package com.eveships.client.ui;

import com.eveships.core.FittingStats;
import com.eveships.entity.ShipEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * Renders one {@link EveWidget} (a HUD component defined in a template's "hud" array).
 * Widget types:
 *   ring        capacitor ring + shield/armor/hull arcs (anchor = ring centre)
 *   bars        stacked shield/armor/hull/cap bars + speed (anchor = panel centre)
 *   speed       speed value + bar (anchor = top-left)
 *   hp_text     shield/armor/hull numbers (anchor = top-left)
 *   module_rack module icon tiles with hotkey tags (anchor = top-left)
 *   target      fire-control strip + locked-target plate (anchor = plate centre)
 *   banner      ship name banner + status chips (anchor = top-left)
 *   text        custom text with {placeholders} (anchor = text start/centre/end)
 *   panel       decorative panel box (anchor = top-left)
 *   image       custom PNG from config/eveships-ui/images/ (anchor = top-left)
 */
public final class EveWidgets {
    private EveWidgets() {
    }

    public static void render(GuiGraphics g, Minecraft mc, ShipEntity ship, FittingStats s, EveWidget w) {
        if (w == null || !w.enabled) {
            return;
        }
        int W = mc.getWindow().getGuiScaledWidth();
        int H = mc.getWindow().getGuiScaledHeight();
        Font font = mc.font;
        g.pose().pushPose();
        g.pose().translate(w.x * W, w.y * H, 0);
        double sc = Math.max(0.1, w.scale * HudLayout.uiScale);
        g.pose().scale((float) sc, (float) sc, 1.0f);
        String t = w.type == null ? "" : w.type.toLowerCase();
        switch (t) {
            case "ring":
                EveHud.drawRing(g, ship, s, font);
                break;
            case "bars":
                EveHud.drawBarCluster(g, ship, s, font);
                break;
            case "speed":
                drawSpeed(g, ship, s, font);
                break;
            case "hp_text":
                drawHpText(g, ship, s, font);
                break;
            case "module_rack":
                EveHud.drawModuleRack(g, ship, font, 0, 0, Math.max(1, w.columns));
                break;
            case "target":
                EveHud.drawTarget(g, mc, ship, font);
                break;
            case "banner":
                EveHud.drawBanner(g, mc, ship, font);
                break;
            case "text":
                drawText(g, ship, s, font, w);
                break;
            case "panel":
                drawPanel(g, w);
                break;
            case "image":
                drawImage(g, w);
                break;
            default:
                break;
        }
        g.pose().popPose();
    }

    // ---- widget types ---------------------------------------------------------

    private static void drawSpeed(GuiGraphics g, ShipEntity ship, FittingStats s, Font font) {
        double cur = ship.getDeltaMovement().length() * 20.0;
        EveUi.small(g, font, Component.translatable("hud.eveships.speed"), 0, 0, EveUi.DIM, 0.75f);
        String spd = String.format("%.0f", cur);
        String max = " / " + Math.round(s.maxSpeed);
        g.drawString(font, spd, 0, 9, EveUi.TEXT, true);
        g.drawString(font, max, font.width(spd), 9, EveUi.DIM, false);
        EveUi.bar(g, 0, 21, 84, 4, s.maxSpeed > 0 ? cur / s.maxSpeed : 0, EveUi.ACCENT);
    }

    private static void drawHpText(GuiGraphics g, ShipEntity ship, FittingStats s, Font font) {
        g.drawString(font, Component.translatable("hud.eveships.shield", EveHud.f(ship.shieldHp()), EveHud.f(s.shieldHP)),
                0, 0, EveUi.SHIELD, false);
        g.drawString(font, Component.translatable("hud.eveships.armor", EveHud.f(ship.armorHp()), EveHud.f(s.armorHP)),
                0, 10, EveUi.ARMOR, false);
        g.drawString(font, Component.translatable("hud.eveships.hull", EveHud.f(ship.hullHp()), EveHud.f(s.hullHP)),
                0, 20, EveUi.HULL, false);
    }

    private static void drawText(GuiGraphics g, ShipEntity ship, FittingStats s, Font font, EveWidget w) {
        String out = fillText(w.text == null ? "" : w.text, ship, s);
        int color = w.color == null || w.color.isEmpty() ? EveUi.TEXT : EveTheme.parseColor(w.color, EveUi.TEXT);
        int tw = font.width(out);
        String a = w.align == null ? "" : w.align.toLowerCase();
        int tx = a.equals("center") ? -tw / 2 : (a.equals("right") ? -tw : 0);
        if (w.background) {
            EveUi.panel(g, tx - 5, -4, tw + 10, 15);
        }
        g.drawString(font, out, tx, 0, color, true);
    }

    /** Replace {placeholders} in a text widget with live ship values. */
    public static String fillText(String raw, ShipEntity ship, FittingStats s) {
        return raw
                .replace("{ship}", ship.hull().name)
                .replace("{class}", Component.translatable("hullclass.eveships." + ship.hull().hullClass).getString())
                .replace("{race}", Component.translatable("race.eveships." + ship.hull().race).getString())
                .replace("{speed}", String.format("%.0f", ship.getDeltaMovement().length() * 20.0))
                .replace("{maxspeed}", String.valueOf(Math.round(s.maxSpeed)))
                .replace("{shield}", EveHud.f(ship.shieldHp()))
                .replace("{armor}", EveHud.f(ship.armorHp()))
                .replace("{hull}", EveHud.f(ship.hullHp()))
                .replace("{cap}", EveHud.f(ship.capacitor()))
                .replace("{maxcap}", EveHud.f(s.capacitor))
                .replace("{waypoints}", String.valueOf(ship.waypointCount()))
                .replace("{firemode}", ship.fireMode().name());
    }

    private static void drawPanel(GuiGraphics g, EveWidget w) {
        int pw = (int) Math.max(4, w.width), ph = (int) Math.max(4, w.height);
        EveUi.panel(g, 0, 0, pw, ph);
        if (w.color != null && !w.color.isEmpty()) {
            int c = EveTheme.parseColor(w.color, EveUi.BORDER);
            g.fill(0, 0, pw, 1, c);
            g.fill(0, ph - 1, pw, ph, c);
            g.fill(0, 0, 1, ph, c);
            g.fill(pw - 1, 0, pw, ph, c);
        }
    }

    private static void drawImage(GuiGraphics g, EveWidget w) {
        EveCustomImages.Entry e = EveCustomImages.get(w.image);
        if (e == null) {
            return;
        }
        int iw = w.width > 0 ? (int) w.width : e.width;
        int ih = w.height > 0 ? (int) w.height : e.height;
        g.blit(e.location, 0, 0, iw, ih, 0.0f, 0.0f, e.width, e.height, e.width, e.height);
    }

    // ---- editor bounds --------------------------------------------------------

    /** Local bounding box {x0, y0, x1, y1} around a widget's anchor. */
    public static int[] localBounds(EveWidget w) {
        String t = w.type == null ? "" : w.type.toLowerCase();
        switch (t) {
            case "ring":
                return new int[]{-50, -50, 50, 50};
            case "bars":
                return new int[]{-120, -48, 120, 48};
            case "speed":
                return new int[]{0, 0, 92, 28};
            case "hp_text":
                return new int[]{0, 0, 112, 32};
            case "module_rack": {
                int cols = Math.max(1, w.columns);
                int rows = Math.max(1, (14 + cols - 1) / cols);
                return new int[]{0, -11, cols * 26, 4 + rows * 32};
            }
            case "target":
                return new int[]{-104, -46, 104, 30};
            case "banner":
                return new int[]{0, 0, 250, 76};
            case "text": {
                String a = w.align == null ? "" : w.align.toLowerCase();
                if (a.equals("center")) {
                    return new int[]{-160, -2, 160, 14};
                }
                if (a.equals("right")) {
                    return new int[]{-320, -2, 0, 14};
                }
                return new int[]{0, -2, 320, 14};
            }
            case "panel":
                return new int[]{0, 0, (int) Math.max(4, w.width), (int) Math.max(4, w.height)};
            case "image": {
                EveCustomImages.Entry e = EveCustomImages.get(w.image);
                int iw = w.width > 0 ? (int) w.width : (e != null ? e.width : 64);
                int ih = w.height > 0 ? (int) w.height : (e != null ? e.height : 64);
                return new int[]{0, 0, Math.max(4, iw), Math.max(4, ih)};
            }
            default:
                return new int[]{0, 0, 120, 20};
        }
    }

    /** Screen-space bounding box of a widget with the current layout / scale. */
    public static int[] screenBounds(EveWidget w, int W, int H) {
        int[] lb = localBounds(w);
        double sc = w.scale * HudLayout.uiScale;
        double ax = w.x * W, ay = w.y * H;
        return new int[]{
                (int) Math.floor(ax + lb[0] * sc), (int) Math.floor(ay + lb[1] * sc),
                (int) Math.ceil(ax + lb[2] * sc), (int) Math.ceil(ay + lb[3] * sc)
        };
    }
}
