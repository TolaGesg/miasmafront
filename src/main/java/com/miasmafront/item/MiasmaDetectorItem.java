package com.miasmafront.item;

import com.miasmafront.config.MiasmaConfig;
import com.miasmafront.registry.ModDataComponents;
import com.miasmafront.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.energy.IEnergyStorage;

import java.util.List;

/**
 * 便携式毒雾监测仪（FE 电力饰品）：
 * - 佩戴于 Curios 专属 miasma_detector 槽位
 * - 接入 NeoForge 标准 Capabilities.EnergyStorage.ITEM，原生兼容 Create Crafts & Additions 特斯拉线圈等充电设备
 * - 潜行右键切换开关状态，开启且有电时持续监测气压与毒暴预警
 */
public class MiasmaDetectorItem extends Item {

    public MiasmaDetectorItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static int getMaxEnergy() {
        return MiasmaConfig.DETECTOR_MAX_ENERGY.get();
    }

    public static int getEnergy(ItemStack stack) {
        Integer e = stack.get(ModDataComponents.ENERGY.get());
        return e == null ? 0 : Math.max(0, Math.min(e, getMaxEnergy()));
    }

    public static void setEnergy(ItemStack stack, int energy) {
        int clamped = Math.max(0, Math.min(energy, getMaxEnergy()));
        stack.set(ModDataComponents.ENERGY.get(), clamped);
    }

    public static boolean isSwitchedOn(ItemStack stack) {
        Boolean on = stack.get(ModDataComponents.ACTIVE.get());
        return on == null || on; // 默认开启
    }

    public static void setSwitchedOn(ItemStack stack, boolean active) {
        stack.set(ModDataComponents.ACTIVE.get(), active);
    }

    /**
     * 是否处于“有效监测中”（开关开启且剩余电量 > 0）
     */
    public static boolean isMonitoringActive(ItemStack stack) {
        return !stack.isEmpty()
                && stack.getItem() instanceof MiasmaDetectorItem
                && isSwitchedOn(stack)
                && getEnergy(stack) > 0;
    }

    /**
     * 创建满电实例（用于创造模式标签页直接测试）
     */
    public static ItemStack createChargedStack() {
        ItemStack stack = new ItemStack(ModItems.MIASMA_DETECTOR.get());
        setEnergy(stack, getMaxEnergy());
        setSwitchedOn(stack, true);
        return stack;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                boolean next = !isSwitchedOn(stack);
                setSwitchedOn(stack, next);
                Component msg = next
                        ? Component.literal("[毒雾监测仪] ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal("监测开启").withStyle(ChatFormatting.GREEN))
                        : Component.literal("[毒雾监测仪] ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal("关机待机").withStyle(ChatFormatting.GRAY));
                player.displayClientMessage(msg, true);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.45f, next ? 1.3f : 0.85f);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        return super.use(level, player, hand);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int max = Math.max(1, getMaxEnergy());
        return Math.round(13.0f * getEnergy(stack) / (float) max);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        int max = Math.max(1, getMaxEnergy());
        float ratio = getEnergy(stack) / (float) max;
        if (ratio < 0.10f) return 0xD9534F; // 低电告警红
        if (ratio < 0.40f) return 0xD4A24C; // 中电琥珀金
        return 0x55B89A; // 充足青绿色
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int energy = getEnergy(stack);
        int max = getMaxEnergy();
        boolean on = isSwitchedOn(stack);

        Component statusComp;
        if (energy <= 0) {
            statusComp = Component.literal("电量耗尽").withStyle(ChatFormatting.RED);
        } else if (!on) {
            statusComp = Component.literal("关机待机").withStyle(ChatFormatting.GRAY);
        } else {
            statusComp = Component.literal("监测开启").withStyle(ChatFormatting.GREEN);
        }

        tooltip.add(Component.literal("当前状态：").withStyle(ChatFormatting.GRAY).append(statusComp));
        tooltip.add(Component.literal("剩余电量：").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(GasMaskItem.formatNum(energy) + " / " + GasMaskItem.formatNum(max) + " FE")
                        .withStyle(energy <= 0 ? ChatFormatting.RED : ChatFormatting.GOLD)));

        if (Screen.hasShiftDown()) {
            tooltip.add(Component.literal("随身监测大气压异动，提前播报蚀骨毒暴预警").withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.literal("潜行右键可切换电源开关以节省电量").withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.literal("支持放入特斯拉线圈等充电设备补充能源").withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.add(Component.literal("按住 [").withStyle(ChatFormatting.DARK_GRAY)
                    .append(Component.literal("Shift").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal("] 查看详情").withStyle(ChatFormatting.DARK_GRAY)));
        }
    }

    /**
     * 标准 NeoForge FE 物品能量存储能力实现（支持只进不出充电）
     */
    public static class DetectorEnergyStorage implements IEnergyStorage {
        private final ItemStack stack;

        public DetectorEnergyStorage(ItemStack stack) {
            this.stack = stack;
        }

        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            if (toReceive <= 0) return 0;
            int stored = getEnergy(stack);
            int max = getMaxEnergy();
            int maxRec = MiasmaConfig.DETECTOR_MAX_RECEIVE.get();
            int accepted = Math.min(max - stored, Math.min(maxRec, toReceive));
            if (accepted > 0 && !simulate) {
                setEnergy(stack, stored + accepted);
            }
            return accepted;
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return getEnergy(stack);
        }

        @Override
        public int getMaxEnergyStored() {
            return getMaxEnergy();
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }
}
