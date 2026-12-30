package com.miasmafront.miasma;

import com.miasmafront.config.MiasmaConfig;
import com.miasmafront.item.GasMaskItem;
import com.miasmafront.item.MiasmaDetectorItem;
import com.miasmafront.network.MiasmaSyncPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockGrowFeatureEvent;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 服务端毒雾核心事件：
 * 1. 玩家毒素暴露计算、防毒面具（Curios 独立槽 + 头盔栏双兼容）内置滤毒池扣减与自动换芯
 * 2. 严守性能红线的错峰轮询：亡灵狂暴 vs T3 催化净化压制、家畜与村民侵蚀
 */
public class MiasmaServerEvents {

    private static final Map<UUID, Float> PLAYER_EXPOSURE = new ConcurrentHashMap<>();

    public static float getExposure(UUID uuid) {
        return PLAYER_EXPOSURE.getOrDefault(uuid, 0.0f);
    }

    /**
     * 优先检索 Curios 独立防毒面具栏位，再兼容原版头盔栏
     */
    private static ItemStack findEquippedGasMask(ServerPlayer player) {
        Optional<SlotResult> curioMask = CuriosApi.getCuriosInventory(player)
                .flatMap(inv -> inv.findFirstCurio(stack -> stack.getItem() instanceof GasMaskItem));
        if (curioMask.isPresent()) {
            return curioMask.get().stack();
        }
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        if (head.getItem() instanceof GasMaskItem) {
            return head;
        }
        return ItemStack.EMPTY;
    }

    /**
     * 自动扫描玩家背包并更换 1 个该面具支持的【最高等级】滤芯/滤罐
     */
    private static boolean tryAutoReloadMask(ServerPlayer player, ItemStack maskStack, GasMaskItem mask) {
        var inv = player.getInventory();
        int chosenSlot = -1;
        GasMaskItem.FilterTier chosenTier = GasMaskItem.FilterTier.NONE;

        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack candidate = inv.getItem(i);
            GasMaskItem.FilterTier ft = mask.getAcceptedFilterTier(candidate);
            if (ft != GasMaskItem.FilterTier.NONE && ft.getRank() > chosenTier.getRank()) {
                chosenSlot = i;
                chosenTier = ft;
                if (chosenTier == GasMaskItem.FilterTier.CATALYTIC) {
                    break;
                }
            }
        }
        if (chosenSlot < 0 || chosenTier == GasMaskItem.FilterTier.NONE) {
            return false;
        }

        int chosenCap = chosenTier.getCapacity();
        inv.getItem(chosenSlot).shrink(1);
        GasMaskItem.setCharge(maskStack, (float) chosenCap, chosenCap, chosenTier);

        // 统计背包中剩余所有该面具可用的备件总数
        int remainingTotal = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (mask.getAcceptedFilterTier(s) != GasMaskItem.FilterTier.NONE) {
                remainingTotal += s.getCount();
            }
        }

        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.BREEZE_IDLE_AIR, SoundSource.PLAYERS, 0.65f, 1.3f);
        player.displayClientMessage(
                Component.translatable("message.miasmafront.mask_auto_reloaded", remainingTotal)
                        .withStyle(ChatFormatting.AQUA),
                true
        );
        return true;
    }

    @SubscribeEvent
    public void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel serverLevel && serverLevel.dimension() == Level.OVERWORLD) {
            MiasmaStormBroadcaster.tickOverworld(serverLevel);
        }
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        MiasmaStormBroadcaster.clearAll();
        MiasmaManager.clearTempZones();
        PLAYER_EXPOSURE.clear();
    }

    /**
     * 每 tick 结算佩戴在 Curios 专属槽位中的「便携式毒雾监测仪」电量消耗与低电/断电提示
     */
    private static boolean tickEquippedDetector(ServerPlayer player) {
        Optional<SlotResult> curio = CuriosApi.getCuriosInventory(player)
                .flatMap(inv -> inv.findFirstCurio(stack -> stack.getItem() instanceof MiasmaDetectorItem));
        if (curio.isEmpty()) return false;

        ItemStack stack = curio.get().stack();
        if (!MiasmaDetectorItem.isSwitchedOn(stack)) return false;

        int prevEnergy = MiasmaDetectorItem.getEnergy(stack);
        if (prevEnergy <= 0) return false;

        int drain = MiasmaConfig.DETECTOR_DRAIN_PER_TICK.get();
        int nextEnergy = Math.max(0, prevEnergy - drain);
        if (nextEnergy != prevEnergy) {
            MiasmaDetectorItem.setEnergy(stack, nextEnergy);
        }

        int maxEnergy = MiasmaDetectorItem.getMaxEnergy();
        int lowThreshold = Math.max(1, maxEnergy / 10);

        if (prevEnergy >= lowThreshold && nextEnergy < lowThreshold && nextEnergy > 0) {
            player.displayClientMessage(
                    Component.literal("[毒雾监测仪] ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal("电量不足 10%").withStyle(ChatFormatting.RED)),
                    true);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 0.5f, 0.75f);
        } else if (nextEnergy == 0) {
            player.displayClientMessage(
                    Component.literal("[毒雾监测仪] ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal("电量已耗尽，监测中断").withStyle(ChatFormatting.DARK_GRAY)),
                    true);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 0.55f, 0.55f);
            return false;
        }
        return true;
    }

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        // 每 tick 结算便携式毒雾监测仪扣电（2 FE/tick）
        boolean detectorActive = tickEquippedDetector(player);

        // 每 10 tick（0.5 秒）结算毒雾暴露并同步客户端状态
        if (player.tickCount % 10 != 0) return;

        ServerLevel level = player.serverLevel();
        Vec3 eyePos = player.getEyePosition();

        int globalLevel = MiasmaManager.getGlobalMiasmaLevel(level);
        double height = MiasmaManager.getCurrentMiasmaHeight(level);
        MiasmaManager.PurificationQuery pq = MiasmaManager.queryPurificationAt(level, eyePos);
        int purifierStrength = pq.maxStrength();
        int effectiveLevel = MiasmaManager.getEffectiveMiasmaLevel(level, eyePos);
        int currentDay = MiasmaManager.getCurrentDay(level);
        boolean stormActive = MiasmaManager.isStormActive(level);
        long ticksUntilStorm = MiasmaManager.getTicksUntilNextStorm(level);
        boolean stormWarningDay = !stormActive && ticksUntilStorm > 0L && ticksUntilStorm <= 12500L;

        float exposure = PLAYER_EXPOSURE.getOrDefault(player.getUUID(), 0.0f);
        int remainingThreat = 0;
        int maskOverloadMult = 1;

        if (player.isCreative() || player.isSpectator()) {
            exposure = Math.max(0.0f, exposure - 15.0f);
        } else if (effectiveLevel > 0) {
            remainingThreat = effectiveLevel;
            ItemStack maskStack = findEquippedGasMask(player);

            if (!maskStack.isEmpty() && maskStack.getItem() instanceof GasMaskItem mask) {
                double basePerSec = MiasmaConfig.MASK_PFU_PER_SEC_PER_LEVEL.get();
                double maskMult = mask.getDrainMultiplier();

                if (stormActive && !pq.insideAnyPurifier()) {
                    // 蚀骨毒暴强压蚀穿：暴露在净气区之外时气密阀失效，滤芯 10 倍速腐蚀，同时玩家直接受毒雾侵蚀
                    float charge = GasMaskItem.getCharge(maskStack);
                    if (charge > 0.0f) {
                        GasMaskItem.FilterTier curTier = GasMaskItem.getFilterTier(maskStack);
                        float crushCost = (float) (basePerSec * effectiveLevel * maskMult * 0.5 * 10.0);
                        GasMaskItem.setCharge(maskStack, Math.max(0.0f, charge - crushCost), GasMaskItem.getMaxCharge(maskStack), curTier);
                    }
                    if (player.tickCount % 40 == 0) {
                        player.displayClientMessage(
                                Component.translatable("message.miasmafront.storm_mask_breached").withStyle(ChatFormatting.RED),
                                true);
                    }
                } else {
                    // 常规毒雾（含净气区内残余毒差）：滤芯耗尽前完全阻断毒雾侵蚀，超出额定防护每高 1 级消耗翻倍
                    boolean depleted = false;
                    float charge = GasMaskItem.getCharge(maskStack);
                    if (charge <= 0.0f) {
                        if (!tryAutoReloadMask(player, maskStack, mask)) {
                            depleted = true;
                        } else {
                            charge = GasMaskItem.getCharge(maskStack);
                        }
                    }

                    if (!depleted) {
                        int ratedProt = mask.getEffectiveProtection(maskStack);
                        int delta = Math.max(0, effectiveLevel - ratedProt);
                        int overload = delta > 0 ? (1 << Math.min(delta, 12)) : 1;
                        double costLeft = basePerSec * effectiveLevel * maskMult * overload * 0.5;

                        int safetyLoops = 0;
                        while (costLeft > 0.001 && safetyLoops < 16) {
                            safetyLoops++;
                            charge = GasMaskItem.getCharge(maskStack);
                            GasMaskItem.FilterTier curTier = GasMaskItem.getFilterTier(maskStack);
                            int maxCap = GasMaskItem.getMaxCharge(maskStack);

                            if (charge >= costLeft) {
                                float next = (float) (charge - costLeft);
                                GasMaskItem.setCharge(maskStack, next, maxCap, curTier);
                                costLeft = 0.0;
                                if (next <= 0.0f) {
                                    tryAutoReloadMask(player, maskStack, mask);
                                }
                            } else {
                                // 防跨颗白嫖：未扣完的差额继续从新装入的滤芯中循环扣除
                                costLeft -= charge;
                                GasMaskItem.setCharge(maskStack, 0.0f, maxCap, GasMaskItem.FilterTier.NONE);
                                if (!tryAutoReloadMask(player, maskStack, mask)) {
                                    depleted = true;
                                    break;
                                }
                            }
                        }

                        if (!depleted) {
                            remainingThreat = 0;
                            if (overload > 1) {
                                maskOverloadMult = overload;
                                // 超载状态每 2 秒播放轻微急促的呼吸阀气流声
                                if (player.tickCount % 40 == 0) {
                                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                                            SoundEvents.BREEZE_IDLE_AIR, SoundSource.PLAYERS, 0.45f, 1.65f);
                                }
                            }
                        }
                    }
                }
            }

            if (remainingThreat > 0) {
                float delta = (float) (MiasmaConfig.BASE_EXPOSURE_PER_SECOND.get() * 0.5 * remainingThreat);
                exposure = Math.min(100.0f, exposure + delta);

                // 佩戴有效便携监测仪且有效毒雾伤害 > 0 时，每 2 秒（40 ticks）播放轻微急促盖革咔哒声
                if (detectorActive && player.tickCount % 40 == 0) {
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.PLAYERS, 0.35f, 1.95f);
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.25f, 1.85f);
                }

                if (exposure >= 50.0f && exposure < 100.0f) {
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 35, 0, true, false));
                    if (exposure >= 75.0f) {
                        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 35, 0, true, false));
                    }
                } else if (exposure >= 100.0f) {
                    player.addEffect(new MobEffectInstance(MobEffects.POISON, 40, Math.min(2, effectiveLevel - 1), true, false));
                    player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 40, 0, true, false));
                    if (player.tickCount % 30 == 0) {
                        player.hurt(level.damageSources().magic(), 1.0f + (effectiveLevel - 1) * 0.5f);
                    }
                }
            } else {
                // 面具阻断毒雾时：不增加侵蚀读数，已有侵蚀读数缓慢回落，且不受毒雾扣血与负面效果
                float rec = (float) (MiasmaConfig.RECOVERY_PER_SECOND.get() * 0.25);
                exposure = Math.max(0.0f, exposure - rec);
            }
        } else {
            float rec = (float) (MiasmaConfig.RECOVERY_PER_SECOND.get() * 0.5);
            exposure = Math.max(0.0f, exposure - rec);
        }

        PLAYER_EXPOSURE.put(player.getUUID(), exposure);

        PacketDistributor.sendToPlayer(player, new MiasmaSyncPayload(
                exposure,
                effectiveLevel,
                globalLevel,
                purifierStrength,
                height,
                currentDay,
                stormActive,
                detectorActive,
                stormWarningDay,
                maskOverloadMult
        ));
    }

    @SubscribeEvent
    public void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        PLAYER_EXPOSURE.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        PLAYER_EXPOSURE.put(event.getEntity().getUUID(), 0.0f);
    }

    /**
     * 错峰低频生态轮询（严守性能红线）：
     * - 亡灵生物：每 40 ticks 按 (entityId + gameTime) % 40 == 0 错峰检测，且仅在 96 格内有玩家时执行
     * - 家畜与村民：每 60 ticks 按 (entityId + gameTime) % 60 == 0 错峰检测
     */
    @SubscribeEvent
    public void onLivingTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity entity)) return;
        if (entity.level().isClientSide() || !(entity.level() instanceof ServerLevel level)) return;
        if (level.dimension() != Level.OVERWORLD) return;

        long time = level.getGameTime();
        int id = entity.getId();

        // 1. 亡灵生物狂暴 vs 净化压制
        if (MiasmaConfig.ENABLE_UNDEAD_FRENZY.get()
                && ((id + time) % 40L == 0L)
                && entity.getType().is(EntityTypeTags.UNDEAD)) {

            // 距离最近玩家 96 格以外直接跳过，极致省 TPS
            if (level.getNearestPlayer(entity, 96.0) == null) return;

            Vec3 pos = entity.position();
            MiasmaManager.PurificationQuery pq = MiasmaManager.queryPurificationAt(level, pos);
            int ambient = MiasmaManager.getAmbientMiasmaLevelAt(level, pos);
            int effective = Math.max(0, ambient - pq.maxStrength());

            if (pq.insideAnyPurifier()) {
                // 踏入运转中的净化器覆盖圈：立即清除毒雾狂暴增益
                entity.removeEffect(MobEffects.MOVEMENT_SPEED);
                entity.removeEffect(MobEffects.DAMAGE_BOOST);
                entity.removeEffect(MobEffects.DAMAGE_RESISTANCE);
                // 若受开启二/三档流体催化的 T3 净化器保护，额外施加 3 秒缓慢 I 压制
                if (pq.boostedT3()) {
                    entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 65, 0, true, false));
                }
            } else if (effective >= 3) {
                if (effective == 3) {
                    entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 65, 0, true, false));
                } else if (effective == 4) {
                    entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 65, 0, true, false));
                    entity.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 65, 0, true, false));
                } else {
                    entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 65, 1, true, false));
                    entity.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 65, 0, true, false));
                    entity.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 65, 0, true, false));
                }
            }
            return;
        }

        // 2. 家畜与村民毒雾侵蚀（每 60 ticks 错峰检测）
        if (MiasmaConfig.ENABLE_LIVESTOCK_EROSION.get()
                && MiasmaConfig.HURT_PASSIVE_MOBS.get()
                && ((id + time) % 60L == 0L)
                && (entity instanceof Animal || entity instanceof AbstractVillager)) {

            if (level.getNearestPlayer(entity, 96.0) == null) return;

            int eff = MiasmaManager.getEffectiveMiasmaLevel(level, entity.position());
            if (eff >= 1) {
                entity.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0, true, false));
                if (eff >= 4) {
                    entity.addEffect(new MobEffectInstance(MobEffects.WITHER, 80, 0, true, false));
                    entity.hurt(level.damageSources().magic(), 1.0f);
                }
            }
        }
    }

    @SubscribeEvent
    public void onMobSpawn(MobSpawnEvent.PositionCheck event) {
        if (!MiasmaConfig.BLOCK_PASSIVE_SPAWNS.get()) return;
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (level.dimension() != Level.OVERWORLD) return;

        LivingEntity mob = event.getEntity();
        if (mob.getType().getCategory() == MobCategory.CREATURE) {
            int eff = MiasmaManager.getEffectiveMiasmaLevel(level, new Vec3(event.getX(), event.getY(), event.getZ()));
            if (eff > 0) {
                event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
            }
        }
    }

    /**
     * 毒雾环境下禁止农作物生长（零区块扫描开销，事件触发时按坐标即时判定）
     */
    @SubscribeEvent
    public void onCropGrow(CropGrowEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (level.dimension() != Level.OVERWORLD) return;
        if (MiasmaManager.getEffectiveMiasmaLevel(level, Vec3.atCenterOf(event.getPos())) > 0) {
            event.setResult(CropGrowEvent.Pre.Result.DO_NOT_GROW);
        }
    }

    /**
     * 毒雾环境下禁止树苗/菌类特征生长
     */
    @SubscribeEvent
    public void onTreeGrow(BlockGrowFeatureEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (level.dimension() != Level.OVERWORLD) return;
        if (MiasmaManager.getEffectiveMiasmaLevel(level, Vec3.atCenterOf(event.getPos())) > 0) {
            event.setCanceled(true);
        }
    }
}
