package com.eveships.entity;

/**
 * Ship fire control modes, EVE style.
 * MANUAL: turrets fire along the pilot's aim direction while the fire key is held.
 * AUTO_HOSTILE: weapons engage the nearest hostile entity automatically.
 * AUTO_ALL: weapons engage any nearby entity automatically.
 * TARGETED: weapons engage the locked target only, when it is in range.
 */
public enum FireMode {
    MANUAL,
    AUTO_HOSTILE,
    AUTO_ALL,
    TARGETED;

    public FireMode next() {
        return values()[(ordinal() + 1) % values().length];
    }
}

