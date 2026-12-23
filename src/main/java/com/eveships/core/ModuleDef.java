package com.eveships.core;

import java.util.HashMap;
import java.util.Map;

/**
 * Data-driven module definition, following EVE Online's module statistics:
 * fitting cost (powergrid, CPU), capacitor use per cycle, cycle time and a set
 * of free-form attributes that the fitting calculator interprets by group.
 * Loaded from data/eveships/modules/&lt;id&gt;.json.
 */
public class ModuleDef {
    public String id = "";
    public String name = "";
    public String category = "HIGH";
    public String group = "TURRET";
    public double powergrid;
    public double cpu;
    public double capacitorUse;
    public double cycleTime = 1.0;
    public Map<String, Double> attributes = new HashMap<>();

    public ModuleCategory category() {
        return ModuleCategory.from(category);
    }

    public ModuleGroup group() {
        return ModuleGroup.from(group);
    }

    public double attr(String key) {
        Double v = attributes.get(key);
        return v == null ? 0.0 : v;
    }

    /** Total damage of one volley, summed over the four damage types. */
    public double volleyDamage() {
        return attr("damageEm") + attr("damageThermal") + attr("damageKinetic") + attr("damageExplosive");
    }

    public void validate() {
        if (id == null || id.isEmpty()) {
            throw new IllegalArgumentException("Module missing id");
        }
        ModuleCategory.from(category);
        ModuleGroup.from(group);
        if (cycleTime < 0) {
            throw new IllegalArgumentException("Module " + id + " has negative cycleTime");
        }
    }
}
