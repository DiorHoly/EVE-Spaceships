package com.eveships.client.ui;

import com.eveships.client.ClientSetup;
import com.eveships.core.FittingStats;
import com.eveships.core.ModuleDef;
import com.eveships.entity.ShipEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * EVE Online style piloting HUD. Every element is drawn in its own local coordinate
 * system around an anchor and transformed by {@link HudLayout} (screen-fraction anchor
 * + scale), so the player can drag / resize it in the in-game layout editor.
 *
 *  - main   : circular capacitor ring wrapped by shield / armor / hull arcs, speed
 *             readout + speed bar, hp numbers and the module icon rack;
 *  - target : fire-control strip + locked-target plate with 3 hp bars (gold when locked);
 *  - banner : ship name / class / race + status chips.
 */
public final class EveHud {
    private EveHud() {
    }

    public static void render(GuiGraphics g, Minecraft mc, ShipEntity ship, FittingStats s) {
        Font font = mc.font;
        int W = mc.getWindow().getGuiScaledWidth();
        int H = mc.getWindow().getGuiScaledHeight();
        if (!HudLayout.loaded) {
            HudLayout.load();
        }

        // ---- custom widget HUD: a template's "hud" array drives the whole HUD ----------
        EveTheme th = EveThemes.active();
        if (th != null && th.hud != null && !th.hud.isEmpty()) {
            for (EveWidget w : th.hud) {
                EveWidgets.render(g, mc, ship, s, w);
            }
            return;
        }

        // ---- legacy 3-element layout (main cluster / target plate / banner) -----------
        // ---- ship banner (top-left anchored) ----
        HudLayout.Elem b = HudLayout.banner;
        g.pose().pushPose();
        g.pose().translate(b.fx * W, b.fy * H, 0);
        g.pose().scale((float) HudLayout.effectiveScale(b), (float) HudLayout.effectiveScale(b), 1.0f);
        drawBanner(g, mc, ship, font);
        g.pose().popPose();

        // ---- target plate (anchored at the plate centre) ----
        HudLayout.Elem t = HudLayout.target;
        g.pose().pushPose();
        g.pose().translate(t.fx * W, t.fy * H, 0);
        g.pose().scale((float) HudLayout.effectiveScale(t), (float) HudLayout.effectiveScale(t), 1.0f);
        drawTarget(g, mc, ship, font);
        g.pose().popPose();

        // ---- main instrument cluster (anchored at the capacitor ring centre) ----
        HudLayout.Elem m = HudLayout.main;
        int anchorX = (int) Math.round(m.fx * W);
        double ms = HudLayout.effectiveScale(m);
        int rackX = "bars".equalsIgnoreCase(EveUi.GAUGE) ? 126 : 58;
        int perRow = Math.max(2, Math.min(5, (int) ((W - anchorX - rackX * ms - 6) / (26 * ms))));
        g.pose().pushPose();
        g.pose().translate(m.fx * W, m.fy * H, 0);
        g.pose().scale((float) HudLayout.effectiveScale(m), (float) HudLayout.effectiveScale(m), 1.0f);
        drawGauges(g, ship, s, font, perRow);
        g.pose().popPose();
    }

    // ---- hit boxes for the layout editor ---------------------------------------

    /** Local bounding box {x0, y0, x1, y1} around an element's anchor. */
    public static int[] localBounds(String id) {
        switch (id) {
            case HudLayout.TARGET:
                return new int[]{-104, -46, 104, 30};
            case HudLayout.BANNER:
                return new int[]{0, 0, 250, 76};
            default:
                return new int[]{-116, -50, 198, 68};
        }
    }

    /** Screen-space bounding box of an element with the current layout. */
    public static int[] screenBounds(String id, int W, int H) {
        HudLayout.Elem e = HudLayout.get(id);
        int[] lb = localBounds(id);
        double ax = e.fx * W, ay = e.fy * H, sc = HudLayout.effectiveScale(e);
        return new int[]{
                (int) Math.floor(ax + lb[0] * sc), (int) Math.floor(ay + lb[1] * sc),
                (int) Math.ceil(ax + lb[2] * sc), (int) Math.ceil(ay + lb[3] * sc)
        };
    }

    // ---- bottom centre: capacitor ring + arcs + speed + module rack -------------

    private static void drawGauges(GuiGraphics g, ShipEntity ship, FittingStats s, Font font, int perRow) {
        if ("bars".equalsIgnoreCase(EveUi.GAUGE)) {
            drawBarCluster(g, ship, s, font);
            drawModuleRack(g, ship, font, 126, -20, perRow);
            return;
        }
        int cx = 0, cy = 0;
        EveUi.arc(g, cx, cy, 29, 36, 0, 360, EveUi.INSET);

        EveUi.ringTrack(g, cx, cy, 43, 2.0);
        EveUi.ringTrack(g, cx, cy, 38, 2.0);
        EveUi.ringTrack(g, cx, cy, 33, 2.0);
        EveUi.ringTrack(g, cx, cy, 24, 5.0);

        double sh = ship.shieldHp() / Math.max(1.0, s.shieldHP);
        double ar = ship.armorHp() / Math.max(1.0, s.armorHP);
        double hu = ship.hullHp() / Math.max(1.0, s.hullHP);
        double cap = ship.capacitor() / Math.max(1.0, s.capacitor);
        EveUi.arc(g, cx, cy, 43, 2.0, -90, 360 * clamp(sh), EveUi.SHIELD);
        EveUi.arc(g, cx, cy, 38, 2.0, -90, 360 * clamp(ar), EveUi.ARMOR);
        EveUi.arc(g, cx, cy, 33, 2.0, -90, 360 * clamp(hu), EveUi.HULL);
        EveUi.arc(g, cx, cy, 24, 5.0, -90, 360 * clamp(cap), EveUi.CAP);

        String pct = Math.round(clamp(cap) * 100) + "%";
        g.drawString(font, pct, cx - font.width(pct) / 2, cy - 7, EveUi.CAP, true);
        Component capLabel = Component.translatable("hud.eveships.cap_short");
        EveUi.small(g, font, capLabel, cx - (int) (font.width(capLabel) * 0.75f) / 2, cy + 3, EveUi.DIM, 0.75f);

        // left block: speed + hp readouts
        int rx = cx - 54;
        double cur = ship.getDeltaMovement().length() * 20.0;
        String spd = String.format("%.0f", cur);
        String max = " / " + Math.round(s.maxSpeed);
        int tw = font.width(spd) + font.width(max);
        g.drawString(font, spd, rx - tw, cy - 20, EveUi.TEXT, true);
        g.drawString(font, max, rx - font.width(max), cy - 20, EveUi.DIM, false);
        Component spLabel = Component.translatable("hud.eveships.speed");
        EveUi.small(g, font, spLabel, rx - (int) (font.width(spLabel) * 0.75f), cy - 30, EveUi.DIM, 0.75f);
        EveUi.bar(g, rx - 54, cy - 8, 54, 4, s.maxSpeed > 0 ? cur / s.maxSpeed : 0, EveUi.ACCENT);

        hpLine(g, font, rx, cy + 2, Component.translatable("hud.eveships.shield",
                f(ship.shieldHp()), f(s.shieldHP)), EveUi.SHIELD);
        hpLine(g, font, rx, cy + 12, Component.translatable("hud.eveships.armor",
                f(ship.armorHp()), f(s.armorHP)), EveUi.ARMOR);
        hpLine(g, font, rx, cy + 22, Component.translatable("hud.eveships.hull",
                f(ship.hullHp()), f(s.hullHP)), EveUi.HULL);

        drawModuleRack(g, ship, font, 58, -20, perRow);
    }

    private static void hpLine(GuiGraphics g, Font font, int right, int y, Component text, int color) {
        g.drawString(font, text, right - font.width(text), y, color, false);
    }

    /** Stand-alone capacitor ring widget (centred on its anchor). */
    static void drawRing(GuiGraphics g, ShipEntity ship, FittingStats s, Font font) {
        int cx = 0, cy = 0;
        EveUi.arc(g, cx, cy, 29, 36, 0, 360, EveUi.INSET);
        EveUi.ringTrack(g, cx, cy, 43, 2.0);
        EveUi.ringTrack(g, cx, cy, 38, 2.0);
        EveUi.ringTrack(g, cx, cy, 33, 2.0);
        EveUi.ringTrack(g, cx, cy, 24, 5.0);

        double sh = ship.shieldHp() / Math.max(1.0, s.shieldHP);
        double ar = ship.armorHp() / Math.max(1.0, s.armorHP);
        double hu = ship.hullHp() / Math.max(1.0, s.hullHP);
        double cap = ship.capacitor() / Math.max(1.0, s.capacitor);
        EveUi.arc(g, cx, cy, 43, 2.0, -90, 360 * clamp(sh), EveUi.SHIELD);
        EveUi.arc(g, cx, cy, 38, 2.0, -90, 360 * clamp(ar), EveUi.ARMOR);
        EveUi.arc(g, cx, cy, 33, 2.0, -90, 360 * clamp(hu), EveUi.HULL);
        EveUi.arc(g, cx, cy, 24, 5.0, -90, 360 * clamp(cap), EveUi.CAP);

        String pct = Math.round(clamp(cap) * 100) + "%";
        g.drawString(font, pct, cx - font.width(pct) / 2, cy - 7, EveUi.CAP, true);
        Component capLabel = Component.translatable("hud.eveships.cap_short");
        EveUi.small(g, font, capLabel, cx - (int) (font.width(capLabel) * 0.75f) / 2, cy + 3, EveUi.DIM, 0.75f);
    }

    /** "bars" gauge variant: stacked shield / armor / hull / capacitor bars + speed. */
    static void drawBarCluster(GuiGraphics g, ShipEntity ship, FittingStats s, Font font) {
        int pw = 236, ph = 92;
        int x = -pw / 2, y = -46;
        EveUi.panel(g, x, y, pw, ph);
        int ix = x + 8, iw = pw - 16;
        int yy = y + 7;
        yy = barStat(g, font, ix, yy, iw, Component.translatable("hud.eveships.shield",
                f(ship.shieldHp()), f(s.shieldHP)), ship.shieldHp() / Math.max(1.0, s.shieldHP), EveUi.SHIELD);
        yy = barStat(g, font, ix, yy, iw, Component.translatable("hud.eveships.armor",
                f(ship.armorHp()), f(s.armorHP)), ship.armorHp() / Math.max(1.0, s.armorHP), EveUi.ARMOR);
        yy = barStat(g, font, ix, yy, iw, Component.translatable("hud.eveships.hull",
                f(ship.hullHp()), f(s.hullHP)), ship.hullHp() / Math.max(1.0, s.hullHP), EveUi.HULL);
        yy = barStat(g, font, ix, yy, iw, Component.translatable("hud.eveships.cap",
                f(ship.capacitor()), f(s.capacitor)), ship.capacitor() / Math.max(1.0, s.capacitor), EveUi.CAP);

        double cur = ship.getDeltaMovement().length() * 20.0;
        String sp = String.format("%.0f", cur) + " / " + Math.round(s.maxSpeed) + " m/s";
        g.drawString(font, Component.translatable("hud.eveships.speed"), ix, yy + 1, EveUi.DIM, false);
        g.drawString(font, sp, ix + iw - font.width(sp), yy + 1, EveUi.TEXT, false);
    }

    private static int barStat(GuiGraphics g, Font font, int x, int y, int w, Component text, double frac, int color) {
        g.drawString(font, text, x, y, color, false);
        String pct = Math.round(clamp(frac) * 100) + "%";
        g.drawString(font, pct, x + w - font.width(pct), y, color, false);
        EveUi.bar(g, x, y + 9, w, 5, frac, color);
        return y + 16;
    }

    static void drawModuleRack(GuiGraphics g, ShipEntity ship, Font font, int x0, int y0, int perRow) {
        List<Integer> act = ShipEntity.activatableSlots(ship.fitting());
        int shown = Math.min(act.size(), ClientSetup.MODULE_KEYS.length);
        if (shown == 0) {
            return;
        }
        int tile = 22, gap = 4;
        EveUi.small(g, font, Component.translatable("hud.eveships.modules"), x0, y0 - 11, EveUi.DIM, 0.75f);
        for (int i = 0; i < shown; i++) {
            int slot = act.get(i);
            ModuleDef m = ship.fitting().get(slot);
            if (m == null) {
                continue;
            }
            int col = i % perRow;
            int row = i / perRow;
            int x = x0 + col * (tile + gap);
            int y = y0 + row * (tile + gap + 6);
            boolean on = ship.isModuleActive(slot);
            g.fill(x, y, x + tile, y + tile, on ? 0xE6123F4E : 0xCC09141B);
            EveUi.icon(g, m.id, x + 1, y + 1, tile - 2);
            if (on) {
                if (EveUi.GLOW) {
                    box(g, x - 1, y - 1, tile + 2, tile + 2, EveUi.ACCENT);
                    box(g, x, y, tile, tile, 0xCC4FD8FF);
                } else {
                    box(g, x, y, tile, tile, EveUi.ACCENT);
                }
            } else {
                box(g, x, y, tile, tile, EveUi.BORDER_DIM);
            }
            String key = ClientSetup.MODULE_KEYS[i].getTranslatedKeyMessage().getString();
            int kw = font.width(key);
            g.fill(x + 1, y + tile - 10, x + 1 + Math.min(tile - 2, kw + 4), y + tile - 1, 0xD805090C);
            if (kw <= tile - 6) {
                g.drawString(font, key, x + 3, y + tile - 9, on ? EveUi.ACCENT : EveUi.DIM, false);
            } else {
                EveUi.small(g, font, Component.literal(key), x + 2, y + tile - 9, on ? EveUi.ACCENT : EveUi.DIM, 0.6f);
            }
        }
    }

    private static void box(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }

    // ---- top centre: fire-control strip + target plate -------------------------

    static void drawTarget(GuiGraphics g, Minecraft mc, ShipEntity ship, Font font) {
        Component mode = Component.translatable("hud.eveships.firemode",
                Component.translatable("firemode.eveships." + ship.fireMode().name()));
        int mw = font.width(mode) + 14;
        g.fill(-mw / 2, -42, mw / 2, -30, 0xB6081219);
        g.fill(-mw / 2, -42, -mw / 2 + 2, -30, EveUi.ACCENT);
        g.drawString(font, mode, -mw / 2 + 8, -40, EveUi.TEXT, false);

        Entity target = mc.level == null ? null : mc.level.getEntity(ship.clientLockedTargetId());
        if (target == null || target.isRemoved()) {
            Component hint = Component.translatable("hud.eveships.no_target");
            EveUi.small(g, font, hint, -(int) (font.width(hint) * 0.75f) / 2, -25, EveUi.DIM, 0.75f);
            return;
        }
        int pw = 192, ph = 50;
        int px = -pw / 2, py = -ph / 2;
        EveUi.panel(g, px, py, pw, ph);

        // locked highlight: pulsing gold corner brackets + bright frame (theme toggle)
        if (EveUi.TARGET_FRAME) {
            long time = mc.level != null ? mc.level.getGameTime() : 0;
            float pulse = 0.55f + 0.45f * (float) Math.sin((time % 2000) * 0.22f);
            int ga = ((int) (pulse * 180) << 24) | (EveUi.GOLD & 0x00FFFFFF);
            int gl = 14;
            g.fill(px - 1, py - 1, px - 1 + gl, py, EveUi.GOLD);
            g.fill(px - 1, py - 1, px, py - 1 + gl, EveUi.GOLD);
            g.fill(px + pw + 1 - gl, py - 1, px + pw + 1, py, EveUi.GOLD);
            g.fill(px + pw, py - 1, px + pw + 1, py - 1 + gl, EveUi.GOLD);
            g.fill(px - 1, py + ph, px - 1 + gl, py + ph + 1, EveUi.GOLD);
            g.fill(px - 1, py + ph + 1 - gl, px, py + ph + 1, EveUi.GOLD);
            g.fill(px + pw + 1 - gl, py + ph, px + pw + 1, py + ph + 1, EveUi.GOLD);
            g.fill(px + pw, py + ph + 1 - gl, px + pw + 1, py + ph + 1, EveUi.GOLD);
            box(g, px + 1, py + 1, pw - 2, ph - 2, ga);
        }

        // gold lock dot in front of the name
        g.fill(px + 8, py + 8, px + 12, py + 12, EveUi.GOLD);
        String nm = target.getDisplayName().getString();
        if (nm.length() > 20) {
            nm = nm.substring(0, 19) + "\u2026";
        }
        g.drawString(font, nm, px + 16, py + 6, EveUi.GOLD, true);
        String dist = Math.round(ship.distanceTo(target)) + "m";
        g.drawString(font, dist, px + pw - 8 - font.width(dist), py + 6, EveUi.DIM, false);

        int bx = px + 8, bw = 118;
        if (target instanceof ShipEntity ts && ts.stats() != null) {
            FittingStats t = ts.stats();
            hpRow(g, font, bx, py + 21, bw, px + pw - 8,
                    ts.shieldHp() / Math.max(1.0, t.shieldHP), EveUi.SHIELD);
            hpRow(g, font, bx, py + 30, bw, px + pw - 8,
                    ts.armorHp() / Math.max(1.0, t.armorHP), EveUi.ARMOR);
            hpRow(g, font, bx, py + 39, bw, px + pw - 8,
                    ts.hullHp() / Math.max(1.0, t.hullHP), EveUi.HULL);
        } else if (target instanceof LivingEntity le) {
            hpRow(g, font, bx, py + 30, bw, px + pw - 8,
                    le.getHealth() / Math.max(1.0f, le.getMaxHealth()), EveUi.RED);
        }
    }

    private static void hpRow(GuiGraphics g, Font font, int x, int y, int w, int right, double frac, int color) {
        frac = clamp(frac);
        EveUi.bar(g, x, y, w, 5, frac, color);
        String pct = Math.round(frac * 100) + "%";
        g.drawString(font, pct, right - font.width(pct), y - 2, color, false);
    }

    // ---- top left: ship banner + status chips ----------------------------------

    static void drawBanner(GuiGraphics g, Minecraft mc, ShipEntity ship, Font font) {
        String nm = ship.hull().name;
        if (nm.length() > 26) {
            nm = nm.substring(0, 25) + "\u2026";
        }
        Component name = Component.literal(nm);
        Component cls = Component.translatable("hullclass.eveships." + ship.hull().hullClass)
                .append("  \u00B7  ")
                .append(Component.translatable("race.eveships." + ship.hull().race));
        int w = Math.max(font.width(name), font.width(cls)) + 16;
        int x = 0, y = 0, h = 32;
        EveUi.panel(g, x, y, w, h);
        g.drawString(font, name, x + 8, y + 5, EveUi.ACCENT, false);
        g.drawString(font, cls, x + 8, y + 16, EveUi.DIM, false);

        List<Component> lines = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        if (ship.warpState() == ShipEntity.WarpState.ALIGNING) {
            lines.add(Component.translatable("hud.eveships.warp_align"));
            colors.add(EveUi.ORANGE);
        } else if (ship.warpState() == ShipEntity.WarpState.IN_FLIGHT) {
            lines.add(Component.translatable("hud.eveships.warp_flight"));
            colors.add(EveUi.ACCENT);
        }
        if (ship.isAutopilot()) {
            lines.add(Component.translatable("hud.eveships.autopilot",
                    ship.waypointIndex(), ship.waypointCount()));
            colors.add(EveUi.GREEN);
        } else if (ship.waypointCount() > 0) {
            int cur = Math.min(Math.max(0, ship.waypointIndex()), ship.waypointCount() - 1) + 1;
            lines.add(Component.translatable("hud.eveships.waypoints", ship.waypointCount(), cur));
            colors.add(EveUi.DIM);
        }
        if (ship.stats() != null && ship.stats().droneCount > 0) {
            if (ship.dronesDeployed()) {
                Entity locked = mc.level == null ? null : mc.level.getEntity(ship.clientLockedTargetId());
                Component what;
                if (locked != null) {
                    what = locked.getDisplayName();
                } else if (ship.fireMode().name().equals("AUTO_HOSTILE")
                        || ship.fireMode().name().equals("AUTO_ALL")) {
                    what = Component.translatable("hud.eveships.drones_auto");
                } else {
                    what = Component.translatable("hud.eveships.drones_standby");
                }
                lines.add(Component.translatable("hud.eveships.drones_deployed",
                        (int) Math.round(ship.stats().droneCount), what));
                colors.add(EveUi.ACCENT);
            } else {
                lines.add(Component.translatable("hud.eveships.drones_idle",
                        (int) Math.round(ship.stats().droneCount)));
                colors.add(EveUi.DIM);
            }
        }
        if (ship.hasJumpDrive()) {
            lines.add(Component.translatable("hud.eveships.jump_drive",
                    ClientSetup.JUMP_KEY.getTranslatedKeyMessage()));
            colors.add(EveUi.ACCENT);
        }
        int cy = y + h + 4;
        for (int i = 0; i < lines.size(); i++) {
            EveUi.chip(g, font, x, cy, lines.get(i), colors.get(i), 0xB6081219);
            cy += 14;
        }
    }

    // ---- helpers ---------------------------------------------------------------

    private static double clamp(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }

    static String f(double v) {
        return v >= 10000 ? String.format("%.0fk", v / 1000.0) : String.format("%.0f", v);
    }
}
