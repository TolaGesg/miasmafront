package com.miasmafront.registry;

import com.miasmafront.MiasmaFront;
import com.miasmafront.block.AirDiffuserBlock;
import com.miasmafront.block.CondenserBlock;
import com.miasmafront.block.ForecasterBlock;
import com.miasmafront.block.PurifierBlock;
import com.miasmafront.block.PurifierTier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 模组方块注册表：三级大气净化器
 */
public class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MiasmaFront.MODID);

    public static final DeferredBlock<Block> PURIFIER_T1 = BLOCKS.register("purifier_t1",
            () -> new PurifierBlock(PurifierTier.TIER_1, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(12.0f, 30.0f)
                    .requiresCorrectToolForDrops()
                    .noOcclusion()
                    .pushReaction(PushReaction.BLOCK)
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(PurifierBlock.ACTIVE) ? 9 : 0)));

    public static final DeferredBlock<Block> PURIFIER_T2 = BLOCKS.register("purifier_t2",
            () -> new PurifierBlock(PurifierTier.TIER_2, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_CYAN)
                    .strength(20.0f, 60.0f)
                    .requiresCorrectToolForDrops()
                    .noOcclusion()
                    .pushReaction(PushReaction.BLOCK)
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(PurifierBlock.ACTIVE) ? 12 : 0)));

    public static final DeferredBlock<Block> PURIFIER_T3 = BLOCKS.register("purifier_t3",
            () -> new PurifierBlock(PurifierTier.TIER_3, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GOLD)
                    .strength(30.0f, 120.0f)
                    .requiresCorrectToolForDrops()
                    .noOcclusion()
                    .pushReaction(PushReaction.BLOCK)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(state -> state.getValue(PurifierBlock.ACTIVE) ? 15 : 0)));

    public static final DeferredBlock<Block> MIASMA_FORECASTER = BLOCKS.register("miasma_forecaster",
            () -> new ForecasterBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(4.0f, 12.0f)
                    .requiresCorrectToolForDrops()
                    .noOcclusion()
                    .sound(SoundType.COPPER)));

    public static final DeferredBlock<Block> MIASMA_CONDENSER = BLOCKS.register("miasma_condenser",
            () -> new CondenserBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(5.0f, 18.0f)
                    .requiresCorrectToolForDrops()
                    .noOcclusion()
                    .sound(SoundType.COPPER)));

    public static final DeferredBlock<Block> AIR_DIFFUSER = BLOCKS.register("air_diffuser",
            () -> new AirDiffuserBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.5f, 10.0f)
                    .requiresCorrectToolForDrops()
                    .pushReaction(PushReaction.BLOCK)
                    .sound(SoundType.METAL)));
}
