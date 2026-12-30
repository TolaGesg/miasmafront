package com.miasmafront.item;

import com.miasmafront.config.MiasmaConfig;
import com.miasmafront.registry.ModDataComponents;
import com.miasmafront.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.Locale;

/**
 * 防毒面具（Curios 独立“防毒面具”栏位 + 头盔栏双兼容，永不碎裂）：
 * - 动态额定防护 = 面具气密底座(1/3/5) + 当前装填滤材过滤加值(+1/+3/+7)
 * - 高阶面具具备自身耗芯倍率（×1.0 / ×1.5 / ×2.0）
 * - 超出额定防护每高 1 级耗芯翻倍，滤芯耗尽前完全阻断毒雾侵蚀
 */
public class GasMaskItem extends Item {

    public enum FilterTier {
        NONE("NONE", 0, "未装填"),
        CARBON("CARBON", 1, "活性炭滤芯"),
        TREATED("TREATED", 2, "复合中和滤罐"),
        CATALYTIC("CATALYTIC", 3, "高能催化滤罐");

        private final String id;
        private final int rank;
        private final String displayName;

        FilterTier(String id, int rank, String displayName) {
            this.id = id;
            this.rank = rank;
            this.displayName = displayName;
        }

        public String getId() { return id; }
        public int getRank() { return rank; }
        public String getDisplayName() { return displayName; }

        public int getBonus() {
            return switch (this) {
                case CARBON -> MiasmaConfig.FILTER_CARBON_BONUS.get();
                case TREATED -> MiasmaConfig.FILTER_TREATED_BONUS.get();
                case CATALYTIC -> MiasmaConfig.FILTER_CATALYTIC_BONUS.get();
                default -> 0;
            };
        }

        public int getCapacity() {
            return switch (this) {
                case CARBON -> MiasmaConfig.PFU_AIR_FILTER.get();
                case TREATED -> MiasmaConfig.PFU_TREATED_FILTER.get();
                case CATALYTIC -> MiasmaConfig.PFU_CATALYTIC_CANISTER.get();
                default -> 0;
            };
        }

        public static FilterTier fromId(String id) {
            if (id == null) return NONE;
            for (FilterTier t : values()) {
                if (t.id.equals(id)) return t;
            }
            return NONE;
        }

        public static FilterTier fromItemStack(ItemStack stack) {
            if (stack.isEmpty()) return NONE;
            if (stack.is(ModItems.CATALYTIC_CANISTER.get())) return CATALYTIC;
            if (stack.is(ModItems.TREATED_FILTER.get())) return TREATED;
            if (stack.is(ModItems.AIR_FILTER.get())) return CARBON;
            return NONE;
        }
    }

    private final int tier;

    public GasMaskItem(int tier, Properties properties) {
        super(properties.stacksTo(1));
        this.tier = tier;
    }

    public int getTier() { return tier; }

    /** 面具气密底座等级（1 / 3 / 5） */
    public int getBaseProtection() {
        return switch (tier) {
            case 1 -> MiasmaConfig.MASK_T1_BASE_LEVEL.get();
            case 2 -> MiasmaConfig.MASK_T2_BASE_LEVEL.get();
            default -> MiasmaConfig.MASK_T3_BASE_LEVEL.get();
        };
    }

    /** 面具自身耗芯倍率（×1.0 / ×1.5 / ×2.0） */
    public double getDrainMultiplier() {
        return switch (tier) {
            case 1 -> MiasmaConfig.MASK_T1_DRAIN_MULT.get();
            case 2 -> MiasmaConfig.MASK_T2_DRAIN_MULT.get();
            default -> MiasmaConfig.MASK_T3_DRAIN_MULT.get();
        };
    }

    public boolean acceptsFilter(FilterTier ft) {
        if (ft == FilterTier.NONE) return false;
        return ft.getRank() <= this.tier;
    }

    public FilterTier getAcceptedFilterTier(ItemStack candidate) {
        FilterTier ft = FilterTier.fromItemStack(candidate);
        return acceptsFilter(ft) ? ft : FilterTier.NONE;
    }

    public int getAcceptedFilterPfu(ItemStack candidate) {
        FilterTier ft = getAcceptedFilterTier(candidate);
        return ft == FilterTier.NONE ? 0 : ft.getCapacity();
    }

    public static float getCharge(ItemStack mask) {
        return mask.getOrDefault(ModDataComponents.FILTER_CHARGE.get(), 0.0f);
    }

    public static int getMaxCharge(ItemStack mask) {
        return Math.max(1, mask.getOrDefault(ModDataComponents.MAX_CHARGE.get(), MiasmaConfig.PFU_AIR_FILTER.get()));
    }

    /**
     * 读取当前装填滤材种类：当余量 <= 0 时自动归为 NONE
     */
    public static FilterTier getFilterTier(ItemStack mask) {
        if (getCharge(mask) <= 0.0f) {
            return FilterTier.NONE;
        }
        String stored = mask.get(ModDataComponents.FILTER_TIER.get());
        if (stored != null) {
            return FilterTier.fromId(stored);
        }
        // 兼容旧存档无 FILTER_TIER 组件的面具：按最大容量反推
        int max = getMaxCharge(mask);
        if (max >= MiasmaConfig.PFU_CATALYTIC_CANISTER.get()) return FilterTier.CATALYTIC;
        if (max >= MiasmaConfig.PFU_TREATED_FILTER.get()) return FilterTier.TREATED;
        return FilterTier.CARBON;
    }

    public static void setCharge(ItemStack mask, float charge, int maxCharge, FilterTier filterTier) {
        float clamped = Math.max(0.0f, Math.min(charge, (float) Math.max(1, maxCharge)));
        mask.set(ModDataComponents.MAX_CHARGE.get(), Math.max(1, maxCharge));
        mask.set(ModDataComponents.FILTER_CHARGE.get(), clamped);
        if (clamped <= 0.0f || filterTier == FilterTier.NONE) {
            mask.set(ModDataComponents.FILTER_TIER.get(), FilterTier.NONE.getId());
        } else {
            mask.set(ModDataComponents.FILTER_TIER.get(), filterTier.getId());
        }
    }

    /**
     * 当前实际额定防护等级（无滤芯时恒为 0 级）
     */
    public int getEffectiveProtection(ItemStack mask) {
        FilterTier ft = getFilterTier(mask);
        if (ft == FilterTier.NONE) return 0;
        return getBaseProtection() + ft.getBonus();
    }

    public static String formatNum(int n) {
        return String.format(Locale.US, "%,d", n);
    }

    private boolean tryManualRefill(ItemStack maskStack, ItemStack filterStack, Player player) {
        FilterTier newTier = getAcceptedFilterTier(filterStack);
        if (newTier == FilterTier.NONE) return false;

        FilterTier curTier = getFilterTier(maskStack);
        int newCap = newTier.getCapacity();
        float curCharge = getCharge(maskStack);

        // 同种滤材且已满则拒绝浪费；其他合法等级滤材允许直接覆盖更新并充满
        if (curTier == newTier && curCharge >= newCap - 1.0f) {
            return false;
        }

        setCharge(maskStack, (float) newCap, newCap, newTier);
        filterStack.shrink(1);
        player.playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 0.75f, 1.15f);
        return true;
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack maskStack, ItemStack carried, Slot slot, ClickAction action, Player player, SlotAccess carriedAccess) {
        if (action != ClickAction.SECONDARY || carried.isEmpty()) return false;
        return tryManualRefill(maskStack, carried, player);
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack maskStack, Slot slot, ClickAction action, Player player) {
        if (action != ClickAction.SECONDARY) return false;
        return tryManualRefill(maskStack, slot.getItem(), player);
    }

    @Override public boolean isBarVisible(ItemStack stack) { return true; }

    @Override
    public int getBarWidth(ItemStack stack) {
        float ratio = Mth.clamp(getCharge(stack) / (float) getMaxCharge(stack), 0.0f, 1.0f);
        return Math.round(13.0f * ratio);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        float ratio = Mth.clamp(getCharge(stack) / (float) getMaxCharge(stack), 0.0f, 1.0f);
        if (ratio <= 0.01f) return 0xC2583E;
        if (ratio < 0.3f) return 0xC99A3E;
        return 0x64B896;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        FilterTier ft = getFilterTier(stack);
        int cur = Math.round(getCharge(stack));
        int max = getMaxCharge(stack);
        int effProt = getEffectiveProtection(stack);
        String multStr = String.format(Locale.ROOT, "×%.1f", getDrainMultiplier());

        if (ft == FilterTier.NONE || cur <= 0) {
            tooltip.add(Component.literal("当前滤材：").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("未装填").withStyle(ChatFormatting.RED)));
        } else {
            tooltip.add(Component.literal("当前滤材：").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(ft.getDisplayName()).withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(" (" + formatNum(cur) + " / " + formatNum(max) + ")").withStyle(ChatFormatting.DARK_GRAY)));
        }

        tooltip.add(Component.literal("额定防护：").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(effProt + " 级毒雾").withStyle(effProt > 0 ? ChatFormatting.AQUA : ChatFormatting.RED)));
        tooltip.add(Component.literal("呼吸耗损：").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(multStr).withStyle(ChatFormatting.GOLD)));

        if (Screen.hasShiftDown()) {
            String compatText = switch (tier) {
                case 1 -> "活性炭滤芯(+" + MiasmaConfig.FILTER_CARBON_BONUS.get() + "级)";
                case 2 -> "活性炭滤芯(+" + MiasmaConfig.FILTER_CARBON_BONUS.get() + "级)、复合中和滤罐(+" + MiasmaConfig.FILTER_TREATED_BONUS.get() + "级)";
                default -> "活性炭(+" + MiasmaConfig.FILTER_CARBON_BONUS.get() + ")、复合中和(+" + MiasmaConfig.FILTER_TREATED_BONUS.get() + ")、高能催化(+" + MiasmaConfig.FILTER_CATALYTIC_BONUS.get() + ")";
            };
            tooltip.add(Component.literal("气密底座：" + getBaseProtection() + " 级  |  耗芯倍率：" + multStr).withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.literal("兼容滤材：" + compatText).withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.literal("超出额定等级每高 1 级消耗翻倍，滤芯耗尽前不会增加毒雾侵蚀").withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.add(Component.literal("按住 [").withStyle(ChatFormatting.DARK_GRAY)
                    .append(Component.literal("Shift").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal("] 查看详情").withStyle(ChatFormatting.DARK_GRAY)));
        }
    }
}
