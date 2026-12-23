package com.eveships.init;

import com.eveships.EveShipsMod;
import com.eveships.core.ModuleCategory;
import com.eveships.core.ModuleDef;
import com.eveships.core.ShipDatabase;
import com.eveships.core.ShipHull;
import com.eveships.item.ModuleItem;
import com.eveships.item.ShipItem;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Registers one ship item per hull and one module item per module definition.
 * Must be built after {@link ShipDatabase#load()}.
 */
public final class ModItems {
    public static final DeferredRegister<Item> REG =
            DeferredRegister.create(ForgeRegistries.ITEMS, EveShipsMod.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, EveShipsMod.MODID);

    public static final List<RegistryObject<Item>> SHIP_ITEMS = new ArrayList<>();
    public static final List<RegistryObject<Item>> MODULE_ITEMS = new ArrayList<>();
    private static final Map<String, RegistryObject<Item>> SHIP_BY_HULL = new HashMap<>();
    private static final Map<String, RegistryObject<Item>> MODULE_BY_ID = new HashMap<>();
    private static boolean built;

    private ModItems() {
    }

    public static void build() {
        if (built) {
            return;
        }
        built = true;
        for (ShipHull hull : ShipDatabase.ships()) {
            RegistryObject<Item> ro = REG.register("ship_" + hull.id, () -> new ShipItem(hull.id));
            SHIP_ITEMS.add(ro);
            SHIP_BY_HULL.put(hull.id, ro);
        }
        for (ModuleDef def : ShipDatabase.modules()) {
            RegistryObject<Item> ro = REG.register("module_" + def.id, () -> new ModuleItem(def.id));
            MODULE_ITEMS.add(ro);
            MODULE_BY_ID.put(def.id, ro);
        }
    }

    public static Item shipItem(String hullId) {
        RegistryObject<Item> ro = SHIP_BY_HULL.get(hullId);
        return ro == null ? null : ro.get();
    }

    public static Item moduleItem(String moduleId) {
        RegistryObject<Item> ro = MODULE_BY_ID.get(moduleId);
        return ro == null ? null : ro.get();
    }

    public static ItemStack moduleStack(String moduleId) {
        Item item = moduleItem(moduleId);
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("eveships",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.eveships"))
                    .icon(() -> new ItemStack(shipItem(ShipDatabase.ships().iterator().next().id)))
                    .displayItems((params, output) -> {
                        for (RegistryObject<Item> ro : SHIP_ITEMS) {
                            output.accept(new ItemStack(ro.get()));
                        }
                        for (ModuleCategory category : ModuleCategory.values()) {
                            for (ModuleDef def : ShipDatabase.modulesByCategory(category)) {
                                output.accept(moduleStack(def.id));
                            }
                        }
                    })
                    .build());
}
