package com.miasmafront.item;

import com.miasmafront.entity.ThrownPurifyingItemEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * 三级投掷式净雾应急道具：
 * - 发烟净雾棒：1 级 / 3.5 格 / 25 秒
 * - 增压净雾罐：3 级 / 4.5 格 / 35 秒
 * - 催化净雾信标：5 级 / 5.5 格 / 45 秒（附加范围内亡灵缓慢压制）
 */
public class PurifyingThrowableItem extends Item {

    private final int tier;
    private final int strength;
    private final float radius;
    private final int durationSeconds;
    private final boolean slowsUndead;

    public PurifyingThrowableItem(int tier, int strength, float radius, int durationSeconds, boolean slowsUndead, Properties properties) {
        super(properties);
        this.tier = tier;
        this.strength = strength;
        this.radius = radius;
        this.durationSeconds = durationSeconds;
        this.slowsUndead = slowsUndead;
    }

    public int getTier() { return tier; }
    public int getStrength() { return strength; }
    public float getRadius() { return radius; }
    public int getDurationSeconds() { return durationSeconds; }
    public boolean slowsUndead() { return slowsUndead; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.SNOWBALL_THROW, SoundSource.NEUTRAL, 0.6f, 0.85f + level.random.nextFloat() * 0.25f);

        if (!level.isClientSide()) {
            ThrownPurifyingItemEntity proj = new ThrownPurifyingItemEntity(level, player);
            proj.setItem(stack.copyWithCount(1));
            proj.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0f, 1.35f, 1.0f);
            level.addFreshEntity(proj);
        }

        player.getCooldowns().addCooldown(this, 60); // 3 秒冷却
        player.awardStat(Stats.ITEM_USED.get(this));
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("净化削减：").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(strength + " 级").withStyle(ChatFormatting.AQUA))
                .append(Component.literal("  |  半径：").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(String.format("%.1f 格", radius)).withStyle(ChatFormatting.WHITE)));
        tooltip.add(Component.literal("持续时间：").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(durationSeconds + " 秒").withStyle(ChatFormatting.GOLD)));

        if (Screen.hasShiftDown()) {
            tooltip.add(Component.literal("投掷后在落点展开临时净气区，与其它净化源取最高强度且不可叠加").withStyle(ChatFormatting.GOLD));
            if (slowsUndead) {
                tooltip.add(Component.literal("催化气雾会周期性迟缓范围内的亡灵生物").withStyle(ChatFormatting.GOLD));
            }
            tooltip.add(Component.literal("蚀骨毒暴期间在室外投掷将被强风瞬间吹散").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tooltip.add(Component.literal("按住 [").withStyle(ChatFormatting.DARK_GRAY)
                    .append(Component.literal("Shift").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal("] 查看详情").withStyle(ChatFormatting.DARK_GRAY)));
        }
    }
}
