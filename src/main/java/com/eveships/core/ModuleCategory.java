package com.eveships.core;

/**
 * EVE Online style fitting slot categories. A module can only be fitted into
 * a slot of the matching category.
 */
public enum ModuleCategory {
    HIGH, MID, LOW, RIG;

    public static ModuleCategory from(String s) {
        for (ModuleCategory c : values()) {
            if (c.name().equalsIgnoreCase(s)) {
                return c;
            }
        }
        throw new IllegalArgumentException("Unknown module category: " + s);
    }
}

