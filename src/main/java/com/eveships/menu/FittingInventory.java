package com.eveships.menu;

import com.eveships.core.Fitting;
import com.eveships.core.ModuleDef;
import com.eveships.init.ModItems;
import com.eveships.item.ModuleItem;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * A Container view over a ship's fitting so the module slots can be wired into
 * a menu. Reads and writes go straight to the Fitting instance owned by the
 * ship entity.
 */
public class FittingInventory implements Container {
    public final Fitting fitting;
    private final Runnable onChanged;

    public FittingInventory(Fitting fitting, Runnable onChanged) {
        this.fitting = fitting;
        this.onChanged = onChanged;
    }

    @Override
    public int getContainerSize() {
        return fitting.size();
    }

    @Override
    public boolean isEmpty() {
        for (int i = 0; i < fitting.size(); i++) {
            if (fitting.get(i) != null) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getItem(int index) {
        ModuleDef m = fitting.get(index);
        return m == null ? ItemStack.EMPTY : ModItems.moduleStack(m.id);
    }

    @Override
    public ItemStack removeItem(int index, int count) {
        ItemStack stack = getItem(index);
        if (!stack.isEmpty()) {
            setItem(index, ItemStack.EMPTY);
            return stack;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItemNoUpdate(int index) {
        ItemStack stack = getItem(index);
        if (!stack.isEmpty()) {
            fitting.set(index, null);
        }
        return stack;
    }

    @Override
    public void setItem(int index, ItemStack stack) {
        ModuleDef m = stack.getItem() instanceof ModuleItem mi ? mi.def() : null;
        fitting.set(index, m);
        this.onChanged.run();
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public void setChanged() {
        this.onChanged.run();
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void clearContent() {
        for (int i = 0; i < fitting.size(); i++) {
            fitting.set(i, null);
        }
        this.onChanged.run();
    }
}
