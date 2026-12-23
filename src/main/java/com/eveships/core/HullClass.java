package com.eveships.core;

/**
 * EVE Online style ship hull classes. Each class has a scale used for the
 * in-world entity size and the rendered model.
 */
public enum HullClass {
    SHUTTLE("shuttle", 24.0f),
    FRIGATE("frigate", 34.0f),
    DESTROYER("destroyer", 44.0f),
    CRUISER("cruiser", 56.0f),
    BATTLECRUISER("battlecruiser", 70.0f),
    BATTLESHIP("battleship", 90.0f),
    DREADNOUGHT("dreadnought", 110.0f),
    CARRIER("carrier", 115.0f),
    SUPERCARRIER("supercarrier", 120.0f),
    TITAN("titan", 130.0f),
    INDUSTRIAL("industrial", 50.0f),
    FREIGHTER("freighter", 100.0f);

    public final String key;
    public final float scale;

    HullClass(String key, float scale) {
        this.key = key;
        this.scale = scale;
    }

    public static HullClass from(String s) {
        for (HullClass h : values()) {
            if (h.name().equalsIgnoreCase(s)) {
                return h;
            }
        }
        throw new IllegalArgumentException("Unknown hull class: " + s);
    }

    /** Size group used by the renderer to pick the matching 3D model. */
    public ShipSize size() {
        switch (this) {
            case SHUTTLE:
            case FRIGATE:
            case DESTROYER:
                return ShipSize.SMALL;
            case CRUISER:
            case BATTLECRUISER:
            case INDUSTRIAL:
                return ShipSize.MEDIUM;
            case BATTLESHIP:
                return ShipSize.LARGE;
            default:
                return ShipSize.CAPITAL;
        }
    }

}
