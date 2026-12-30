package com.miasmafront.block;

import com.miasmafront.config.MiasmaConfig;
import com.miasmafront.miasma.MiasmaSavedData;
import com.miasmafront.registry.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 净气导流风口（无需独立应力）：
 * - 手持扳手或空手潜行先右键主净化机记录绑定，再右键本风口建立连接（<=48 格，每台主机上限 3 个）
 * - 主机运转且本风口未受红石充能时，展开半径 6 格、与主机同强度的分流净气区（毒暴有效）
 */
public class AirDiffuserBlock extends BaseEntityBlock {

    public static final com.mojang.serialization.MapCodec<AirDiffuserBlock> CODEC = simpleCodec(AirDiffuserBlock::new);
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    private static final TagKey<Item> WRENCH_TAG =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "tools/wrench"));

    public record PendingBind(ResourceLocation dim, BlockPos purifierPos) {}

    private static final Map<UUID, PendingBind> PENDING_BINDS = new ConcurrentHashMap<>();

    public AirDiffuserBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(ACTIVE, false));
    }

    @Override
    protected com.mojang.serialization.MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    public static boolean isWrench(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(WRENCH_TAG)) return true;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id.getNamespace().equals("create") && id.getPath().equals("wrench");
    }

    public static void recordHostSelection(ServerPlayer player, ServerLevel level, BlockPos purifierPos) {
        PENDING_BINDS.put(player.getUUID(), new PendingBind(level.dimension().location(), purifierPos.immutable()));
        player.displayClientMessage(
                Component.literal("[导流风口] ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal("已选定主净化机，请右键净气导流风口完成连接").withStyle(ChatFormatting.AQUA)),
                true);
        level.playSound(null, purifierPos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.45f, 1.35f);
    }

    public static void clearPendingBind(UUID uuid) {
        PENDING_BINDS.remove(uuid);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AirDiffuserBlockEntity(ModBlockEntities.AIR_DIFFUSER.get(), pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.AIR_DIFFUSER.get(), AirDiffuserBlockEntity::serverTick);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (isWrench(stack) && !player.isShiftKeyDown()) {
            if (!level.isClientSide() && player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
                tryBind(sp, sl, pos);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
            if (com.miasmafront.miasma.MiasmaManager.isAboveWindShearAltitude(pos)) {
                sp.displayClientMessage(
                        Component.literal(com.miasmafront.miasma.MiasmaManager.HIGH_ALTITUDE_WARNING).withStyle(ChatFormatting.RED),
                        true);
            }
            if (player.isShiftKeyDown() || PENDING_BINDS.containsKey(player.getUUID())) {
                tryBind(sp, sl, pos);
                return InteractionResult.CONSUME;
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    private static void tryBind(ServerPlayer player, ServerLevel level, BlockPos diffuserPos) {
        PendingBind pending = PENDING_BINDS.get(player.getUUID());
        if (pending == null) {
            player.displayClientMessage(
                    Component.literal("[导流风口] ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal("请先手持扳手或空手潜行右键一台大气净化机").withStyle(ChatFormatting.YELLOW)),
                    true);
            return;
        }

        if (!pending.dim().equals(level.dimension().location())) {
            player.displayClientMessage(
                    Component.literal("[导流风口] ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal("无法跨维度连接主净化机").withStyle(ChatFormatting.RED)),
                    true);
            return;
        }

        int maxDist = MiasmaConfig.DIFFUSER_MAX_DISTANCE.get();
        double distSq = pending.purifierPos().distSqr(diffuserPos);
        if (distSq > (double) maxDist * (double) maxDist) {
            player.displayClientMessage(
                    Component.literal("[导流风口] ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal("超出最大连接距离（上限 " + maxDist + " 格）").withStyle(ChatFormatting.RED)),
                    true);
            return;
        }

        BlockEntity hostBe = level.getBlockEntity(pending.purifierPos());
        BlockEntity selfBe = level.getBlockEntity(diffuserPos);
        if (!(hostBe instanceof PurifierBlockEntity purifier) || !(selfBe instanceof AirDiffuserBlockEntity diffuser)) {
            player.displayClientMessage(
                    Component.literal("[导流风口] ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal("目标主净化机已失效").withStyle(ChatFormatting.RED)),
                    true);
            PENDING_BINDS.remove(player.getUUID());
            return;
        }

        // 若风口已绑定旧主机，先解绑旧主机
        BlockPos oldHostPos = diffuser.getBoundPurifierPos();
        if (oldHostPos != null && !oldHostPos.equals(pending.purifierPos())) {
            if (level.getBlockEntity(oldHostPos) instanceof PurifierBlockEntity oldPurifier) {
                oldPurifier.unbindDiffuser(diffuserPos);
            }
        }

        int maxPerHost = MiasmaConfig.DIFFUSER_MAX_PER_PURIFIER.get();
        if (!purifier.bindDiffuser(diffuserPos, maxPerHost)) {
            player.displayClientMessage(
                    Component.literal("[导流风口] ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal("该主净化机已达绑定上限（最多 " + maxPerHost + " 个）").withStyle(ChatFormatting.RED)),
                    true);
            return;
        }

        diffuser.setBoundPurifierPos(pending.purifierPos());
        PENDING_BINDS.remove(player.getUUID());
        player.displayClientMessage(
                Component.literal("[导流风口] ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal("已成功连接主净化机").withStyle(ChatFormatting.GREEN)),
                true);
        level.playSound(null, diffuserPos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.6f, 1.55f);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof AirDiffuserBlockEntity diffuser) {
                BlockPos hostPos = diffuser.getBoundPurifierPos();
                if (hostPos != null && serverLevel.isLoaded(hostPos)
                        && serverLevel.getBlockEntity(hostPos) instanceof PurifierBlockEntity purifier) {
                    purifier.unbindDiffuser(pos);
                }
            }
            MiasmaSavedData.get(serverLevel).removeDiffuser(pos);
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(ACTIVE)) return;
        if (random.nextInt(3) == 0) {
            double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.45;
            double y = pos.getY() + 1.04;
            double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.45;
            level.addParticle(ParticleTypes.CLOUD, x, y, z, 0.0, 0.028, 0.0);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int radius = MiasmaConfig.DIFFUSER_RADIUS.get();
        tooltip.add(Component.literal("分流净气区半径：").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(radius + " 格").withStyle(ChatFormatting.AQUA)));

        if (Screen.hasShiftDown()) {
            tooltip.add(Component.literal("无需独立应力，使用扳手或空手潜行先右键净化机再右键本方块即可绑定").withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.literal("同步主机净化强度展开分流净气区，每激活一个使主机滤材消耗 ×1.25").withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.literal("通入红石信号可临时关闭本风口并免除对应分流消耗").withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.add(Component.literal("按住 [").withStyle(ChatFormatting.DARK_GRAY)
                    .append(Component.literal("Shift").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal("] 查看详情").withStyle(ChatFormatting.DARK_GRAY)));
        }
    }
}
