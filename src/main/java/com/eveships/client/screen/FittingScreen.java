package com.eveships.client.screen;

import com.eveships.client.ui.EveUi;
import com.eveships.client.ui.HudLayout;
import com.eveships.core.FittingStats;
import com.eveships.core.ModuleCategory;
import com.eveships.core.ShipHull;
import com.eveships.menu.FittingMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.EnumMap;
import java.util.Map;

/**
 * EVE Online fitting window: dark teal panel with corner brackets, module slot
 * sections coloured by slot category (high / mid / low / rig) and a live fitting
 * statistics column with PG / CPU bars and the ship's derived stats.
 */
public class FittingScreen extends AbstractContainerScreen<FittingMenu> {
    private static final int IMAGE_WIDTH = 380;
    private static final int IMAGE_HEIGHT = 214;

    public FittingScreen(FittingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = IMAGE_WIDTH;
        this.imageHeight = IMAGE_HEIGHT;
        this.titleLabelY = -1000;                // we draw our own EVE-style header
        this.inventoryLabelY = -1000;            // ...and our own inventory caption
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        this.renderBackground(g);
        int x0 = this.leftPos, y0 = this.topPos;
        EveUi.panel(g, x0, y0, IMAGE_WIDTH, IMAGE_HEIGHT);
        EveUi.header(g, this.font, x0, y0, IMAGE_WIDTH, 14,
                Component.translatable("container.eveships.fitting"),
                Component.literal("EVE ONLINE  \u00B7  FITTING"));

        // section boxes around the module slots of every category
        Map<ModuleCategory, int[]> boxes = new EnumMap<>(ModuleCategory.class);
        for (Slot slot : this.menu.slots) {
            if (slot instanceof FittingMenu.FittingModuleSlot fs) {
                int sx = x0 + slot.x, sy = y0 + slot.y;
                int[] b = boxes.get(fs.category);
                if (b == null) {
                    boxes.put(fs.category, new int[]{sx, sy, sx + 16, sy + 16});
                } else {
                    b[0] = Math.min(b[0], sx);
                    b[1] = Math.min(b[1], sy);
                    b[2] = Math.max(b[2], sx + 16);
                    b[3] = Math.max(b[3], sy + 16);
                }
            }
        }
        for (Map.Entry<ModuleCategory, int[]> e : boxes.entrySet()) {
            ModuleCategory cat = e.getKey();
            int[] b = e.getValue();
            EveUi.inset(g, b[0] - 3, y0 + 22, (b[2] - b[0]) + 6, (b[3] - y0 - 22) + 5);
            EveUi.small(g, this.font, Component.translatable("modulecategory.eveships." + cat.name()),
                    b[0], y0 + 15, catText(cat), 0.75f);
        }
        // slot plates
        for (Slot slot : this.menu.slots) {
            if (slot instanceof FittingMenu.FittingModuleSlot fs) {
                int sx = x0 + slot.x, sy = y0 + slot.y;
                g.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF060C10);
                g.fill(sx, sy, sx + 16, sy + 16, catFill(fs.category));
                g.fill(sx, sy, sx + 16, sy + 1, catText(fs.category));
            }
        }
        // inventory block
        EveUi.inset(g, x0 + 4, y0 + 126, 164, 82);
        EveUi.small(g, this.font, Component.translatable("container.inventory"), x0 + 8, y0 + 116, EveUi.DIM, 0.75f);

        renderStats(g);
    }

    private void renderStats(GuiGraphics g) {
        FittingStats s = this.menu.stats();
        if (s == null) {
            return;
        }
        ShipHull hull = this.menu.fitting().hull();
        int x = this.leftPos + 176;
        int w = 196;
        int y = this.topPos + 8;
        EveUi.inset(g, x - 4, y - 4, w + 2, 200);

        g.drawString(this.font, hull.name, x, y, EveUi.GOLD, false);
        y += 10;
        g.drawString(this.font, Component.translatable("hullclass.eveships." + hull.hullClass)
                .append("  \u00B7  ")
                .append(Component.translatable("race.eveships." + hull.race)), x, y, EveUi.DIM, false);
        y += 12;
        g.fill(x, y, x + w - 8, y + 1, EveUi.BORDER_DIM);
        y += 5;

        // PG / CPU with bars
        g.drawString(this.font, Component.translatable("screen.eveships.pg",
                f(s.pgUsed), f(s.pgCapacity)), x, y, EveUi.TEXT, false);
        y += 9;
        EveUi.bar(g, x, y, w - 12, 5, s.pgUsePct() / 100.0,
                s.pgUsed <= s.pgCapacity ? 0xFFE0A820 : EveUi.RED);
        y += 10;
        g.drawString(this.font, Component.translatable("screen.eveships.cpu",
                f(s.cpuUsed), f(s.cpuCapacity)), x, y, EveUi.TEXT, false);
        y += 9;
        EveUi.bar(g, x, y, w - 12, 5, s.cpuUsePct() / 100.0,
                s.cpuUsed <= s.cpuCapacity ? 0xFF40A0C8 : EveUi.RED);
        y += 11;

        g.fill(x, y, x + w - 8, y + 1, EveUi.BORDER_DIM);
        y += 5;

        row(g, x, y, w, Component.translatable("screen.eveships.dps", f(s.dps)), EveUi.GOLD);
        y += 10;
        row(g, x, y, w, Component.translatable("screen.eveships.alpha", f(s.alpha)), EveUi.TEXT);
        y += 10;
        if (s.droneCount > 0) {
            row(g, x, y, w, Component.translatable("screen.eveships.drones", f(s.droneCount), f(s.droneDps)),
                    0xFF9FD8FF);
            y += 10;
        }
        row(g, x, y, w, Component.translatable("screen.eveships.ehp", f(s.ehp)), 0xFFFFA0A0);
        y += 10;
        row(g, x, y, w, Component.translatable("screen.eveships.hp",
                f(s.shieldHP), f(s.armorHP), f(s.hullHP)), 0xFFB8C8D2);
        y += 10;
        row(g, x, y, w, Component.translatable("screen.eveships.speed", f(s.maxSpeed), f(s.signatureRadius)),
                0xFF90E090);
        y += 10;
        row(g, x, y, w, Component.translatable("screen.eveships.mass", f(s.mass), f(s.alignTime)),
                0xFFB8C8D2);
        y += 10;
        row(g, x, y, w, Component.translatable("screen.eveships.cap",
                f(s.capUsePerSec), f(s.peakCapRecharge)),
                s.capStable() ? 0xFF80D080 : EveUi.ORANGE);
        y += 10;
        row(g, x, y, w, s.capStable()
                        ? Component.translatable("screen.eveships.cap_stable")
                        : Component.translatable("screen.eveships.cap_unstable"),
                s.capStable() ? EveUi.GREEN : EveUi.ORANGE);
        y += 10;
        row(g, x, y, w, Component.translatable("screen.eveships.rep", f(s.repairPerSec)), 0xFFC0C0C0);
        y += 13;

        // fitting verdict chip
        Component verdict = s.fitValid
                ? Component.translatable("screen.eveships.fit_ok")
                : Component.translatable("screen.eveships.fit_bad");
        EveUi.chip(g, this.font, x, y, verdict,
                s.fitValid ? EveUi.GREEN : EveUi.RED,
                s.fitValid ? 0xCC0F2A22 : 0xCC2A1010);
    }

    private void row(GuiGraphics g, int x, int y, int w, Component text, int color) {
        g.fill(x, y + 1, x + 2, y + 8, color);
        g.drawString(this.font, text, x + 6, y, color, false);
    }

    // ---- global UI scale (screen scaled around its centre, mouse un-scaled) --------

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (Math.abs(HudLayout.uiScale - 1.0) <= 1.0e-4) {
            super.render(g, mouseX, mouseY, partialTick);
            return;
        }
        EveUi.pushUiScale(g, this.width, this.height);
        super.render(g, (int) Math.round(EveUi.unscaleX(mouseX, this.width)),
                (int) Math.round(EveUi.unscaleY(mouseY, this.height)), partialTick);
        EveUi.popUiScale(g);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return super.mouseClicked(EveUi.unscaleX(mouseX, this.width), EveUi.unscaleY(mouseY, this.height), button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return super.mouseReleased(EveUi.unscaleX(mouseX, this.width), EveUi.unscaleY(mouseY, this.height), button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return super.mouseDragged(EveUi.unscaleX(mouseX, this.width), EveUi.unscaleY(mouseY, this.height),
                button, dragX, dragY);
    }

    private static int catFill(ModuleCategory category) {
        switch (category) {
            case HIGH: return 0xFF193A2C;
            case MID: return 0xFF16324A;
            case LOW: return 0xFF3C2F16;
            default: return 0xFF2D2240;
        }
    }

    private static int catText(ModuleCategory category) {
        switch (category) {
            case HIGH: return 0xFF7BE0A0;
            case MID: return 0xFF7FC8FF;
            case LOW: return 0xFFF0C060;
            default: return 0xFFC79BFF;
        }
    }

    private static String f(double v) {
        if (v >= 10000.0) {
            return String.format("%.1fk", v / 1000.0);
        }
        if (v >= 100.0) {
            return String.format("%.0f", v);
        }
        return String.format("%.1f", v);
    }
}
