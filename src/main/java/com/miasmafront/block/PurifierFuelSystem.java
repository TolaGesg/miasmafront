package com.miasmafront.block;

import com.miasmafront.config.MiasmaConfig;
import com.miasmafront.registry.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * 四阶净化耗材准入校验 & T3 背面流体增幅识别引擎（含岩浆高温热解档）
 */
public class PurifierFuelSystem {

    private static final TagKey<Fluid> TAG_BIOETHANOL = fluidTag("c", "bioethanol");
    private static final TagKey<Fluid> TAG_ETHANOL = fluidTag("c", "ethanol");
    private static final TagKey<Fluid> TAG_PLANT_OIL = fluidTag("c", "plant_oil");
    private static final TagKey<Fluid> TAG_DIESEL = fluidTag("c", "diesel");
    private static final TagKey<Fluid> TAG_BIODIESEL = fluidTag("c", "biodiesel");
    private static final TagKey<Fluid> TAG_GASOLINE = fluidTag("c", "gasoline");

    private static TagKey<Fluid> fluidTag(String ns, String path) {
        return TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath(ns, path));
    }

    public static int getAcceptedPfu(PurifierTier tier, ItemStack stack) {
        if (stack.isEmpty()) return 0;

        if (stack.is(Items.COAL) || stack.is(Items.CHARCOAL)) {
            return tier == PurifierTier.TIER_1 ? MiasmaConfig.PFU_COAL.get() : 0;
        }
        if (stack.is(ModItems.AIR_FILTER.get())) {
            return (tier == PurifierTier.TIER_1 || tier == PurifierTier.TIER_2) ? MiasmaConfig.PFU_AIR_FILTER.get() : 0;
        }
        if (stack.is(ModItems.TREATED_FILTER.get())) {
            return MiasmaConfig.PFU_TREATED_FILTER.get();
        }
        if (stack.is(ModItems.CATALYTIC_CANISTER.get())) {
            return (tier == PurifierTier.TIER_2 || tier == PurifierTier.TIER_3) ? MiasmaConfig.PFU_CATALYTIC_CANISTER.get() : 0;
        }
        return 0;
    }

    /**
     * T3 流体增幅档位：
     * 1 = 水冷 | 2 = 生物醇 | 3 = 石化催化 | 4 = 岩浆高温热解
     */
    public enum FluidBoostTier {
        NONE(0),
        WATER_COOLING(1),
        BIO_ALCOHOL(2),
        PETRO_CATALYTIC(3),
        LAVA_PYROLYSIS(4);

        private final int code;

        FluidBoostTier(int code) { this.code = code; }
        public int getCode() { return code; }

        public static FluidBoostTier byCode(int code) {
            for (FluidBoostTier t : values()) {
                if (t.code == code) return t;
            }
            return NONE;
        }

        public int getMbPerSec() {
            return switch (this) {
                case WATER_COOLING -> MiasmaConfig.FLUID_WATER_MB_PER_SEC.get();
                case BIO_ALCOHOL -> MiasmaConfig.FLUID_BIO_MB_PER_SEC.get();
                case PETRO_CATALYTIC -> MiasmaConfig.FLUID_PETRO_MB_PER_SEC.get();
                case LAVA_PYROLYSIS -> MiasmaConfig.FLUID_LAVA_MB_PER_SEC.get();
                default -> 0;
            };
        }

        public int getStrengthBonus() {
            return switch (this) {
                case BIO_ALCOHOL -> MiasmaConfig.FLUID_BIO_STRENGTH_BONUS.get();
                case PETRO_CATALYTIC -> MiasmaConfig.FLUID_PETRO_STRENGTH_BONUS.get();
                case LAVA_PYROLYSIS -> MiasmaConfig.FLUID_LAVA_STRENGTH_BONUS.get();
                default -> 0;
            };
        }

        public int getRadiusBonus() {
            return switch (this) {
                case WATER_COOLING -> MiasmaConfig.FLUID_WATER_RADIUS_BONUS.get();
                case BIO_ALCOHOL -> MiasmaConfig.FLUID_BIO_RADIUS_BONUS.get();
                case PETRO_CATALYTIC -> MiasmaConfig.FLUID_PETRO_RADIUS_BONUS.get();
                case LAVA_PYROLYSIS -> MiasmaConfig.FLUID_LAVA_RADIUS_BONUS.get();
                default -> 0;
            };
        }

        public double getFuelMultiplier() {
            return switch (this) {
                case WATER_COOLING -> MiasmaConfig.FLUID_WATER_FUEL_MULT.get();
                case PETRO_CATALYTIC -> MiasmaConfig.FLUID_PETRO_FUEL_MULT.get();
                default -> 1.0;
            };
        }

        public boolean isHighTierCatalytic() {
            return this == BIO_ALCOHOL || this == PETRO_CATALYTIC || this == LAVA_PYROLYSIS;
        }
    }

    public static FluidBoostTier classifyFluid(FluidStack stack) {
        if (stack.isEmpty()) return FluidBoostTier.NONE;
        return classifyFluid(stack.getFluid());
    }

    public static FluidBoostTier classifyFluid(Fluid fluid) {
        if (fluid == Fluids.EMPTY) return FluidBoostTier.NONE;

        if (fluid == Fluids.WATER) {
            return FluidBoostTier.WATER_COOLING;
        }
        if (fluid == Fluids.LAVA) {
            return FluidBoostTier.LAVA_PYROLYSIS;
        }

        if (fluid.is(TAG_DIESEL) || fluid.is(TAG_BIODIESEL) || fluid.is(TAG_GASOLINE)) {
            return FluidBoostTier.PETRO_CATALYTIC;
        }
        ResourceLocation id = BuiltInRegistries.FLUID.getKey(fluid);
        String path = id.getPath();
        if (path.contains("diesel") || path.contains("gasoline")) {
            return FluidBoostTier.PETRO_CATALYTIC;
        }

        if (fluid.is(TAG_BIOETHANOL) || fluid.is(TAG_ETHANOL) || fluid.is(TAG_PLANT_OIL)) {
            return FluidBoostTier.BIO_ALCOHOL;
        }
        if (path.contains("ethanol") || path.contains("plant_oil")) {
            return FluidBoostTier.BIO_ALCOHOL;
        }

        return FluidBoostTier.NONE;
    }

    public static boolean isSupportedFluid(FluidStack stack) {
        return classifyFluid(stack) != FluidBoostTier.NONE;
    }

    /**
     * 动态生成流体增幅描述文本，实时读取当前配置文件/生效数值（用于工程师护目镜与 GUI 液位槽）
     */
    @Nullable
    public static MutableComponent formatBoostTooltip(int boostCode) {
        FluidBoostTier tier = FluidBoostTier.byCode(boostCode);
        if (boostCode == 1) {
            return Component.translatable("gui.miasmafront.fluid.boost.water",
                    tier.getRadiusBonus(), formatMult(tier.getFuelMultiplier()));
        } else if (boostCode == 2) {
            return Component.translatable("gui.miasmafront.fluid.boost.bio",
                    tier.getStrengthBonus(), tier.getRadiusBonus());
        } else if (boostCode == 3) {
            return Component.translatable("gui.miasmafront.fluid.boost.petro",
                    tier.getStrengthBonus(), tier.getRadiusBonus(), formatMult(tier.getFuelMultiplier()));
        } else if (boostCode == 4) {
            return Component.translatable("gui.miasmafront.fluid.boost.lava",
                    tier.getStrengthBonus(), tier.getRadiusBonus());
        }
        return null;
    }

    private static String formatMult(double mult) {
        String s = String.format(Locale.ROOT, "%.2f", mult);
        if (s.endsWith("0")) {
            s = s.substring(0, s.length() - 1);
        }
        return s;
    }
}
