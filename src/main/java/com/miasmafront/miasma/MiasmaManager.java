package com.miasmafront.miasma;

import com.miasmafront.config.MiasmaConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 毒雾与「蚀骨毒暴」核心计算引擎：
 * - 常态毒雾：第 4 天起 1 级，每 3 天升 1 级，最高 20 级，顶层高度升至 Y=105，地下全沉积至 Y=-64
 * - 蚀骨毒暴（每 5 天尸潮夜 12500~23500 tick 或指令触发）：
 *   1) 顶层高度暴涨至 Y=320 封锁高空飞艇
 *   2) 毒雾等级额外附加 3 + (常态等级 / 3)
 *   3) 暴露在激活净化机净气区之外时单兵防毒面具被强压蚀穿失效且 10 倍速腐蚀
 */
public class MiasmaManager {

    /** 与 The Hordes (hordeStartTime=13000, hordeSpawnDuration=10000) 像素级对齐的起止 tick */
    public static final long STORM_START_TICK = 13000L;
    public static final long STORM_END_TICK = 23000L;

    /**
     * 与 Minecraft F3 Day 及 The Hordes (dayTime / 24000) 完全对齐的 0-based 游戏日
     */
    public static int getHordeAlignedDay(ServerLevel level) {
        MiasmaSavedData data = MiasmaSavedData.get(level);
        long rawDay = level.getServer().overworld().getDayTime() / 24000L;
        return Math.max(0, (int) rawDay + data.getDayOffset());
    }

    public static int getCurrentDay(ServerLevel level) {
        return getHordeAlignedDay(level) + 1;
    }

    public static long getTimeOfDay(ServerLevel level) {
        return level.getServer().overworld().getDayTime() % 24000L;
    }

    /**
     * 判断今天是否为周期性毒暴日（与 The Hordes hordeSpawnDays=7, spawnFirstDay=false 完全对齐：hordeDay = 7, 14, 21, 28...）
     */
    public static boolean isStormDay(ServerLevel level) {
        if (!MiasmaConfig.ENABLE_MIASMA_STORM.get()) return false;
        int hDay = getHordeAlignedDay(level);
        int interval = Math.max(1, MiasmaConfig.STORM_INTERVAL_DAYS.get());
        return hDay > 0 && (hDay % interval == 0);
    }

    /**
     * 毒暴日白天预警阶段（0 ~ STORM_START_TICK）
     */
    public static boolean isStormWarningPhase(ServerLevel level) {
        MiasmaSavedData data = MiasmaSavedData.get(level);
        if (data.getStormOverride() == 0) return false;
        return isStormDay(level) && getTimeOfDay(level) < STORM_START_TICK;
    }

    /**
     * 当前是否处于「蚀骨毒暴」爆发中（13000 ~ 23000 ticks，与 The Hordes 同步起止）
     */
    public static boolean isStormActive(ServerLevel level) {
        MiasmaSavedData data = MiasmaSavedData.get(level);
        if (data.getStormOverride() == 1) return true;
        if (data.getStormOverride() == 0) return false;
        if (!isStormDay(level)) return false;
        long tod = getTimeOfDay(level);
        return tod >= STORM_START_TICK && tod < STORM_END_TICK;
    }

    /**
     * 计算距离下一次蚀骨毒暴爆发的精确 tick 数：
     * - 未启用毒暴返回 -1
     * - 当前正处于毒暴中返回 0
     */
    public static long getTicksUntilNextStorm(ServerLevel level) {
        if (!MiasmaConfig.ENABLE_MIASMA_STORM.get()) return -1L;
        if (isStormActive(level)) return 0L;

        MiasmaSavedData data = MiasmaSavedData.get(level);
        int hDay = getHordeAlignedDay(level);
        long tod = getTimeOfDay(level);
        int interval = Math.max(1, MiasmaConfig.STORM_INTERVAL_DAYS.get());

        // 若今日为毒暴日且尚未到夜晚爆发点（且未被手动强制跳过）
        if (data.getStormOverride() != 0 && hDay > 0 && (hDay % interval == 0) && tod < STORM_START_TICK) {
            return STORM_START_TICK - tod;
        }

        // 查找下一个满足 d > 0 且 d % interval == 0 的 hordeDay
        int nextHDay = ((hDay / interval) + 1) * interval;
        long daysDiff = nextHDay - hDay;
        return (24000L - tod) + (daysDiff - 1L) * 24000L + STORM_START_TICK;
    }

    /**
     * 获取当前毒暴的预计剩余持续 tick 数：
     * - 未处于毒暴中返回 0
     * - 手动强制开启返回 -1
     */
    public static long getStormRemainingTicks(ServerLevel level) {
        if (!isStormActive(level)) return 0L;
        MiasmaSavedData data = MiasmaSavedData.get(level);
        if (data.getStormOverride() == 1) {
            return -1L;
        }
        long tod = getTimeOfDay(level);
        return Math.max(0L, STORM_END_TICK - tod);
    }

    /**
     * 计算指定 0-based 游戏日（hordeDay）的常态毒雾基础等级：
     * - 前 4 天（hDay 0~3）：0 级
     * - 第 5~7 天直至首轮七日毒暴夜（hDay 4~7）：1 级
     * - 首轮七日大考过后的黎明（hDay 8）：2 级，此后每 7 天提升 1 级，上限 20 级
     */
    public static int getBaseMiasmaLevelForHordeDay(ServerLevel level, int hDay) {
        MiasmaSavedData data = MiasmaSavedData.get(level);
        if (data.getForcedLevel() >= 0) {
            return data.getForcedLevel();
        }
        int safeDays = MiasmaConfig.SAFE_DAYS.get();
        if (hDay < safeDays) {
            return 0;
        }
        int interval = Math.max(1, MiasmaConfig.STORM_INTERVAL_DAYS.get());
        if (hDay <= interval) {
            return 1;
        }
        int daysPerLevel = Math.max(1, MiasmaConfig.DAYS_PER_LEVEL_UP.get());
        int computed = 2 + ((hDay - (interval + 1)) / daysPerLevel);
        return Math.min(computed, MiasmaConfig.MAX_MIASMA_LEVEL.get());
    }

    /**
     * 预估下一次（或当前）蚀骨毒暴的峰值环境毒雾等级
     */
    public static int getPredictedStormPeakLevel(ServerLevel level) {
        if (isStormActive(level)) {
            return getGlobalMiasmaLevel(level);
        }
        int hDay = getHordeAlignedDay(level);
        long tod = getTimeOfDay(level);
        int interval = Math.max(1, MiasmaConfig.STORM_INTERVAL_DAYS.get());
        MiasmaSavedData data = MiasmaSavedData.get(level);

        int targetHDay;
        if (data.getStormOverride() != 0 && hDay > 0 && (hDay % interval == 0) && tod < STORM_START_TICK) {
            targetHDay = hDay;
        } else {
            targetHDay = ((hDay / interval) + 1) * interval;
        }
        int base = Math.max(0, getBaseMiasmaLevelForHordeDay(level, targetHDay));
        return base + 2 + (base / 4);
    }

    /**
     * 格式化倒计时（超过 20 分钟即 1 个游戏日时显示“X天 X分XX秒”）
     */
    public static String formatCountdown(long ticks) {
        if (ticks < 0L) return "未知";
        long totalSec = ticks / 20L;
        if (totalSec >= 1200L) {
            long days = totalSec / 1200L;
            long rem = totalSec % 1200L;
            long mins = rem / 60L;
            long secs = rem % 60L;
            return String.format("%d天 %d分%02d秒", days, mins, secs);
        }
        long mins = totalSec / 60L;
        long secs = totalSec % 60L;
        return String.format("%d分%02d秒", mins, secs);
    }

    /**
     * 获取常态自然毒雾等级（不含毒暴加成）
     */
    public static int getBaseMiasmaLevel(ServerLevel level) {
        return getBaseMiasmaLevelForHordeDay(level, getHordeAlignedDay(level));
    }

    /**
     * 获取当前全局环境毒雾等级（毒暴期间叠加 2 + 常态等级 / 4，向下取整）
     */
    public static int getGlobalMiasmaLevel(ServerLevel level) {
        int base = Math.max(0, getBaseMiasmaLevel(level));
        if (isStormActive(level)) {
            return base + 2 + (base / 4);
        }
        return base;
    }

    /**
     * 获取当前毒雾顶层高度（毒暴期间直接封空至 Y = 320）
     */
    public static double getCurrentMiasmaHeight(ServerLevel level) {
        if (isStormActive(level)) {
            return 320.0;
        }
        int globalLevel = getGlobalMiasmaLevel(level);
        if (globalLevel <= 0) {
            return -999.0;
        }
        MiasmaSavedData data = MiasmaSavedData.get(level);
        int startY = MiasmaConfig.START_Y.get();
        int maxY = MiasmaConfig.MAX_Y.get();
        if (data.getForcedLevel() > 0) {
            return maxY;
        }
        int day = getCurrentDay(level);
        int safeDays = MiasmaConfig.SAFE_DAYS.get();
        int daysToMax = Math.max(1, MiasmaConfig.DAYS_TO_MAX_Y.get());
        double progress = Math.min(1.0, Math.max(0.0, (double) (day - safeDays) / (double) daysToMax));
        return startY + (maxY - startY) * progress;
    }

    private record TempZone(Vec3 pos, float radius, int strength, long lastTick) {}

    private static final Map<UUID, TempZone> TEMP_ZONES = new ConcurrentHashMap<>();

    public static void registerTempZone(UUID id, Vec3 pos, float radius, int strength, long gameTime) {
        TEMP_ZONES.put(id, new TempZone(pos, radius, strength, gameTime));
    }

    public static void unregisterTempZone(UUID id) {
        TEMP_ZONES.remove(id);
    }

    /** 固定净气设施允许运行的最高海拔（超过 Y=105 存在高空强风切变） */
    public static final int MAX_PURIFIER_ALTITUDE = 105;
    /** 高空强风切变停机提示 */
    public static final String HIGH_ALTITUDE_WARNING = "海拔超过 Y=105，高空强风切变击碎正压气幕，固定净气设施无法运行";

    /**
     * 判断方块位置是否超过高空强风切变海拔上限（Y > 105）
     */
    public static boolean isAboveWindShearAltitude(BlockPos pos) {
        return pos != null && pos.getY() > MAX_PURIFIER_ALTITUDE;
    }

    /**
     * 物理子世界 / 虚拟结构兜底判定：
     * 若方块实体处于 Sable 物理子世界、Create Contraption 虚拟世界或 Sable Plot 物理域坐标段，返回 true
     */
    public static boolean isInPhysicsOrContraptionWorld(Level level, BlockPos pos) {
        if (level == null) return true;
        String cls = level.getClass().getName().toLowerCase(Locale.ROOT);
        if (cls.contains("sable") || cls.contains("sublevel") || cls.contains("contraption") || cls.contains("virtual")) {
            return true;
        }
        // Sable Plot 物理域通常位于远离常规世界的超大坐标段
        return Math.abs(pos.getX()) >= 1_000_000 || Math.abs(pos.getZ()) >= 1_000_000;
    }

    public static void clearTempZones() {
        TEMP_ZONES.clear();
    }

    public static boolean isInsideCylinder(BlockPos purifierPos, int radius, Vec3 targetPos) {
        int py = purifierPos.getY();
        double minY = py - 16.0;
        double maxY = Math.max(py + 32.0, 105.0);
        if (targetPos.y < minY || targetPos.y > maxY) {
            return false;
        }
        double dx = targetPos.x - (purifierPos.getX() + 0.5);
        double dz = targetPos.z - (purifierPos.getZ() + 0.5);
        return (dx * dx + dz * dz) <= (double) radius * (double) radius;
    }

    public static boolean isInsideDiffuserCylinder(BlockPos diffuserPos, int radius, Vec3 targetPos) {
        int py = diffuserPos.getY();
        double minY = py - 8.0;
        double maxY = Math.max(py + 16.0, 105.0);
        if (targetPos.y < minY || targetPos.y > maxY) {
            return false;
        }
        double dx = targetPos.x - (diffuserPos.getX() + 0.5);
        double dz = targetPos.z - (diffuserPos.getZ() + 0.5);
        return (dx * dx + dz * dz) <= (double) radius * (double) radius;
    }

    /**
     * 判断坐标是否处于任意激活的固定净化机或净气导流风口净气区内（不含临时投掷净雾道具）
     */
    public static boolean isInsideFixedShield(ServerLevel level, Vec3 pos) {
        if (level.dimension() != Level.OVERWORLD) {
            return false;
        }
        MiasmaSavedData data = MiasmaSavedData.get(level);
        for (MiasmaSavedData.PurifierNode node : data.getActiveNodes().values()) {
            if (isInsideCylinder(node.pos(), node.radius(), pos)) {
                return true;
            }
        }
        for (MiasmaSavedData.DiffuserNode dNode : data.getActiveDiffusers().values()) {
            if (isInsideDiffuserCylinder(dNode.pos(), dNode.radius(), pos)) {
                return true;
            }
        }
        return false;
    }

    /**
     * insideAnyPurifier 代表是否处于合法固定净气区内（主净化机或净气导流风口），临时投掷道具不赋予毒暴固定净气区权限
     */
    public record PurificationQuery(int maxStrength, boolean insideAnyPurifier, boolean boostedT3) {}

    public static PurificationQuery queryPurificationAt(ServerLevel level, Vec3 pos) {
        if (level.dimension() != Level.OVERWORLD) {
            return new PurificationQuery(0, false, false);
        }
        MiasmaSavedData data = MiasmaSavedData.get(level);
        int bestStrength = 0;
        boolean insideFixedShield = false;
        boolean boostedT3 = false;

        // 1. 主净化机节点
        for (MiasmaSavedData.PurifierNode node : data.getActiveNodes().values()) {
            if (isInsideCylinder(node.pos(), node.radius(), pos)) {
                insideFixedShield = true;
                if (node.strength() > bestStrength) {
                    bestStrength = node.strength();
                }
                if (node.boostedT3()) {
                    boostedT3 = true;
                }
            }
        }

        // 2. 净气导流风口分流净气区
        for (MiasmaSavedData.DiffuserNode dNode : data.getActiveDiffusers().values()) {
            if (isInsideDiffuserCylinder(dNode.pos(), dNode.radius(), pos)) {
                insideFixedShield = true;
                if (dNode.strength() > bestStrength) {
                    bestStrength = dNode.strength();
                }
            }
        }

        // 3. 地面投掷净雾区（不可叠加，仅与上述净化源取单一最高值，不授予毒暴固定净气区权限）
        long now = level.getGameTime();
        var it = TEMP_ZONES.entrySet().iterator();
        while (it.hasNext()) {
            TempZone z = it.next().getValue();
            if (now - z.lastTick() > 40L) {
                it.remove();
                continue;
            }
            double dy = Math.abs(pos.y - z.pos().y);
            if (dy <= 4.5) {
                double dx = pos.x - z.pos().x;
                double dz = pos.z - z.pos().z;
                if (dx * dx + dz * dz <= (double) z.radius() * (double) z.radius()) {
                    if (z.strength() > bestStrength) {
                        bestStrength = z.strength();
                    }
                }
            }
        }

        return new PurificationQuery(bestStrength, insideFixedShield, boostedT3);
    }

    public static int getPurificationStrengthAt(ServerLevel level, Vec3 pos) {
        return queryPurificationAt(level, pos).maxStrength();
    }

    public static int getAmbientMiasmaLevelAt(ServerLevel level, Vec3 pos) {
        if (level.dimension() != Level.OVERWORLD) {
            return 0;
        }
        int globalLevel = getGlobalMiasmaLevel(level);
        if (globalLevel <= 0) {
            return 0;
        }
        double topY = getCurrentMiasmaHeight(level);
        if (pos.y > topY || pos.y < level.getMinBuildHeight()) {
            return 0;
        }
        // 非蚀骨毒暴期间，高空（Y > 130）悬浮气溶胶略微稀薄（减 2 级，最低保持 1 级，绝不为 0）
        if (!isStormActive(level) && pos.y > 130.0 && globalLevel > 1) {
            return Math.max(1, globalLevel - 2);
        }
        return globalLevel;
    }

    public static int getEffectiveMiasmaLevel(ServerLevel level, Vec3 pos) {
        int ambient = getAmbientMiasmaLevelAt(level, pos);
        if (ambient <= 0) {
            return 0;
        }
        int purifierStrength = getPurificationStrengthAt(level, pos);
        return Math.max(0, ambient - purifierStrength);
    }
}
