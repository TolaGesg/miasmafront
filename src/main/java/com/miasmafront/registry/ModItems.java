package com.miasmafront.registry;

import com.miasmafront.MiasmaFront;
import com.miasmafront.config.MiasmaConfig;
import com.miasmafront.item.AirFilterItem;
import com.miasmafront.item.GasMaskItem;
import com.miasmafront.item.MiasmaCrystalItem;
import com.miasmafront.item.MiasmaDetectorItem;
import com.miasmafront.item.PurifyingThrowableItem;
import com.miasmafront.item.UpgradeChipItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 模组物品与创造模式标签页注册表
 */
public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MiasmaFront.MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MiasmaFront.MODID);

    // 三级净化器方块物品 & 气压预警仪方块物品
    public static final DeferredItem<BlockItem> PURIFIER_T1 = ITEMS.register("purifier_t1",
            () -> new BlockItem(ModBlocks.PURIFIER_T1.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> PURIFIER_T2 = ITEMS.register("purifier_t2",
            () -> new BlockItem(ModBlocks.PURIFIER_T2.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> PURIFIER_T3 = ITEMS.register("purifier_t3",
            () -> new BlockItem(ModBlocks.PURIFIER_T3.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> MIASMA_FORECASTER = ITEMS.register("miasma_forecaster",
            () -> new BlockItem(ModBlocks.MIASMA_FORECASTER.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> MIASMA_CONDENSER = ITEMS.register("miasma_condenser",
            () -> new BlockItem(ModBlocks.MIASMA_CONDENSER.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> AIR_DIFFUSER = ITEMS.register("air_diffuser",
            () -> new BlockItem(ModBlocks.AIR_DIFFUSER.get(), new Item.Properties()));

    // 三阶专属净化耗材（活性炭滤芯 + 复合中和滤罐 + 高能催化滤罐）
    public static final DeferredItem<Item> AIR_FILTER = ITEMS.register("air_filter",
            () -> new AirFilterItem(
                    () -> MiasmaConfig.PFU_AIR_FILTER.get(),
                    () -> MiasmaConfig.FILTER_CARBON_BONUS.get(),
                    "tooltip.miasmafront.fuel_tiers.t1_t2",
                    "tooltip.miasmafront.air_filter_extra",
                    new Item.Properties()));

    public static final DeferredItem<Item> TREATED_FILTER = ITEMS.register("treated_filter",
            () -> new AirFilterItem(
                    () -> MiasmaConfig.PFU_TREATED_FILTER.get(),
                    () -> MiasmaConfig.FILTER_TREATED_BONUS.get(),
                    "tooltip.miasmafront.fuel_tiers.t1_t2_t3",
                    "tooltip.miasmafront.treated_filter_extra",
                    new Item.Properties()));

    public static final DeferredItem<Item> CATALYTIC_CANISTER = ITEMS.register("catalytic_canister",
            () -> new AirFilterItem(
                    () -> MiasmaConfig.PFU_CATALYTIC_CANISTER.get(),
                    () -> MiasmaConfig.FILTER_CATALYTIC_BONUS.get(),
                    "tooltip.miasmafront.fuel_tiers.t2_t3",
                    "tooltip.miasmafront.catalytic_canister_extra",
                    new Item.Properties()));

    // 节能芯片 1~4 级
    public static final DeferredItem<Item> CHIP_ENERGY_1 = ITEMS.register("chip_energy_1",
            () -> new UpgradeChipItem(UpgradeChipItem.ChipType.ENERGY, 1, new Item.Properties()));
    public static final DeferredItem<Item> CHIP_ENERGY_2 = ITEMS.register("chip_energy_2",
            () -> new UpgradeChipItem(UpgradeChipItem.ChipType.ENERGY, 2, new Item.Properties()));
    public static final DeferredItem<Item> CHIP_ENERGY_3 = ITEMS.register("chip_energy_3",
            () -> new UpgradeChipItem(UpgradeChipItem.ChipType.ENERGY, 3, new Item.Properties()));
    public static final DeferredItem<Item> CHIP_ENERGY_4 = ITEMS.register("chip_energy_4",
            () -> new UpgradeChipItem(UpgradeChipItem.ChipType.ENERGY, 4, new Item.Properties()));

    // 扩域芯片 1~4 级
    public static final DeferredItem<Item> CHIP_RANGE_1 = ITEMS.register("chip_range_1",
            () -> new UpgradeChipItem(UpgradeChipItem.ChipType.RANGE, 1, new Item.Properties()));
    public static final DeferredItem<Item> CHIP_RANGE_2 = ITEMS.register("chip_range_2",
            () -> new UpgradeChipItem(UpgradeChipItem.ChipType.RANGE, 2, new Item.Properties()));
    public static final DeferredItem<Item> CHIP_RANGE_3 = ITEMS.register("chip_range_3",
            () -> new UpgradeChipItem(UpgradeChipItem.ChipType.RANGE, 3, new Item.Properties()));
    public static final DeferredItem<Item> CHIP_RANGE_4 = ITEMS.register("chip_range_4",
            () -> new UpgradeChipItem(UpgradeChipItem.ChipType.RANGE, 4, new Item.Properties()));

    // 增压芯片 1~4 级
    public static final DeferredItem<Item> CHIP_STRENGTH_1 = ITEMS.register("chip_strength_1",
            () -> new UpgradeChipItem(UpgradeChipItem.ChipType.STRENGTH, 1, new Item.Properties()));
    public static final DeferredItem<Item> CHIP_STRENGTH_2 = ITEMS.register("chip_strength_2",
            () -> new UpgradeChipItem(UpgradeChipItem.ChipType.STRENGTH, 2, new Item.Properties()));
    public static final DeferredItem<Item> CHIP_STRENGTH_3 = ITEMS.register("chip_strength_3",
            () -> new UpgradeChipItem(UpgradeChipItem.ChipType.STRENGTH, 3, new Item.Properties()));
    public static final DeferredItem<Item> CHIP_STRENGTH_4 = ITEMS.register("chip_strength_4",
            () -> new UpgradeChipItem(UpgradeChipItem.ChipType.STRENGTH, 4, new Item.Properties()));

    // 三级防毒面具（Curios 独立栏位 + 永不碎裂滤毒池，无头部建模）
    public static final DeferredItem<Item> GAS_MASK_T1 = ITEMS.register("gas_mask_t1",
            () -> new GasMaskItem(1, new Item.Properties()));
    public static final DeferredItem<Item> GAS_MASK_T2 = ITEMS.register("gas_mask_t2",
            () -> new GasMaskItem(2, new Item.Properties()));
    public static final DeferredItem<Item> GAS_MASK_T3 = ITEMS.register("gas_mask_t3",
            () -> new GasMaskItem(3, new Item.Properties()));

    // 便携式毒雾监测仪（FE 电力饰品，Curios 独立栏位）
    public static final DeferredItem<Item> MIASMA_DETECTOR = ITEMS.register("miasma_detector",
            () -> new MiasmaDetectorItem(new Item.Properties()));

    // 瘴气结晶（城外高危采集资源）
    public static final DeferredItem<Item> MIASMA_CRYSTAL = ITEMS.register("miasma_crystal",
            () -> new MiasmaCrystalItem(new Item.Properties()));

    // 三级投掷式净雾应急道具
    public static final DeferredItem<Item> PURIFYING_FLARE = ITEMS.register("purifying_flare",
            () -> new PurifyingThrowableItem(1, 1, 3.5f, 25, false, new Item.Properties().stacksTo(16)));
    public static final DeferredItem<Item> PURIFYING_CANISTER = ITEMS.register("purifying_canister",
            () -> new PurifyingThrowableItem(2, 3, 4.5f, 35, false, new Item.Properties().stacksTo(16)));
    public static final DeferredItem<Item> CATALYTIC_BEACON = ITEMS.register("catalytic_beacon",
            () -> new PurifyingThrowableItem(3, 5, 5.5f, 45, true, new Item.Properties().stacksTo(8)));

    // 专属创造模式标签页
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MIASMA_TAB = CREATIVE_TABS.register("miasmafront_tab", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.miasmafront"))
                    .icon(() -> new ItemStack(PURIFIER_T2.get()))
                    .displayItems((params, output) -> {
                        output.accept(PURIFIER_T1.get());
                        output.accept(PURIFIER_T2.get());
                        output.accept(PURIFIER_T3.get());
                        output.accept(AIR_DIFFUSER.get());
                        output.accept(MIASMA_FORECASTER.get());
                        output.accept(MIASMA_CONDENSER.get());
                        output.accept(MIASMA_CRYSTAL.get());
                        output.accept(AIR_FILTER.get());
                        output.accept(TREATED_FILTER.get());
                        output.accept(CATALYTIC_CANISTER.get());
                        output.accept(PURIFYING_FLARE.get());
                        output.accept(PURIFYING_CANISTER.get());
                        output.accept(CATALYTIC_BEACON.get());
                        output.accept(CHIP_ENERGY_1.get());
                        output.accept(CHIP_ENERGY_2.get());
                        output.accept(CHIP_ENERGY_3.get());
                        output.accept(CHIP_ENERGY_4.get());
                        output.accept(CHIP_RANGE_1.get());
                        output.accept(CHIP_RANGE_2.get());
                        output.accept(CHIP_RANGE_3.get());
                        output.accept(CHIP_RANGE_4.get());
                        output.accept(CHIP_STRENGTH_1.get());
                        output.accept(CHIP_STRENGTH_2.get());
                        output.accept(CHIP_STRENGTH_3.get());
                        output.accept(CHIP_STRENGTH_4.get());
                        output.accept(GAS_MASK_T1.get());
                        output.accept(GAS_MASK_T2.get());
                        output.accept(GAS_MASK_T3.get());
                        output.accept(MiasmaDetectorItem.createChargedStack());
                    })
                    .build());
}
