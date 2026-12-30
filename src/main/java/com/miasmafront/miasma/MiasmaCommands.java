package com.miasmafront.miasma;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * 毒雾与蚀骨毒暴调试指令：
 * /miasma status
 * /miasma setday <天数>
 * /miasma setlevel <等级> (-1 恢复自然演化)
 * /miasma storm start | stop
 * /miasma reset
 */
public class MiasmaCommands {

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("miasma")
                .then(Commands.literal("status").executes(ctx -> {
                    ServerLevel level = ctx.getSource().getLevel();
                    int day = MiasmaManager.getCurrentDay(level);
                    int baseLvl = MiasmaManager.getBaseMiasmaLevel(level);
                    int globalLvl = MiasmaManager.getGlobalMiasmaLevel(level);
                    boolean storm = MiasmaManager.isStormActive(level);
                    double height = MiasmaManager.getCurrentMiasmaHeight(level);
                    int localPurify = MiasmaManager.getPurificationStrengthAt(level, ctx.getSource().getPosition());
                    int localEff = MiasmaManager.getEffectiveMiasmaLevel(level, ctx.getSource().getPosition());
                    int nodes = MiasmaSavedData.get(level).getActiveNodes().size();

                    ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                            "§a[毒雾防线]§r 第 %d 天 | 常态: §e%d 级§r | 当前环境: §c%d 级%s§r | 覆盖海拔: §eY=%.0f§r | 此处净化: §b%d 级§r | 有效毒雾: §c%d 级§r | 活跃节点: %d",
                            day, baseLvl, globalLvl, storm ? " (蚀骨毒暴)" : "", height < 0 ? 0.0 : height, localPurify, localEff, nodes
                    )), false);
                    return 1;
                }))
                .then(Commands.literal("setday")
                        .requires(s -> s.hasPermission(2))
                        .then(Commands.argument("day", IntegerArgumentType.integer(1, 9999))
                                .executes(ctx -> {
                                    int targetDay = IntegerArgumentType.getInteger(ctx, "day");
                                    ServerLevel level = ctx.getSource().getLevel();
                                    long rawDay = level.getServer().overworld().getDayTime() / 24000L;
                                    MiasmaSavedData data = MiasmaSavedData.get(level);
                                    data.setForcedLevel(-1);
                                    data.setDayOffset(targetDay - (int) rawDay - 1);
                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                            "§a[毒雾防线]§r 已将演化天数设为第 " + targetDay + " 天（当前环境毒雾: "
                                                    + MiasmaManager.getGlobalMiasmaLevel(level) + " 级）"
                                    ), true);
                                    return 1;
                                })))
                .then(Commands.literal("setlevel")
                        .requires(s -> s.hasPermission(2))
                        .then(Commands.argument("level", IntegerArgumentType.integer(-1, 50))
                                .executes(ctx -> {
                                    int lvl = IntegerArgumentType.getInteger(ctx, "level");
                                    ServerLevel level = ctx.getSource().getLevel();
                                    MiasmaSavedData.get(level).setForcedLevel(lvl);
                                    if (lvl < 0) {
                                        ctx.getSource().sendSuccess(() -> Component.literal("§a[毒雾防线]§r 已恢复按游戏天数自然演化毒雾等级。"), true);
                                    } else {
                                        ctx.getSource().sendSuccess(() -> Component.literal("§a[毒雾防线]§r 已锁定常态毒雾为 " + lvl + " 级。"), true);
                                    }
                                    return 1;
                                })))
                .then(Commands.literal("storm")
                        .requires(s -> s.hasPermission(2))
                        .then(Commands.literal("start").executes(ctx -> {
                            ServerLevel level = ctx.getSource().getLevel();
                            MiasmaSavedData.get(level).setStormOverride(1);
                            ctx.getSource().sendSuccess(() -> Component.literal("§7已手动开启蚀骨毒暴"), false);
                            return 1;
                        }))
                        .then(Commands.literal("stop").executes(ctx -> {
                            ServerLevel level = ctx.getSource().getLevel();
                            MiasmaSavedData data = MiasmaSavedData.get(level);
                            // 若当前处于自然毒暴夜窗内则临时压制（0），否则恢复自动周期（-1）以便继续预测未来毒暴
                            boolean naturalStorm = MiasmaManager.isStormDay(level)
                                    && MiasmaManager.getTimeOfDay(level) >= MiasmaManager.STORM_START_TICK
                                    && MiasmaManager.getTimeOfDay(level) < MiasmaManager.STORM_END_TICK;
                            data.setStormOverride(naturalStorm ? 0 : -1);
                            ctx.getSource().sendSuccess(() -> Component.literal("§7已手动结束蚀骨毒暴"), false);
                            return 1;
                        })))
                .then(Commands.literal("reset")
                        .requires(s -> s.hasPermission(2))
                        .executes(ctx -> {
                            ServerLevel level = ctx.getSource().getLevel();
                            MiasmaSavedData.get(level).resetAll();
                            ctx.getSource().sendSuccess(() -> Component.literal("§a[毒雾防线]§r 已重置天数偏移、强制等级与毒暴状态。"), true);
                            return 1;
                        }))
        );
    }
}
