package com.eveships.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** Balance settings for the mod, editable in eveships-common.toml. */
public final class EveConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.DoubleValue DAMAGE_SCALE;
    public static final ForgeConfigSpec.DoubleValue RANGE_SCALE;
    public static final ForgeConfigSpec.DoubleValue SPEED_DIVISOR;
    public static final ForgeConfigSpec.DoubleValue AUTO_ACQUIRE_RANGE;
    public static final ForgeConfigSpec.DoubleValue WARP_SPEED;
    public static final ForgeConfigSpec.DoubleValue WARP_MIN_DISTANCE;
    public static final ForgeConfigSpec.DoubleValue WEB_FACTOR;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.comment("EVE Spaceships balance settings").push("balance");
        DAMAGE_SCALE = builder.comment("Multiplier applied to weapon volley damage "
                        + "(EVE numbers are balanced for long fights).")
                .defineInRange("damageScale", 4.0, 0.1, 100.0);
        RANGE_SCALE = builder.comment("EVE ranges in meters are divided by this value "
                        + "to get Minecraft block distances.")
                .defineInRange("rangeScale", 250.0, 10.0, 10000.0);
        SPEED_DIVISOR = builder.comment("EVE max velocity (m/s) is divided by this value "
                        + "to get Minecraft blocks per second.")
                .defineInRange("speedDivisor", 150.0, 20.0, 1000.0);
        AUTO_ACQUIRE_RANGE = builder.comment("Auto fire control acquisition radius in blocks.")
                .defineInRange("autoAcquireRange", 48.0, 8.0, 256.0);
        WARP_SPEED = builder.comment("Warp flight speed in blocks per tick.")
                .defineInRange("warpSpeed", 4.0, 1.0, 50.0);
        WARP_MIN_DISTANCE = builder.comment("Minimum warp distance in blocks.")
                .defineInRange("warpMinDistance", 16.0, 4.0, 256.0);
        WEB_FACTOR = builder.comment("Speed multiplier applied to a stasis-webbed ship.")
                .defineInRange("webFactor", 0.45, 0.05, 1.0);
        builder.pop();
        SPEC = builder.build();
    }

    private EveConfig() {
    }
}

