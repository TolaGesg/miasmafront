package com.miasmafront;

import com.miasmafront.block.AirDiffuserBlock;
import com.miasmafront.block.PurifierBlock;
import com.miasmafront.config.MiasmaConfig;
import com.miasmafront.item.MiasmaDetectorItem;
import com.miasmafront.miasma.MiasmaCommands;
import com.miasmafront.miasma.MiasmaServerEvents;
import com.miasmafront.network.ModNetwork;
import com.miasmafront.registry.ModBlockEntities;
import com.miasmafront.registry.ModBlocks;
import com.miasmafront.registry.ModDataComponents;
import com.miasmafront.registry.ModEntities;
import com.miasmafront.registry.ModItems;
import com.miasmafront.registry.ModMenuTypes;
import com.simibubi.create.api.contraption.BlockMovementChecks;
import com.simibubi.create.api.stress.BlockStressValues;
import net.minecraft.core.Direction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * 毒雾防线（Miasma Front）模组主入口
 */
@Mod(MiasmaFront.MODID)
public class MiasmaFront {
    public static final String MODID = "miasmafront";

    public MiasmaFront(IEventBus modEventBus, ModContainer modContainer) {
        // 注册配置文件
        modContainer.registerConfig(ModConfig.Type.COMMON, MiasmaConfig.SPEC);

        // 注册数据组件、方块、物品、方块实体、菜单与创造标签页
        ModDataComponents.DATA_COMPONENTS.register(modEventBus);
        ModBlocks.BLOCKS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModItems.CREATIVE_TABS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModEntities.ENTITIES.register(modEventBus);
        ModMenuTypes.MENUS.register(modEventBus);

        // 在 MOD 总线上注册网络、Capabilities 与 Create 真实应力负载（BlockStressValues.IMPACTS）
        modEventBus.addListener(ModNetwork::register);
        modEventBus.addListener(this::registerCapabilities);
        modEventBus.addListener(this::onCommonSetup);

        // 注册游戏事件总线（毒雾计算、生物影响、指令）
        NeoForge.EVENT_BUS.register(new MiasmaServerEvents());
        NeoForge.EVENT_BUS.register(new MiasmaCommands());
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            // 向 Create 6.0 动力学网络注册真实应力消耗（净化机、气压预警仪、毒雾冷凝器）
            BlockStressValues.IMPACTS.register(ModBlocks.PURIFIER_T1.get(), () -> MiasmaConfig.T1_STRESS_IMPACT.get());
            BlockStressValues.IMPACTS.register(ModBlocks.PURIFIER_T2.get(), () -> MiasmaConfig.T2_STRESS_IMPACT.get());
            BlockStressValues.IMPACTS.register(ModBlocks.PURIFIER_T3.get(), () -> MiasmaConfig.T3_STRESS_IMPACT.get());
            BlockStressValues.IMPACTS.register(ModBlocks.MIASMA_FORECASTER.get(), () -> MiasmaConfig.FORECASTER_STRESS_IMPACT.get());
            BlockStressValues.IMPACTS.register(ModBlocks.MIASMA_CONDENSER.get(), () -> MiasmaConfig.CONDENSER_STRESS_IMPACT.get());

            // 代码级阻断：禁止三级净化机与净气导流风口被 Create Contraption 或强力胶/底盘粘连组装
            BlockMovementChecks.registerMovementAllowedCheck((state, world, pos) -> {
                if (state.getBlock() instanceof PurifierBlock || state.getBlock() instanceof AirDiffuserBlock) {
                    return BlockMovementChecks.CheckResult.FAIL;
                }
                return BlockMovementChecks.CheckResult.PASS;
            });
            BlockMovementChecks.registerAttachedCheck((state, world, pos, direction) -> {
                if (state.getBlock() instanceof PurifierBlock || state.getBlock() instanceof AirDiffuserBlock) {
                    return BlockMovementChecks.CheckResult.FAIL;
                }
                return BlockMovementChecks.CheckResult.PASS;
            });
        });
    }

    private void registerCapabilities(RegisterCapabilitiesEvent event) {
        // 物品接口：仅顶部与非背面的水平侧面开放（底部留给传动杆，背面留给流体管道）
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                ModBlockEntities.PURIFIER.get(),
                (be, side) -> {
                    if (side == null) return be.getAutomationItemHandler();
                    Direction back = be.getBlockState().getValue(PurifierBlock.HORIZONTAL_FACING).getOpposite();
                    if (side == Direction.UP || (side.getAxis().isHorizontal() && side != back)) {
                        return be.getAutomationItemHandler();
                    }
                    return null;
                }
        );

        // 流体接口：严格仅对 T3 净化器的背面（HORIZONTAL_FACING.getOpposite()）开放，供 Create 流体管道自动吸附连接
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                ModBlockEntities.PURIFIER.get(),
                (be, side) -> {
                    if (!be.getTier().supportsFluidBoost()) return null;
                    Direction back = be.getBlockState().getValue(PurifierBlock.HORIZONTAL_FACING).getOpposite();
                    if (side == back) {
                        return be.getInputOnlyFluidHandler();
                    }
                    return null;
                }
        );

        // 毒雾冷凝器物品接口：仅水平侧面开放只出不进抽取瘴气结晶（底部留给传动杆）
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                ModBlockEntities.CONDENSER.get(),
                (be, side) -> {
                    if (side == null || side.getAxis().isHorizontal()) {
                        return be.getExtractOnlyHandler();
                    }
                    return null;
                }
        );

        // FE 电力接口：为便携式毒雾监测仪注册标准 NeoForge 物品能量存储能力（兼容 Create Crafts & Additions 特斯拉线圈充电）
        event.registerItem(
                Capabilities.EnergyStorage.ITEM,
                (stack, ctx) -> new MiasmaDetectorItem.DetectorEnergyStorage(stack),
                ModItems.MIASMA_DETECTOR.get()
        );
    }
}
