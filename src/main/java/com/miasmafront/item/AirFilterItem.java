package com.miasmafront.item;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.function.IntSupplier;

/**
 * 净化滤材物品类（活性炭滤芯 / 复合中和滤罐 / 高能催化滤罐）
 * 采用克制 Create 风格配色 + Shift 折叠详情
 */
public class AirFilterItem extends Item {
    private final IntSupplier pfuSupplier;
    private final IntSupplier maskBonusSupplier;
    private final String devicesKey;
    private final String descKey;

    public AirFilterItem(IntSupplier pfuSupplier, IntSupplier maskBonusSupplier, String devicesKey, String descKey, Properties properties) {
        super(properties);
        this.pfuSupplier = pfuSupplier;
        this.maskBonusSupplier = maskBonusSupplier;
        this.devicesKey = devicesKey;
        this.descKey = descKey;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("净化容量：").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(GasMaskItem.formatNum(pfuSupplier.getAsInt())).withStyle(ChatFormatting.GOLD)));
        tooltip.add(Component.literal("面具过滤加成：").withStyle(ChatFormatting.GRAY)
                .append(Component.literal("+" + maskBonusSupplier.getAsInt() + " 级").withStyle(ChatFormatting.AQUA)));

        if (Screen.hasShiftDown()) {
            tooltip.add(Component.literal("适用设备：").withStyle(ChatFormatting.GRAY)
                    .append(Component.translatable(devicesKey).withStyle(ChatFormatting.WHITE)));
            tooltip.add(Component.translatable(descKey).withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.add(Component.literal("按住 [").withStyle(ChatFormatting.DARK_GRAY)
                    .append(Component.literal("Shift").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal("] 查看详情").withStyle(ChatFormatting.DARK_GRAY)));
        }
    }
}
