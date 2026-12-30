package com.miasmafront.block;

import com.miasmafront.config.MiasmaConfig;
import com.miasmafront.miasma.MiasmaManager;
import com.miasmafront.miasma.MiasmaSavedData;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 净气导流风口方块实体：
 * - 与绑定的主净化机同步激活状态与净化强度
 * - 通入红石信号可临时关闭并免除主净化机对应的分流消耗
 * - 实现 Create 工程师护目镜面板（IHaveGoggleInformation）
 */
public class AirDiffuserBlockEntity extends BlockEntity implements IHaveGoggleInformation {

    @Nullable
    private BlockPos boundPurifierPos = null;
    private boolean active = false;
    private boolean redstoneDisabled = false;
    private boolean unanchoredLocked = false;
    private boolean highAltitudeLocked = false;
    private int syncedStrength = 0;
    private int ticker = 0;

    public AirDiffuserBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Nullable
    public BlockPos getBoundPurifierPos() {
        return boundPurifierPos;
    }

    public void setBoundPurifierPos(@Nullable BlockPos pos) {
        this.boundPurifierPos = pos == null ? null : pos.immutable();
        setChanged();
        syncToClient();
    }

    public boolean isDiffuserActive() {
        return active;
    }

    public boolean isRedstoneDisabled() {
        return redstoneDisabled;
    }

    public int getEffectiveRadius() {
        return MiasmaConfig.DIFFUSER_RADIUS.get();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AirDiffuserBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        be.ticker++;
        if (be.ticker < 10) return;
        be.ticker = 0;

        boolean prevActive = be.active;
        boolean prevRedstone = be.redstoneDisabled;
        boolean prevLocked = be.unanchoredLocked;
        boolean prevHighAlt = be.highAltitudeLocked;
        int prevStrength = be.syncedStrength;

        // 物理子世界 / 移动结构停机兜底 & 高空强风切变停机判定
        be.unanchoredLocked = MiasmaManager.isInPhysicsOrContraptionWorld(serverLevel, pos);
        be.highAltitudeLocked = MiasmaManager.isAboveWindShearAltitude(pos);
        be.redstoneDisabled = serverLevel.hasNeighborSignal(pos);
        boolean nextActive = false;
        int nextStrength = 0;

        if (!be.unanchoredLocked && !be.highAltitudeLocked && !be.redstoneDisabled && be.boundPurifierPos != null && serverLevel.isLoaded(be.boundPurifierPos)) {
            if (serverLevel.getBlockEntity(be.boundPurifierPos) instanceof PurifierBlockEntity host) {
                if (host.getStatus() == PurifierBlockEntity.STATUS_RUNNING) {
                    nextActive = true;
                    nextStrength = host.getEffectiveStrength();
                }
            } else {
                // 主机方块已不存在，自动解绑
                be.boundPurifierPos = null;
            }
        }

        be.active = nextActive;
        be.syncedStrength = nextStrength;

        if (state.getBlock() instanceof AirDiffuserBlock && state.getValue(AirDiffuserBlock.ACTIVE) != nextActive) {
            serverLevel.setBlock(pos, state.setValue(AirDiffuserBlock.ACTIVE, nextActive), Block.UPDATE_ALL);
        }

        if (serverLevel.dimension() == Level.OVERWORLD) {
            MiasmaSavedData data = MiasmaSavedData.get(serverLevel);
            if (nextActive && be.boundPurifierPos != null) {
                data.updateDiffuser(pos, be.boundPurifierPos, be.getEffectiveRadius(), nextStrength);
            } else {
                data.removeDiffuser(pos);
            }
        }

        if (prevActive != nextActive || prevRedstone != be.redstoneDisabled || prevLocked != be.unanchoredLocked || prevHighAlt != be.highAltitudeLocked || prevStrength != nextStrength) {
            be.setChanged();
            be.syncToClient();
        }
    }

    private void syncToClient() {
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.miasmafront.air_diffuser").withStyle(ChatFormatting.WHITE)));

        Component statusComp;
        if (unanchoredLocked) {
            statusComp = Component.literal("未锚定于稳固地面，设备锁死").withStyle(ChatFormatting.RED);
        } else if (highAltitudeLocked) {
            statusComp = Component.literal(MiasmaManager.HIGH_ALTITUDE_WARNING).withStyle(ChatFormatting.RED);
        } else if (boundPurifierPos == null) {
            statusComp = Component.literal("未绑定主净化机").withStyle(ChatFormatting.YELLOW);
        } else if (redstoneDisabled) {
            statusComp = Component.literal("红石已关闭（免除分流能耗）").withStyle(ChatFormatting.GRAY);
        } else if (active) {
            statusComp = Component.literal("分流净气区开启").withStyle(ChatFormatting.GREEN);
        } else {
            statusComp = Component.literal("待机（等待主机运转）").withStyle(ChatFormatting.AQUA);
        }

        tooltip.add(Component.literal("    ")
                .append(Component.literal("状态：").withStyle(ChatFormatting.GRAY))
                .append(statusComp));

        if (boundPurifierPos != null) {
            tooltip.add(Component.literal("    ")
                    .append(Component.literal("绑定主机：").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal(boundPurifierPos.getX() + ", " + boundPurifierPos.getY() + ", " + boundPurifierPos.getZ())
                            .withStyle(ChatFormatting.WHITE)));
            tooltip.add(Component.literal("    ")
                    .append(Component.literal("同步强度：").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal(syncedStrength + " 级").withStyle(ChatFormatting.AQUA))
                    .append(Component.literal("  |  覆盖半径：").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal(getEffectiveRadius() + " 格").withStyle(ChatFormatting.WHITE)));
        }
        return true;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (boundPurifierPos != null) {
            tag.putInt("HostX", boundPurifierPos.getX());
            tag.putInt("HostY", boundPurifierPos.getY());
            tag.putInt("HostZ", boundPurifierPos.getZ());
        }
        tag.putBoolean("Active", active);
        tag.putBoolean("RedstoneOff", redstoneDisabled);
        tag.putBoolean("UnanchoredLocked", unanchoredLocked);
        tag.putBoolean("HighAltitudeLocked", highAltitudeLocked);
        tag.putInt("SyncedStrength", syncedStrength);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("HostX")) {
            boundPurifierPos = new BlockPos(tag.getInt("HostX"), tag.getInt("HostY"), tag.getInt("HostZ"));
        } else {
            boundPurifierPos = null;
        }
        active = tag.getBoolean("Active");
        redstoneDisabled = tag.getBoolean("RedstoneOff");
        unanchoredLocked = tag.getBoolean("UnanchoredLocked");
        highAltitudeLocked = tag.getBoolean("HighAltitudeLocked");
        syncedStrength = tag.getInt("SyncedStrength");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider registries) {
        loadAdditional(pkt.getTag(), registries);
    }
}
