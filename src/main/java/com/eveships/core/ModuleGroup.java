package com.eveships.core;

/**
 * EVE Online style module groups. The group drives how the fitting calculator
 * applies the module's attributes to the ship.
 */
public enum ModuleGroup {
    TURRET,
    MISSILE_LAUNCHER,
    SHIELD_BOOSTER,
    SHIELD_EXTENDER,
    ARMOR_REPAIRER,
    ARMOR_PLATE,
    PROPULSION,
    ELECTRONIC_WARFARE,
    ENGINEERING,
    DAMAGE_CONTROL,
    RIG,
    /** Passive resistance hardener: adds a single damage-type resist (em/thermal/kinetic/explosive). */
    HARDENER,
    /** Drone bay module: launches autonomous combat drones. */
    DRONE,
    /** Fighter bay module: launches fighter squadrons (carriers). */
    FIGHTER,
    /** Cynosural field generator: lights a beacon capital ships can jump to. */
    CYNO,
    /** Weapon upgrade: boosts damage / rate of fire of one weapon family. */
    DAMAGE_MOD,
    /** Smart bomb: area-of-effect damage burst around the ship. */
    SMARTBOMB;

    public static ModuleGroup from(String s) {
        for (ModuleGroup g : values()) {
            if (g.name().equalsIgnoreCase(s)) {
                return g;
            }
        }
        throw new IllegalArgumentException("Unknown module group: " + s);
    }
}
