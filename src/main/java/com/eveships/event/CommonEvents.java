package com.eveships.event;

import com.eveships.EveShipsMod;
import com.eveships.entity.ShipEntity;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Shared (server + client) gameplay guards.
 */
@Mod.EventBusSubscriber(modid = EveShipsMod.MODID)
public final class CommonEvents {
    private CommonEvents() {
    }

    /**
     * While piloting, the person sits inside the hull: all damage must go to the ship
     * (ShipEntity.hurt), never to the pilot. The pilot's hitbox is also collapsed in
     * ShipEntity.positionRider, so nothing can target or pick them in the first place.
     * Sources that bypass invulnerability (void, /kill) still work.
     */
    @SubscribeEvent
    public static void onLivingAttack(LivingAttackEvent event) {
        if (event.getEntity() instanceof Player player
                && player.getVehicle() instanceof ShipEntity
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
        }
    }
}
