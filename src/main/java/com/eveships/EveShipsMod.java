package com.eveships;

import com.eveships.core.ShipDatabase;
import com.eveships.config.EveConfig;
import com.eveships.init.ModEntities;
import com.eveships.init.ModItems;
import com.eveships.init.ModMenuTypes;
import com.eveships.network.ModPackets;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(EveShipsMod.MODID)
public class EveShipsMod {
    public static final String MODID = "eveships";
    public static final Logger LOGGER = LogManager.getLogger("EveShips");

    public EveShipsMod() {
        // The ship/module database must exist before any item is registered.
        ShipDatabase.load();
        ModItems.build();
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, EveConfig.SPEC);

        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModItems.REG.register(modBus);
        ModItems.TABS.register(modBus);
        ModEntities.REG.register(modBus);
        ModMenuTypes.REG.register(modBus);

        ModPackets.init();
        MinecraftForge.EVENT_BUS.register(this);
    }


    /** True while running inside Forge's GameTest server. */
    public static boolean isGametest() {
        return net.minecraftforge.gametest.ForgeGameTestHooks.isGametestServer();
    }

    /**
     * Ship size multiplier: ships are 10x bigger than the original release. The GameTest
     * server keeps the old small sizes so its 40-block flight arena and the calibrated
     * test distances still fit.
     */
    public static float shipScale() {
        return isGametest() ? 0.1f : 1.0f;
    }

    /** Engagement-distance multiplier for the 10x hulls (weapon/drone/lock range): x5. */
    public static double distanceScale() {
        return isGametest() ? 1.0 : 5.0;
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MODID, path);
    }
}
