package com.eveships.client.screen;

import com.eveships.client.ui.EveTheme;
import com.eveships.client.ui.EveThemes;
import com.eveships.client.ui.EveUi;
import com.eveships.client.ui.HudLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * UI template ("UI 样板") picker - VISUAL themes, not layouts. Lists the *.json themes
 * the player dropped into config/eveships-ui/ (palette + component variants), shows a
 * colour swatch strip for each, and applies one with a click. Re-scanned every time
 * the screen opens, so files can be edited without restarting.
 */
public class HudTemplateScreen extends Screen {
    private static final int PANEL_W = 430;
    private static final int ROW_H = 30;
    private static final int MAX_ROWS = 8;
    private static final int ROW_TOP = 42;
    private static final int BTN_H = 16;

    private final boolean fromEditor;
    private final List<EveTheme> themes = new ArrayList<>();
    private int scroll;
    private Component notice;

    public HudTemplateScreen(boolean fromEditor) {
        super(Component.translatable("screen.eveships.templates.title"));
        this.fromEditor = fromEditor;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        rescan();
    }

    private void rescan() {
        EveThemes.ensureDefaults();
        this.themes.clear();
        this.themes.addAll(EveThemes.loadAll());
        this.scroll = 0;
    }

    private int rows() {
        return Math.min(this.themes.size(), MAX_ROWS);
    }

    private int panelH() {
        return ROW_TOP + Math.max(1, rows()) * ROW_H + 38;
    }

    private int panelX() {
        return (this.width - PANEL_W) / 2;
    }

    private int panelY() {
        return Math.max(4, (this.height - panelH()) / 2);
    }

    private static boolean inRect(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** Small 5-swatch colour preview (panel / accent / gold / shield / cap). */
    private static void swatches(GuiGraphics g, EveTheme t, int x, int y) {
        EveTheme.Colors c = t.colors != null ? t.colors : new EveTheme.Colors();
        int[] cols = {
                EveTheme.parseColor(c.panel, 0xFF081219),
                EveTheme.parseColor(c.accent, 0xFF4FD8FF),
                EveTheme.parseColor(c.gold, 0xFFFFC65A),
                EveTheme.parseColor(c.shield, 0xFF3E8FE8),
                EveTheme.parseColor(c.cap, 0xFF32D8D8),
        };
        int border = EveTheme.parseColor(c.border, 0xFF2A6072);
        for (int i = 0; i < cols.length; i++) {
            int sx = x + i * 12;
            g.fill(sx, y, sx + 10, y + 10, cols[i]);
            g.fill(sx, y, sx + 10, y + 1, border);
            g.fill(sx, y + 9, sx + 10, y + 10, border);
            g.fill(sx, y, sx + 1, y + 10, border);
            g.fill(sx + 9, y, sx + 10, y + 10, border);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        int total = this.themes.size();
        int rows = Math.min(total, MAX_ROWS);
        this.scroll = Mth.clamp(this.scroll, 0, Math.max(0, total - MAX_ROWS));
        int x = panelX();
        int y = panelY();
        int h = panelH();

        EveUi.panel(g, x, y, PANEL_W, h);
        EveUi.header(g, this.font, x, y, PANEL_W, 18,
                Component.translatable("screen.eveships.templates.title"),
                Component.literal("VISUAL  \u00B7  THEMES"));
        EveUi.small(g, this.font, Component.translatable("screen.eveships.templates.hint"),
                x + 10, y + 24, EveUi.DIM, 0.75f);

        if (total == 0) {
            g.drawString(this.font, Component.translatable("screen.eveships.templates.empty"),
                    x + 16, y + ROW_TOP + 4, EveUi.DIM, false);
        }

        int rowY = y + ROW_TOP;
        for (int r = 0; r < rows; r++) {
            int idx = this.scroll + r;
            EveTheme t = this.themes.get(idx);
            int ry = rowY + r * ROW_H;
            boolean hover = inRect(mouseX, mouseY, x + 8, ry, PANEL_W - 16, ROW_H - 2);
            boolean active = t.name != null && t.name.equals(HudLayout.theme);
            g.fill(x + 8, ry, x + PANEL_W - 8, ry + ROW_H - 2,
                    active ? EveUi.ROW_ACTIVE : (hover ? EveUi.ROW_HOVER : EveUi.ROW));
            g.fill(x + 8, ry, x + 10, ry + ROW_H - 2,
                    active ? EveUi.GOLD : (hover ? EveUi.ACCENT : EveUi.ACCENT_DIM));
            g.drawString(this.font, t.name, x + 16, ry + 5,
                    active ? EveUi.GOLD : (hover ? EveUi.ACCENT : EveUi.TEXT), false);
            String desc = t.description == null ? "" : t.description;
            if (active) {
                desc = desc.isEmpty() ? Component.translatable("screen.eveships.templates.in_use").getString()
                        : desc + "  \u00B7  " + Component.translatable("screen.eveships.templates.in_use").getString();
            }
            if (!desc.isEmpty()) {
                if (desc.length() > 40) {
                    desc = desc.substring(0, 39) + "\u2026";
                }
                EveUi.small(g, this.font, Component.literal(desc), x + 16, ry + 17, EveUi.DIM, 0.75f);
            }
            swatches(g, t, x + PANEL_W - 14 - 58, ry + 9);
        }

        // footer: back | rescan | default theme
        int fy = y + h - 24;
        boolean hoverBack = inRect(mouseX, mouseY, x + 8, fy, 56, BTN_H);
        EveUi.button(g, this.font, x + 8, fy, 56, BTN_H,
                Component.translatable("screen.eveships.templates.back"), hoverBack, EveUi.TEXT);
        boolean hoverRescan = inRect(mouseX, mouseY, x + 70, fy, 78, BTN_H);
        EveUi.button(g, this.font, x + 70, fy, 78, BTN_H,
                Component.translatable("screen.eveships.templates.rescan"), hoverRescan, EveUi.TEXT);
        int dx = x + PANEL_W - 8 - 96;
        boolean hoverDefault = inRect(mouseX, mouseY, dx, fy, 96, BTN_H);
        EveUi.button(g, this.font, dx, fy, 96, BTN_H,
                Component.translatable("screen.eveships.templates.default_theme"), hoverDefault, EveUi.TEXT);

        if (this.notice != null) {
            g.drawString(this.font, this.notice, x + (PANEL_W - this.font.width(this.notice)) / 2,
                    fy - 13, EveUi.GOLD, false);
        } else if (total > MAX_ROWS) {
            Component page = Component.translatable("screen.eveships.waypoints.page",
                    this.scroll + 1, Math.min(total, this.scroll + MAX_ROWS), total);
            g.drawString(this.font, page, x + (PANEL_W - this.font.width(page)) / 2, fy - 13, EveUi.DIM, false);
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        int mx = (int) mouseX;
        int my = (int) mouseY;
        int x = panelX();
        int y = panelY();
        int h = panelH();
        int total = this.themes.size();
        int rows = Math.min(total, MAX_ROWS);
        int rowY = y + ROW_TOP;
        for (int r = 0; r < rows; r++) {
            int ry = rowY + r * ROW_H;
            if (inRect(mx, my, x + 8, ry, PANEL_W - 16, ROW_H - 2)) {
                EveTheme t = this.themes.get(this.scroll + r);
                EveThemes.apply(t);
                HudLayout.theme = t.name;
                HudLayout.save();
                this.notice = Component.translatable("screen.eveships.templates.applied", t.name);
                return true;
            }
        }
        int fy = y + h - 24;
        if (inRect(mx, my, x + 8, fy, 56, BTN_H)) {
            this.onClose();
            return true;
        }
        if (inRect(mx, my, x + 70, fy, 78, BTN_H)) {
            rescan();
            this.notice = Component.translatable("screen.eveships.templates.rescanned");
            return true;
        }
        if (inRect(mx, my, x + PANEL_W - 8 - 96, fy, 96, BTN_H)) {
            EveTheme def = EveTheme.defaultTheme();
            EveThemes.apply(def);
            HudLayout.theme = def.name;
            HudLayout.save();
            this.notice = Component.translatable("screen.eveships.templates.applied", def.name);
            return true;
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        int maxScroll = Math.max(0, this.themes.size() - MAX_ROWS);
        if (maxScroll > 0) {
            this.scroll = Mth.clamp(this.scroll - (int) Math.signum(delta), 0, maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public void onClose() {
        if (this.fromEditor && this.minecraft != null) {
            this.minecraft.setScreen(new HudLayoutScreen());
        } else {
            super.onClose();
        }
    }
}
