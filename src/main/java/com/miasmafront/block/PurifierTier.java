package com.miasmafront.block;

import com.miasmafront.config.MiasmaConfig;

/**
 * 净化器三级梯度定义（低基础平台参数，突出芯片与流体构筑权重）：
 * 安山: 3 插槽, 基础强度 1 级, 半径 8 格, 最低 16 RPM (4.0 SU/RPM), 裸机 4.0/秒
 * 铜制: 6 插槽, 基础强度 2 级, 半径 15 格, 最低 32 RPM (8.0 SU/RPM), 裸机 10.0/秒
 * 黄铜: 10 插槽, 基础强度 3 级, 半径 24 格, 最低 64 RPM (16.0 SU/RPM), 裸机 24.0/秒（支持背面流体增幅）
 */
public enum PurifierTier {
    TIER_1("t1", 1, 1, 8, 3, false),
    TIER_2("t2", 2, 2, 15, 6, false),
    TIER_3("t3", 3, 3, 24, 10, true);

    private final String id;
    private final int level;
    private final int baseStrength;
    private final int baseRadius;
    private final int chipSlots;
    private final boolean supportsFluidBoost;

    PurifierTier(String id, int level, int baseStrength, int baseRadius, int chipSlots, boolean supportsFluidBoost) {
        this.id = id;
        this.level = level;
        this.baseStrength = baseStrength;
        this.baseRadius = baseRadius;
        this.chipSlots = chipSlots;
        this.supportsFluidBoost = supportsFluidBoost;
    }

    public String getId() { return id; }
    public int getLevel() { return level; }
    public int getBaseStrength() { return baseStrength; }
    public int getBaseRadius() { return baseRadius; }
    public int getChipSlots() { return chipSlots; }
    public boolean supportsFluidBoost() { return supportsFluidBoost; }

    public double getMinRpm() {
        return switch (this) {
            case TIER_1 -> MiasmaConfig.T1_MIN_RPM.get();
            case TIER_2 -> MiasmaConfig.T2_MIN_RPM.get();
            case TIER_3 -> MiasmaConfig.T3_MIN_RPM.get();
        };
    }

    public float getStressImpact() {
        return switch (this) {
            case TIER_1 -> MiasmaConfig.T1_STRESS_IMPACT.get().floatValue();
            case TIER_2 -> MiasmaConfig.T2_STRESS_IMPACT.get().floatValue();
            case TIER_3 -> MiasmaConfig.T3_STRESS_IMPACT.get().floatValue();
        };
    }

    public double getBasePfuPerSec() {
        return switch (this) {
            case TIER_1 -> MiasmaConfig.T1_BASE_PFU_PER_SEC.get();
            case TIER_2 -> MiasmaConfig.T2_BASE_PFU_PER_SEC.get();
            case TIER_3 -> MiasmaConfig.T3_BASE_PFU_PER_SEC.get();
        };
    }
}
