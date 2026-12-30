package com.miasmafront.registry;

import com.miasmafront.MiasmaFront;
import com.miasmafront.entity.PurifyingZoneEntity;
import com.miasmafront.entity.ThrownPurifyingItemEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 模组实体注册表：投掷净雾飞行物 & 地面持久净雾区实体
 */
public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, MiasmaFront.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<ThrownPurifyingItemEntity>> PURIFYING_PROJECTILE =
            ENTITIES.register("purifying_projectile", () ->
                    EntityType.Builder.<ThrownPurifyingItemEntity>of(ThrownPurifyingItemEntity::new, MobCategory.MISC)
                            .sized(0.25f, 0.25f)
                            .clientTrackingRange(4)
                            .updateInterval(10)
                            .build("purifying_projectile"));

    public static final DeferredHolder<EntityType<?>, EntityType<PurifyingZoneEntity>> PURIFYING_ZONE =
            ENTITIES.register("purifying_zone", () ->
                    EntityType.Builder.<PurifyingZoneEntity>of(PurifyingZoneEntity::new, MobCategory.MISC)
                            .sized(0.5f, 0.5f)
                            .fireImmune()
                            .clientTrackingRange(10)
                            .updateInterval(20)
                            .build("purifying_zone"));
}
