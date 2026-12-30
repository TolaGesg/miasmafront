package com.miasmafront.item;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * 瘴气结晶：由毒雾冷凝器在城外高危毒区抽吸凝结的高纯度毒晶，用于高阶芯片与催化信标
 */
public class MiasmaCrystalItem extends Item {

    public MiasmaCrystalItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("高浓度重质毒雾的冷凝析出物").withStyle(ChatFormatting.GRAY));
        if (Screen.hasShiftDown()) {
            tooltip.add(Component.literal("作为核心催化剂用于制作三、四级芯片与催化净雾信标").withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.literal("需在净气区外的毒雾区架设毒雾冷凝器采集").withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.add(Component.literal("按住 [").withStyle(ChatFormatting.DARK_GRAY)
                    .append(Component.literal("Shift").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal("] 查看详情").withStyle(ChatFormatting.DARK_GRAY)));
        }
    }
}
