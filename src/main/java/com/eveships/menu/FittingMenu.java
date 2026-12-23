package com.eveships.menu;

import com.eveships.core.Fitting;
import com.eveships.core.FittingStats;
import com.eveships.core.ModuleCategory;
import com.eveships.core.ModuleDef;
import com.eveships.core.ShipDatabase;
import com.eveships.core.ShipHull;
import com.eveships.entity.ShipEntity;
import com.eveships.init.ModMenuTypes;
import com.eveships.item.ModuleItem;
import com.eveships.network.S2CStatsPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;

/**
 * EVE Online style fitting window. The left side holds the ship's module slots
 * grouped by category (high / mid / low / rig), the bottom holds the player
 * inventory. Fitting changes write through to the ship entity and recompute
 * the derived statistics.
 *
 * IMPORTANT: this class must stay free of client-only references. The menu
 * type is registered with a method reference to {@link #fromNetwork}, and the
 * JVM verifies that method on the dedicated server too; any reference to a
 * client class (Minecraft, LocalPlayer, ...) would crash the server at
 * registration. The client therefore builds the menu from the hull id sent in
 * the open-screen buffer and binds the ship entity later via S2CStatsPacket.
 */
public class FittingMenu extends AbstractContainerMenu {
    @Nullable
    private ShipEntity ship;
    private final Player player;
    private final FittingInventory fittingInv;
    private FittingStats stats;

    public FittingMenu(int containerId, Inventory playerInv, Player player, @Nullable ShipEntity ship) {
        this(containerId, playerInv, player, ship,
                ship != null ? ship.fitting().hull() : ShipDatabase.ships().iterator().next());
    }

    public static FittingMenu createWithHull(int containerId, Inventory playerInv, Player player, ShipHull hull) {
        return new FittingMenu(containerId, playerInv, player, null, hull);
    }

    private FittingMenu(int containerId, Inventory playerInv, Player player,
                        @Nullable ShipEntity ship, ShipHull hull) {
        super(ModMenuTypes.FITTING.get(), containerId);
        this.player = player;
        this.ship = ship;
        // On the server the menu edits the ship's own fitting so every change
        // takes effect immediately; on the client it works on a local copy that
        // the container sync and stats packets keep up to date.
        Fitting fitting = ship != null ? ship.fitting() : new Fitting(hull);
        this.fittingInv = new FittingInventory(fitting, this::onFittingChanged);
        this.stats = ship != null ? ship.stats() : new FittingStats();

        int n = fitting.size();
        for (int i = 0; i < n; i++) {
            ModuleCategory category = fitting.hull().categoryAt(i);
            SlotPos pos = slotPosition(fitting, i);
            addSlot(new FittingModuleSlot(this.fittingInv, i, category, pos.x, pos.y));
        }
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                addSlot(new Slot(playerInv, c + r * 9 + 9, 8 + c * 18, 132 + r * 18));
            }
        }
        for (int c = 0; c < 9; c++) {
            addSlot(new Slot(playerInv, c, 8 + c * 18, 190));
        }
    }

    /**
     * Client-side construction from the open-screen packet. Fully common-safe:
     * only reads the hull id and builds the slot layout from the database.
     */
    public static FittingMenu fromNetwork(int containerId, Inventory playerInv, FriendlyByteBuf buf) {
        String hullId = buf.readUtf();
        ShipHull hull = ShipDatabase.ship(hullId);
        if (hull == null) {
            hull = ShipDatabase.ships().iterator().next();
        }
        return createWithHull(containerId, playerInv, playerInv.player, hull);
    }

    @Nullable
    public ShipEntity ship() {
        return this.ship;
    }

    public FittingStats stats() {
        return this.stats;
    }

    public void setStats(FittingStats stats) {
        this.stats = stats;
    }

    public Fitting fitting() {
        return this.fittingInv.fitting;
    }

    /** Client-only: binds the ship entity when the stats packet arrives. */
    public void attachShip(ShipEntity ship, FittingStats stats, List<String> moduleIds) {
        this.ship = ship;
        this.stats = stats;
        this.fittingInv.fitting.fromIdList(moduleIds);
    }

    private void onFittingChanged() {
        this.slotsChanged(this.fittingInv);
    }

    @Override
    public void slotsChanged(Container container) {
        if (container == this.fittingInv && this.ship != null) {
            this.ship.recomputeStats();
            if (this.player instanceof ServerPlayer sp) {
                S2CStatsPacket.send(sp, this.ship);
            }
        }
        super.slotsChanged(container);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();
            int fitEnd = this.fittingInv.getContainerSize();
            if (index < fitEnd) {
                if (!this.moveItemStackTo(stack, fitEnd, fitEnd + 36, true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                ModuleDef def = stack.getItem() instanceof ModuleItem mi ? mi.def() : null;
                if (def == null) {
                    return ItemStack.EMPTY;
                }
                boolean moved = false;
                for (int i = 0; i < fitEnd; i++) {
                    Slot s = this.slots.get(i);
                    if (s instanceof FittingModuleSlot fs && fs.category == def.category() && !s.hasItem()) {
                        ItemStack one = stack.split(1);
                        s.set(one);
                        moved = true;
                        break;
                    }
                }
                if (!moved) {
                    return ItemStack.EMPTY;
                }
            }
            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return result;
    }

    @Override
    public boolean stillValid(Player player) {
        if (this.ship == null) {
            return true; // client-side menu before the ship entity is attached
        }
        return !this.ship.isRemoved() && player.distanceToSqr(this.ship) < 4096.0;
    }

    // ---- slot layout (shared with the screen) ---------------------------

    public static int sectionX(ModuleCategory category) {
        switch (category) {
            case HIGH: return 8;
            case MID: return 48;
            case LOW: return 88;
            default: return 128;
        }
    }

    /** Slot render position for a fitting slot index (2 columns x 4 rows per category). */
    public static class SlotPos {
        public final int x;
        public final int y;
        public SlotPos(int x, int y) {
            this.x = x;
            this.y = y;
        }
    }

    public static SlotPos slotPosition(Fitting fitting, int index) {
        ModuleCategory category = fitting.hull().categoryAt(index);
        int start;
        switch (category) {
            case HIGH: start = 0; break;
            case MID: start = fitting.hull().midStart(); break;
            case LOW: start = fitting.hull().lowStart(); break;
            default: start = fitting.hull().rigStart();
        }
        int j = index - start;
        int col = j / 4;
        int row = j % 4;
        return new SlotPos(sectionX(category) + col * 18, 24 + row * 18);
    }

    /** A module slot that only accepts modules of the matching category. */
    public static class FittingModuleSlot extends Slot {
        public final ModuleCategory category;

        public FittingModuleSlot(Container container, int index, ModuleCategory category, int x, int y) {
            super(container, index, x, y);
            this.category = category;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            if (stack.getItem() instanceof ModuleItem mi) {
                ModuleDef def = mi.def();
                return def != null && def.category() == this.category;
            }
            return false;
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }
}
