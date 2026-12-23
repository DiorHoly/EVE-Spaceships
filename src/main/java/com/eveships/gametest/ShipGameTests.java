package com.eveships.gametest;

import com.eveships.EveShipsMod;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Registers the ship game tests on the mod event bus. */
@Mod.EventBusSubscriber(modid = EveShipsMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ShipGameTests {
    @SubscribeEvent
    public static void onRegisterGameTests(RegisterGameTestsEvent event) {
        event.register(ShipCombatTest.class);
    }
}

