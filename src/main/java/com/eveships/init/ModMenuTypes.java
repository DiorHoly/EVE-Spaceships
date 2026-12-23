package com.eveships.init;

import com.eveships.EveShipsMod;
import com.eveships.menu.FittingMenu;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModMenuTypes {
    public static final DeferredRegister<MenuType<?>> REG =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, EveShipsMod.MODID);

    public static final RegistryObject<MenuType<FittingMenu>> FITTING = REG.register("fitting",
            () -> IForgeMenuType.create(FittingMenu::fromNetwork));
}
