package com.miasmafront.miasma;

import com.miasmafront.item.MiasmaDetectorItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;

import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 蚀骨毒暴四阶段统一监测与仪器去重通报引擎：
 * - 彻底禁止无设备全服广播
 * - 仅向处于活跃「气压预警仪」广播半径内，或佩戴开启且有电「便携式毒雾监测仪」的玩家发送冷峻仪器电文
 * - 同一事件同一 tick 内每位玩家仅收到一次消息，优先使用 [气压预警仪] 前缀
 */
public class MiasmaStormBroadcaster {

    public enum StormEventType {
        MORNING_WARNING,
        IMMINENT_WARNING,
        STORM_STARTED,
        STORM_ENDED
    }

    private record ActiveForecaster(BlockPos pos, int radius, long lastHeartbeatTick) {}

    private static final Map<BlockPos, ActiveForecaster> ACTIVE_FORECASTERS = new ConcurrentHashMap<>();

    public static void registerForecaster(BlockPos pos, int radius, long gameTime) {
        ACTIVE_FORECASTERS.put(pos.immutable(), new ActiveForecaster(pos.immutable(), radius, gameTime));
    }

    public static void unregisterForecaster(BlockPos pos) {
        ACTIVE_FORECASTERS.remove(pos);
    }

    public static void clearAll() {
        ACTIVE_FORECASTERS.clear();
    }

    /**
     * 主世界每 tick 检测毒暴阶段跃迁（极轻量整数判定），按需触发去重分发
     */
    public static void tickOverworld(ServerLevel level) {
        long gameTime = level.getGameTime();

        // 每 40 ticks 清理一次失效/卸载的预警仪心跳记录
        if (gameTime % 40L == 0L && !ACTIVE_FORECASTERS.isEmpty()) {
            Iterator<Map.Entry<BlockPos, ActiveForecaster>> it = ACTIVE_FORECASTERS.entrySet().iterator();
            while (it.hasNext()) {
                if (gameTime - it.next().getValue().lastHeartbeatTick() > 60L) {
                    it.remove();
                }
            }
        }

        MiasmaSavedData data = MiasmaSavedData.get(level);
        int currentDay = MiasmaManager.getCurrentDay(level);
        boolean stormNow = MiasmaManager.isStormActive(level);
        boolean wasStorm = data.isLastKnownStormActive();

        // 若曾被手动临时压制（0），离开自然毒暴夜窗后自动恢复为周期模式（-1）
        if (data.getStormOverride() == 0 && (!MiasmaManager.isStormDay(level) || MiasmaManager.getTimeOfDay(level) >= MiasmaManager.STORM_END_TICK)) {
            data.setStormOverride(-1);
        }

        // 1. 爆发瞬间
        if (stormNow && !wasStorm) {
            data.setLastKnownStormActive(true);
            int globalLvl = MiasmaManager.getGlobalMiasmaLevel(level);
            dispatch(level, StormEventType.STORM_STARTED, globalLvl);
            return;
        }

        // 2. 消退瞬间
        if (!stormNow && wasStorm) {
            data.setLastKnownStormActive(false);
            dispatch(level, StormEventType.STORM_ENDED, 0);
            return;
        }

        // 3. 晨间与黄昏临近预警（每 20 ticks 检测一次即可）
        if (!stormNow && gameTime % 20L == 0L) {
            long ticksUntil = MiasmaManager.getTicksUntilNextStorm(level);
            if (ticksUntil > 0L && ticksUntil <= 12000L) {
                if (ticksUntil <= 2000L) {
                    if (data.getLastImminentWarnDay() != currentDay) {
                        data.setLastImminentWarnDay(currentDay);
                        dispatch(level, StormEventType.IMMINENT_WARNING, 0);
                    }
                } else {
                    if (data.getLastMorningWarnDay() != currentDay) {
                        data.setLastMorningWarnDay(currentDay);
                        int peak = MiasmaManager.getPredictedStormPeakLevel(level);
                        dispatch(level, StormEventType.MORNING_WARNING, peak);
                    }
                }
            }
        }
    }

    /**
     * 查找玩家佩戴在 Curios 专属槽位中且处于开启+有电状态的便携式毒雾监测仪
     */
    public static ItemStack findActiveDetector(ServerPlayer player) {
        Optional<SlotResult> result = CuriosApi.getCuriosInventory(player)
                .flatMap(inv -> inv.findFirstCurio(stack -> stack.getItem() instanceof MiasmaDetectorItem));
        if (result.isPresent()) {
            ItemStack stack = result.get().stack();
            if (MiasmaDetectorItem.isMonitoringActive(stack)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private static void dispatch(ServerLevel level, StormEventType type, int levelArg) {
        // 1. 在所有运转中的气压预警仪位置播放一次柔和机械摇铃/蜂鸣（预警与爆发时）
        if (type != StormEventType.STORM_ENDED) {
            for (ActiveForecaster f : ACTIVE_FORECASTERS.values()) {
                if (level.isLoaded(f.pos())) {
                    level.playSound(null, f.pos(), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 0.45f, 1.45f);
                    level.playSound(null, f.pos(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.40f, 1.25f);
                }
            }
        }

        // 2. 遍历主世界玩家，严格去重：每位玩家最多收到一条消息，优先 [气压预警仪]
        for (ServerPlayer player : level.players()) {
            boolean inForecasterRange = isWithinAnyForecaster(player);
            boolean hasDetector = !findActiveDetector(player).isEmpty();

            if (!inForecasterRange && !hasDetector) {
                continue;
            }

            String prefix = inForecasterRange ? "[气压预警仪] " : "[毒雾监测仪] ";
            Component msg = buildMessage(prefix, type, levelArg);
            player.sendSystemMessage(msg);

            // 若由便携监测仪触发，附加克制的电子提示蜂鸣（音量约 0.5f）
            if (!inForecasterRange && hasDetector) {
                playDetectorBeep(player, type);
            }
        }
    }

    private static boolean isWithinAnyForecaster(ServerPlayer player) {
        double px = player.getX();
        double py = player.getY();
        double pz = player.getZ();
        for (ActiveForecaster f : ACTIVE_FORECASTERS.values()) {
            double dx = px - (f.pos().getX() + 0.5);
            double dy = py - (f.pos().getY() + 0.5);
            double dz = pz - (f.pos().getZ() + 0.5);
            double r = f.radius();
            if (dx * dx + dy * dy + dz * dz <= r * r) {
                return true;
            }
        }
        return false;
    }

    private static Component buildMessage(String prefix, StormEventType type, int levelArg) {
        Component prefixComp = Component.literal(prefix).withStyle(ChatFormatting.GRAY);
        return switch (type) {
            case MORNING_WARNING -> prefixComp.copy().append(
                    Component.literal("大气压持续走低，预计今夜爆发蚀骨毒暴（预估强度 " + levelArg + " 级）")
                            .withStyle(ChatFormatting.GOLD));
            case IMMINENT_WARNING -> prefixComp.copy().append(
                    Component.literal("高浓度毒云正在聚拢，蚀骨毒暴即将降临")
                            .withStyle(ChatFormatting.GOLD));
            case STORM_STARTED -> prefixComp.copy().append(
                    Component.literal("蚀骨毒暴已至 · 高空空域封锁，当前环境毒雾 " + levelArg + " 级")
                            .withStyle(ChatFormatting.RED));
            case STORM_ENDED -> prefixComp.copy().append(
                    Component.literal("大气压回稳，蚀骨毒暴已消退")
                            .withStyle(ChatFormatting.GREEN));
        };
    }

    private static void playDetectorBeep(ServerPlayer player, StormEventType type) {
        float pitch = switch (type) {
            case STORM_STARTED -> 0.85f;
            case STORM_ENDED -> 1.35f;
            default -> 1.15f;
        };
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 0.5f, pitch);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.35f, 1.4f);
    }
}
