package com.eveships.client;

import com.eveships.EveShipsMod;
import com.eveships.client.render.CynoFieldRenderer;
import com.eveships.client.render.DroneEntityRenderer;
import com.eveships.client.render.MissileEntityRenderer;
import com.eveships.client.render.ShipEntityRenderer;
import com.eveships.client.screen.FittingScreen;
import com.eveships.init.ModEntities;
import com.eveships.init.ModMenuTypes;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = EveShipsMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    public static final KeyMapping FIRE_KEY =
            new KeyMapping("key.eveships.fire", InputConstants.KEY_R, "key.categories.eveships");
    public static final KeyMapping MODE_KEY =
            new KeyMapping("key.eveships.firemode", InputConstants.KEY_G, "key.categories.eveships");
    public static final KeyMapping LOCK_KEY =
            new KeyMapping("key.eveships.locktarget", InputConstants.KEY_V, "key.categories.eveships");
    public static final KeyMapping WP_ADD_KEY =
            new KeyMapping("key.eveships.wp_add", InputConstants.KEY_N, "key.categories.eveships");
    public static final KeyMapping WP_CLEAR_KEY =
            new KeyMapping("key.eveships.wp_clear", InputConstants.KEY_B, "key.categories.eveships");
    public static final KeyMapping AUTOPILOT_KEY =
            new KeyMapping("key.eveships.autopilot", InputConstants.KEY_Y, "key.categories.eveships");
    public static final KeyMapping CAMERA_KEY =
            new KeyMapping("key.eveships.camera", InputConstants.KEY_C, "key.categories.eveships");
    public static final KeyMapping WARP_KEY =
            new KeyMapping("key.eveships.warp", InputConstants.KEY_Z, "key.categories.eveships");
    /** Third-person free-look toggle: the mouse then only moves the camera. */
    public static final KeyMapping FREELOOK_KEY =
            new KeyMapping("key.eveships.freelook", InputConstants.KEY_X, "key.categories.eveships");
    /** Waypoint list screen: pick the current waypoint / delete entries. */
    public static final KeyMapping WAYPOINT_LIST_KEY =
            new KeyMapping("key.eveships.waypoint_list", InputConstants.KEY_L, "key.categories.eveships");
    /** Launch / recall all drones and fighter wings (EVE-mobile style one-button control). */
    public static final KeyMapping DRONE_KEY =
            new KeyMapping("key.eveships.drones", InputConstants.KEY_U, "key.categories.eveships");
    /** Capital jump drive: jump to the nearest lit cynosural field. */
    public static final KeyMapping JUMP_KEY =
            new KeyMapping("key.eveships.jump", InputConstants.KEY_J, "key.categories.eveships");
    /** Opens the in-game HUD layout editor (drag / scale the piloting UI). */
    public static final KeyMapping HUD_LAYOUT_KEY =
            new KeyMapping("key.eveships.hud_layout", InputConstants.KEY_H, "key.categories.eveships");

    /**
     * Module activation keys, one per active module (EVE style). The vanilla
     * hotbar slots 1-9 are disabled while piloting, so 1-9 / 0 / - / = are free
     * for switching active modules on and off.
     */
    public static final KeyMapping[] MODULE_KEYS = new KeyMapping[14];

    static {
        int[] codes = {
                InputConstants.KEY_1, InputConstants.KEY_2, InputConstants.KEY_3,
                InputConstants.KEY_4, InputConstants.KEY_5, InputConstants.KEY_6,
                InputConstants.KEY_7, InputConstants.KEY_8, InputConstants.KEY_9,
                InputConstants.KEY_0, InputConstants.KEY_MINUS, InputConstants.KEY_EQUALS,
                InputConstants.KEY_LBRACKET, InputConstants.KEY_RBRACKET
        };
        for (int i = 0; i < MODULE_KEYS.length; i++) {
            MODULE_KEYS[i] = new KeyMapping("key.eveships.module." + (i + 1),
                    InputConstants.Type.KEYSYM, codes[i], "key.categories.eveships");
        }
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            EntityRenderers.register(ModEntities.SHIP.get(), ShipEntityRenderer::new);
            EntityRenderers.register(ModEntities.MISSILE.get(), MissileEntityRenderer::new);
            EntityRenderers.register(ModEntities.DRONE.get(), DroneEntityRenderer::new);
            EntityRenderers.register(ModEntities.CYNO_FIELD.get(), CynoFieldRenderer::new);
            MenuScreens.register(ModMenuTypes.FITTING.get(), FittingScreen::new);
        });
    }

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(FIRE_KEY);
        event.register(MODE_KEY);
        event.register(LOCK_KEY);
        event.register(WP_ADD_KEY);
        event.register(WP_CLEAR_KEY);
        event.register(AUTOPILOT_KEY);
        event.register(CAMERA_KEY);
        event.register(WARP_KEY);
        event.register(FREELOOK_KEY);
        event.register(WAYPOINT_LIST_KEY);
        event.register(DRONE_KEY);
        event.register(JUMP_KEY);
        event.register(HUD_LAYOUT_KEY);
        for (KeyMapping km : MODULE_KEYS) {
            event.register(km);
        }
    }
}
