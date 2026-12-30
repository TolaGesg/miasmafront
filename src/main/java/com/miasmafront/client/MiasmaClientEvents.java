package com.miasmafront.client;

import com.miasmafront.MiasmaFront;
import com.miasmafront.block.AirDiffuserBlockEntity;
import com.miasmafront.block.PurifierBlockEntity;
import com.miasmafront.config.MiasmaConfig;
import com.miasmafront.item.GasMaskItem;
import com.miasmafront.menu.PurifierScreen;
import com.miasmafront.registry.ModBlockEntities;
import com.miasmafront.registry.ModEntities;
import com.miasmafront.registry.ModMenuTypes;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.OrientedRotatingVisual;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.joml.Vector3f;

/**
 * 客户端渲染事件：
 * - 低空黄绿色重质毒雾平滑渲染（完全兼容 Sodium）
 * - 毒雾孢子环境微粒
 * - 左下/顶部紧凑型 HUD 毒素暴露条
 */
public class MiasmaClientEvents {

    private static final ResourceLocation HUD_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(MiasmaFront.MODID, "textures/gui/miasma_hud.png");
    private static final TagKey<Item> WRENCH_TAG =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "tools/wrench"));
    private static final DustParticleOptions BOUNDARY_ACTIVE_DUST =
            new DustParticleOptions(new Vector3f(0.42f, 0.78f, 0.68f), 1.1f);
    private static final DustParticleOptions BOUNDARY_IDLE_DUST =
            new DustParticleOptions(new Vector3f(0.72f, 0.56f, 0.34f), 1.0f);

    @EventBusSubscriber(modid = MiasmaFront.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ModBus {
        @SubscribeEvent
        public static void onRegisterScreens(RegisterMenuScreensEvent event) {
            event.register(ModMenuTypes.PURIFIER_MENU.get(), PurifierScreen::new);
        }

        @SubscribeEvent
        public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(ModBlockEntities.PURIFIER.get(), PurifierRenderer::new);
            event.registerBlockEntityRenderer(ModBlockEntities.FORECASTER.get(), ForecasterRenderer::new);
            event.registerBlockEntityRenderer(ModBlockEntities.CONDENSER.get(), CondenserRenderer::new);
            event.registerEntityRenderer(ModEntities.PURIFYING_PROJECTILE.get(), ThrownItemRenderer::new);
            event.registerEntityRenderer(ModEntities.PURIFYING_ZONE.get(), NoopRenderer::new);
        }

        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> {
                // 注册 Flywheel 1.0.6 Visualizer：在开启 Sodium/Flywheel 时同样流畅渲染底部旋转半轴
                SimpleBlockEntityVisualizer.builder(ModBlockEntities.PURIFIER.get())
                        .factory((ctx, be, pt) -> new OrientedRotatingVisual<>(
                                ctx, be, pt,
                                Direction.SOUTH,
                                Direction.DOWN,
                                Models.partial(AllPartialModels.SHAFT_HALF)
                        ))
                        .skipVanillaRender(be -> true)
                        .apply();

                SimpleBlockEntityVisualizer.builder(ModBlockEntities.FORECASTER.get())
                        .factory((ctx, be, pt) -> new OrientedRotatingVisual<>(
                                ctx, be, pt,
                                Direction.SOUTH,
                                Direction.DOWN,
                                Models.partial(AllPartialModels.SHAFT_HALF)
                        ))
                        .skipVanillaRender(be -> true)
                        .apply();

                SimpleBlockEntityVisualizer.builder(ModBlockEntities.CONDENSER.get())
                        .factory((ctx, be, pt) -> new OrientedRotatingVisual<>(
                                ctx, be, pt,
                                Direction.SOUTH,
                                Direction.DOWN,
                                Models.partial(AllPartialModels.SHAFT_HALF)
                        ))
                        .skipVanillaRender(be -> true)
                        .apply();
            });
        }

        @SubscribeEvent
        public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
            event.registerAbove(
                    VanillaGuiLayers.HOTBAR,
                    ResourceLocation.fromNamespaceAndPath(MiasmaFront.MODID, "miasma_hud"),
                    MiasmaClientEvents::renderHud
            );
        }
    }

    @EventBusSubscriber(modid = MiasmaFront.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
    public static class GameBus {
        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            ClientMiasmaState.tickSmooth();

            Minecraft mc = Minecraft.getInstance();
            Player player = mc.player;
            if (player == null || mc.level == null || mc.isPaused()) return;

            // 身处有效毒雾中时生成飘浮毒雾孢子微粒
            int eff = ClientMiasmaState.getEffectiveLevel();
            if (eff > 0) {
                RandomSource rand = mc.level.random;
                int count = Math.min(4, eff);
                for (int i = 0; i < count; i++) {
                    if (rand.nextInt(3) == 0) {
                        double px = player.getX() + (rand.nextDouble() - 0.5) * 14.0;
                        double py = player.getY() + rand.nextDouble() * 4.0;
                        double pz = player.getZ() + (rand.nextDouble() - 0.5) * 14.0;
                        mc.level.addParticle(ParticleTypes.SPORE_BLOSSOM_AIR, px, py, pz, 0.0, -0.01, 0.0);
                    }
                }
            }

            // 手持扳手时每 8 ticks 可视化附近净化器的水平圆柱体边界（近处加密、远处稀疏保帧率）
            if ((player.tickCount % 8 == 0) && isHoldingWrench(player)) {
                renderNearbyPurifierBoundaries(mc, player);
            }
        }

        private static boolean isHoldingWrench(Player player) {
            return isWrenchStack(player.getMainHandItem()) || isWrenchStack(player.getOffhandItem());
        }

        private static boolean isWrenchStack(ItemStack stack) {
            if (stack.isEmpty()) return false;
            if (stack.is(WRENCH_TAG)) return true;
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            return id.getNamespace().equals("create") && id.getPath().equals("wrench");
        }

        private static void renderNearbyPurifierBoundaries(Minecraft mc, Player player) {
            int pChunkX = player.chunkPosition().x;
            int pChunkZ = player.chunkPosition().z;
            int scanChunks = 6; // 覆盖半径 96 格以上已加载区块

            for (int cx = pChunkX - scanChunks; cx <= pChunkX + scanChunks; cx++) {
                for (int cz = pChunkZ - scanChunks; cz <= pChunkZ + scanChunks; cz++) {
                    LevelChunk chunk = mc.level.getChunkSource().getChunkNow(cx, cz);
                    if (chunk == null) continue;
                    for (var be : chunk.getBlockEntities().values()) {
                        int r;
                        boolean active;
                        BlockPos pos;
                        if (be instanceof PurifierBlockEntity purifier) {
                            r = purifier.getEffectiveRadius();
                            active = purifier.getStatus() == PurifierBlockEntity.STATUS_RUNNING;
                            pos = purifier.getBlockPos();
                        } else if (be instanceof AirDiffuserBlockEntity diffuser) {
                            r = diffuser.getEffectiveRadius();
                            active = diffuser.isDiffuserActive();
                            pos = diffuser.getBlockPos();
                        } else {
                            continue;
                        }

                        if (r <= 0) continue;

                        double centerX = pos.getX() + 0.5;
                        double centerZ = pos.getZ() + 0.5;
                        double dx = player.getX() - centerX;
                        double dz = player.getZ() - centerZ;
                        double horizDist = Math.sqrt(dx * dx + dz * dz);

                        if (horizDist > r + 20.0) continue;

                        DustParticleOptions dust = active ? BOUNDARY_ACTIVE_DUST : BOUNDARY_IDLE_DUST;
                        double baseY = player.getY() + 0.35;

                        // 1. 远景稀疏整圈采样（48 点，极致省性能）
                        int sparseCount = 48;
                        for (int i = 0; i < sparseCount; i++) {
                            double ang = (Math.PI * 2.0 * i) / sparseCount;
                            double bx = centerX + Math.cos(ang) * r;
                            double bz = centerZ + Math.sin(ang) * r;
                            mc.level.addParticle(dust, bx, baseY, bz, 0.0, 0.01, 0.0);
                        }

                        // 2. 靠近玩家一侧的圆弧加密采样（精准对齐脚下与视线空气墙）
                        double playerAngle = Math.atan2(dz, dx);
                        int denseSteps = 20;
                        double arcHalf = Math.min(Math.PI * 0.45, 16.0 / Math.max(8.0, r));
                        for (int i = -denseSteps; i <= denseSteps; i++) {
                            double ang = playerAngle + (arcHalf * i) / denseSteps;
                            double bx = centerX + Math.cos(ang) * r;
                            double bz = centerZ + Math.sin(ang) * r;
                            mc.level.addParticle(dust, bx, baseY, bz, 0.0, 0.01, 0.0);
                            if (i % 2 == 0) {
                                mc.level.addParticle(dust, bx, baseY + 1.5, bz, 0.0, 0.01, 0.0);
                            }
                        }
                    }
                }
            }
        }

        @SubscribeEvent
        public static void onItemTooltip(ItemTooltipEvent event) {
            ItemStack stack = event.getItemStack();
            if (stack.is(Items.COAL) || stack.is(Items.CHARCOAL)) {
                event.getToolTip().add(Component.literal("净化容量: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(GasMaskItem.formatNum(MiasmaConfig.PFU_COAL.get())).withStyle(ChatFormatting.GOLD)));
                if (Screen.hasShiftDown()) {
                    event.getToolTip().add(Component.literal("适用设备: ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal("安山大气净化机").withStyle(ChatFormatting.WHITE)));
                } else {
                    event.getToolTip().add(Component.literal("按住 [").withStyle(ChatFormatting.DARK_GRAY)
                            .append(Component.literal("Shift").withStyle(ChatFormatting.GRAY))
                            .append(Component.literal("] 查看详情").withStyle(ChatFormatting.DARK_GRAY)));
                }
            }
        }

        @SubscribeEvent
        public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
            ClientMiasmaState.reset();
        }

        @SubscribeEvent
        public static void onFogColor(ViewportEvent.ComputeFogColor event) {
            float factor = ClientMiasmaState.getSmoothFogFactor();
            if (factor <= 0.005f) return;

            // 压抑的黄绿色末日毒雾色调
            float toxicR = 0.36f;
            float toxicG = 0.48f;
            float toxicB = 0.24f;

            event.setRed(lerp(event.getRed(), toxicR, factor * 0.82f));
            event.setGreen(lerp(event.getGreen(), toxicG, factor * 0.82f));
            event.setBlue(lerp(event.getBlue(), toxicB, factor * 0.82f));
        }

        @SubscribeEvent
        public static void onRenderFog(ViewportEvent.RenderFog event) {
            float factor = ClientMiasmaState.getSmoothFogFactor();
            if (factor <= 0.005f) return;

            float near = event.getNearPlaneDistance();
            float far = event.getFarPlaneDistance();

            // 有效毒雾等级越高，能见度越低（平滑过渡）
            float targetNear = Math.max(2.0f, 12.0f - factor * 8.0f);
            float targetFar = Math.max(18.0f, 58.0f - factor * 34.0f);

            event.setNearPlaneDistance(lerp(near, Math.min(near, targetNear), factor));
            event.setFarPlaneDistance(lerp(far, Math.min(far, targetFar), factor));
            event.setCanceled(true);
        }
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    /**
     * 原版像素纹理悬浮 HUD：
     * - 彻底去除网页感黑底卡片与生硬文本符号
     * - 左侧 12x12 专属像素状态图标 + 右侧 0.85x 柔和像素阴影文字 + 84x9 倒角铆钉金属刻度槽与 BossBar 质感填充条
     * - 紧贴快捷栏右侧，完全安全（非毒雾/非净化区且暴露为 0）时自动隐藏
     */
    private static void renderHud(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;

        float exposure = ClientMiasmaState.getExposure();
        int eff = ClientMiasmaState.getEffectiveLevel();
        int globalLvl = ClientMiasmaState.getGlobalLevel();
        int purifierStr = ClientMiasmaState.getPurifierStrength();
        boolean detectorActive = ClientMiasmaState.isDetectorActive();
        boolean storm = ClientMiasmaState.isStormActive();
        boolean warnDay = ClientMiasmaState.isStormWarningDay();
        int overloadMult = ClientMiasmaState.getMaskOverloadMult();

        boolean showMainBar = !(eff <= 0 && exposure <= 0.5f && (globalLvl <= 0 || purifierStr <= 0));
        if (!showMainBar && !detectorActive && overloadMult <= 1) {
            return;
        }

        int screenW = g.guiWidth();
        int screenH = g.guiHeight();

        // 紧贴原版快捷栏右侧（原版快捷栏宽 182，右边界 screenW / 2 + 91）
        int baseX = screenW / 2 + 96;
        int baseY = screenH - 22;
        int contentX = baseX + 15;

        if (showMainBar) {
            // 1. 左侧绘制 12x12 像素状态小图标（无文字字符符号）
            int iconU;
            String statusText;
            int textColor;
            if (eff > 0) {
                iconU = 0; // 毒雾面具警告像素图标
                statusText = (storm ? "蚀骨毒暴 " : "毒雾 ") + eff + " 级  " + Math.round(exposure) + "%";
                textColor = storm ? 0xFFE05A47 : (exposure >= 75f ? 0xFFE07A5F : (exposure >= 40f ? 0xFFE8C468 : 0xFFA3C982));
            } else if (purifierStr > 0) {
                iconU = 16; // 净气区安全像素图标
                statusText = "净气区 " + purifierStr + " 级";
                textColor = 0xFF78D6C6;
            } else {
                iconU = 32; // 高空安全羽翼像素图标
                statusText = "安全空域  " + Math.round(exposure) + "%";
                textColor = 0xFF9AC8E2;
            }

            g.blit(HUD_TEXTURE, baseX, baseY + 4, iconU, 38, 12, 12, 128, 64);

            // 2. 右侧上方绘制紧凑柔和像素阴影文字（0.85x 缩放）
            var pose = g.pose();
            pose.pushPose();
            pose.translate(contentX, baseY + 1, 0);
            pose.scale(0.85f, 0.85f, 1.0f);
            g.drawString(mc.font, statusText, 0, 0, textColor, true);
            pose.popPose();

            // 3. 文字正下方紧贴 84x9 像素金属刻度进度槽外框
            int barX = contentX;
            int barY = baseY + 10;
            g.blit(HUD_TEXTURE, barX, barY, 0, 0, 84, 9, 128, 64);

            // 4. 槽内绘制 BossBar 质感像素明暗填充条（80x5）
            int fillV;
            float ratio;
            if (eff <= 0 && purifierStr > 0 && exposure <= 0.5f) {
                // 净气区完全安全态：满格柔和青绿状态条
                fillV = 12;
                ratio = 1.0f;
            } else {
                fillV = exposure >= 75f ? 28 : (exposure >= 40f ? 20 : 12);
                ratio = Math.min(1.0f, Math.max(0.0f, exposure / 100.0f));
            }
            int fillW = Math.round(80 * ratio);
            if (fillW > 0) {
                g.blit(HUD_TEXTURE, barX + 2, barY + 2, 0, fillV, fillW, 5, 128, 64);
            }
        }

        // 5. 面具超载倍率提示（滤芯过载 ×N）与便携式监测仪气压预测行
        int extraY = showMainBar ? baseY - 9 : baseY + 7;
        int extraX = showMainBar ? contentX : baseX + 2;

        if (overloadMult > 1) {
            var pose = g.pose();
            pose.pushPose();
            pose.translate(extraX, extraY, 0);
            pose.scale(0.8f, 0.8f, 1.0f);
            g.drawString(mc.font, "滤芯过载 ×" + overloadMult, 0, 0, 0xFFE05A47, true);
            pose.popPose();
            extraY -= 9;
        }

        if (detectorActive) {
            String pressureText;
            int pressureColor;
            if (storm) {
                pressureText = "蚀骨毒暴封锁中";
                pressureColor = 0xFFE05A47;
            } else if (warnDay) {
                pressureText = "气压走低 · 今夜毒暴";
                pressureColor = 0xFFE8C468;
            } else {
                pressureText = "气压平稳";
                pressureColor = 0xFF8FB89C;
            }

            var pose = g.pose();
            pose.pushPose();
            pose.translate(extraX, extraY, 0);
            pose.scale(0.8f, 0.8f, 1.0f);
            g.drawString(mc.font, pressureText, 0, 0, pressureColor, true);
            pose.popPose();
        }
    }
}
