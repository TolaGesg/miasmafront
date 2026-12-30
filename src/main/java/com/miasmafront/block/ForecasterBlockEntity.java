package com.miasmafront.block;

import com.miasmafront.config.MiasmaConfig;
import com.miasmafront.miasma.MiasmaManager;
import com.miasmafront.miasma.MiasmaStormBroadcaster;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * 气压预警仪方块实体（继承 Create KineticBlockEntity）：
 * - 常规档（16~63 RPM）：32 格广播半径，判断未来 1 游戏日内趋势
 * - 精密档（>= 64 RPM）：64 格广播半径，实时解算精确倒计时与预估风暴峰值等级
 * - 工程师护目镜独占详细面板（不向 Jade 暴露内部数据），支持红石比较器线性预警信号
 */
public class ForecasterBlockEntity extends KineticBlockEntity {

    private boolean stormActive = false;
    private long ticksUntilStorm = -1L;
    private long stormRemainingTicks = 0L;
    private int predictedPeakLevel = 0;
    private int comparatorSignal = 0;
    private int syncTicker = 0;

    public ForecasterBlockEntity(BlockEntityType<?> typeIn, BlockPos pos, BlockState state) {
        super(typeIn, pos, state);
    }

    @Override
    public float calculateStressApplied() {
        float impact = MiasmaConfig.FORECASTER_STRESS_IMPACT.get().floatValue();
        this.lastStressApplied = impact;
        return impact;
    }

    public int getComparatorSignal() {
        return comparatorSignal;
    }

    private boolean isRunning() {
        return !isOverStressed() && Math.abs(getSpeed()) >= MiasmaConfig.FORECASTER_MIN_RPM.get();
    }

    private boolean isPrecisionMode() {
        return !isOverStressed() && Math.abs(getSpeed()) >= MiasmaConfig.FORECASTER_PRECISION_RPM.get();
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide() || !(level instanceof ServerLevel serverLevel)) {
            return;
        }

        boolean running = isRunning();
        boolean precision = isPrecisionMode();

        // 注册或注销预警仪广播心跳
        if (running && serverLevel.dimension() == Level.OVERWORLD) {
            int radius = precision
                    ? MiasmaConfig.FORECASTER_PRECISION_RADIUS.get()
                    : MiasmaConfig.FORECASTER_NORMAL_RADIUS.get();
            if (syncTicker % 10 == 0) {
                MiasmaStormBroadcaster.registerForecaster(worldPosition, radius, serverLevel.getGameTime());
            }
        } else {
            MiasmaStormBroadcaster.unregisterForecaster(worldPosition);
        }

        // 每 20 ticks（1 秒）刷新一次预测数据、比较器信号并同步给客户端护目镜
        syncTicker++;
        if (syncTicker >= 20) {
            syncTicker = 0;
            ServerLevel overworld = serverLevel.getServer().overworld();
            this.stormActive = MiasmaManager.isStormActive(overworld);
            this.ticksUntilStorm = MiasmaManager.getTicksUntilNextStorm(overworld);
            this.stormRemainingTicks = MiasmaManager.getStormRemainingTicks(overworld);
            this.predictedPeakLevel = MiasmaManager.getPredictedStormPeakLevel(overworld);

            int nextSignal = computeComparatorSignal(running);
            if (nextSignal != this.comparatorSignal) {
                this.comparatorSignal = nextSignal;
                serverLevel.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
            sendData();
        }
    }

    private int computeComparatorSignal(boolean running) {
        if (!running) return 0;
        if (stormActive) return 15;
        if (ticksUntilStorm > 0L && ticksUntilStorm < 12000L) {
            int sig = 1 + (int) Math.floor(((12000L - ticksUntilStorm) / 12000.0) * 14.0);
            return Math.max(1, Math.min(14, sig));
        }
        return 0;
    }

    @Override
    public void remove() {
        if (level != null && !level.isClientSide()) {
            MiasmaStormBroadcaster.unregisterForecaster(worldPosition);
        }
        super.remove();
    }

    /**
     * 空手右键快捷检视回显到 ActionBar 的核心单行文本
     */
    public Component getQuickInspectMessage() {
        int minRpm = (int) Math.round(MiasmaConfig.FORECASTER_MIN_RPM.get());
        int precRpm = (int) Math.round(MiasmaConfig.FORECASTER_PRECISION_RPM.get());
        Component prefix = Component.literal("[气压预警仪] ").withStyle(ChatFormatting.GRAY);

        if (!isRunning()) {
            return prefix.copy().append(
                    Component.literal("转速不足（需至少 " + minRpm + " RPM）").withStyle(ChatFormatting.RED));
        }

        if (isPrecisionMode()) {
            if (stormActive) {
                String rem = stormRemainingTicks >= 0L
                        ? "预计剩余 " + MiasmaManager.formatCountdown(stormRemainingTicks)
                        : "持续封锁中";
                return prefix.copy().append(
                        Component.literal("蚀骨毒暴肆虐中（" + rem + "）").withStyle(ChatFormatting.RED));
            }
            if (ticksUntilStorm > 0L) {
                return prefix.copy().append(
                        Component.literal("下次毒暴：剩余 " + MiasmaManager.formatCountdown(ticksUntilStorm)
                                + "（预估峰值 " + predictedPeakLevel + " 级）").withStyle(ChatFormatting.GOLD));
            }
            return prefix.copy().append(Component.literal("近期气压平稳").withStyle(ChatFormatting.GREEN));
        } else {
            if (stormActive) {
                return prefix.copy().append(
                        Component.literal("蚀骨毒暴肆虐中（提升至 " + precRpm + " RPM 解算精确时间）").withStyle(ChatFormatting.RED));
            }
            if (ticksUntilStorm > 0L && ticksUntilStorm <= 24000L) {
                return prefix.copy().append(
                        Component.literal("今夜将爆发蚀骨毒暴（提升至 " + precRpm + " RPM 解算精确时间）").withStyle(ChatFormatting.GOLD));
            }
            return prefix.copy().append(Component.literal("近期气压平稳").withStyle(ChatFormatting.GREEN));
        }
    }

    /**
     * Create 工程师护目镜（IHaveGoggleInformation）独占悬浮面板
     */
    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);

        int minRpm = (int) Math.round(MiasmaConfig.FORECASTER_MIN_RPM.get());
        int precRpm = (int) Math.round(MiasmaConfig.FORECASTER_PRECISION_RPM.get());

        if (!isRunning()) {
            tooltip.add(Component.literal("    ")
                    .append(Component.literal("状态：").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal("转速不足（需至少 " + minRpm + " RPM）").withStyle(ChatFormatting.RED)));
            return true;
        }

        if (isPrecisionMode()) {
            int radius = MiasmaConfig.FORECASTER_PRECISION_RADIUS.get();
            tooltip.add(Component.literal("    ")
                    .append(Component.literal("状态：").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal("精密演算中（广播半径 " + radius + " 格）").withStyle(ChatFormatting.AQUA)));

            if (stormActive) {
                String rem = stormRemainingTicks >= 0L
                        ? "预计剩余 " + MiasmaManager.formatCountdown(stormRemainingTicks)
                        : "持续状态";
                tooltip.add(Component.literal("    ")
                        .append(Component.literal("当前状态：").withStyle(ChatFormatting.GRAY))
                        .append(Component.literal("蚀骨毒暴肆虐中（" + rem + "）").withStyle(ChatFormatting.RED)));
            } else if (ticksUntilStorm > 0L) {
                tooltip.add(Component.literal("    ")
                        .append(Component.literal("下次毒暴：").withStyle(ChatFormatting.GRAY))
                        .append(Component.literal("剩余 " + MiasmaManager.formatCountdown(ticksUntilStorm)
                                + "（预估峰值 " + predictedPeakLevel + " 级）").withStyle(ChatFormatting.GOLD)));
            } else {
                tooltip.add(Component.literal("    ")
                        .append(Component.literal("气象趋势：").withStyle(ChatFormatting.GRAY))
                        .append(Component.literal("近期气压平稳").withStyle(ChatFormatting.GREEN)));
            }
        } else {
            int radius = MiasmaConfig.FORECASTER_NORMAL_RADIUS.get();
            tooltip.add(Component.literal("    ")
                    .append(Component.literal("状态：").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal("常规监测中（广播半径 " + radius + " 格）").withStyle(ChatFormatting.GREEN)));

            if (stormActive) {
                tooltip.add(Component.literal("    ")
                        .append(Component.literal("气象趋势：").withStyle(ChatFormatting.GRAY))
                        .append(Component.literal("蚀骨毒暴肆虐中（提升至 " + precRpm + " RPM 解算精确时间）").withStyle(ChatFormatting.RED)));
            } else if (ticksUntilStorm > 0L && ticksUntilStorm <= 24000L) {
                tooltip.add(Component.literal("    ")
                        .append(Component.literal("气象趋势：").withStyle(ChatFormatting.GRAY))
                        .append(Component.literal("今夜将爆发蚀骨毒暴（提升至 " + precRpm + " RPM 解算精确时间）").withStyle(ChatFormatting.GOLD)));
            } else {
                tooltip.add(Component.literal("    ")
                        .append(Component.literal("气象趋势：").withStyle(ChatFormatting.GRAY))
                        .append(Component.literal("近期气压平稳").withStyle(ChatFormatting.GREEN)));
            }
        }
        return true;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putBoolean("StormActive", stormActive);
        tag.putLong("TicksUntilStorm", ticksUntilStorm);
        tag.putLong("StormRemaining", stormRemainingTicks);
        tag.putInt("PredictedPeak", predictedPeakLevel);
        tag.putInt("CompSignal", comparatorSignal);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        stormActive = tag.getBoolean("StormActive");
        ticksUntilStorm = tag.contains("TicksUntilStorm") ? tag.getLong("TicksUntilStorm") : -1L;
        stormRemainingTicks = tag.getLong("StormRemaining");
        predictedPeakLevel = tag.getInt("PredictedPeak");
        comparatorSignal = tag.getInt("CompSignal");
    }
}
