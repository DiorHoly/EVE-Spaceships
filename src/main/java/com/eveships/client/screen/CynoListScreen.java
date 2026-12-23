package com.eveships.client.screen;

import com.eveships.client.ui.EveUi;
import com.eveships.client.ui.HudLayout;
import com.eveships.entity.CynoFieldEntity;
import com.eveships.entity.ShipEntity;
import com.eveships.network.C2SJumpPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * EVE Online style cynosural beacon list for the capital jump drive: every acceptable
 * field in jump range is listed with its owner, distance, coordinates and the time it
 * has left. Clicking a row jumps to that beacon.
 */
public class CynoListScreen extends Screen {
    private static final int PANEL_W = 380;
    private static final int ROW_H = 20;
    private static final int MAX_ROWS = 10;
    private static final int ROW_TOP = 46;

    private final ShipEntity ship;
    private final List<CynoFieldEntity> beacons = new ArrayList<>();
    private int scroll;

    public CynoListScreen(ShipEntity ship) {
        super(Component.translatable("screen.eveships.cyno.title"));
        this.ship = ship;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        this.beacons.clear();
        if (this.minecraft != null && this.minecraft.level != null) {
            // Walk the client's loaded entities (cheap) instead of an AABB query over a
            // 1000-block box, which would scan ~2M entity sections on the client thread.
            double r2 = ShipEntity.JUMP_RANGE * ShipEntity.JUMP_RANGE;
            for (Entity e : this.minecraft.level.entitiesForRendering()) {
                if (e instanceof CynoFieldEntity f && !f.isRemoved()
                        && f.distanceToSqr(this.ship) <= r2) {
                    this.beacons.add(f);
                }
            }
            this.beacons.sort(Comparator.comparingDouble(f -> f.distanceToSqr(this.ship)));
        }
    }

    private int panelX() {
        return (this.width - PANEL_W) / 2;
    }

    private int rows() {
        return Math.min(this.beacons.size(), MAX_ROWS);
    }

    private int panelH() {
        return ROW_TOP + Math.max(1, rows()) * ROW_H + 36;
    }

    private int panelY() {
        return Math.max(4, (this.height - panelH()) / 2);
    }

    private static boolean inRect(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        boolean uiScaled = Math.abs(HudLayout.uiScale - 1.0) > 1.0e-4;
        if (uiScaled) {
            EveUi.pushUiScale(g, this.width, this.height);
            mouseX = (int) Math.round(EveUi.unscaleX(mouseX, this.width));
            mouseY = (int) Math.round(EveUi.unscaleY(mouseY, this.height));
        }
        int total = this.beacons.size();
        int rows = Math.min(total, MAX_ROWS);
        this.scroll = Mth.clamp(this.scroll, 0, Math.max(0, total - MAX_ROWS));
        int x = panelX();
        int y = panelY();
        int h = panelH();

        EveUi.panel(g, x, y, PANEL_W, h);
        EveUi.header(g, this.font, x, y, PANEL_W, 18,
                Component.translatable("screen.eveships.cyno.title"),
                Component.literal("CYNOSURAL  \u00B7  JUMP DRIVE"));
        EveUi.small(g, this.font, Component.translatable("screen.eveships.cyno.hint"),
                x + 10, y + 24, EveUi.DIM, 0.75f);

        if (total == 0) {
            g.drawString(this.font, Component.translatable("screen.eveships.cyno.empty"),
                    x + 16, y + ROW_TOP + 4, EveUi.DIM, false);
        }

        int rowY = y + ROW_TOP;
        Component jumpLabel = Component.translatable("screen.eveships.cyno.jump");
        int jumpW = this.font.width(jumpLabel);
        for (int r = 0; r < rows; r++) {
            int idx = this.scroll + r;
            CynoFieldEntity f = this.beacons.get(idx);
            int ry = rowY + r * ROW_H;
            boolean hover = inRect(mouseX, mouseY, x + 8, ry, PANEL_W - 16, ROW_H - 2);
            g.fill(x + 8, ry, x + PANEL_W - 8, ry + ROW_H - 2, hover ? EveUi.ROW_HOVER : EveUi.ROW);
            g.fill(x + 8, ry, x + 10, ry + ROW_H - 2, hover ? EveUi.ACCENT : EveUi.ACCENT_DIM);

            String owner = f.ownerName() == null || f.ownerName().isEmpty() ? "?" : f.ownerName();
            if (owner.length() > 16) {
                owner = owner.substring(0, 15) + "\u2026";
            }
            String label = "\u2605 " + (idx + 1) + ". " + owner;
            g.drawString(this.font, label, x + 14, ry + 5, hover ? EveUi.ACCENT : EveUi.TEXT, false);

            int dist = (int) Math.round(Math.sqrt(f.distanceToSqr(this.ship)));
            String info = Component.translatable("screen.eveships.cyno.info", dist,
                    f.getBlockX(), f.getBlockY(), f.getBlockZ(), f.life() / 20).getString();
            int btnX = x + PANEL_W - 12 - jumpW;
            g.drawString(this.font, info, btnX - 8 - this.font.width(info), ry + 5, 0xFF90A8B8, false);
            g.drawString(this.font, jumpLabel, btnX, ry + 5, hover ? EveUi.GOLD : 0xFF4FB0CC, false);
            if (hover) {
                g.fill(btnX - 3, ry + 4, x + PANEL_W - 10, ry + 15, 0x33FFC65A);
            }
        }

        // footer: close button (+ page indicator when scrollable)
        int fy = y + h - 26;
        boolean hoverClose = inRect(mouseX, mouseY, x + PANEL_W - 80, fy, 72, 18);
        EveUi.button(g, this.font, x + PANEL_W - 80, fy, 72, 18, Component.translatable("gui.done"),
                hoverClose, EveUi.TEXT);
        if (total > MAX_ROWS) {
            Component page = Component.translatable("screen.eveships.waypoints.page",
                    this.scroll + 1, Math.min(total, this.scroll + MAX_ROWS), total);
            g.drawString(this.font, page, x + (PANEL_W - this.font.width(page)) / 2, fy + 5, EveUi.DIM, false);
        }

        super.render(g, mouseX, mouseY, partialTick);
        if (uiScaled) {
            EveUi.popUiScale(g);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        mouseX = EveUi.unscaleX(mouseX, this.width);
        mouseY = EveUi.unscaleY(mouseY, this.height);
        int mx = (int) mouseX;
        int my = (int) mouseY;
        int total = this.beacons.size();
        int rows = Math.min(total, MAX_ROWS);
        int x = panelX();
        int y = panelY();
        int h = panelH();
        int rowY = y + ROW_TOP;
        for (int r = 0; r < rows; r++) {
            int ry = rowY + r * ROW_H;
            if (inRect(mx, my, x + 8, ry, PANEL_W - 16, ROW_H - 2)) {
                CynoFieldEntity f = this.beacons.get(this.scroll + r);
                C2SJumpPacket.jump(f.getId());
                this.onClose();
                return true;
            }
        }
        int fy = y + h - 26;
        if (inRect(mx, my, x + PANEL_W - 80, fy, 72, 18)) {
            this.onClose();
            return true;
        }
        if (!inRect(mx, my, x, y, PANEL_W, h)) {
            this.onClose();
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        mouseX = EveUi.unscaleX(mouseX, this.width);
        mouseY = EveUi.unscaleY(mouseY, this.height);
        int maxScroll = Math.max(0, this.beacons.size() - MAX_ROWS);
        if (maxScroll > 0) {
            this.scroll = Mth.clamp(this.scroll - (int) Math.signum(delta), 0, maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }
}
