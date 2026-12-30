package com.miasmafront.block;

import com.miasmafront.config.MiasmaConfig;
import com.miasmafront.item.GasMaskItem;
import com.miasmafront.item.UpgradeChipItem;
import com.miasmafront.menu.PurifierMenu;
import com.miasmafront.miasma.MiasmaManager;
import com.miasmafront.miasma.MiasmaSavedData;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 大气净化器动力学方块实体（Create KineticBlockEntity + 工程师护目镜 + 断供预警 + 客户端状态同步）
 */
public class PurifierBlockEntity extends KineticBlockEntity implements MenuProvider {

    public static final int FUEL_SLOT = 0;
    public static final int FLUID_CAPACITY = 4000;

    public static final int STATUS_REDSTONE = 1;
    public static final int STATUS_LOW_RPM  = 2;
    public static final int STATUS_NO_FUEL  = 3;
    public static final int STATUS_STANDBY    = 4;
    public static final int STATUS_RUNNING    = 5;
    public static final int STATUS_UNANCHORED = 6;
    public static final int STATUS_HIGH_ALTITUDE = 7;

    private final PurifierTier tier;
    private final ItemStackHandler inventory;
    private final IItemHandler automationItemHandler;
    private final FluidTank fluidTank;
    private final IFluidHandler inputOnlyFluidHandler;

    private double pfuStored = 0.0;
    private double pfuMax = 600.0;

    private int status = STATUS_LOW_RPM;
    private int effectiveStrength;
    private int effectiveRadius;
    private double pfuPerSec = 1.0;
    private int fluidBoostCode = 0;

    private boolean lowFuelWarned = false;
    private int secondTicker = 0;
    private int syncNodeTicker = 0;
    private int clientSyncTicker = 0;
    private int lastComparatorSignal = -1;
    private final Set<BlockPos> boundDiffusers = new LinkedHashSet<>();
    private int activeDiffuserCount = 0;

    public final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> (int) Math.round(pfuStored);
                case 1 -> Math.max(1, (int) Math.round(pfuMax));
                case 2 -> effectiveStrength;
                case 3 -> effectiveRadius;
                case 4 -> (int) Math.round(pfuPerSec * 100.0);
                case 5 -> status;
                case 6 -> (int) Math.round(Math.abs(getSpeed()));
                case 7 -> fluidTank.getFluidAmount();
                case 8 -> fluidBoostCode;
                case 9 -> (int) Math.round(tier.getMinRpm());
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> pfuStored = value;
                case 1 -> pfuMax = Math.max(1, value);
                case 2 -> effectiveStrength = value;
                case 3 -> effectiveRadius = value;
                case 4 -> pfuPerSec = value / 100.0;
                case 5 -> status = value;
                case 8 -> fluidBoostCode = value;
            }
        }

        @Override
        public int getCount() { return 10; }
    };

    public PurifierBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.tier = (state.getBlock() instanceof PurifierBlock pb) ? pb.getTier() : PurifierTier.TIER_1;
        this.effectiveStrength = tier.getBaseStrength();
        this.effectiveRadius = tier.getBaseRadius();

        this.inventory = new ItemStackHandler(1 + tier.getChipSlots()) {
            @Override
            protected void onContentsChanged(int slot) {
                setChanged();
                recalculateStats(status == STATUS_RUNNING || status == STATUS_STANDBY);
                sendData();
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                if (slot == FUEL_SLOT) {
                    return PurifierFuelSystem.getAcceptedPfu(tier, stack) > 0;
                }
                return stack.getItem() instanceof UpgradeChipItem;
            }

            @Override
            public int getSlotLimit(int slot) {
                return slot == FUEL_SLOT ? 64 : 1;
            }
        };

        this.automationItemHandler = new IItemHandler() {
            @Override public int getSlots() { return 1; }
            @Override public ItemStack getStackInSlot(int slot) { return slot == 0 ? inventory.getStackInSlot(FUEL_SLOT) : ItemStack.EMPTY; }
            @Override public int getSlotLimit(int slot) { return 64; }
            @Override public boolean isItemValid(int slot, ItemStack stack) {
                return slot == 0 && PurifierFuelSystem.getAcceptedPfu(tier, stack) > 0;
            }
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (slot != 0 || PurifierFuelSystem.getAcceptedPfu(tier, stack) <= 0) return stack;
                return inventory.insertItem(FUEL_SLOT, stack, simulate);
            }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
                // 严禁外部物流抽走芯片或滤材
                return ItemStack.EMPTY;
            }
        };

        this.fluidTank = new FluidTank(FLUID_CAPACITY, PurifierFuelSystem::isSupportedFluid) {
            @Override
            protected void onContentsChanged() {
                setChanged();
                sendData();
            }
        };

        this.inputOnlyFluidHandler = new IFluidHandler() {
            @Override public int getTanks() { return 1; }
            @Override public FluidStack getFluidInTank(int tank) { return fluidTank.getFluidInTank(tank); }
            @Override public int getTankCapacity(int tank) { return fluidTank.getTankCapacity(tank); }
            @Override public boolean isFluidValid(int tank, FluidStack stack) { return fluidTank.isFluidValid(tank, stack); }
            @Override public int fill(FluidStack resource, FluidAction action) { return fluidTank.fill(resource, action); }
            @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }
            @Override public FluidStack drain(int maxDrain, FluidAction action) { return FluidStack.EMPTY; }
        };
    }

    public PurifierTier getTier() { return tier; }
    public ItemStackHandler getInventory() { return inventory; }
    public IItemHandler getAutomationItemHandler() { return automationItemHandler; }
    public FluidTank getFluidTank() { return fluidTank; }
    public IFluidHandler getInputOnlyFluidHandler() { return inputOnlyFluidHandler; }
    public int getStatus() { return status; }
    public int getEffectiveRadius() { return effectiveRadius; }
    public int getEffectiveStrength() { return effectiveStrength; }
    public int getFluidBoostCode() { return fluidBoostCode; }

    @Override
    public float calculateStressApplied() {
        float impact = tier.getStressImpact();
        this.lastStressApplied = impact;
        return impact;
    }

    public void recalculateStats(boolean fluidBoostActive) {
        int strength = tier.getBaseStrength();
        int radius = tier.getBaseRadius();
        double chipMultProduct = 1.0;

        // 所有通用插槽芯片能耗倍率逐枚独立叠乘
        for (int i = 1; i < inventory.getSlots(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (stack.getItem() instanceof UpgradeChipItem chip) {
                chipMultProduct *= chip.getEnergyMultiplier();
                switch (chip.getChipType()) {
                    case RANGE -> radius += chip.getRangeBonus();
                    case STRENGTH -> strength += chip.getStrengthBonus();
                    default -> {}
                }
            }
        }

        double fluidFuelMult = 1.0;
        PurifierFuelSystem.FluidBoostTier activeBoost = PurifierFuelSystem.FluidBoostTier.NONE;

        if (tier.supportsFluidBoost() && !fluidTank.isEmpty()) {
            PurifierFuelSystem.FluidBoostTier candidate = PurifierFuelSystem.classifyFluid(fluidTank.getFluid());
            if (candidate != PurifierFuelSystem.FluidBoostTier.NONE
                    && fluidTank.getFluidAmount() >= candidate.getMbPerSec()) {
                activeBoost = candidate;
                if (fluidBoostActive) {
                    strength += candidate.getStrengthBonus();
                    radius += candidate.getRadiusBonus();
                    fluidFuelMult = candidate.getFuelMultiplier();
                }
            }
        }

        double minMult = MiasmaConfig.MIN_ENERGY_MULTIPLIER.get();
        double totalChipMult = Math.max(minMult, chipMultProduct);
        int activeDiffs = countActiveDiffusers();
        this.activeDiffuserCount = activeDiffs;
        double diffuserMult = activeDiffs > 0
                ? Math.pow(MiasmaConfig.DIFFUSER_COST_MULTIPLIER.get(), activeDiffs)
                : 1.0;
        double rate = tier.getBasePfuPerSec() * totalChipMult * fluidFuelMult * diffuserMult;

        this.effectiveStrength = strength;
        this.effectiveRadius = radius;
        this.pfuPerSec = Math.max(0.05, rate);
        this.fluidBoostCode = activeBoost.getCode();
    }

    public boolean bindDiffuser(BlockPos diffuserPos, int maxLimit) {
        BlockPos immutable = diffuserPos.immutable();
        pruneInvalidDiffusers();
        if (boundDiffusers.contains(immutable)) {
            return true;
        }
        if (boundDiffusers.size() >= maxLimit) {
            return false;
        }
        boundDiffusers.add(immutable);
        setChanged();
        recalculateStats(status == STATUS_RUNNING || status == STATUS_STANDBY);
        sendData();
        return true;
    }

    public void unbindDiffuser(BlockPos diffuserPos) {
        if (boundDiffusers.remove(diffuserPos)) {
            setChanged();
            recalculateStats(status == STATUS_RUNNING || status == STATUS_STANDBY);
            sendData();
        }
    }

    private void pruneInvalidDiffusers() {
        if (level == null || level.isClientSide() || boundDiffusers.isEmpty()) return;
        Iterator<BlockPos> it = boundDiffusers.iterator();
        boolean changed = false;
        while (it.hasNext()) {
            BlockPos dp = it.next();
            if (level.isLoaded(dp)) {
                if (!(level.getBlockEntity(dp) instanceof AirDiffuserBlockEntity dbe)
                        || !worldPosition.equals(dbe.getBoundPurifierPos())) {
                    it.remove();
                    changed = true;
                }
            }
        }
        if (changed) setChanged();
    }

    private int countActiveDiffusers() {
        if (level == null || level.isClientSide()) {
            return activeDiffuserCount;
        }
        pruneInvalidDiffusers();
        int count = 0;
        for (BlockPos dp : boundDiffusers) {
            if (level.isLoaded(dp) && level.getBlockEntity(dp) instanceof AirDiffuserBlockEntity dbe) {
                if (!dbe.isRedstoneDisabled() && !level.hasNeighborSignal(dp)) {
                    count++;
                }
            }
        }
        return count;
    }

    /**
     * 红石比较器输出（0~15）：读取当前缓冲余量 + 燃料槽内滤材折算储量占满载容量的比例
     */
    public int getComparatorSignal() {
        ItemStack slotStack = inventory.getStackInSlot(FUEL_SLOT);
        int perItem = PurifierFuelSystem.getAcceptedPfu(tier, slotStack);
        double totalPfu = pfuStored + (perItem > 0 ? (double) slotStack.getCount() * perItem : 0.0);
        if (totalPfu <= 0.01) {
            return 0;
        }
        double unitPfu = perItem > 0 ? perItem : Math.max(600.0, pfuMax);
        double fullCapacity = unitPfu * 64.0;
        int sig = (int) Math.floor((totalPfu / fullCapacity) * 14.0) + 1;
        return Math.max(1, Math.min(15, sig));
    }

    private void updateComparatorIfChanged(ServerLevel serverLevel) {
        int sig = getComparatorSignal();
        if (sig != lastComparatorSignal) {
            lastComparatorSignal = sig;
            serverLevel.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    /**
     * 计算当前总剩余续航秒数（当前燃烧余量 + 槽位同类备用燃料折算）
     */
    public int getTotalRemainingSeconds() {
        double totalPfu = pfuStored;
        ItemStack slotStack = inventory.getStackInSlot(FUEL_SLOT);
        int perItem = PurifierFuelSystem.getAcceptedPfu(tier, slotStack);
        if (perItem > 0) {
            totalPfu += (double) slotStack.getCount() * perItem;
        }
        return (int) Math.round(totalPfu / Math.max(0.05, pfuPerSec));
    }

    private void notifyNearbyPlayers(ServerLevel serverLevel, Component msg, boolean emergency) {
        double range = effectiveRadius + 12.0;
        double rangeSq = range * range;
        Vec3 center = Vec3.atCenterOf(worldPosition);
        for (ServerPlayer sp : serverLevel.players()) {
            double dx = sp.getX() - center.x;
            double dz = sp.getZ() - center.z;
            if (dx * dx + dz * dz <= rangeSq) {
                sp.sendSystemMessage(msg);
                serverLevel.playSound(null, sp.getX(), sp.getY(), sp.getZ(),
                        emergency ? SoundEvents.BELL_RESONATE : SoundEvents.NOTE_BLOCK_PLING.value(),
                        SoundSource.BLOCKS, 0.85f, emergency ? 0.6f : 0.9f);
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide() || !(level instanceof ServerLevel serverLevel)) {
            return;
        }

        int prevStatus = this.status;

        // 0. 物理子世界 / 移动结构停机兜底：未锚定于稳固地面时强制锁死
        if (MiasmaManager.isInPhysicsOrContraptionWorld(serverLevel, worldPosition)) {
            this.status = STATUS_UNANCHORED;
            recalculateStats(false);
            updateActiveStateAndNode(serverLevel, false, prevStatus != this.status);
            return;
        }

        // 0.5 高空强风切变硬限制：海拔 Y > 105 无法撑开正压气幕，强制停机并注销净气区
        if (MiasmaManager.isAboveWindShearAltitude(worldPosition)) {
            this.status = STATUS_HIGH_ALTITUDE;
            recalculateStats(false);
            updateActiveStateAndNode(serverLevel, false, prevStatus != this.status);
            return;
        }

        int ambientLevel = MiasmaManager.getAmbientMiasmaLevelAt(serverLevel, Vec3.atCenterOf(worldPosition));

        // 1. 红石关停
        if (level.hasNeighborSignal(worldPosition)) {
            this.status = STATUS_REDSTONE;
            recalculateStats(false);
            updateActiveStateAndNode(serverLevel, false, prevStatus != this.status);
            return;
        }

        // 2. 动力不足或过载
        double currentRpm = Math.abs(getSpeed());
        if (isOverStressed() || currentRpm < tier.getMinRpm()) {
            this.status = STATUS_LOW_RPM;
            recalculateStats(false);
            if (prevStatus == STATUS_RUNNING && ambientLevel > 0) {
                notifyNearbyPlayers(serverLevel,
                        Component.translatable("message.miasmafront.alert_shutdown").withStyle(ChatFormatting.RED),
                        true);
            }
            updateActiveStateAndNode(serverLevel, false, prevStatus != this.status);
            return;
        }

        // 3. 燃料耗尽
        ItemStack fuelStack = inventory.getStackInSlot(FUEL_SLOT);
        int slotFuelPfu = PurifierFuelSystem.getAcceptedPfu(tier, fuelStack);
        if (pfuStored <= 0.0 && slotFuelPfu <= 0) {
            this.status = STATUS_NO_FUEL;
            recalculateStats(false);
            if (prevStatus == STATUS_RUNNING && ambientLevel > 0) {
                notifyNearbyPlayers(serverLevel,
                        Component.translatable("message.miasmafront.alert_shutdown").withStyle(ChatFormatting.RED),
                        true);
            }
            updateActiveStateAndNode(serverLevel, false, prevStatus != this.status);
            return;
        }

        // 4. 智能待机（环境常规毒雾 == 0）
        if (ambientLevel <= 0) {
            this.status = STATUS_STANDBY;
            recalculateStats(true);
            updateActiveStateAndNode(serverLevel, false, prevStatus != this.status);
            return;
        }

        // 5. 净化运转中
        if (pfuStored <= 0.0 && slotFuelPfu > 0) {
            fuelStack.shrink(1);
            pfuStored = slotFuelPfu;
            pfuMax = slotFuelPfu;
            setChanged();
        }

        this.status = STATUS_RUNNING;
        recalculateStats(true);

        double pfuThisTick = this.pfuPerSec / 20.0;
        pfuStored = Math.max(0.0, pfuStored - pfuThisTick);

        secondTicker++;
        if (secondTicker >= 20) {
            secondTicker = 0;
            if (tier.supportsFluidBoost() && fluidBoostCode != 0) {
                PurifierFuelSystem.FluidBoostTier boost = PurifierFuelSystem.FluidBoostTier.byCode(fluidBoostCode);
                int mbCost = boost.getMbPerSec();
                if (mbCost > 0 && fluidTank.getFluidAmount() >= mbCost) {
                    fluidTank.drain(mbCost, IFluidHandler.FluidAction.EXECUTE);
                }
            }

            // 低燃料预警判定（首次跌破配置秒数时广播，补充后重置）
            int warnSec = MiasmaConfig.LOW_FUEL_WARNING_SECONDS.get();
            int totalRemain = getTotalRemainingSeconds();
            if (totalRemain < warnSec) {
                if (!lowFuelWarned) {
                    lowFuelWarned = true;
                    notifyNearbyPlayers(serverLevel,
                            Component.translatable("message.miasmafront.alert_low_fuel").withStyle(ChatFormatting.YELLOW),
                            false);
                }
            } else if (totalRemain > warnSec + 15) {
                lowFuelWarned = false;
            }
            setChanged();
        }

        updateActiveStateAndNode(serverLevel, true, prevStatus != this.status);
    }

    private void updateActiveStateAndNode(ServerLevel serverLevel, boolean isRunning, boolean statusChanged) {
        BlockState state = getBlockState();
        if (state.getBlock() instanceof PurifierBlock && state.getValue(PurifierBlock.ACTIVE) != isRunning) {
            serverLevel.setBlock(worldPosition, state.setValue(PurifierBlock.ACTIVE, isRunning), Block.UPDATE_ALL);
        }

        syncNodeTicker++;
        if (syncNodeTicker >= 10 || statusChanged) {
            syncNodeTicker = 0;
            if (serverLevel.dimension() == Level.OVERWORLD) {
                MiasmaSavedData data = MiasmaSavedData.get(serverLevel);
                if (isRunning) {
                    boolean boostedT3 = tier.supportsFluidBoost()
                            && PurifierFuelSystem.FluidBoostTier.byCode(fluidBoostCode).isHighTierCatalytic();
                    data.updateNode(worldPosition, effectiveRadius, effectiveStrength, boostedT3);
                } else {
                    data.removeNode(worldPosition);
                }
            }
        }

        // 每 2 秒或状态变化时同步客户端数据包（用于工程师护目镜与手持扳手边界渲染），并刷新红石比较器信号
        clientSyncTicker++;
        if (clientSyncTicker >= 40 || statusChanged) {
            clientSyncTicker = 0;
            updateComparatorIfChanged(serverLevel);
            sendData();
        }
    }

    /**
     * Create 工程师护目镜（IHaveGoggleInformation）悬浮信息面板：
     * 先调用 super.addToGoggleTooltip 显示 Create 原生应力与转速，再追加净化器运行状态与 T3 储罐信息
     */
    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);

        // 1. 当前运行状态
        Component statusComp = switch (status) {
            case STATUS_RUNNING -> Component.translatable("gui.miasmafront.status.running").withStyle(ChatFormatting.GREEN);
            case STATUS_STANDBY -> Component.translatable("gui.miasmafront.status.standby").withStyle(ChatFormatting.AQUA);
            case STATUS_REDSTONE -> Component.translatable("gui.miasmafront.status.redstone").withStyle(ChatFormatting.RED);
            case STATUS_NO_FUEL -> Component.translatable("gui.miasmafront.status.no_fuel").withStyle(ChatFormatting.YELLOW);
            case STATUS_UNANCHORED -> Component.literal("未锚定于稳固地面，设备锁死").withStyle(ChatFormatting.RED);
            case STATUS_HIGH_ALTITUDE -> Component.literal(MiasmaManager.HIGH_ALTITUDE_WARNING).withStyle(ChatFormatting.RED);
            default -> Component.translatable("gui.miasmafront.status.low_rpm", (int) Math.round(tier.getMinRpm())).withStyle(ChatFormatting.RED);
        };
        tooltip.add(Component.literal("    ").append(Component.literal("状态: ").withStyle(ChatFormatting.GRAY)).append(statusComp));

        // 2. 净化强度与圆柱体半径
        tooltip.add(Component.literal("    ")
                .append(Component.literal("净化强度: ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(effectiveStrength + " 级").withStyle(ChatFormatting.AQUA))
                .append(Component.literal("  |  覆盖半径: ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(effectiveRadius + " 格").withStyle(ChatFormatting.WHITE)));

        // 3. 消耗速率与剩余续航
        int sec = getTotalRemainingSeconds();
        String timeStr = formatDuration(sec);
        tooltip.add(Component.literal("    ")
                .append(Component.literal("消耗速率: ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(String.format("%.1f / 秒", pfuPerSec)).withStyle(ChatFormatting.GOLD))
                .append(Component.literal("  |  剩余续航: ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(timeStr).withStyle(sec < MiasmaConfig.LOW_FUEL_WARNING_SECONDS.get() ? ChatFormatting.RED : ChatFormatting.GREEN)));

        // 4. T3 背面流体储罐与增幅档位
        if (tier.supportsFluidBoost()) {
            FluidStack fs = fluidTank.getFluid();
            if (fs.isEmpty()) {
                tooltip.add(Component.literal("    ").append(
                        Component.literal("背面储罐: 空 (0 / " + FLUID_CAPACITY + " mB)").withStyle(ChatFormatting.DARK_GRAY)));
            } else {
                tooltip.add(Component.literal("    ").append(
                        Component.literal("背面储罐: ").withStyle(ChatFormatting.GRAY)
                                .append(fs.getHoverName().copy().withStyle(ChatFormatting.AQUA))
                                .append(Component.literal(" " + fs.getAmount() + " / " + FLUID_CAPACITY + " mB").withStyle(ChatFormatting.GRAY))));
                var boostComp = PurifierFuelSystem.formatBoostTooltip(fluidBoostCode);
                if (boostComp != null) {
                    tooltip.add(Component.literal("    ").append(boostComp.withStyle(ChatFormatting.GOLD)));
                }
            }
        }
        return true;
    }

    private static String formatDuration(int totalSec) {
        if (totalSec <= 0) return "0秒";
        if (totalSec >= 3600) {
            return (totalSec / 3600) + "小时" + ((totalSec % 3600) / 60) + "分";
        }
        if (totalSec >= 60) {
            return (totalSec / 60) + "分" + (totalSec % 60) + "秒";
        }
        return totalSec + "秒";
    }

    public void dropContents() {
        if (level == null) return;
        SimpleContainer container = new SimpleContainer(inventory.getSlots());
        for (int i = 0; i < inventory.getSlots(); i++) {
            container.setItem(i, inventory.getStackInSlot(i));
        }
        Containers.dropContents(level, worldPosition, container);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put("Inventory", inventory.serializeNBT(registries));
        tag.putDouble("PfuStored", pfuStored);
        tag.putDouble("PfuMax", pfuMax);
        tag.putInt("RunStatus", status);
        tag.putInt("EffStrength", effectiveStrength);
        tag.putInt("EffRadius", effectiveRadius);
        tag.putDouble("PfuPerSec", pfuPerSec);
        tag.putInt("FluidBoostCode", fluidBoostCode);
        tag.putBoolean("LowFuelWarned", lowFuelWarned);
        tag.putInt("ActiveDiffusers", activeDiffuserCount);
        if (!clientPacket) {
            ListTag diffList = new ListTag();
            for (BlockPos dp : boundDiffusers) {
                CompoundTag dt = new CompoundTag();
                dt.putInt("X", dp.getX());
                dt.putInt("Y", dp.getY());
                dt.putInt("Z", dp.getZ());
                diffList.add(dt);
            }
            tag.put("BoundDiffusers", diffList);
        }
        if (tier.supportsFluidBoost()) {
            CompoundTag tankTag = new CompoundTag();
            fluidTank.writeToNBT(registries, tankTag);
            tag.put("FluidTank", tankTag);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (tag.contains("Inventory")) {
            inventory.deserializeNBT(registries, tag.getCompound("Inventory"));
        }
        pfuStored = tag.getDouble("PfuStored");
        pfuMax = Math.max(1.0, tag.getDouble("PfuMax"));
        status = tag.contains("RunStatus") ? tag.getInt("RunStatus") : STATUS_LOW_RPM;
        if (tag.contains("EffStrength")) effectiveStrength = tag.getInt("EffStrength");
        if (tag.contains("EffRadius")) effectiveRadius = tag.getInt("EffRadius");
        if (tag.contains("PfuPerSec")) pfuPerSec = Math.max(0.05, tag.getDouble("PfuPerSec"));
        fluidBoostCode = tag.getInt("FluidBoostCode");
        lowFuelWarned = tag.getBoolean("LowFuelWarned");
        activeDiffuserCount = tag.getInt("ActiveDiffusers");
        if (!clientPacket && tag.contains("BoundDiffusers")) {
            boundDiffusers.clear();
            ListTag diffList = tag.getList("BoundDiffusers", Tag.TAG_COMPOUND);
            for (int i = 0; i < diffList.size(); i++) {
                CompoundTag dt = diffList.getCompound(i);
                boundDiffusers.add(new BlockPos(dt.getInt("X"), dt.getInt("Y"), dt.getInt("Z")));
            }
        }
        if (tier.supportsFluidBoost() && tag.contains("FluidTank")) {
            fluidTank.readFromNBT(registries, tag.getCompound("FluidTank"));
        }
        if (!clientPacket) {
            recalculateStats(status == STATUS_RUNNING);
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.miasmafront.purifier_" + tier.getId());
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        recalculateStats(status == STATUS_RUNNING || status == STATUS_STANDBY);
        return new PurifierMenu(containerId, playerInventory, this, this.dataAccess);
    }
}
