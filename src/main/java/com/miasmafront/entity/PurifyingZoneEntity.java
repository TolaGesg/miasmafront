package com.miasmafront.entity;

import com.miasmafront.miasma.MiasmaManager;
import com.miasmafront.registry.ModEntities;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

import java.util.List;

/**
 * 投掷净雾道具落地后生成的持久地面净雾区域实体：
 * - 持续释放对应色系环形边界粒子与内部气雾
 * - 向 MiasmaManager 注册临时净气源（不可叠加，仅取单一最高值，不构成毒暴固定净气区）
 * - 催化净雾信标（tier=3）每 2 秒对范围内亡灵生物施加缓慢 I
 */
public class PurifyingZoneEntity extends Entity {

    private static final EntityDataAccessor<Integer> DATA_TIER =
            SynchedEntityData.defineId(PurifyingZoneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_RADIUS =
            SynchedEntityData.defineId(PurifyingZoneEntity.class, EntityDataSerializers.FLOAT);

    private static final DustParticleOptions DUST_FLARE =
            new DustParticleOptions(new Vector3f(0.80f, 0.84f, 0.82f), 1.0f);
    private static final DustParticleOptions DUST_CANISTER =
            new DustParticleOptions(new Vector3f(0.58f, 0.88f, 0.85f), 1.05f);
    private static final DustParticleOptions DUST_BEACON =
            new DustParticleOptions(new Vector3f(0.78f, 0.85f, 0.48f), 1.1f);

    private int tier = 1;
    private int strength = 1;
    private float radius = 3.5f;
    private int remainingTicks = 500;
    private boolean slowsUndead = false;

    public PurifyingZoneEntity(EntityType<? extends PurifyingZoneEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public PurifyingZoneEntity(Level level, double x, double y, double z,
                               int tier, int strength, float radius, int durationTicks, boolean slowsUndead) {
        this(ModEntities.PURIFYING_ZONE.get(), level);
        this.setPos(x, y, z);
        this.tier = tier;
        this.strength = strength;
        this.radius = radius;
        this.remainingTicks = durationTicks;
        this.slowsUndead = slowsUndead;
        this.entityData.set(DATA_TIER, tier);
        this.entityData.set(DATA_RADIUS, radius);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_TIER, 1);
        builder.define(DATA_RADIUS, 3.5f);
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide()) {
            spawnClientParticles();
            return;
        }

        if (!(this.level() instanceof ServerLevel serverLevel)) return;

        // 若蚀骨毒暴降临且本区域不在固定净气区内，立即被暴风吹散熄灭
        if (MiasmaManager.isStormActive(serverLevel)
                && !MiasmaManager.isInsideFixedShield(serverLevel, this.position())) {
            serverLevel.playSound(null, getX(), getY(), getZ(),
                    SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 0.7f, 0.9f);
            serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE,
                    getX(), getY() + 0.3, getZ(), 10, 0.5, 0.25, 0.5, 0.04);
            MiasmaManager.unregisterTempZone(this.getUUID());
            this.discard();
            return;
        }

        // 注册/续期临时净气区
        MiasmaManager.registerTempZone(this.getUUID(), this.position(), this.radius, this.strength, serverLevel.getGameTime());

        // 催化净雾信标（tier 3）：每 2 秒对范围内亡灵生物附加缓慢 I
        if (this.slowsUndead && this.tickCount % 40 == 0) {
            AABB box = new AABB(
                    getX() - radius, getY() - 2.0, getZ() - radius,
                    getX() + radius, getY() + 4.5, getZ() + radius
            );
            List<LivingEntity> mobs = serverLevel.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e.isAlive() && e.getType().is(EntityTypeTags.UNDEAD));
            double rSq = radius * radius;
            for (LivingEntity mob : mobs) {
                double dx = mob.getX() - getX();
                double dz = mob.getZ() - getZ();
                if (dx * dx + dz * dz <= rSq) {
                    mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 65, 0, true, false));
                }
            }
        }

        this.remainingTicks--;
        if (this.remainingTicks <= 0) {
            MiasmaManager.unregisterTempZone(this.getUUID());
            this.discard();
        }
    }

    private void spawnClientParticles() {
        int t = this.entityData.get(DATA_TIER);
        float r = this.entityData.get(DATA_RADIUS);
        DustParticleOptions dust = (t == 3) ? DUST_BEACON : (t == 2 ? DUST_CANISTER : DUST_FLARE);

        // 每 2 ticks 绘制平滑旋转的环形边界粒子
        if (this.tickCount % 2 == 0) {
            int points = 16;
            double offset = (this.tickCount * 0.08);
            for (int i = 0; i < points; i++) {
                double ang = offset + (Math.PI * 2.0 * i) / points;
                double px = getX() + Math.cos(ang) * r;
                double pz = getZ() + Math.sin(ang) * r;
                this.level().addParticle(dust, px, getY() + 0.18, pz, 0.0, 0.012, 0.0);
            }
        }

        // 内部柔和气雾粒子
        if (this.tickCount % 3 == 0) {
            double ang = this.random.nextDouble() * Math.PI * 2.0;
            double dist = Math.sqrt(this.random.nextDouble()) * (r * 0.85);
            double px = getX() + Math.cos(ang) * dist;
            double py = getY() + 0.15 + this.random.nextDouble() * 1.4;
            double pz = getZ() + Math.sin(ang) * dist;
            this.level().addParticle(ParticleTypes.CLOUD, px, py, pz, 0.0, 0.015, 0.0);
            if (t == 3 && this.random.nextInt(3) == 0) {
                this.level().addParticle(ParticleTypes.END_ROD, px, py + 0.2, pz, 0.0, 0.02, 0.0);
            }
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide()) {
            MiasmaManager.unregisterTempZone(this.getUUID());
        }
        super.remove(reason);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.tier = tag.contains("Tier") ? tag.getInt("Tier") : 1;
        this.strength = tag.contains("Strength") ? tag.getInt("Strength") : 1;
        this.radius = tag.contains("Radius") ? tag.getFloat("Radius") : 3.5f;
        this.remainingTicks = tag.contains("RemainingTicks") ? tag.getInt("RemainingTicks") : 500;
        this.slowsUndead = tag.getBoolean("SlowsUndead");
        this.entityData.set(DATA_TIER, this.tier);
        this.entityData.set(DATA_RADIUS, this.radius);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Tier", this.tier);
        tag.putInt("Strength", this.strength);
        tag.putFloat("Radius", this.radius);
        tag.putInt("RemainingTicks", this.remainingTicks);
        tag.putBoolean("SlowsUndead", this.slowsUndead);
    }

    @Override
    public boolean isPickable() {
        return false;
    }
}
