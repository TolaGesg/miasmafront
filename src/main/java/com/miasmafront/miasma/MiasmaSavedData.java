package com.miasmafront.miasma;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

/**
 * 主世界持久化数据：保存活跃的净化器节点快照（含 T3 高阶流体催化标记）与毒雾时间控制状态
 */
public class MiasmaSavedData extends SavedData {
    private static final String DATA_NAME = "miasmafront_world_data";

    /**
     * 净化节点运行时快照（boostedT3 表示该节点为开启二/三档流体催化的黄铜核心净化机）
     */
    public record PurifierNode(BlockPos pos, int radius, int strength, boolean boostedT3) {
    }

    /**
     * 净气导流风口分流净气区运行时快照（水平半径 6 格、垂直 [Y-8, max(Y+16, 105)]）
     */
    public record DiffuserNode(BlockPos pos, BlockPos hostPos, int radius, int strength) {
    }

    private final Map<BlockPos, PurifierNode> activeNodes = new HashMap<>();
    private final Map<BlockPos, DiffuserNode> activeDiffusers = new HashMap<>();
    private boolean frozen = false;
    private int dayOffset = 0;
    private int forcedLevel = -1;
    private int stormOverride = -1; // -1=按周期自动，0=强制关闭，1=强制爆发毒暴
    private int lastMorningWarnDay = -1;
    private int lastImminentWarnDay = -1;
    private boolean lastKnownStormActive = false;

    public static MiasmaSavedData get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(
                new Factory<>(MiasmaSavedData::new, MiasmaSavedData::load),
                DATA_NAME
        );
    }

    public MiasmaSavedData() {}

    public static MiasmaSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        MiasmaSavedData data = new MiasmaSavedData();
        data.frozen = tag.getBoolean("Frozen");
        data.dayOffset = tag.getInt("DayOffset");
        data.forcedLevel = tag.contains("ForcedLevel") ? tag.getInt("ForcedLevel") : -1;
        data.stormOverride = tag.contains("StormOverride") ? tag.getInt("StormOverride") : -1;
        data.lastMorningWarnDay = tag.contains("LastMorningWarnDay") ? tag.getInt("LastMorningWarnDay") : -1;
        data.lastImminentWarnDay = tag.contains("LastImminentWarnDay") ? tag.getInt("LastImminentWarnDay") : -1;
        data.lastKnownStormActive = tag.getBoolean("LastKnownStormActive");

        ListTag nodes = tag.getList("ActiveNodes", Tag.TAG_COMPOUND);
        for (int i = 0; i < nodes.size(); i++) {
            CompoundTag n = nodes.getCompound(i);
            BlockPos pos = new BlockPos(n.getInt("X"), n.getInt("Y"), n.getInt("Z"));
            int radius = n.getInt("Radius");
            int strength = n.getInt("Strength");
            boolean boostedT3 = n.getBoolean("BoostedT3");
            data.activeNodes.put(pos, new PurifierNode(pos, radius, strength, boostedT3));
        }

        ListTag diffusers = tag.getList("ActiveDiffusers", Tag.TAG_COMPOUND);
        for (int i = 0; i < diffusers.size(); i++) {
            CompoundTag d = diffusers.getCompound(i);
            BlockPos pos = new BlockPos(d.getInt("X"), d.getInt("Y"), d.getInt("Z"));
            BlockPos host = new BlockPos(d.getInt("HX"), d.getInt("HY"), d.getInt("HZ"));
            int radius = d.getInt("Radius");
            int strength = d.getInt("Strength");
            data.activeDiffusers.put(pos, new DiffuserNode(pos, host, radius, strength));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("Frozen", frozen);
        tag.putInt("DayOffset", dayOffset);
        tag.putInt("ForcedLevel", forcedLevel);
        tag.putInt("StormOverride", stormOverride);
        tag.putInt("LastMorningWarnDay", lastMorningWarnDay);
        tag.putInt("LastImminentWarnDay", lastImminentWarnDay);
        tag.putBoolean("LastKnownStormActive", lastKnownStormActive);

        ListTag nodes = new ListTag();
        for (PurifierNode node : activeNodes.values()) {
            CompoundTag n = new CompoundTag();
            n.putInt("X", node.pos().getX());
            n.putInt("Y", node.pos().getY());
            n.putInt("Z", node.pos().getZ());
            n.putInt("Radius", node.radius());
            n.putInt("Strength", node.strength());
            n.putBoolean("BoostedT3", node.boostedT3());
            nodes.add(n);
        }
        tag.put("ActiveNodes", nodes);

        ListTag diffusers = new ListTag();
        for (DiffuserNode node : activeDiffusers.values()) {
            CompoundTag d = new CompoundTag();
            d.putInt("X", node.pos().getX());
            d.putInt("Y", node.pos().getY());
            d.putInt("Z", node.pos().getZ());
            d.putInt("HX", node.hostPos().getX());
            d.putInt("HY", node.hostPos().getY());
            d.putInt("HZ", node.hostPos().getZ());
            d.putInt("Radius", node.radius());
            d.putInt("Strength", node.strength());
            diffusers.add(d);
        }
        tag.put("ActiveDiffusers", diffusers);
        return tag;
    }

    public void updateNode(BlockPos pos, int radius, int strength, boolean boostedT3) {
        PurifierNode existing = activeNodes.get(pos);
        if (existing == null || existing.radius() != radius || existing.strength() != strength || existing.boostedT3() != boostedT3) {
            activeNodes.put(pos.immutable(), new PurifierNode(pos.immutable(), radius, strength, boostedT3));
            setDirty();
        }
    }

    public void removeNode(BlockPos pos) {
        if (activeNodes.remove(pos) != null) {
            setDirty();
        }
    }

    public Map<BlockPos, PurifierNode> getActiveNodes() { return activeNodes; }

    public void updateDiffuser(BlockPos pos, BlockPos hostPos, int radius, int strength) {
        DiffuserNode existing = activeDiffusers.get(pos);
        if (existing == null || !existing.hostPos().equals(hostPos)
                || existing.radius() != radius || existing.strength() != strength) {
            activeDiffusers.put(pos.immutable(), new DiffuserNode(pos.immutable(), hostPos.immutable(), radius, strength));
            setDirty();
        }
    }

    public void removeDiffuser(BlockPos pos) {
        if (activeDiffusers.remove(pos) != null) {
            setDirty();
        }
    }

    public Map<BlockPos, DiffuserNode> getActiveDiffusers() { return activeDiffusers; }
    public boolean isFrozen() { return frozen; }
    public void setFrozen(boolean frozen) { this.frozen = frozen; setDirty(); }
    public int getDayOffset() { return dayOffset; }
    public void setDayOffset(int dayOffset) { this.dayOffset = dayOffset; setDirty(); }
    public int getForcedLevel() { return forcedLevel; }
    public void setForcedLevel(int forcedLevel) { this.forcedLevel = forcedLevel; setDirty(); }
    public int getStormOverride() { return stormOverride; }
    public void setStormOverride(int stormOverride) { this.stormOverride = stormOverride; setDirty(); }
    public int getLastMorningWarnDay() { return lastMorningWarnDay; }
    public void setLastMorningWarnDay(int day) { this.lastMorningWarnDay = day; setDirty(); }
    public int getLastImminentWarnDay() { return lastImminentWarnDay; }
    public void setLastImminentWarnDay(int day) { this.lastImminentWarnDay = day; setDirty(); }
    public boolean isLastKnownStormActive() { return lastKnownStormActive; }
    public void setLastKnownStormActive(boolean active) {
        if (this.lastKnownStormActive != active) {
            this.lastKnownStormActive = active;
            setDirty();
        }
    }

    public void resetAll() {
        this.frozen = false;
        this.dayOffset = 0;
        this.forcedLevel = -1;
        this.stormOverride = -1;
        this.lastMorningWarnDay = -1;
        this.lastImminentWarnDay = -1;
        this.lastKnownStormActive = false;
        setDirty();
    }
}
