package com.miasmafront.block;

import com.miasmafront.config.MiasmaConfig;
import com.miasmafront.miasma.MiasmaManager;
import com.miasmafront.registry.ModItems;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.List;

/**
 * 毒雾冷凝器方块实体：
 * - 强制露天毒区（净气区外且环境毒雾 >= 2 级）
 * - 每满 1200 冷凝点凝结 1 颗瘴气结晶（常态每秒 L * (|RPM|>=128 ? 1.5 : 1.0)，毒暴期间 ×5.0）
 * - 侧面仅暴露只出不进的结晶抽取接口
 */
public class CondenserBlockEntity extends KineticBlockEntity {

    public static final int STATUS_LOW_RPM = 1;
    public static final int STATUS_INSIDE_SHIELD = 2;
    public static final int STATUS_LOW_MIASMA = 3;
    public static final int STATUS_FULL = 4;
    public static final int STATUS_RUNNING = 5;

    private final ItemStackHandler outputInventory;
    private final IItemHandler extractOnlyHandler;

    private double progress = 0.0;
    private int status = STATUS_LOW_RPM;
    private boolean stormBoosted = false;
    private int secondTicker = 0;

    public CondenserBlockEntity(BlockEntityType<?> typeIn, BlockPos pos, BlockState state) {
        super(typeIn, pos, state);
        this.outputInventory = new ItemStackHandler(1) {
            @Override
            protected void onContentsChanged(int slot) {
                setChanged();
                sendData();
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return stack.is(ModItems.MIASMA_CRYSTAL.get());
            }
        };

        // 外部自动化只出不进（供侧面漏斗/溜槽抽取瘴气结晶）
        this.extractOnlyHandler = new IItemHandler() {
            @Override public int getSlots() { return 1; }
            @Override public ItemStack getStackInSlot(int slot) { return outputInventory.getStackInSlot(0); }
            @Override public int getSlotLimit(int slot) { return 64; }
            @Override public boolean isItemValid(int slot, ItemStack stack) { return false; }
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return outputInventory.extractItem(0, amount, simulate);
            }
        };
    }

    public IItemHandler getExtractOnlyHandler() {
        return extractOnlyHandler;
    }

    public ItemStack extractAllCrystals() {
        ItemStack current = outputInventory.getStackInSlot(0);
        if (current.isEmpty()) return ItemStack.EMPTY;
        return outputInventory.extractItem(0, current.getCount(), false);
    }

    public void dropContents() {
        if (level == null) return;
        ItemStack stack = outputInventory.getStackInSlot(0);
        if (!stack.isEmpty()) {
            SimpleContainer c = new SimpleContainer(1);
            c.setItem(0, stack);
            Containers.dropContents(level, worldPosition, c);
        }
    }

    @Override
    public float calculateStressApplied() {
        float impact = MiasmaConfig.CONDENSER_STRESS_IMPACT.get().floatValue();
        this.lastStressApplied = impact;
        return impact;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide() || !(level instanceof ServerLevel serverLevel)) {
            return;
        }

        secondTicker++;
        if (secondTicker < 20) {
            return;
        }
        secondTicker = 0;

        double absRpm = Math.abs(getSpeed());
        double minRpm = MiasmaConfig.CONDENSER_MIN_RPM.get();
        this.stormBoosted = false;

        if (isOverStressed() || absRpm < minRpm) {
            this.status = STATUS_LOW_RPM;
            sendData();
            return;
        }

        if (serverLevel.dimension() != Level.OVERWORLD) {
            this.status = STATUS_LOW_MIASMA;
            sendData();
            return;
        }

        Vec3 center = Vec3.atCenterOf(worldPosition);
        if (MiasmaManager.isInsideFixedShield(serverLevel, center)) {
            this.status = STATUS_INSIDE_SHIELD;
            sendData();
            return;
        }

        int ambient = MiasmaManager.getAmbientMiasmaLevelAt(serverLevel, center);
        if (ambient < 2) {
            this.status = STATUS_LOW_MIASMA;
            sendData();
            return;
        }

        ItemStack stored = outputInventory.getStackInSlot(0);
        if (stored.getCount() >= 64) {
            this.status = STATUS_FULL;
            sendData();
            return;
        }

        this.status = STATUS_RUNNING;
        double speedMult = absRpm >= 128.0 ? 1.5 : 1.0;
        double gain = ambient * speedMult;

        if (MiasmaManager.isStormActive(serverLevel)) {
            this.stormBoosted = true;
            gain *= MiasmaConfig.CONDENSER_STORM_MULTIPLIER.get();
        }

        double threshold = Math.max(10.0, MiasmaConfig.CONDENSER_POINTS_PER_CRYSTAL.get());
        this.progress += gain;

        while (this.progress >= threshold) {
            ItemStack cur = outputInventory.getStackInSlot(0);
            if (cur.getCount() >= 64) {
                this.progress = threshold;
                this.status = STATUS_FULL;
                break;
            }
            this.progress -= threshold;
            outputInventory.insertItem(0, new ItemStack(ModItems.MIASMA_CRYSTAL.get(), 1), false);
        }

        setChanged();
        sendData();
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);

        int minRpm = (int) Math.round(MiasmaConfig.CONDENSER_MIN_RPM.get());
        Component statusComp = switch (status) {
            case STATUS_RUNNING -> Component.literal("冷凝作业中").withStyle(ChatFormatting.GREEN);
            case STATUS_INSIDE_SHIELD -> Component.literal("位于净气区内（已暂停）").withStyle(ChatFormatting.YELLOW);
            case STATUS_LOW_MIASMA -> Component.literal("环境毒雾不足 2 级（已暂停）").withStyle(ChatFormatting.GRAY);
            case STATUS_FULL -> Component.literal("结晶舱已满").withStyle(ChatFormatting.GOLD);
            default -> Component.literal("转速不足（需至少 " + minRpm + " RPM）").withStyle(ChatFormatting.RED);
        };

        tooltip.add(Component.literal("    ")
                .append(Component.literal("状态：").withStyle(ChatFormatting.GRAY))
                .append(statusComp));

        double threshold = Math.max(10.0, MiasmaConfig.CONDENSER_POINTS_PER_CRYSTAL.get());
        int pct = Math.min(100, (int) Math.floor((progress / threshold) * 100.0));
        int count = outputInventory.getStackInSlot(0).getCount();

        tooltip.add(Component.literal("    ")
                .append(Component.literal("冷凝进度：").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(pct + "%").withStyle(ChatFormatting.AQUA))
                .append(Component.literal("  |  结晶存量：").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(count + " / 64").withStyle(ChatFormatting.WHITE)));

        if (stormBoosted && status == STATUS_RUNNING) {
            tooltip.add(Component.literal("    ")
                    .append(Component.literal("蚀骨毒暴加速：产率 ×" + String.format("%.0f", MiasmaConfig.CONDENSER_STORM_MULTIPLIER.get()))
                            .withStyle(ChatFormatting.GOLD)));
        }
        return true;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put("Output", outputInventory.serializeNBT(registries));
        tag.putDouble("Progress", progress);
        tag.putInt("Status", status);
        tag.putBoolean("StormBoosted", stormBoosted);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (tag.contains("Output")) {
            outputInventory.deserializeNBT(registries, tag.getCompound("Output"));
        }
        progress = tag.getDouble("Progress");
        status = tag.contains("Status") ? tag.getInt("Status") : STATUS_LOW_RPM;
        stormBoosted = tag.getBoolean("StormBoosted");
    }
}
