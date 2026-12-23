package com.eveships.core;

import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

/**
 * A ship's fitting: one entry per slot (null = empty). Slot categories are
 * enforced on write so a module can never occupy a slot of the wrong category.
 */
public class Fitting {
    private final ShipHull hull;
    private final List<ModuleDef> modules;

    public Fitting(ShipHull hull) {
        this.hull = hull;
        this.modules = new ArrayList<>(hull.totalSlots());
        for (int i = 0; i < hull.totalSlots(); i++) {
            modules.add(null);
        }
    }

    public ShipHull hull() {
        return hull;
    }

    public int size() {
        return modules.size();
    }

    public ModuleDef get(int index) {
        return modules.get(index);
    }

    /** Returns false when the module category does not match the slot. */
    public boolean set(int index, ModuleDef module) {
        if (module != null && module.category() != hull.categoryAt(index)) {
            return false;
        }
        modules.set(index, module);
        return true;
    }

    public List<ModuleDef> modules() {
        // Null entries represent empty slots; List.copyOf would NPE on them.
        return new ArrayList<>(modules);
    }

    public int count(ModuleCategory category) {
        int n = 0;
        for (ModuleDef m : modules) {
            if (m != null && m.category() == category) {
                n++;
            }
        }
        return n;
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(modules.size());
        for (ModuleDef m : modules) {
            buf.writeUtf(m == null ? "" : m.id);
        }
    }

    public void read(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        modules.clear();
        for (int i = 0; i < n; i++) {
            String id = buf.readUtf();
            ModuleDef m = id.isEmpty() ? null : ShipDatabase.module(id);
            if (m != null && m.category() != hull.categoryAt(i)) {
                m = null;
            }
            modules.add(m);
        }
    }

    /** Serialized as a list of module ids; used for entity NBT persistence. */
    public List<String> toIdList() {
        List<String> ids = new ArrayList<>(modules.size());
        for (ModuleDef m : modules) {
            ids.add(m == null ? "" : m.id);
        }
        return ids;
    }

    public void fromIdList(List<String> ids) {
        modules.clear();
        for (int i = 0; i < hull.totalSlots(); i++) {
            ModuleDef m = i < ids.size() && !ids.get(i).isEmpty() ? ShipDatabase.module(ids.get(i)) : null;
            if (m != null && m.category() != hull.categoryAt(i)) {
                m = null;
            }
            modules.add(m);
        }
    }
}

