package com.miasmafront.item;

import com.miasmafront.config.MiasmaConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * 净化机通用插槽芯片（节能 / 扩域 / 增压 × 一至四级）
 */
public class UpgradeChipItem extends Item {

    public enum ChipType {
        ENERGY,
        RANGE,
        STRENGTH
    }

    private final ChipType chipType;
    private final int level;

    public UpgradeChipItem(ChipType chipType, int level, Properties properties) {
        super(properties.stacksTo(16));
        this.chipType = chipType;
        this.level = level;
    }

    public ChipType getChipType() { return chipType; }
    public int getLevel() { return level; }

    public double getEnergyMultiplier() {
        return switch (chipType) {
            case ENERGY -> switch (level) {
                case 1 -> MiasmaConfig.ENERGY_CHIP_MULT_1.get();
                case 2 -> MiasmaConfig.ENERGY_CHIP_MULT_2.get();
                case 3 -> MiasmaConfig.ENERGY_CHIP_MULT_3.get();
                default -> MiasmaConfig.ENERGY_CHIP_MULT_4.get();
            };
            case RANGE -> switch (level) {
                case 1 -> MiasmaConfig.RANGE_CHIP_MULT_1.get();
                case 2 -> MiasmaConfig.RANGE_CHIP_MULT_2.get();
                case 3 -> MiasmaConfig.RANGE_CHIP_MULT_3.get();
                default -> MiasmaConfig.RANGE_CHIP_MULT_4.get();
            };
            case STRENGTH -> switch (level) {
                case 1 -> MiasmaConfig.STRENGTH_CHIP_MULT_1.get();
                case 2 -> MiasmaConfig.STRENGTH_CHIP_MULT_2.get();
                case 3 -> MiasmaConfig.STRENGTH_CHIP_MULT_3.get();
                default -> MiasmaConfig.STRENGTH_CHIP_MULT_4.get();
            };
        };
    }

    /** 扩域芯片半径加成：+3 / +6 / +10 / +16 格 */
    public int getRangeBonus() {
        if (chipType != ChipType.RANGE) return 0;
        return switch (level) {
            case 1 -> 3;
            case 2 -> 6;
            case 3 -> 10;
            default -> 16;
        };
    }

    /** 增压芯片强度加成：+1 / +2 / +3 / +4 级 */
    public int getStrengthBonus() {
        if (chipType != ChipType.STRENGTH) return 0;
        return switch (level) {
            case 1 -> 1;
            case 2 -> 2;
            case 3 -> 3;
            default -> 4;
        };
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        String multStr = String.format("×%.2f", getEnergyMultiplier());
        switch (chipType) {
            case ENERGY -> tooltip.add(Component.literal("运转能耗: ").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(multStr).withStyle(ChatFormatting.GREEN)));
            case RANGE -> {
                tooltip.add(Component.literal("覆盖半径: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal("+" + getRangeBonus() + " 格").withStyle(ChatFormatting.GREEN)));
                tooltip.add(Component.literal("运转能耗: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(multStr).withStyle(ChatFormatting.RED)));
            }
            case STRENGTH -> {
                tooltip.add(Component.literal("净化强度: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal("+" + getStrengthBonus() + " 级").withStyle(ChatFormatting.GREEN)));
                tooltip.add(Component.literal("运转能耗: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(multStr).withStyle(ChatFormatting.RED)));
            }
        }
        tooltip.add(Component.literal("安装于大气净化机的插槽中").withStyle(ChatFormatting.DARK_GRAY));
    }
}
