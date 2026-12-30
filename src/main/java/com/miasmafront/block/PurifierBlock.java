package com.miasmafront.block;

import com.miasmafront.item.GasMaskItem;
import com.miasmafront.miasma.MiasmaSavedData;
import com.miasmafront.registry.ModBlockEntities;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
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
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * 大气净化器方块（继承 Create HorizontalKineticBlock + IBE）：
 * - 自带 HORIZONTAL_FACING（facing）属性，正面朝向玩家，背面（HORIZONTAL_FACING.getOpposite()）为流体管道接口
 * - 仅底部（Direction.DOWN）连接 Create 垂直传动杆（Axis.Y），自动挂载/卸载 Create 真实动力学网络
 */
public class PurifierBlock extends HorizontalKineticBlock implements IBE<PurifierBlockEntity> {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    // 5-Box 组合轮廓：扣除底部中央 [4,0,4]~[12,3,12] 的 8x8x3 立体机械轴承凹槽
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(0, 3, 0, 16, 16, 16),  // 主箱体上半部
            Block.box(0, 0, 0, 16, 3, 4),    // 北侧底梁
            Block.box(0, 0, 12, 16, 3, 16),  // 南侧底梁
            Block.box(0, 0, 4, 4, 3, 12),    // 西侧底梁
            Block.box(12, 0, 4, 16, 3, 12)   // 东侧底梁
    );

    private final PurifierTier tier;

    public PurifierBlock(PurifierTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
        this.registerDefaultState(this.defaultBlockState()
                .setValue(HORIZONTAL_FACING, Direction.NORTH)
                .setValue(ACTIVE, false));
    }

    public PurifierTier getTier() {
        return tier;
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
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("基础强度: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(tier.getBaseStrength() + " 级").withStyle(ChatFormatting.AQUA)));
        tooltip.add(Component.literal("基础半径: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(tier.getBaseRadius() + " 格").withStyle(ChatFormatting.WHITE)));
        tooltip.add(Component.literal("所需转速: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal((int) Math.round(tier.getMinRpm()) + " RPM").withStyle(ChatFormatting.GOLD)));

        if (Screen.hasShiftDown()) {
            tooltip.add(Component.literal("需从底部接入传动杆驱动，消耗对应等级滤材驱散毒雾。").withStyle(ChatFormatting.DARK_GRAY));
            tooltip.add(Component.literal("手持扳手靠近可查看当前净化边界。").withStyle(ChatFormatting.DARK_GRAY));
            if (tier.supportsFluidBoost()) {
                tooltip.add(Component.literal("可从背面接入流体管道通入冷却水或燃油强化性能。").withStyle(ChatFormatting.DARK_GRAY));
            }
        } else {
            tooltip.add(Component.literal("按住 [").withStyle(ChatFormatting.DARK_GRAY)
                    .append(Component.literal("Shift").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal("] 查看详情").withStyle(ChatFormatting.DARK_GRAY)));
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ACTIVE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // 正面（north 模型面）严格朝向玩家，背面（south 模型面）即为 HORIZONTAL_FACING.getOpposite()
        return this.defaultBlockState()
                .setValue(HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite())
                .setValue(ACTIVE, false);
    }

    /**
     * 仅底部允许 Create 传动杆接入
     */
    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face == Direction.DOWN;
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return Direction.Axis.Y;
    }

    @Override
    public Class<PurifierBlockEntity> getBlockEntityClass() {
        return PurifierBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends PurifierBlockEntity> getBlockEntityType() {
        return ModBlockEntities.PURIFIER.get();
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof PurifierBlockEntity purifier) {
            return purifier.getComparatorSignal();
        }
        return 0;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        // 手持扳手（非潜行）右键净化机记录绑定主机，供净气导流风口连接
        if (AirDiffuserBlock.isWrench(stack) && !player.isShiftKeyDown()) {
            if (!level.isClientSide() && player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
                AirDiffuserBlock.recordHostSelection(sp, sl, pos);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer && level instanceof ServerLevel sl) {
            // 空手潜行右键净化机记录绑定主机
            if (player.isShiftKeyDown() && player.getMainHandItem().isEmpty()) {
                AirDiffuserBlock.recordHostSelection(serverPlayer, sl, pos);
                return InteractionResult.CONSUME;
            }
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof PurifierBlockEntity purifier) {
                if (com.miasmafront.miasma.MiasmaManager.isAboveWindShearAltitude(pos)) {
                    serverPlayer.displayClientMessage(
                            Component.literal(com.miasmafront.miasma.MiasmaManager.HIGH_ALTITUDE_WARNING).withStyle(ChatFormatting.RED),
                            true);
                }
                serverPlayer.openMenu(purifier, buf -> buf.writeBlockPos(pos));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof PurifierBlockEntity purifier) {
                purifier.dropContents();
            }
            if (level instanceof ServerLevel serverLevel) {
                MiasmaSavedData.get(serverLevel).removeNode(pos);
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(ACTIVE)) return;

        if (random.nextInt(2) == 0) {
            double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.5;
            double y = pos.getY() + 1.04;
            double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.5;
            level.addParticle(ParticleTypes.CLOUD, x, y, z, 0.0, 0.035, 0.0);
        }

        if (tier.supportsFluidBoost() && random.nextInt(3) == 0) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof PurifierBlockEntity purifier && purifier.getFluidBoostCode() > 0) {
                double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.55;
                double y = pos.getY() + 1.06;
                double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.55;
                level.addParticle(ParticleTypes.END_ROD, x, y, z, 0.0, 0.045, 0.0);
            }
        }
    }
}
