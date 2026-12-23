package com.eveships.client.ui;

import com.eveships.EveShipsMod;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * Shared EVE Online style UI drawing helpers: the dark teal palette, thin-bordered
 * panels with bright corner brackets, circular gauge arcs (capacitor / shield /
 * armor / hull), segmented bars, chips, key caps and module icon tiles.
 */
public final class EveUi {
    private EveUi() {
    }

    // ---- EVE Online palette -------------------------------------------------
    public static int PANEL = 0xE6081219;
    public static int PANEL_SOFT = 0xA6081219;
    public static int PANEL_HEAD = 0xD80E1F2A;
    public static int INSET = 0x66040A0E;
    public static int ROW = 0x9910202A;
    public static int ROW_HOVER = 0xD0163C4C;
    public static int ROW_ACTIVE = 0xCC1A4556;
    public static int BORDER = 0xFF2A6072;
    public static int BORDER_DIM = 0x882A6072;
    public static int ACCENT = 0xFF4FD8FF;
    public static int ACCENT_DIM = 0x994FD8FF;
    public static int TEXT = 0xFFD8EAF2;
    public static int DIM = 0xFF7F97A6;
    public static int GOLD = 0xFFFFC65A;
    public static int GREEN = 0xFF6FF0A4;
    public static int RED = 0xFFFF5E5E;
    public static int ORANGE = 0xFFFFA23C;
    public static int SHIELD = 0xFF3E8FE8;
    public static int ARMOR = 0xFFD9A431;
    public static int HULL = 0xFFC84040;
    public static int CAP = 0xFF32D8D8;
    public static int BTN = 0xFF17303C;
    public static int BTN_HOVER = 0xFF24566A;
    public static int TRACK = 0xFF16262E;
    public static int BAR_TRACK = 0xFF0A141A;

    // ---- theme component variants (set by applyTheme) ---------------------------
    /** "ring" = circular capacitor ring + arcs; "bars" = stacked bar gauges. */
    public static String GAUGE = "ring";
    public static boolean CORNERS = true;
    public static boolean FRAME = true;
    public static boolean GLOW = true;
    public static boolean TARGET_FRAME = true;

    /** Apply a visual UI template (palette + component variants). */
    public static void applyTheme(EveTheme t) {
        if (t == null) {
            t = EveTheme.defaultTheme();
        }
        EveTheme.Colors c = t.colors != null ? t.colors : new EveTheme.Colors();
        PANEL = EveTheme.parseColor(c.panel, 0xE6081219);
        PANEL_SOFT = PANEL;
        PANEL_HEAD = EveTheme.parseColor(c.panelHead, 0xD80E1F2A);
        INSET = EveTheme.parseColor(c.inset, 0x66040A0E);
        ROW = EveTheme.parseColor(c.row, 0x9910202A);
        ROW_HOVER = EveTheme.parseColor(c.rowHover, 0xD0163C4C);
        ROW_ACTIVE = EveTheme.parseColor(c.rowActive, 0xCC1A4556);
        BORDER = EveTheme.parseColor(c.border, 0xFF2A6072);
        BORDER_DIM = EveTheme.parseColor(c.borderDim, 0x882A6072);
        ACCENT = EveTheme.parseColor(c.accent, 0xFF4FD8FF);
        ACCENT_DIM = EveTheme.parseColor(c.accentDim, 0x994FD8FF);
        TEXT = EveTheme.parseColor(c.text, 0xFFD8EAF2);
        DIM = EveTheme.parseColor(c.dim, 0xFF7F97A6);
        GOLD = EveTheme.parseColor(c.gold, 0xFFFFC65A);
        GREEN = EveTheme.parseColor(c.green, 0xFF6FF0A4);
        RED = EveTheme.parseColor(c.red, 0xFFFF5E5E);
        ORANGE = EveTheme.parseColor(c.orange, 0xFFFFA23C);
        SHIELD = EveTheme.parseColor(c.shield, 0xFF3E8FE8);
        ARMOR = EveTheme.parseColor(c.armor, 0xFFD9A431);
        HULL = EveTheme.parseColor(c.hull, 0xFFC84040);
        CAP = EveTheme.parseColor(c.cap, 0xFF32D8D8);
        BTN = EveTheme.parseColor(c.btn, 0xFF17303C);
        BTN_HOVER = EveTheme.parseColor(c.btnHover, 0xFF24566A);
        TRACK = EveTheme.parseColor(c.track, 0xFF16262E);
        BAR_TRACK = EveTheme.parseColor(c.barTrack, 0xFF0A141A);
        EveTheme.Components m = t.components != null ? t.components : new EveTheme.Components();
        GAUGE = "bars".equalsIgnoreCase(m.gauge) ? "bars" : "ring";
        CORNERS = m.corners;
        FRAME = m.frame;
        GLOW = m.glow;
        TARGET_FRAME = m.targetFrame;
    }

    public static ResourceLocation moduleTexture(String moduleId) {
        return EveShipsMod.id("textures/item/module_" + moduleId + ".png");
    }

    /** Push the global UI scale around the screen centre (call {@link #popUiScale} after). */
    public static void pushUiScale(GuiGraphics g, int W, int H) {
        double s = HudLayout.uiScale;
        g.pose().pushPose();
        g.pose().translate(W / 2.0, H / 2.0, 0);
        g.pose().scale((float) s, (float) s, 1.0f);
        g.pose().translate(-W / 2.0, -H / 2.0, 0);
    }

    public static void popUiScale(GuiGraphics g) {
        g.pose().popPose();
    }

    /** Convert a screen mouse coordinate into the un-scaled (screen layout) coordinates. */
    public static double unscaleX(double x, int W) {
        double s = HudLayout.uiScale;
        return (x - W / 2.0) / s + W / 2.0;
    }

    public static double unscaleY(double y, int H) {
        double s = HudLayout.uiScale;
        return (y - H / 2.0) / s + H / 2.0;
    }

    /** Translucent dark panel with a thin border and EVE-style bright corner brackets. */
    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, PANEL);
        if (FRAME) {
            g.fill(x, y, x + w, y + 1, BORDER);
            g.fill(x, y + h - 1, x + w, y + h, BORDER);
            g.fill(x, y, x + 1, y + h, BORDER);
            g.fill(x + w - 1, y, x + w, y + h, BORDER);
        }
        if (CORNERS) {
            g.fill(x, y, x + 9, y + 1, ACCENT);
            g.fill(x, y, x + 1, y + 9, ACCENT);
            g.fill(x + w - 9, y, x + w, y + 1, ACCENT);
            g.fill(x + w - 1, y, x + w, y + 9, ACCENT);
            g.fill(x, y + h - 1, x + 9, y + h, ACCENT);
            g.fill(x, y + h - 9, x + 1, y + h, ACCENT);
            g.fill(x + w - 9, y + h - 1, x + w, y + h, ACCENT);
            g.fill(x + w - 1, y + h - 9, x + w, y + h, ACCENT);
        }
    }

    /** Header strip: slightly lighter band + accent underline + optional right-hand note. */
    public static void header(GuiGraphics g, Font font, int x, int y, int w, int h, Component title,
                              Component rightNote) {
        g.fill(x + 1, y + 1, x + w - 1, y + h, PANEL_HEAD);
        g.fill(x + 6, y + h - 1, x + 6 + Math.min(w - 12, font.width(title) + 2), y + h, ACCENT);
        g.drawString(font, title, x + 8, y + (h - 8) / 2 + 1, ACCENT, false);
        if (rightNote != null) {
            g.drawString(font, rightNote, x + w - 8 - font.width(rightNote), y + (h - 8) / 2 + 1, DIM, false);
        }
    }

    /** Recessed dark inset with a thin outline. */
    public static void inset(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, INSET);
        g.fill(x, y, x + w, y + 1, BORDER_DIM);
        g.fill(x, y + h - 1, x + w, y + h, BORDER_DIM);
        g.fill(x, y, x + 1, y + h, BORDER_DIM);
        g.fill(x + w - 1, y, x + w, y + h, BORDER_DIM);
    }

    /** Horizontal bar: track + fill + a 1px highlight on top of the fill. */
    public static void bar(GuiGraphics g, int x, int y, int w, int h, double frac, int color) {
        frac = Math.max(0.0, Math.min(1.0, frac));
        g.fill(x, y, x + w, y + h, BAR_TRACK);
        g.fill(x, y, x + w, y + 1, TRACK);
        int fill = (int) Math.round(frac * w);
        if (fill > 0) {
            g.fill(x, y, x + fill, y + h, color);
            g.fill(x, y, x + fill, y + 1, 0x40FFFFFF);
        }
        g.fill(x, y, x, y + h, BORDER);
        g.fill(x + w, y, x + w + 1, y + h, BORDER);
    }

    /**
     * Circular gauge arc drawn as a chain of tiny quads (angles in degrees, 0 = +X,
     * clockwise on screen because Y points down). Start at the top: -90.
     */
    public static void arc(GuiGraphics g, int cx, int cy, double radius, double thickness,
                           double startDeg, double sweepDeg, int color) {
        if (Math.abs(sweepDeg) < 0.5) {
            return;
        }
        int steps = Math.max(8, (int) Math.ceil(Math.abs(sweepDeg) / 3.0));
        double half = Math.max(0.5, thickness * 0.5);
        double prevX = 0, prevY = 0;
        for (int i = 0; i <= steps; i++) {
            double a = Math.toRadians(startDeg + sweepDeg * i / steps);
            double px = cx + Math.cos(a) * radius;
            double py = cy + Math.sin(a) * radius;
            if (i > 0) {
                int x1 = (int) Math.floor(Math.min(prevX, px) - half);
                int y1 = (int) Math.floor(Math.min(prevY, py) - half);
                int x2 = (int) Math.ceil(Math.max(prevX, px) + half);
                int y2 = (int) Math.ceil(Math.max(prevY, py) + half);
                g.fill(x1, y1, x2, y2, color);
            }
            prevX = px;
            prevY = py;
        }
    }

    /** Full dim track ring behind an arc gauge. */
    public static void ringTrack(GuiGraphics g, int cx, int cy, double radius, double thickness) {
        arc(g, cx, cy, radius, thickness, 0, 360, TRACK);
    }

    /** Small pill chip; returns the total width used. */
    public static int chip(GuiGraphics g, Font font, int x, int y, Component text, int fg, int bg) {
        int w = font.width(text) + 10;
        g.fill(x, y, x + w, y + 11, bg);
        g.fill(x, y, x + 2, y + 11, fg);
        g.drawString(font, text, x + 6, y + 2, fg, false);
        return w;
    }

    /** Small key-cap box ("1", "V", ...). Returns its width. */
    public static int keyCap(GuiGraphics g, Font font, int x, int y, String key, int color) {
        int w = Math.max(9, font.width(key) + 5);
        g.fill(x, y, x + w, y + 10, 0xD80A141A);
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + 9, x + w, y + 10, color);
        g.fill(x, y, x + 1, y + 10, color);
        g.fill(x + w - 1, y, x + w, y + 10, color);
        g.drawString(font, key, x + (w - font.width(key)) / 2, y + 1, color, false);
        return w;
    }

    /** Draw a module icon (128px texture) scaled into a size x size square. */
    public static void icon(GuiGraphics g, String moduleId, int x, int y, int size) {
        g.blit(moduleTexture(moduleId), x, y, size, size, 0.0f, 0.0f, 128, 128, 128, 128);
    }

    /** Text at a scaled size (0.75 etc) — used for tiny captions. */
    public static void small(GuiGraphics g, Font font, Component text, int x, int y, int color, float scale) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1.0f);
        g.drawString(font, text, 0, 0, color, false);
        g.pose().popPose();
    }

    /** Button look; hover brightens it. */
    public static void button(GuiGraphics g, Font font, int x, int y, int w, int h, Component label, boolean hover,
                              int color) {
        g.fill(x, y, x + w, y + h, hover ? BTN_HOVER : BTN);
        g.fill(x, y, x + w, y + 1, hover ? ACCENT : BORDER);
        g.fill(x, y + h - 1, x + w, y + h, hover ? ACCENT : BORDER);
        g.fill(x, y, x + 1, y + h, hover ? ACCENT : BORDER);
        g.fill(x + w - 1, y, x + w, y + h, hover ? ACCENT : BORDER);
        g.drawString(font, label, x + (w - font.width(label)) / 2, y + (h - 8) / 2, hover ? ACCENT : color, false);
    }
}
