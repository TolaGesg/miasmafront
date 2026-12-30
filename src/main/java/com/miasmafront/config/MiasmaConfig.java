package com.miasmafront.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * 毒雾防线（Miasma Front）通用配置文件
 * 支持 20 级常态毒雾、四级芯片独立叠乘、周期性「蚀骨毒暴」及全套流体与耗材平衡参数
 */
public class MiasmaConfig {
    public static final ModConfigSpec SPEC;

    // 毒雾演化与蚀骨毒暴配置
    public static final ModConfigSpec.IntValue SAFE_DAYS;
    public static final ModConfigSpec.IntValue START_Y;
    public static final ModConfigSpec.IntValue MAX_Y;
    public static final ModConfigSpec.IntValue DAYS_TO_MAX_Y;
    public static final ModConfigSpec.IntValue DAYS_PER_LEVEL_UP;
    public static final ModConfigSpec.IntValue MAX_MIASMA_LEVEL;
    public static final ModConfigSpec.IntValue STORM_INTERVAL_DAYS;
    public static final ModConfigSpec.BooleanValue ENABLE_MIASMA_STORM;

    // 暴露与生物配置
    public static final ModConfigSpec.DoubleValue BASE_EXPOSURE_PER_SECOND;
    public static final ModConfigSpec.DoubleValue RECOVERY_PER_SECOND;
    public static final ModConfigSpec.BooleanValue HURT_PASSIVE_MOBS;
    public static final ModConfigSpec.BooleanValue BLOCK_PASSIVE_SPAWNS;
    public static final ModConfigSpec.BooleanValue ENABLE_UNDEAD_FRENZY;
    public static final ModConfigSpec.BooleanValue ENABLE_LIVESTOCK_EROSION;

    // 防毒面具气密底座、耗芯倍率、滤材过滤加值与预警配置
    public static final ModConfigSpec.IntValue MASK_T1_BASE_LEVEL;
    public static final ModConfigSpec.IntValue MASK_T2_BASE_LEVEL;
    public static final ModConfigSpec.IntValue MASK_T3_BASE_LEVEL;
    public static final ModConfigSpec.DoubleValue MASK_T1_DRAIN_MULT;
    public static final ModConfigSpec.DoubleValue MASK_T2_DRAIN_MULT;
    public static final ModConfigSpec.DoubleValue MASK_T3_DRAIN_MULT;
    public static final ModConfigSpec.IntValue FILTER_CARBON_BONUS;
    public static final ModConfigSpec.IntValue FILTER_TREATED_BONUS;
    public static final ModConfigSpec.IntValue FILTER_CATALYTIC_BONUS;
    public static final ModConfigSpec.DoubleValue MASK_PFU_PER_SEC_PER_LEVEL;
    public static final ModConfigSpec.IntValue LOW_FUEL_WARNING_SECONDS;

    // 三级净化机 Create 动力学与基础消耗
    public static final ModConfigSpec.DoubleValue T1_MIN_RPM;
    public static final ModConfigSpec.DoubleValue T1_STRESS_IMPACT;
    public static final ModConfigSpec.DoubleValue T1_BASE_PFU_PER_SEC;

    public static final ModConfigSpec.DoubleValue T2_MIN_RPM;
    public static final ModConfigSpec.DoubleValue T2_STRESS_IMPACT;
    public static final ModConfigSpec.DoubleValue T2_BASE_PFU_PER_SEC;

    public static final ModConfigSpec.DoubleValue T3_MIN_RPM;
    public static final ModConfigSpec.DoubleValue T3_STRESS_IMPACT;
    public static final ModConfigSpec.DoubleValue T3_BASE_PFU_PER_SEC;

    // 四阶耗材净化容量
    public static final ModConfigSpec.IntValue PFU_COAL;
    public static final ModConfigSpec.IntValue PFU_AIR_FILTER;
    public static final ModConfigSpec.IntValue PFU_TREATED_FILTER;
    public static final ModConfigSpec.IntValue PFU_CATALYTIC_CANISTER;

    // 四级芯片独立叠乘能耗倍率
    public static final ModConfigSpec.DoubleValue MIN_ENERGY_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue RANGE_CHIP_MULT_1;
    public static final ModConfigSpec.DoubleValue RANGE_CHIP_MULT_2;
    public static final ModConfigSpec.DoubleValue RANGE_CHIP_MULT_3;
    public static final ModConfigSpec.DoubleValue RANGE_CHIP_MULT_4;
    public static final ModConfigSpec.DoubleValue STRENGTH_CHIP_MULT_1;
    public static final ModConfigSpec.DoubleValue STRENGTH_CHIP_MULT_2;
    public static final ModConfigSpec.DoubleValue STRENGTH_CHIP_MULT_3;
    public static final ModConfigSpec.DoubleValue STRENGTH_CHIP_MULT_4;
    public static final ModConfigSpec.DoubleValue ENERGY_CHIP_MULT_1;
    public static final ModConfigSpec.DoubleValue ENERGY_CHIP_MULT_2;
    public static final ModConfigSpec.DoubleValue ENERGY_CHIP_MULT_3;
    public static final ModConfigSpec.DoubleValue ENERGY_CHIP_MULT_4;

    // 黄铜核心净化机背面流体增幅
    public static final ModConfigSpec.IntValue FLUID_WATER_MB_PER_SEC;
    public static final ModConfigSpec.IntValue FLUID_WATER_RADIUS_BONUS;
    public static final ModConfigSpec.DoubleValue FLUID_WATER_FUEL_MULT;

    public static final ModConfigSpec.IntValue FLUID_BIO_MB_PER_SEC;
    public static final ModConfigSpec.IntValue FLUID_BIO_STRENGTH_BONUS;
    public static final ModConfigSpec.IntValue FLUID_BIO_RADIUS_BONUS;

    public static final ModConfigSpec.IntValue FLUID_PETRO_MB_PER_SEC;
    public static final ModConfigSpec.IntValue FLUID_PETRO_STRENGTH_BONUS;
    public static final ModConfigSpec.IntValue FLUID_PETRO_RADIUS_BONUS;
    public static final ModConfigSpec.DoubleValue FLUID_PETRO_FUEL_MULT;

    public static final ModConfigSpec.IntValue FLUID_LAVA_MB_PER_SEC;
    public static final ModConfigSpec.IntValue FLUID_LAVA_STRENGTH_BONUS;
    public static final ModConfigSpec.IntValue FLUID_LAVA_RADIUS_BONUS;

    // 便携式毒雾监测仪（FE 电力饰品）
    public static final ModConfigSpec.IntValue DETECTOR_MAX_ENERGY;
    public static final ModConfigSpec.IntValue DETECTOR_MAX_RECEIVE;
    public static final ModConfigSpec.IntValue DETECTOR_DRAIN_PER_TICK;

    // 气压预警仪（Create 动力学方块）
    public static final ModConfigSpec.DoubleValue FORECASTER_MIN_RPM;
    public static final ModConfigSpec.DoubleValue FORECASTER_PRECISION_RPM;
    public static final ModConfigSpec.DoubleValue FORECASTER_STRESS_IMPACT;
    public static final ModConfigSpec.IntValue FORECASTER_NORMAL_RADIUS;
    public static final ModConfigSpec.IntValue FORECASTER_PRECISION_RADIUS;

    // 毒雾冷凝器（城外高危采集动力学方块）
    public static final ModConfigSpec.DoubleValue CONDENSER_MIN_RPM;
    public static final ModConfigSpec.DoubleValue CONDENSER_STRESS_IMPACT;
    public static final ModConfigSpec.DoubleValue CONDENSER_POINTS_PER_CRYSTAL;
    public static final ModConfigSpec.DoubleValue CONDENSER_STORM_MULTIPLIER;

    // 净气导流风口（基地布局扩展）
    public static final ModConfigSpec.IntValue DIFFUSER_MAX_DISTANCE;
    public static final ModConfigSpec.IntValue DIFFUSER_MAX_PER_PURIFIER;
    public static final ModConfigSpec.IntValue DIFFUSER_RADIUS;
    public static final ModConfigSpec.DoubleValue DIFFUSER_COST_MULTIPLIER;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.comment("毒雾演化与蚀骨毒暴设置（Miasma & Storm）").push("miasma");
        SAFE_DAYS = builder.comment("开局安全发育期天数（第 1~4 天恒为 0 级，默认 4 天）").defineInRange("safeDays", 4, 0, 100);
        START_Y = builder.comment("毒雾初现起始海拔 Y（默认 55）").defineInRange("startY", 55, -64, 320);
        MAX_Y = builder.comment("常态毒雾最高海拔 Y（默认 320，全海拔覆盖）").defineInRange("maxY", 320, -64, 320);
        DAYS_TO_MAX_Y = builder.comment("安全期后毒雾上升至最高海拔所需天数（默认 12 天）").defineInRange("daysToMaxY", 12, 1, 200);
        DAYS_PER_LEVEL_UP = builder.comment("首轮七日大考后每过多少天常态毒雾提升 1 级（默认 7 天）").defineInRange("daysPerLevelUp", 7, 1, 100);
        MAX_MIASMA_LEVEL = builder.comment("常态自然毒雾最高等级（默认 20 级）").defineInRange("maxMiasmaLevel", 20, 1, 50);
        ENABLE_MIASMA_STORM = builder.comment("是否启用周期性蚀骨毒暴（默认 true）").define("enableMiasmaStorm", true);
        STORM_INTERVAL_DAYS = builder.comment("蚀骨毒暴触发周期天数（与 The Hordes 尸潮夜对齐，默认每 7 天）").defineInRange("stormIntervalDays", 7, 1, 100);
        builder.pop();

        builder.comment("毒素暴露与生物生态设置（Exposure & Mobs）").push("exposure");
        BASE_EXPOSURE_PER_SECOND = builder.comment("1 级有效毒雾每秒增加暴露百分比（默认 3.5%）").defineInRange("baseExposurePerSecond", 3.5, 0.1, 50.0);
        RECOVERY_PER_SECOND = builder.comment("安全空气中每秒恢复暴露百分比（默认 8.0%）").defineInRange("recoveryPerSecond", 8.0, 0.5, 100.0);
        HURT_PASSIVE_MOBS = builder.comment("毒雾是否伤害被动生物（默认 true）").define("hurtPassiveMobs", true);
        BLOCK_PASSIVE_SPAWNS = builder.comment("是否禁止被动生物在毒雾区自然生成（默认 true）").define("blockPassiveSpawns", true);
        ENABLE_UNDEAD_FRENZY = builder.comment("是否启用亡灵狂暴与催化净化压制（默认 true）").define("enableUndeadFrenzy", true);
        ENABLE_LIVESTOCK_EROSION = builder.comment("是否启用家畜与村民毒雾侵蚀（默认 true）").define("enableLivestockErosion", true);
        builder.pop();

        builder.comment("防毒面具动态额定防护与耗芯设置（Gas Masks）").push("gas_masks");
        MASK_T1_BASE_LEVEL = builder.comment("简易防毒面具气密底座等级（默认 1 级）").defineInRange("maskT1BaseLevel", 1, 0, 20);
        MASK_T2_BASE_LEVEL = builder.comment("制式防毒面具气密底座等级（默认 3 级）").defineInRange("maskT2BaseLevel", 3, 0, 20);
        MASK_T3_BASE_LEVEL = builder.comment("重型密封面罩气密底座等级（默认 5 级）").defineInRange("maskT3BaseLevel", 5, 0, 20);
        MASK_T1_DRAIN_MULT = builder.comment("简易防毒面具自身耗芯倍率（默认 1.0）").defineInRange("maskT1DrainMult", 1.0, 0.1, 10.0);
        MASK_T2_DRAIN_MULT = builder.comment("制式防毒面具自身耗芯倍率（默认 1.5）").defineInRange("maskT2DrainMult", 1.5, 0.1, 10.0);
        MASK_T3_DRAIN_MULT = builder.comment("重型密封面罩自身耗芯倍率（默认 2.0）").defineInRange("maskT3DrainMult", 2.0, 0.1, 10.0);
        FILTER_CARBON_BONUS = builder.comment("活性炭滤芯面具过滤加成等级（默认 +1 级）").defineInRange("filterCarbonBonus", 1, 0, 20);
        FILTER_TREATED_BONUS = builder.comment("复合中和滤罐面具过滤加成等级（默认 +3 级）").defineInRange("filterTreatedBonus", 3, 0, 20);
        FILTER_CATALYTIC_BONUS = builder.comment("高能催化滤罐面具过滤加成等级（默认 +7 级）").defineInRange("filterCatalyticBonus", 7, 0, 20);
        MASK_PFU_PER_SEC_PER_LEVEL = builder.comment("面具每抵御 1 级毒雾每秒基础消耗容量（默认 2.0）").defineInRange("maskPfuPerSecPerLevel", 2.0, 0.05, 50.0);
        LOW_FUEL_WARNING_SECONDS = builder.comment("净化机低燃料预警阈值秒数（默认 120 秒）").defineInRange("lowFuelWarningSeconds", 120, 10, 3600);
        builder.pop();

        builder.comment("三级净化机动力学与基础消耗（Create Kinetics）").push("purifier");
        T1_MIN_RPM = builder.defineInRange("t1MinRpm", 16.0, 1.0, 256.0);
        T1_STRESS_IMPACT = builder.defineInRange("t1StressImpact", 4.0, 0.0, 256.0);
        T1_BASE_PFU_PER_SEC = builder.defineInRange("t1BasePfuPerSec", 4.0, 0.1, 1000.0);

        T2_MIN_RPM = builder.defineInRange("t2MinRpm", 32.0, 1.0, 256.0);
        T2_STRESS_IMPACT = builder.defineInRange("t2StressImpact", 8.0, 0.0, 256.0);
        T2_BASE_PFU_PER_SEC = builder.defineInRange("t2BasePfuPerSec", 10.0, 0.1, 1000.0);

        T3_MIN_RPM = builder.defineInRange("t3MinRpm", 64.0, 1.0, 256.0);
        T3_STRESS_IMPACT = builder.defineInRange("t3StressImpact", 16.0, 0.0, 256.0);
        T3_BASE_PFU_PER_SEC = builder.defineInRange("t3BasePfuPerSec", 24.0, 0.1, 1000.0);
        builder.pop();

        builder.comment("四阶净化耗材容量（1:4 梯度）").push("fuels");
        PFU_COAL = builder.defineInRange("pfuCoal", 600, 10, 1000000);
        PFU_AIR_FILTER = builder.defineInRange("pfuAirFilter", 2400, 10, 1000000);
        PFU_TREATED_FILTER = builder.defineInRange("pfuTreatedFilter", 9600, 10, 1000000);
        PFU_CATALYTIC_CANISTER = builder.defineInRange("pfuCatalyticCanister", 38400, 10, 1000000);
        builder.pop();

        builder.comment("四级芯片独立叠乘能耗倍率（Multiplicative Stacking）").push("chips");
        MIN_ENERGY_MULTIPLIER = builder.defineInRange("minEnergyMultiplier", 0.20, 0.05, 1.0);
        RANGE_CHIP_MULT_1 = builder.defineInRange("rangeChipMult1", 1.12, 1.0, 5.0);
        RANGE_CHIP_MULT_2 = builder.defineInRange("rangeChipMult2", 1.22, 1.0, 5.0);
        RANGE_CHIP_MULT_3 = builder.defineInRange("rangeChipMult3", 1.35, 1.0, 5.0);
        RANGE_CHIP_MULT_4 = builder.defineInRange("rangeChipMult4", 1.55, 1.0, 5.0);
        STRENGTH_CHIP_MULT_1 = builder.defineInRange("strengthChipMult1", 1.15, 1.0, 5.0);
        STRENGTH_CHIP_MULT_2 = builder.defineInRange("strengthChipMult2", 1.28, 1.0, 5.0);
        STRENGTH_CHIP_MULT_3 = builder.defineInRange("strengthChipMult3", 1.42, 1.0, 5.0);
        STRENGTH_CHIP_MULT_4 = builder.defineInRange("strengthChipMult4", 1.65, 1.0, 5.0);
        ENERGY_CHIP_MULT_1 = builder.defineInRange("energyChipMult1", 0.90, 0.1, 1.0);
        ENERGY_CHIP_MULT_2 = builder.defineInRange("energyChipMult2", 0.82, 0.1, 1.0);
        ENERGY_CHIP_MULT_3 = builder.defineInRange("energyChipMult3", 0.72, 0.1, 1.0);
        ENERGY_CHIP_MULT_4 = builder.defineInRange("energyChipMult4", 0.60, 0.1, 1.0);
        builder.pop();

        builder.comment("黄铜核心净化机背面流体增幅设置（Fluid Boost）").push("fluid_boost");
        FLUID_WATER_MB_PER_SEC = builder.defineInRange("waterMbPerSec", 10, 1, 500);
        FLUID_WATER_RADIUS_BONUS = builder.defineInRange("waterRadiusBonus", 4, 0, 128);
        FLUID_WATER_FUEL_MULT = builder.defineInRange("waterFuelMultiplier", 0.85, 0.1, 2.0);

        FLUID_BIO_MB_PER_SEC = builder.defineInRange("bioMbPerSec", 5, 1, 500);
        FLUID_BIO_STRENGTH_BONUS = builder.defineInRange("bioStrengthBonus", 2, 0, 10);
        FLUID_BIO_RADIUS_BONUS = builder.defineInRange("bioRadiusBonus", 8, 0, 128);

        FLUID_PETRO_MB_PER_SEC = builder.defineInRange("petroMbPerSec", 4, 1, 500);
        FLUID_PETRO_STRENGTH_BONUS = builder.defineInRange("petroStrengthBonus", 3, 0, 10);
        FLUID_PETRO_RADIUS_BONUS = builder.defineInRange("petroRadiusBonus", 12, 0, 128);
        FLUID_PETRO_FUEL_MULT = builder.defineInRange("petroFuelMultiplier", 0.75, 0.1, 2.0);

        FLUID_LAVA_MB_PER_SEC = builder.defineInRange("lavaMbPerSec", 8, 1, 500);
        FLUID_LAVA_STRENGTH_BONUS = builder.defineInRange("lavaStrengthBonus", 1, 0, 10);
        FLUID_LAVA_RADIUS_BONUS = builder.defineInRange("lavaRadiusBonus", 6, 0, 128);
        builder.pop();

        builder.comment("便携式毒雾监测仪（FE 电力饰品）").push("miasma_detector");
        DETECTOR_MAX_ENERGY = builder.defineInRange("maxEnergy", 48000, 1000, 10000000);
        DETECTOR_MAX_RECEIVE = builder.defineInRange("maxReceivePerTick", 1000, 10, 100000);
        DETECTOR_DRAIN_PER_TICK = builder.defineInRange("drainPerTick", 2, 0, 100);
        builder.pop();

        builder.comment("气压预警仪（Create 动力学方块）").push("miasma_forecaster");
        FORECASTER_MIN_RPM = builder.defineInRange("minRpm", 16.0, 1.0, 256.0);
        FORECASTER_PRECISION_RPM = builder.defineInRange("precisionRpm", 64.0, 16.0, 256.0);
        FORECASTER_STRESS_IMPACT = builder.defineInRange("stressImpact", 2.0, 0.0, 64.0);
        FORECASTER_NORMAL_RADIUS = builder.defineInRange("normalBroadcastRadius", 32, 8, 256);
        FORECASTER_PRECISION_RADIUS = builder.defineInRange("precisionBroadcastRadius", 64, 16, 512);
        builder.pop();

        builder.comment("毒雾冷凝器（Miasma Condenser）").push("miasma_condenser");
        CONDENSER_MIN_RPM = builder.defineInRange("minRpm", 32.0, 1.0, 256.0);
        CONDENSER_STRESS_IMPACT = builder.defineInRange("stressImpact", 4.0, 0.0, 64.0);
        CONDENSER_POINTS_PER_CRYSTAL = builder.defineInRange("pointsPerCrystal", 1200.0, 100.0, 100000.0);
        CONDENSER_STORM_MULTIPLIER = builder.defineInRange("stormMultiplier", 5.0, 1.0, 50.0);
        builder.pop();

        builder.comment("净气导流风口（Air Diffuser）").push("air_diffuser");
        DIFFUSER_MAX_DISTANCE = builder.defineInRange("maxBindDistance", 48, 8, 256);
        DIFFUSER_MAX_PER_PURIFIER = builder.defineInRange("maxPerPurifier", 3, 1, 16);
        DIFFUSER_RADIUS = builder.defineInRange("radius", 6, 2, 32);
        DIFFUSER_COST_MULTIPLIER = builder.defineInRange("costMultiplierPerActive", 1.25, 1.0, 5.0);
        builder.pop();

        SPEC = builder.build();
    }
}
