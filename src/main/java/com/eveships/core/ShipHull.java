package com.eveships.core;

/**
 * Data-driven ship hull definition, following EVE Online's hull statistics:
 * slot layout, powergrid, CPU, capacitor, shield/armor/hull HP, resistances,
 * speed, signature radius, mass and agility.
 * Loaded from data/eveships/ships/&lt;id&gt;.json.
 */
public class ShipHull {
    public String id = "";
    public String name = "";
    public String race = "";
    public String hullClass = "FRIGATE";
    public int techLevel = 1;
    public Slots slots = new Slots();
    public double powergrid;
    public double cpu;
    public double capacitor;
    public double capacitorRechargeTime = 100.0;
    public double shieldHP;
    public double armorHP;
    public double hullHP;
    public double shieldRechargeTime = 1000.0;
    public Resists shieldResists = new Resists();
    public Resists armorResists = new Resists();
    public double maxVelocity = 300.0;
    public double signatureRadius = 40.0;
    public double mass = 1_000_000.0;
    public double agility = 1.0;
    public double cargoHold;
    public double warpSpeed = 3.0;
    public String description = "";

    public static class Slots {
        public int high;
        public int mid;
        public int low;
        public int rig;
    }

    /** Resistances in percent (0-100), ordered EM / Thermal / Kinetic / Explosive. */
    public static class Resists {
        public double em;
        public double thermal;
        public double kinetic;
        public double explosive;

        public double at(int i) {
            switch (i) {
                case 0: return em;
                case 1: return thermal;
                case 2: return kinetic;
                default: return explosive;
            }
        }

        public double average() {
            return (em + thermal + kinetic + explosive) / 4.0;
        }

        public Resists plus(double emA, double thA, double knA, double exA) {
            Resists r = new Resists();
            r.em = clamp(em + emA);
            r.thermal = clamp(thermal + thA);
            r.kinetic = clamp(kinetic + knA);
            r.explosive = clamp(explosive + exA);
            return r;
        }

        private static double clamp(double v) {
            return Math.max(0.0, Math.min(90.0, v));
        }
    }

    public HullClass hullClass() {
        return HullClass.from(hullClass);
    }

    public int totalSlots() {
        return slots.high + slots.mid + slots.low + slots.rig;
    }

    public int midStart() {
        return slots.high;
    }

    public int lowStart() {
        return slots.high + slots.mid;
    }

    public int rigStart() {
        return slots.high + slots.mid + slots.low;
    }

    /** Returns the fitting category of the slot with the given flat index. */
    public ModuleCategory categoryAt(int index) {
        if (index < slots.high) {
            return ModuleCategory.HIGH;
        }
        if (index < slots.high + slots.mid) {
            return ModuleCategory.MID;
        }
        if (index < slots.high + slots.mid + slots.low) {
            return ModuleCategory.LOW;
        }
        return ModuleCategory.RIG;
    }

    /** Fail-fast validation of loaded data so config errors surface clearly. */
    /** Collision box fitted to the rendered mesh (blocks at full size); 0 -> fall back to the class scale. */
    public double boxWidth;
    public double boxHeight;
    public double boxLength;

    public void validate() {
        if (id == null || id.isEmpty()) {
            throw new IllegalArgumentException("Ship hull missing id");
        }
        if (slots == null || slots.high < 0 || slots.mid < 0 || slots.low < 0 || slots.rig < 0) {
            throw new IllegalArgumentException("Ship " + id + " has invalid slots");
        }
        HullClass.from(hullClass);
        if (powergrid < 0 || cpu < 0 || capacitor < 0 || maxVelocity <= 0 || mass <= 0) {
            throw new IllegalArgumentException("Ship " + id + " has invalid core stats");
        }
    }
}

