package com.miasmafront.block;

import com.miasmafront.config.MiasmaConfig;
import com.miasmafront.miasma.MiasmaStormBroadcaster;
import com.miasmafront.registry.ModBlockEntities;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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
 * 气压预警仪方块（Create HorizontalKineticBlock + IBE）：
 * - 仅底部接入 Create 垂直传动杆（16 RPM 常规监测 / 64 RPM 精密演算）
 * - 支持安装在 Create Aeronautics 飞艇与移动结构上（不加入 non_movable 标签）
 * - 支持原版红石比较器信号输出与空手右键 ActionBar 快捷检视
 */
public class ForecasterBlock extends HorizontalKineticBlock implements IBE<ForecasterBlockEntity> {

    // 与净化机同款的 5-Box 底部 8x8x3 立体轴承凹槽轮廓
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(0, 3, 0, 16, 16, 16),
            Block.box(0, 0, 0, 16, 3, 4),
            Block.box(0, 0, 12, 16, 3, 16),
            Block.box(0, 0, 4, 4, 3, 12),
            Block.box(12, 0, 4, 16, 3, 12)
    );

    public ForecasterBlock(Properties properties) {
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
    public Class<ForecasterBlockEntity> getBlockEntityClass() {
        return ForecasterBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ForecasterBlockEntity> getBlockEntityType() {
        return ModBlockEntities.FORECASTER.get();
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof ForecasterBlockEntity forecaster) {
            return forecaster.getComparatorSignal();
        }
        return 0;
    }

    /**
     * 空手右键快捷检视：将当前核心气象趋势或精确倒计时回显在 ActionBar 上
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer && player.getMainHandItem().isEmpty()) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof ForecasterBlockEntity forecaster) {
                serverPlayer.displayClientMessage(forecaster.getQuickInspectMessage(), true);
            }
            return InteractionResult.CONSUME;
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide()) {
            MiasmaStormBroadcaster.unregisterForecaster(pos);
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int minRpm = (int) Math.round(MiasmaConfig.FORECASTER_MIN_RPM.get());
        int precRpm = (int) Math.round(MiasmaConfig.FORECASTER_PRECISION_RPM.get());
        tooltip.add(Component.literal("最低转速：").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(minRpm + " RPM").withStyle(ChatFormatting.GOLD)));

        if (Screen.hasShiftDown()) {
            tooltip.add(Component.literal("从底部接入应力驱动，监测大气压并向周边播报毒暴预警").withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.literal("提升至 " + precRpm + " RPM 解锁精确倒计时与更广广播覆盖").withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.literal("支持接入红石比较器，随毒暴逼近线性输出预警信号").withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.add(Component.literal("按住 [").withStyle(ChatFormatting.DARK_GRAY)
                    .append(Component.literal("Shift").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal("] 查看详情").withStyle(ChatFormatting.DARK_GRAY)));
        }
    }
}
