package com.miasmafront.registry;

import com.miasmafront.MiasmaFront;
import com.miasmafront.block.AirDiffuserBlockEntity;
import com.miasmafront.block.CondenserBlockEntity;
import com.miasmafront.block.ForecasterBlockEntity;
import com.miasmafront.block.PurifierBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 方块实体注册表
 */
public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MiasmaFront.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PurifierBlockEntity>> PURIFIER =
            BLOCK_ENTITIES.register("purifier", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new PurifierBlockEntity(ModBlockEntities.PURIFIER.get(), pos, state),
                    ModBlocks.PURIFIER_T1.get(),
                    ModBlocks.PURIFIER_T2.get(),
                    ModBlocks.PURIFIER_T3.get()
            ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ForecasterBlockEntity>> FORECASTER =
            BLOCK_ENTITIES.register("miasma_forecaster", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new ForecasterBlockEntity(ModBlockEntities.FORECASTER.get(), pos, state),
                    ModBlocks.MIASMA_FORECASTER.get()
            ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CondenserBlockEntity>> CONDENSER =
            BLOCK_ENTITIES.register("miasma_condenser", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new CondenserBlockEntity(ModBlockEntities.CONDENSER.get(), pos, state),
                    ModBlocks.MIASMA_CONDENSER.get()
            ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AirDiffuserBlockEntity>> AIR_DIFFUSER =
            BLOCK_ENTITIES.register("air_diffuser", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new AirDiffuserBlockEntity(ModBlockEntities.AIR_DIFFUSER.get(), pos, state),
                    ModBlocks.AIR_DIFFUSER.get()
            ).build(null));
}
