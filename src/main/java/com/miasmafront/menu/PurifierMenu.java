package com.miasmafront.menu;

import com.miasmafront.block.PurifierBlockEntity;
import com.miasmafront.block.PurifierFuelSystem;
import com.miasmafront.block.PurifierTier;
import com.miasmafront.item.UpgradeChipItem;
import com.miasmafront.registry.ModMenuTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * 净化器容器菜单（同步五态状态、转速、PFU 消耗速率、剩余续航与 T3 流体储罐）
 */
public class PurifierMenu extends AbstractContainerMenu {

    public static final int GUI_WIDTH = 176;
    public static final int GUI_HEIGHT = 198;

    private final PurifierBlockEntity blockEntity;
    private final ContainerData data;
    private final PurifierTier tier;
    private final int machineSlots;

    public PurifierMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv,
                getBlockEntity(playerInv, extraData),
                new SimpleContainerData(10));
    }

    private static PurifierBlockEntity getBlockEntity(Inventory playerInv, FriendlyByteBuf buf) {
        BlockEntity be = playerInv.player.level().getBlockEntity(buf.readBlockPos());
        if (be instanceof PurifierBlockEntity purifier) {
            return purifier;
        }
        throw new IllegalStateException("找不到净化器方块实体");
    }

    public PurifierMenu(int containerId, Inventory playerInv, PurifierBlockEntity be, ContainerData data) {
        super(ModMenuTypes.PURIFIER_MENU.get(), containerId);
        this.blockEntity = be;
        this.data = data;
        this.tier = be.getTier();
        this.machineSlots = 1 + tier.getChipSlots();

        IItemHandler handler = be.getInventory();

        // 槽位 0：合规滤材输入槽（严格校验该机器准入门槛）
        int fuelX = tier.supportsFluidBoost() ? 38 : 20;
        this.addSlot(new SlotItemHandler(handler, PurifierBlockEntity.FUEL_SLOT, fuelX, 38) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return PurifierFuelSystem.getAcceptedPfu(tier, stack) > 0;
            }
        });

        // 槽位 1..N：通用芯片插槽（T1=3格, T2=6格, T3=10格）
        int chipCount = tier.getChipSlots();
        int cols = (chipCount <= 6) ? 3 : 5;
        int startX = (cols == 3) ? 104 : 74;
        int startY = (chipCount <= 3) ? 38 : 28;

        for (int i = 0; i < chipCount; i++) {
            int col = i % cols;
            int row = i / cols;
            this.addSlot(new SlotItemHandler(handler, 1 + i, startX + col * 18, startY + row * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.getItem() instanceof UpgradeChipItem;
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }

        // 玩家背包（3x9）
        int invTop = 116;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, invTop + row * 18));
            }
        }
        // 玩家快捷栏（1x9）
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, 8 + col * 18, invTop + 58));
        }

        this.addDataSlots(data);
    }

    public PurifierTier getTier() { return tier; }
    public PurifierBlockEntity getBlockEntity() { return blockEntity; }

    public int getPfuStored() { return data.get(0); }
    public int getPfuMax() { return Math.max(1, data.get(1)); }
    public int getEffectiveStrength() { return data.get(2); }
    public int getEffectiveRadius() { return data.get(3); }
    public double getPfuPerSec() { return data.get(4) / 100.0; }
    public int getStatus() { return data.get(5); }
    public int getCurrentRpm() { return data.get(6); }
    public int getFluidAmount() { return data.get(7); }
    public int getFluidBoostCode() { return data.get(8); }
    public int getMinRpm() { return data.get(9); }

    public FluidStack getClientFluidStack() {
        return blockEntity != null ? blockEntity.getFluidTank().getFluid() : FluidStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return blockEntity != null
                && !blockEntity.isRemoved()
                && player.distanceToSqr(
                        blockEntity.getBlockPos().getX() + 0.5,
                        blockEntity.getBlockPos().getY() + 0.5,
                        blockEntity.getBlockPos().getZ() + 0.5) <= 64.0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();

            if (index < machineSlots) {
                if (!this.moveItemStackTo(stack, machineSlots, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                if (stack.getItem() instanceof UpgradeChipItem) {
                    if (!this.moveItemStackTo(stack, 1, machineSlots, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (PurifierFuelSystem.getAcceptedPfu(tier, stack) > 0) {
                    if (!this.moveItemStackTo(stack, 0, 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else {
                    return ItemStack.EMPTY;
                }
            }

            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return result;
    }
}
