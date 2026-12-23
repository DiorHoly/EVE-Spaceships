package com.eveships.client.screen;

import com.eveships.client.ui.EveHud;
import com.eveships.client.ui.EveTheme;
import com.eveships.client.ui.EveThemes;
import com.eveships.client.ui.EveWidget;
import com.eveships.client.ui.EveWidgets;
import com.eveships.client.ui.EveUi;
import com.eveships.client.ui.HudLayout;
import com.eveships.entity.ShipEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * In-game HUD layout editor: shows the live HUD, lets the player drag each element
 * (main instrument cluster / target plate / ship banner) to a new anchor and scale
 * it with the mouse wheel. The layout is stored in config/eveships-ui.json.
 */
public class HudLayoutScreen extends Screen {
    private static final int BTN_H = 16;
    private static final int BTN_GAP = 6;
    /** reset / global-scale - / global-scale + / selected-scale - / selected-scale + / done */
    private static final int[] BTN_WIDTHS = {68, 52, 52, 52, 52, 52};

    private static Component btnLabel(int i) {
        switch (i) {
            case 0: return Component.translatable("screen.eveships.hud_layout.reset");
            case 1: return Component.translatable("screen.eveships.hud_layout.ui_minus");
            case 2: return Component.translatable("screen.eveships.hud_layout.ui_plus");
            case 3: return Component.translatable("screen.eveships.hud_layout.sel_minus");
            case 4: return Component.translatable("screen.eveships.hud_layout.sel_plus");
            default: return Component.translatable("screen.eveships.hud_layout.done");
        }
    }

    private java.util.List<EveWidget> widgets() {
        EveTheme a = EveThemes.active();
        return a != null && a.hud != null ? a.hud : java.util.Collections.emptyList();
    }

    private boolean widgetMode() {
        return !widgets().isEmpty();
    }

    private int btnStart(int W) {
        int total = BTN_GAP * (BTN_WIDTHS.length - 1);
        for (int w : BTN_WIDTHS) {
            total += w;
        }
        return (W - total) / 2;
    }

    private String selected;
    private int selWidget = -1;
    private boolean dragging;
    private double dragOffX, dragOffY;

    public HudLayoutScreen() {
        super(Component.translatable("screen.eveships.hud_layout.title"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- drawing -----------------------------------------------------------------

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int W = this.width, H = this.height;
        g.fill(0, 0, W, H, 0x99060A0E);

        Minecraft mc = this.minecraft;
        if (mc != null && mc.player != null && mc.player.getVehicle() instanceof ShipEntity ship
                && ship.stats() != null) {
            EveHud.render(g, mc, ship, ship.stats());
        }

        // element outlines: widget list (custom "hud" template) or the legacy 3 elements
        java.util.List<EveWidget> wl = widgets();
        if (!wl.isEmpty()) {
            for (int i = 0; i < wl.size(); i++) {
                EveWidget w = wl.get(i);
                if (!w.enabled) {
                    continue;
                }
                int[] r = EveWidgets.screenBounds(w, W, H);
                boolean sel = i == selWidget;
                boolean hover = mouseX >= r[0] && mouseX < r[2] && mouseY >= r[1] && mouseY < r[3];
                int col = sel ? EveUi.ACCENT : (hover ? 0xCC8FE8FF : 0x664FD8FF);
                dashedBox(g, r[0], r[1], r[2], r[3], col);
                Component label = Component.literal("[" + i + "] " + w.type);
                int lw = this.font.width(label) + 8;
                g.fill(r[0], r[1] - 11, r[0] + lw, r[1], sel ? 0xE60E2C3A : 0xB6081219);
                g.drawString(this.font, label, r[0] + 4, r[1] - 10, sel ? EveUi.ACCENT : EveUi.DIM, false);
            }
        } else {
            for (String id : HudLayout.IDS) {
                int[] r = EveHud.screenBounds(id, W, H);
                boolean sel = id.equals(selected);
                boolean hover = mouseX >= r[0] && mouseX < r[2] && mouseY >= r[1] && mouseY < r[3];
                int col = sel ? EveUi.ACCENT : (hover ? 0xCC8FE8FF : 0x664FD8FF);
                dashedBox(g, r[0], r[1], r[2], r[3], col);
                Component label = Component.translatable("screen.eveships.hud_layout.elem." + id);
                int lw = this.font.width(label) + 8;
                g.fill(r[0], r[1] - 11, r[0] + lw, r[1], sel ? 0xE60E2C3A : 0xB6081219);
                g.drawString(this.font, label, r[0] + 4, r[1] - 10, sel ? EveUi.ACCENT : EveUi.DIM, false);
            }
        }

        // top title + hint
        Component title = Component.translatable("screen.eveships.hud_layout.title");
        g.drawString(this.font, title, (W - this.font.width(title)) / 2, 6, EveUi.ACCENT, true);
        Component hint = Component.translatable("screen.eveships.hud_layout.hint");
        EveUi.small(g, this.font, hint, (W - (int) (this.font.width(hint) * 0.75f)) / 2, 18, EveUi.DIM, 0.75f);

        // active template name (top-left) + "UI 样板 ▸" button (top-right)
        Component tplName = HudLayout.theme == null || HudLayout.theme.isEmpty()
                ? Component.translatable("screen.eveships.hud_layout.template_custom")
                : Component.literal(HudLayout.theme);
        Component tplLine = Component.translatable("screen.eveships.hud_layout.template", tplName);
        EveUi.small(g, this.font, tplLine, 8, 8, EveUi.DIM, 0.75f);
        boolean hoverTpl = inRect(mouseX, mouseY, W - 94, 6, 88, 16);
        EveUi.button(g, this.font, W - 94, 6, 88, 16,
                Component.translatable("screen.eveships.hud_layout.templates"), hoverTpl, EveUi.TEXT);

        // bottom bar: reset / global scale -+ / selected scale -+ / done
        int fy = H - 24;
        int bx = btnStart(W);
        for (int i = 0; i < BTN_WIDTHS.length; i++) {
            boolean hover = inRect(mouseX, mouseY, bx, fy, BTN_WIDTHS[i], BTN_H);
            EveUi.button(g, this.font, bx, fy, BTN_WIDTHS[i], BTN_H, btnLabel(i), hover, EveUi.TEXT);
            bx += BTN_WIDTHS[i] + BTN_GAP;
        }

        Component uiInfo = Component.translatable("screen.eveships.hud_layout.ui_scale",
                Math.round(HudLayout.uiScale * 100));
        g.drawString(this.font, uiInfo, (W - this.font.width(uiInfo)) / 2, fy - 25, EveUi.ACCENT, false);

        Component info;
        int infoColor;
        if (!wl.isEmpty()) {
            if (selWidget >= 0 && selWidget < wl.size()) {
                EveWidget sw = wl.get(selWidget);
                info = Component.translatable("screen.eveships.hud_layout.selected",
                        Component.literal("[" + selWidget + "] " + sw.type), Math.round(sw.scale * 100));
                infoColor = EveUi.GOLD;
            } else {
                info = Component.translatable("screen.eveships.hud_layout.widget_hint");
                infoColor = EveUi.DIM;
            }
        } else if (selected != null) {
            HudLayout.Elem e = HudLayout.get(selected);
            info = Component.translatable("screen.eveships.hud_layout.selected",
                    Component.translatable("screen.eveships.hud_layout.elem." + selected),
                    Math.round(e.scale * 100));
            infoColor = EveUi.GOLD;
        } else {
            info = Component.translatable("screen.eveships.hud_layout.none");
            infoColor = EveUi.DIM;
        }
        g.drawString(this.font, info, (W - this.font.width(info)) / 2, fy - 14, infoColor, false);

        super.render(g, mouseX, mouseY, partialTick);
    }

    private static void dashedBox(GuiGraphics g, int x0, int y0, int x1, int y1, int col) {
        for (int x = x0; x < x1; x += 6) {
            g.fill(x, y0, Math.min(x + 3, x1), y0 + 1, col);
            g.fill(x, y1 - 1, Math.min(x + 3, x1), y1, col);
        }
        for (int y = y0; y < y1; y += 6) {
            g.fill(x0, y, x0 + 1, Math.min(y + 3, y1), col);
            g.fill(x1 - 1, y, x1, Math.min(y + 3, y1), col);
        }
    }

    private static boolean inRect(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** Topmost element under the cursor at screen coords, or null. */
    private String hit(double mx, double my) {
        for (int i = HudLayout.IDS.length - 1; i >= 0; i--) {
            String id = HudLayout.IDS[i];
            int[] r = EveHud.screenBounds(id, this.width, this.height);
            if (mx >= r[0] && mx < r[2] && my >= r[1] && my < r[3]) {
                return id;
            }
        }
        return null;
    }

    // ---- interaction -------------------------------------------------------------

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        int W = this.width, H = this.height;
        if (inRect((int) mouseX, (int) mouseY, W - 94, 6, 88, 16)) {
            this.minecraft.setScreen(new HudTemplateScreen(true));
            return true;
        }
        int fy = H - 24;
        int bx = btnStart(W);
        for (int i = 0; i < BTN_WIDTHS.length; i++) {
            if (inRect((int) mouseX, (int) mouseY, bx, fy, BTN_WIDTHS[i], BTN_H)) {
                switch (i) {
                    case 0:
                        if (widgetMode()) {
                            EveTheme def = EveTheme.defaultTheme();
                            EveThemes.apply(def);
                            HudLayout.theme = def.name;
                            HudLayout.save();
                            this.selWidget = -1;
                        } else {
                            HudLayout.resetDefaults();
                            HudLayout.save();
                            this.selected = null;
                        }
                        break;
                    case 1:
                        HudLayout.uiScale = clamp(HudLayout.uiScale - 0.05,
                                HudLayout.MIN_UI_SCALE, HudLayout.MAX_UI_SCALE);
                        markCustom();
                        HudLayout.save();
                        break;
                    case 2:
                        HudLayout.uiScale = clamp(HudLayout.uiScale + 0.05,
                                HudLayout.MIN_UI_SCALE, HudLayout.MAX_UI_SCALE);
                        markCustom();
                        HudLayout.save();
                        break;
                    case 3:
                        if (widgetMode()) {
                            java.util.List<EveWidget> wl2 = widgets();
                            if (this.selWidget >= 0 && this.selWidget < wl2.size()) {
                                EveWidget sw = wl2.get(this.selWidget);
                                sw.scale = clamp(sw.scale - 0.05, 0.2, 4.0);
                                EveThemes.saveActiveTheme();
                            }
                        } else if (this.selected != null) {
                            HudLayout.Elem es = HudLayout.get(this.selected);
                            es.scale = clamp(es.scale - 0.05, HudLayout.MIN_SCALE, HudLayout.MAX_SCALE);
                            markCustom();
                            HudLayout.save();
                        }
                        break;
                    case 4:
                        if (widgetMode()) {
                            java.util.List<EveWidget> wl3 = widgets();
                            if (this.selWidget >= 0 && this.selWidget < wl3.size()) {
                                EveWidget sw = wl3.get(this.selWidget);
                                sw.scale = clamp(sw.scale + 0.05, 0.2, 4.0);
                                EveThemes.saveActiveTheme();
                            }
                        } else if (this.selected != null) {
                            HudLayout.Elem ep = HudLayout.get(this.selected);
                            ep.scale = clamp(ep.scale + 0.05, HudLayout.MIN_SCALE, HudLayout.MAX_SCALE);
                            markCustom();
                            HudLayout.save();
                        }
                        break;
                    default:
                        this.onClose();
                        break;
                }
                return true;
            }
            bx += BTN_WIDTHS[i] + BTN_GAP;
        }
        if (widgetMode()) {
            java.util.List<EveWidget> wl4 = widgets();
            for (int i = wl4.size() - 1; i >= 0; i--) {
                EveWidget w = wl4.get(i);
                if (!w.enabled) {
                    continue;
                }
                int[] r = EveWidgets.screenBounds(w, W, H);
                if (mouseX >= r[0] && mouseX < r[2] && mouseY >= r[1] && mouseY < r[3]) {
                    this.selWidget = i;
                    this.dragging = true;
                    this.dragOffX = mouseX - w.x * W;
                    this.dragOffY = mouseY - w.y * H;
                    return true;
                }
            }
            this.selWidget = -1;
            return true;
        }
        String id = hit(mouseX, mouseY);
        if (id != null) {
            this.selected = id;
            HudLayout.Elem e = HudLayout.get(id);
            this.dragOffX = mouseX - e.fx * W;
            this.dragOffY = mouseY - e.fy * H;
            this.dragging = true;
            return true;
        }
        this.selected = null;
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.dragging && button == 0) {
            if (widgetMode()) {
                java.util.List<EveWidget> wl = widgets();
                if (this.selWidget >= 0 && this.selWidget < wl.size()) {
                    EveWidget w = wl.get(this.selWidget);
                    w.x = clamp((mouseX - this.dragOffX) / this.width, 0.0, 1.0);
                    w.y = clamp((mouseY - this.dragOffY) / this.height, 0.0, 1.0);
                }
                return true;
            }
            if (this.selected != null) {
                HudLayout.Elem e = HudLayout.get(this.selected);
                e.fx = clamp((mouseX - this.dragOffX) / this.width, 0.0, 1.0);
                e.fy = clamp((mouseY - this.dragOffY) / this.height, 0.0, 1.0);
                markCustom();
                return true;
            }
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (this.dragging) {
            this.dragging = false;
            if (widgetMode()) {
                EveThemes.saveActiveTheme();
            } else {
                HudLayout.save();
            }
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (widgetMode()) {
            java.util.List<EveWidget> wl = widgets();
            int wi = this.selWidget;
            for (int k = wl.size() - 1; k >= 0; k--) {
                int[] r = EveWidgets.screenBounds(wl.get(k), this.width, this.height);
                if (mouseX >= r[0] && mouseX < r[2] && mouseY >= r[1] && mouseY < r[3]) {
                    wi = k;
                    break;
                }
            }
            if (wi >= 0 && wi < wl.size() && delta != 0.0) {
                if (hasControlDown()) {
                    HudLayout.uiScale = clamp(HudLayout.uiScale + Math.signum(delta) * 0.05,
                            HudLayout.MIN_UI_SCALE, HudLayout.MAX_UI_SCALE);
                    HudLayout.save();
                } else {
                    EveWidget w = wl.get(wi);
                    w.scale = clamp(w.scale + Math.signum(delta) * 0.05, 0.2, 4.0);
                    this.selWidget = wi;
                    EveThemes.saveActiveTheme();
                }
                return true;
            }
            return super.mouseScrolled(mouseX, mouseY, delta);
        }
        String id = hit(mouseX, mouseY);
        if (id == null) {
            id = this.selected;
        }
        if (id != null && delta != 0.0) {
            if (hasControlDown()) {
                // Ctrl + wheel : scale the WHOLE UI
                HudLayout.uiScale = clamp(HudLayout.uiScale + Math.signum(delta) * 0.05,
                        HudLayout.MIN_UI_SCALE, HudLayout.MAX_UI_SCALE);
            } else {
                HudLayout.Elem e = HudLayout.get(id);
                e.scale = clamp(e.scale + Math.signum(delta) * 0.05, HudLayout.MIN_SCALE, HudLayout.MAX_SCALE);
                this.selected = id;
            }
            markCustom();
            HudLayout.save();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (widgetMode() && this.selWidget >= 0 && this.selWidget < widgets().size()) {
            double step = (modifiers & 0x01) != 0 ? 1.0 : 5.0;
            EveWidget w = widgets().get(this.selWidget);
            boolean moved = true;
            switch (keyCode) {
                case 263: w.x -= step / this.width; break;
                case 262: w.x += step / this.width; break;
                case 265: w.y -= step / this.height; break;
                case 264: w.y += step / this.height; break;
                default: moved = false;
            }
            if (moved) {
                w.x = clamp(w.x, 0.0, 1.0);
                w.y = clamp(w.y, 0.0, 1.0);
                EveThemes.saveActiveTheme();
                return true;
            }
        }
        if (this.selected != null) {
            double step = (modifiers & 0x01) != 0 ? 1.0 : 5.0; // Shift = fine nudge
            HudLayout.Elem e = HudLayout.get(this.selected);
            boolean moved = true;
            switch (keyCode) {
                case 263: e.fx -= step / this.width; break;   // left
                case 262: e.fx += step / this.width; break;   // right
                case 265: e.fy -= step / this.height; break;  // up
                case 264: e.fy += step / this.height; break;  // down
                default: moved = false;
            }
            if (moved) {
                e.fx = clamp(e.fx, 0.0, 1.0);
                e.fy = clamp(e.fy, 0.0, 1.0);
                markCustom();
                HudLayout.save();
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        HudLayout.save();
        super.onClose();
    }

    /** Layout edits no longer change the visual theme (样板) - kept as a no-op hook. */
    private void markCustom() {
    }

    private static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}
