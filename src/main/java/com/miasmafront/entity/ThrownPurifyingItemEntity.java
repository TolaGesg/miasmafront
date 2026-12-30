package com.miasmafront.entity;

import com.miasmafront.item.PurifyingThrowableItem;
import com.miasmafront.miasma.MiasmaManager;
import com.miasmafront.registry.ModEntities;
import com.miasmafront.registry.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 投掷式净雾道具飞行实体（使用原版 ThrownItemRenderer 渲染 2D 物品）
 */
public class ThrownPurifyingItemEntity extends ThrowableItemProjectile {

    public ThrownPurifyingItemEntity(EntityType<? extends ThrownPurifyingItemEntity> type, Level level) {
        super(type, level);
    }

    public ThrownPurifyingItemEntity(Level level, LivingEntity shooter) {
        super(ModEntities.PURIFYING_PROJECTILE.get(), shooter, level);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.PURIFYING_FLARE.get();
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (this.level().isClientSide() || !(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        Vec3 hitPos = result.getLocation();
        ItemStack stack = this.getItem();
        if (stack.getItem() instanceof PurifyingThrowableItem item) {
            // 蚀骨毒暴期间若落点不在固定净化机/导流风口净气区内，瞬间被暴风吹散熄灭
            boolean storm = MiasmaManager.isStormActive(serverLevel);
            if (storm && !MiasmaManager.isInsideFixedShield(serverLevel, hitPos)) {
                serverLevel.playSound(null, hitPos.x, hitPos.y, hitPos.z,
                        SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 0.8f, 0.9f);
                serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE,
                        hitPos.x, hitPos.y + 0.2, hitPos.z, 14, 0.35, 0.25, 0.35, 0.04);
                this.discard();
                return;
            }

            // 落地生成持久地面净雾区实体
            PurifyingZoneEntity zone = new PurifyingZoneEntity(
                    serverLevel,
                    hitPos.x,
                    hitPos.y + 0.05,
                    hitPos.z,
                    item.getTier(),
                    item.getStrength(),
                    item.getRadius(),
                    item.getDurationSeconds() * 20,
                    item.slowsUndead()
            );
            serverLevel.addFreshEntity(zone);
            serverLevel.playSound(null, hitPos.x, hitPos.y, hitPos.z,
                    SoundEvents.BREEZE_IDLE_AIR, SoundSource.NEUTRAL, 0.9f, 1.15f);
            serverLevel.sendParticles(ParticleTypes.CLOUD,
                    hitPos.x, hitPos.y + 0.25, hitPos.z, 10, 0.4, 0.2, 0.4, 0.03);
        }

        this.discard();
    }
}
