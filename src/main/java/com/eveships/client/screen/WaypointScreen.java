package com.eveships.client.screen;

import com.eveships.client.ui.EveUi;
import com.eveships.client.ui.HudLayout;
import com.eveships.entity.ShipEntity;
import com.eveships.network.C2SWaypointPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * EVE Online style waypoint list: every waypoint is shown with its coordinates and
 * distance. Clicking a row selects it as the current target (autopilot / warp start
 * from it); a row's "delete" button removes it; the footer can clear the whole list.
 * Mouse wheel scrolls when there are more than MAX_ROWS entries.
 */
public class WaypointScreen extends Screen {
    private static final int PANEL_W = 380;
    private static final int ROW_H = 20;
    private static final int MAX_ROWS = 10;
    private static final int ROW_TOP = 46;

    private final ShipEntity ship;
    private int scroll;

    public WaypointScreen(ShipEntity ship) {
        super(Component.translatable("screen.eveships.waypoints.title", ship.waypointCount()));
        this.ship = ship;
    }

    /** Opening the list must not pause a single-player world (same as the fitting screen). */
    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int panelX() {
        return (this.width - PANEL_W) / 2;
    }

    private int rows() {
        return Math.min(this.ship.waypointCount(), MAX_ROWS);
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
        List<BlockPos> wps = this.ship.waypoints();
        int total = wps.size();
        int rows = Math.min(total, MAX_ROWS);
        this.scroll = Mth.clamp(this.scroll, 0, Math.max(0, total - MAX_ROWS));
        int x = panelX();
        int y = panelY();
        int h = panelH();

        EveUi.panel(g, x, y, PANEL_W, h);
        EveUi.header(g, this.font, x, y, PANEL_W, 18,
                Component.translatable("screen.eveships.waypoints.title", total),
                Component.literal("NAVIGATION  \u00B7  WAYPOINTS"));
        EveUi.small(g, this.font, Component.translatable("screen.eveships.waypoints.hint"),
                x + 10, y + 24, EveUi.DIM, 0.75f);

        if (total == 0) {
            g.drawString(this.font, Component.translatable("screen.eveships.waypoints.empty"),
                    x + 16, y + ROW_TOP + 4, EveUi.DIM, false);
        }

        int rowY = y + ROW_TOP;
        Component delLabel = Component.translatable("screen.eveships.waypoints.remove");
        int delW = this.font.width(delLabel);
        for (int r = 0; r < rows; r++) {
            int idx = this.scroll + r;
            BlockPos wp = wps.get(idx);
            int ry = rowY + r * ROW_H;
            boolean current = idx == this.ship.waypointIndex();
            boolean hover = inRect(mouseX, mouseY, x + 8, ry, PANEL_W - 16, ROW_H - 2);
            int bg = current ? EveUi.ROW_ACTIVE : (hover ? EveUi.ROW_HOVER : EveUi.ROW);
            g.fill(x + 8, ry, x + PANEL_W - 8, ry + ROW_H - 2, bg);
            if (current) {
                g.fill(x + 8, ry, x + 10, ry + ROW_H - 2, EveUi.GOLD);
            }

            String label = (current ? "\u25B6 " : "   ") + (idx + 1) + ".  ["
                    + wp.getX() + ", " + wp.getY() + ", " + wp.getZ() + "]";
            g.drawString(this.font, label, x + 14, ry + 5, current ? EveUi.GOLD : EveUi.TEXT, false);

            double dist = this.ship.position().distanceTo(
                    new Vec3(wp.getX() + 0.5, wp.getY() + 1.0, wp.getZ() + 0.5));
            String distText = Component.translatable("screen.eveships.waypoints.dist",
                    (int) Math.round(dist)).getString();
            int delX = x + PANEL_W - 12 - delW;
            g.drawString(this.font, distText, delX - 8 - this.font.width(distText), ry + 5, 0xFF90A8B8, false);

            boolean hoverDel = hover && mouseX >= delX - 6;
            g.drawString(this.font, delLabel, delX, ry + 5, hoverDel ? EveUi.RED : 0xFFB06060, false);
            if (hoverDel) {
                g.fill(delX - 2, ry + 4, x + PANEL_W - 10, ry + 4 + 10, 0x22FF6060);
            }
        }

        // footer: clear all / close, page indicator in the middle when scrollable
        int fy = y + h - 26;
        boolean hoverClear = inRect(mouseX, mouseY, x + 8, fy, 76, 18);
        EveUi.button(g, this.font, x + 8, fy, 76, 18,
                Component.translatable("screen.eveships.waypoints.clear"), hoverClear, EveUi.TEXT);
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
        List<BlockPos> wps = this.ship.waypoints();
        int total = wps.size();
        int rows = Math.min(total, MAX_ROWS);
        int x = panelX();
        int y = panelY();
        int h = panelH();
        int rowY = y + ROW_TOP;
        int delW = this.font.width(Component.translatable("screen.eveships.waypoints.remove"));
        for (int r = 0; r < rows; r++) {
            int idx = this.scroll + r;
            int ry = rowY + r * ROW_H;
            if (inRect(mx, my, x + 8, ry, PANEL_W - 16, ROW_H - 2)) {
                int delX = x + PANEL_W - 12 - delW;
                if (mx >= delX - 6) {
                    C2SWaypointPacket.remove(idx); // stay open: the list shrinks
                } else {
                    C2SWaypointPacket.select(idx);
                    this.onClose();
                }
                return true;
            }
        }
        int fy = y + h - 26;
        if (inRect(mx, my, x + 8, fy, 76, 18)) {
            C2SWaypointPacket.clear();
            return true;
        }
        if (inRect(mx, my, x + PANEL_W - 80, fy, 72, 18)) {
            this.onClose();
            return true;
        }
        if (!inRect(mx, my, x, y, PANEL_W, h)) {
            this.onClose(); // click outside the panel closes the list
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        mouseX = EveUi.unscaleX(mouseX, this.width);
        mouseY = EveUi.unscaleY(mouseY, this.height);
        int maxScroll = Math.max(0, this.ship.waypointCount() - MAX_ROWS);
        if (maxScroll > 0) {
            this.scroll = Mth.clamp(this.scroll - (int) Math.signum(delta), 0, maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }
}
