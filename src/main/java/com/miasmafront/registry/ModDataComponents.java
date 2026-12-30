package com.miasmafront.registry;

import com.miasmafront.MiasmaFront;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 1.21.1 标准物品数据组件注册表：防毒面具内置滤毒池（永不碎裂）
 */
public class ModDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MiasmaFront.MODID);

    /** 当前剩余滤毒点数（PFU，浮点存储防舍入丢失） */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> FILTER_CHARGE =
            DATA_COMPONENTS.registerComponentType("filter_charge", builder -> builder
                    .persistent(Codec.FLOAT)
                    .networkSynchronized(ByteBufCodecs.FLOAT));

    /** 当前装填滤材的最大容量（PFU） */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> MAX_CHARGE =
            DATA_COMPONENTS.registerComponentType("max_charge", builder -> builder
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT));

    /** 当前装填滤材种类（NONE / CARBON / TREATED / CATALYTIC） */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> FILTER_TIER =
            DATA_COMPONENTS.registerComponentType("filter_tier", builder -> builder
                    .persistent(Codec.STRING)
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8));

    /** 便携式毒雾监测仪当前存储电量（FE） */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> ENERGY =
            DATA_COMPONENTS.registerComponentType("energy", builder -> builder
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT));

    /** 便携式毒雾监测仪电源开关状态（默认 true 开启） */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> ACTIVE =
            DATA_COMPONENTS.registerComponentType("active", builder -> builder
                    .persistent(Codec.BOOL)
                    .networkSynchronized(ByteBufCodecs.BOOL));
}
