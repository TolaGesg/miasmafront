package com.miasmafront.block;

import com.miasmafront.config.MiasmaConfig;
import com.miasmafront.registry.ModBlockEntities;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * 毒雾冷凝器方块（Create HorizontalKineticBlock + IBE）：
 * - 底部 3px 内凹轴承槽接入旋转动力（最低 32 RPM，4.0 SU/RPM）
 * - 强制在净气区外的 2 级及以上毒雾区中作业，凝结产出瘴气结晶
 * - 空手右键可直接取出内部结晶，侧面支持漏斗/溜槽自动抽取
 */
public class CondenserBlock extends HorizontalKineticBlock implements IBE<CondenserBlockEntity> {

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(0, 3, 0, 16, 16, 16),
            Block.box(0, 0, 0, 16, 3, 4),
            Block.box(0, 0, 12, 16, 3, 16),
            Block.box(0, 0, 4, 4, 3, 12),
            Block.box(12, 0, 4, 16, 3, 12)
    );

    public CondenserBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face == Direction.DOWN;
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return Direction.Axis.Y;
    }

    @Override
    public Class<CondenserBlockEntity> getBlockEntityClass() {
        return CondenserBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CondenserBlockEntity> getBlockEntityType() {
        return ModBlockEntities.CONDENSER.get();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && player.getMainHandItem().isEmpty()) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof CondenserBlockEntity condenser) {
                ItemStack extracted = condenser.extractAllCrystals();
                if (!extracted.isEmpty()) {
                    if (!player.getInventory().add(extracted)) {
                        player.drop(extracted, false);
                    }
                    level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.7f, 1.25f);
                } else {
                    player.displayClientMessage(
                            Component.literal("[毒雾冷凝器] ").withStyle(ChatFormatting.GRAY)
                                    .append(Component.literal("当前暂无已凝结的瘴气结晶").withStyle(ChatFormatting.DARK_GRAY)),
                            true);
                }
                return InteractionResult.CONSUME;
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof CondenserBlockEntity condenser) {
                condenser.dropContents();
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int minRpm = (int) Math.round(MiasmaConfig.CONDENSER_MIN_RPM.get());
        tooltip.add(Component.literal("最低转速：").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(minRpm + " RPM").withStyle(ChatFormatting.GOLD)));

        if (Screen.hasShiftDown()) {
            tooltip.add(Component.literal("必须放置于净气区外的 2 级及以上毒雾区中作业").withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.literal("提升至 128 RPM 可提高抽吸效率，蚀骨毒暴期间产率大幅飙升").withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.literal("空手右键可取出瘴气结晶，亦支持侧面漏斗自动抽取").withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.add(Component.literal("按住 [").withStyle(ChatFormatting.DARK_GRAY)
                    .append(Component.literal("Shift").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal("] 查看详情").withStyle(ChatFormatting.DARK_GRAY)));
        }
    }
}
