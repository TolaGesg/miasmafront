package com.miasmafront.menu;

import com.miasmafront.block.PurifierBlockEntity;
import com.miasmafront.block.PurifierFuelSystem;
import com.miasmafront.item.GasMaskItem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

/**
 * 净化器工业风 GUI：
 * - 显示五态运行状态（运转中 / 智能待机 / 转速不足 / 红石关停 / 缺燃料）
 * - 显示实时强度、覆盖半径、PFU/s 消耗与预计剩余续航时间
 * - T3 专属左侧像素竖向玻璃刻度液位槽 + 鼠标悬停显示流体名称、液量与实时增幅
 */
public class PurifierScreen extends AbstractContainerScreen<PurifierMenu> {

    private static final int TANK_X = 12;
    private static final int TANK_Y = 24;
    private static final int TANK_W = 14;
    private static final int TANK_H = 42;

    public PurifierScreen(PurifierMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = PurifierMenu.GUI_WIDTH;
        this.imageHeight = PurifierMenu.GUI_HEIGHT;
        this.inventoryLabelY = 105;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;

        // 工业复古灰边框与面板
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF21242B);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, 0xFF565E6B);
        g.fill(x + 2, y + 2, x + imageWidth - 2, y + imageHeight - 2, 0xFF373D47);

        // 标题栏与底部两行实时信息面板
        g.fill(x + 2, y + 2, x + imageWidth - 2, y + 17, 0xFF252932);
        g.fill(x + 7, y + 70, x + imageWidth - 7, y + 101, 0xFF232730);

        // 槽位凹陷
        for (Slot slot : this.menu.slots) {
            int sx = x + slot.x - 1;
            int sy = y + slot.y - 1;
            g.fill(sx, sy, sx + 18, sy + 18, 0xFF1A1D24);
            g.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0xFF4B525E);
        }

        // 燃料槽下方 PFU 进度条
        int fuelBarX = x + (menu.getTier().supportsFluidBoost() ? 33 : 15);
        int fuelBarY = y + 58;
        int fuelBarW = 26;
        g.fill(fuelBarX, fuelBarY, fuelBarX + fuelBarW, fuelBarY + 5, 0xFF15181F);
        float pfuRatio = Math.min(1.0f, Math.max(0.0f, (float) menu.getPfuStored() / (float) menu.getPfuMax()));
        int fillW = Math.round(fuelBarW * pfuRatio);
        int barCol = menu.getStatus() == PurifierBlockEntity.STATUS_RUNNING ? 0xFF64B896
                : (menu.getStatus() == PurifierBlockEntity.STATUS_STANDBY ? 0xFF78C2D6 : 0xFFC99A3E);
        if (fillW > 0) {
            g.fill(fuelBarX, fuelBarY, fuelBarX + fillW, fuelBarY + 5, barCol);
        }

        // T3 专属像素风竖向玻璃刻度液位槽
        if (menu.getTier().supportsFluidBoost()) {
            int tx = x + TANK_X;
            int ty = y + TANK_Y;
            g.fill(tx, ty, tx + TANK_W, ty + TANK_H, 0xFF181B22);
            g.fill(tx + 1, ty + 1, tx + TANK_W - 1, ty + TANK_H - 1, 0xFF2B313C);

            int amount = menu.getFluidAmount();
            if (amount > 0) {
                float fRatio = Math.min(1.0f, amount / (float) PurifierBlockEntity.FLUID_CAPACITY);
                int fh = Math.max(1, Math.round((TANK_H - 2) * fRatio));
                int fy = ty + TANK_H - 1 - fh;
                int code = menu.getFluidBoostCode();
                int fluidColor;
                if (code == 1) {
                    fluidColor = 0xFF3E7CB1; // 工业水冷
                } else if (code == 2) {
                    fluidColor = 0xFF8FB85C; // 生物醇助燃
                } else if (code == 3) {
                    fluidColor = 0xFFC98A2E; // 石化高能催化
                } else if (code == 4) {
                    fluidColor = 0xFFD95B26; // 岩浆高温热解
                } else {
                    fluidColor = 0xFF5D7A8C;
                }
                int fluidHighlight = (fluidColor & 0x00FFFFFF) | 0xFF000000;
                g.fill(tx + 1, fy, tx + TANK_W - 1, ty + TANK_H - 1, fluidColor);
                // 左侧玻璃高光条
                g.fill(tx + 2, fy, tx + 4, ty + TANK_H - 1, blendBright(fluidHighlight));
            }

            // 玻璃刻度横线（25% / 50% / 75%）
            for (int step = 1; step <= 3; step++) {
                int ly = ty + (TANK_H * step) / 4;
                g.fill(tx + 1, ly, tx + 5, ly + 1, 0xAA9CA3AF);
            }
        }
    }

    private int blendBright(int argb) {
        int r = Math.min(255, ((argb >> 16) & 0xFF) + 32);
        int gr = Math.min(255, ((argb >> 8) & 0xFF) + 32);
        int b = Math.min(255, (argb & 0xFF) + 32);
        return 0xFF000000 | (r << 16) | (gr << 8) | b;
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, 8, 5, 0xFFE5E7EB, false);
        g.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFFD1D5DB, false);

        int fuelLabelX = menu.getTier().supportsFluidBoost() ? 33 : 15;
        g.drawString(this.font, Component.translatable("gui.miasmafront.fuel"), fuelLabelX, 26, 0xFF9CA3AF, false);

        int chipLabelX = (menu.getTier().getChipSlots() <= 6) ? 104 : 74;
        int chipLabelY = (menu.getTier().getChipSlots() <= 3) ? 26 : 18;
        g.drawString(this.font, Component.translatable("gui.miasmafront.chips"), chipLabelX, chipLabelY, 0xFF9CA3AF, false);

        // 第一行状态栏：状态 + 实时转速
        int status = menu.getStatus();
        String statusText;
        int statusColor;
        switch (status) {
            case PurifierBlockEntity.STATUS_RUNNING -> {
                statusText = Component.translatable("gui.miasmafront.status.running").getString();
                statusColor = 0xFF64B896;
            }
            case PurifierBlockEntity.STATUS_STANDBY -> {
                statusText = Component.translatable("gui.miasmafront.status.standby").getString();
                statusColor = 0xFF78D6C6;
            }
            case PurifierBlockEntity.STATUS_REDSTONE -> {
                statusText = Component.translatable("gui.miasmafront.status.redstone").getString();
                statusColor = 0xFFE07A5F;
            }
            case PurifierBlockEntity.STATUS_NO_FUEL -> {
                statusText = Component.translatable("gui.miasmafront.status.no_fuel").getString();
                statusColor = 0xFFE8C468;
            }
            case PurifierBlockEntity.STATUS_UNANCHORED -> {
                statusText = "未锚定地面，设备锁死";
                statusColor = 0xFFE05A47;
            }
            case PurifierBlockEntity.STATUS_HIGH_ALTITUDE -> {
                statusText = "高空强风切变（Y>105 停机）";
                statusColor = 0xFFE05A47;
            }
            default -> {
                statusText = Component.translatable("gui.miasmafront.status.low_rpm", menu.getMinRpm()).getString();
                statusColor = 0xFFE07A5F;
            }
        }

        // 用 0.85x 紧凑渲染底部两行数据，确保绝不越界
        var pose = g.pose();
        pose.pushPose();
        pose.translate(10, 74, 0);
        pose.scale(0.85f, 0.85f, 1.0f);
        g.drawString(this.font, statusText + "  (" + menu.getCurrentRpm() + " RPM)", 0, 0, statusColor, false);

        // 第二行：强度 / 半径 / 消耗速率 / 预计续航（无工程缩写）
        double rate = Math.max(0.05, menu.getPfuPerSec());
        int remainSec = (int) Math.round(menu.getPfuStored() / rate);
        String remainStr = remainSec >= 3600
                ? (remainSec / 3600) + "小时" + ((remainSec % 3600) / 60) + "分"
                : (remainSec >= 60 ? (remainSec / 60) + "分" + (remainSec % 60) + "秒" : remainSec + "秒");
        String line2 = String.format("强度:%d级  半径:%d格  %.1f/秒  余:%s",
                menu.getEffectiveStrength(), menu.getEffectiveRadius(), rate, remainStr);
        g.drawString(this.font, line2, 0, 14, 0xFFE8D59B, false);
        pose.popPose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g, mouseX, mouseY, partialTick);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);

        // T3 流体槽鼠标悬停 Tooltip
        if (menu.getTier().supportsFluidBoost()) {
            int tx = this.leftPos + TANK_X;
            int ty = this.topPos + TANK_Y;
            if (mouseX >= tx && mouseX <= tx + TANK_W && mouseY >= ty && mouseY <= ty + TANK_H) {
                List<Component> tips = new ArrayList<>();
                FluidStack fs = menu.getClientFluidStack();
                int amt = menu.getFluidAmount();
                if (amt <= 0 || fs.isEmpty()) {
                    tips.add(Component.translatable("gui.miasmafront.fluid.empty").withStyle(ChatFormatting.GRAY));
                    tips.add(Component.literal("0 / " + PurifierBlockEntity.FLUID_CAPACITY + " mB").withStyle(ChatFormatting.DARK_GRAY));
                    tips.add(Component.translatable("gui.miasmafront.fluid.hint").withStyle(ChatFormatting.DARK_AQUA));
                } else {
                    tips.add(fs.getHoverName().copy().withStyle(ChatFormatting.AQUA));
                    tips.add(Component.literal(amt + " / " + PurifierBlockEntity.FLUID_CAPACITY + " mB").withStyle(ChatFormatting.GRAY));
                    int code = menu.getFluidBoostCode();
                    var boostComp = PurifierFuelSystem.formatBoostTooltip(code);
                    if (boostComp != null) {
                        ChatFormatting color = (code == 3 || code == 4) ? ChatFormatting.GOLD : ChatFormatting.GREEN;
                        tips.add(boostComp.withStyle(color));
                    }
                }
                g.renderComponentTooltip(this.font, tips, mouseX, mouseY);
            }
        }
    }
}
