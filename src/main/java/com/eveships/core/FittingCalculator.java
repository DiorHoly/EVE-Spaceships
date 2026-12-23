package com.eveships.core;

/**
 * Computes EVE Online style derived statistics from a hull plus its fitted
 * modules. Resists stack additively and cap at 90% for simplicity (no
 * stacking penalties yet).
 */
public final class FittingCalculator {
    private FittingCalculator() {
    }

    public static FittingStats compute(Fitting fitting) {
        ShipHull h = fitting.hull();
        FittingStats s = new FittingStats();

        double shieldFlat = 0, armorFlat = 0, hullFlat = 0;
        double shieldPct = 0, armorPct = 0, hullPct = 0;
        double speedMult = 1, sigMult = 1, massAdd = 0, agilityPct = 0, speedPct = 0;
        double capRechargePct = 0, capFlat = 0, pgPct = 0, cpuPct = 0;
        double shieldEm = 0, shieldTh = 0, shieldKn = 0, shieldEx = 0;
        double armorEm = 0, armorTh = 0, armorKn = 0, armorEx = 0;
        double hullEm = 0, hullTh = 0, hullKn = 0, hullEx = 0;
        double dps = 0, alpha = 0, rep = 0, capUse = 0;
        // weapon-family damage pools + weapon-upgrade bonuses (damage mods)
        double hybridDps = 0, energyDps = 0, projDps = 0, missileDps = 0;
        double hybridAlpha = 0, energyAlpha = 0, projAlpha = 0, missileAlpha = 0;
        double hybridDmg = 0, energyDmg = 0, projDmg = 0, missileDmg = 0;
        double hybridRof = 0, energyRof = 0, projRof = 0, missileRof = 0;

        for (ModuleDef m : fitting.modules()) {
            if (m == null) {
                continue;
            }
            s.pgUsed += m.powergrid;
            s.cpuUsed += m.cpu;
            capUse += m.cycleTime > 0 ? m.capacitorUse / m.cycleTime : 0.0;

            switch (m.group()) {
                case TURRET:
                case MISSILE_LAUNCHER: {
                    double volley = m.volleyDamage();
                    double d = volley / Math.max(m.cycleTime, 1.0);
                    if (m.group() == ModuleGroup.MISSILE_LAUNCHER) {
                        missileDps += d; missileAlpha += volley;
                    } else if (m.attr("damageEm") > 0) {
                        energyDps += d; energyAlpha += volley;
                    } else if (m.attr("damageExplosive") > 0) {
                        projDps += d; projAlpha += volley;
                    } else {
                        hybridDps += d; hybridAlpha += volley;
                    }
                    break;
                }
                case DAMAGE_MOD: {
                    // weapon upgrades: MFS=hybrid, Heat Sink=energy, Gyro=projectile, BCS=missiles
                    double db = m.attr("damageBonusPct");
                    double rf = m.attr("rofBonusPct");
                    if (m.id.startsWith("magnetic_field_stabilizer")) {
                        hybridDmg += db; hybridRof += rf;
                    } else if (m.id.startsWith("heat_sink")) {
                        energyDmg += db; energyRof += rf;
                    } else if (m.id.startsWith("gyrostabilizer")) {
                        projDmg += db; projRof += rf;
                    } else if (m.id.startsWith("ballistic_control_system")) {
                        missileDmg += db; missileRof += rf;
                    }
                    break;
                }
                case SHIELD_BOOSTER:
                    rep += m.attr("shieldBoostPerCycle") / Math.max(m.cycleTime, 1.0);
                    break;
                case ARMOR_REPAIRER:
                    rep += m.attr("armorRepairPerCycle") / Math.max(m.cycleTime, 1.0);
                    break;
                case SHIELD_EXTENDER:
                    shieldFlat += m.attr("shieldHPBonus");
                    massAdd += m.attr("massAddition");
                    break;
                case ARMOR_PLATE:
                    armorFlat += m.attr("armorHPBonus");
                    massAdd += m.attr("massAddition");
                    break;
                case PROPULSION:
                    speedMult = Math.max(speedMult, m.attr("speedMultiplier"));
                    sigMult = Math.max(sigMult, m.attr("signatureMultiplier"));
                    massAdd += m.attr("massAddition");
                    break;
                case ENGINEERING:
                    capRechargePct += m.attr("capacitorRechargeBonus");
                    capFlat += m.attr("capacitorBonus");
                    agilityPct += m.attr("agilityBonus");
                    massAdd += m.attr("massAddition");
                    speedPct += m.attr("velocityBonus");
                    // reactor control / co-processor / reinforced bulkheads
                    pgPct += m.attr("powergridPct");
                    cpuPct += m.attr("cpuPct");
                    hullPct += m.attr("hullHPPct");
                    break;
                case DAMAGE_CONTROL: {
                    double all = m.attr("resistAllBonus");
                    shieldEm += all; shieldTh += all; shieldKn += all; shieldEx += all;
                    armorEm += all; armorTh += all; armorKn += all; armorEx += all;
                    hullEm += all; hullTh += all; hullKn += all; hullEx += all;
                    break;
                }
                case RIG:
                    shieldPct += m.attr("shieldHPPct");
                    armorPct += m.attr("armorHPPct");
                    hullPct += m.attr("hullHPPct");
                    pgPct += m.attr("powergridPct");
                    cpuPct += m.attr("cpuPct");
                    speedPct += m.attr("speedPct");
                    capRechargePct += m.attr("capacitorRechargePct");
                    shieldEm += m.attr("shieldEmResist");
                    shieldTh += m.attr("shieldThermalResist");
                    shieldKn += m.attr("shieldKineticResist");
                    shieldEx += m.attr("shieldExplosiveResist");
                    armorEm += m.attr("armorEmResist");
                    armorTh += m.attr("armorThermalResist");
                    armorKn += m.attr("armorKineticResist");
                    armorEx += m.attr("armorExplosiveResist");
                    break;
                case ELECTRONIC_WARFARE:
                    break;
                case HARDENER: {
                    double em = m.attr("resistEmBonus");
                    double th = m.attr("resistThermalBonus");
                    double kn = m.attr("resistKineticBonus");
                    double ex = m.attr("resistExplosiveBonus");
                    shieldEm += em; shieldTh += th; shieldKn += kn; shieldEx += ex;
                    armorEm += em; armorTh += th; armorKn += kn; armorEx += ex;
                    hullEm += em; hullTh += th; hullKn += kn; hullEx += ex;
                    break;
                }
                case DRONE:
                case FIGHTER: {
                    double count = m.attr("droneCount");
                    double volley = m.attr("droneDamageEm") + m.attr("droneDamageThermal")
                            + m.attr("droneDamageKinetic") + m.attr("droneDamageExplosive");
                    double interval = Math.max(0.5, m.attr("droneCycleTime"));
                    s.droneCount += count;
                    s.droneDps += count * volley / interval;
                    break;
                }
                case CYNO:
                    // beacon module: no passive fitting effect
                    break;
            }
        }

        // combine the weapon-family pools, applying the fitted weapon-upgrade bonuses
        dps = hybridDps * (1 + hybridDmg / 100.0) / (1 - hybridRof / 100.0)
                + energyDps * (1 + energyDmg / 100.0) / (1 - energyRof / 100.0)
                + projDps * (1 + projDmg / 100.0) / (1 - projRof / 100.0)
                + missileDps * (1 + missileDmg / 100.0) / (1 - missileRof / 100.0);
        alpha = hybridAlpha * (1 + hybridDmg / 100.0)
                + energyAlpha * (1 + energyDmg / 100.0)
                + projAlpha * (1 + projDmg / 100.0)
                + missileAlpha * (1 + missileDmg / 100.0);

        s.shieldHP = h.shieldHP * (1 + shieldPct / 100.0) + shieldFlat;
        s.armorHP = h.armorHP * (1 + armorPct / 100.0) + armorFlat;
        s.hullHP = h.hullHP * (1 + hullPct / 100.0);

        ShipHull.Resists shieldR = h.shieldResists.plus(shieldEm, shieldTh, shieldKn, shieldEx);
        ShipHull.Resists armorR = h.armorResists.plus(armorEm, armorTh, armorKn, armorEx);
        ShipHull.Resists hullR = new ShipHull.Resists().plus(hullEm, hullTh, hullKn, hullEx);

        s.shieldEmResist = shieldR.em;
        s.shieldThermalResist = shieldR.thermal;
        s.shieldKineticResist = shieldR.kinetic;
        s.shieldExplosiveResist = shieldR.explosive;
        s.armorEmResist = armorR.em;
        s.armorThermalResist = armorR.thermal;
        s.armorKineticResist = armorR.kinetic;
        s.armorExplosiveResist = armorR.explosive;
        s.hullEmResist = hullR.em;
        s.hullThermalResist = hullR.thermal;
        s.hullKineticResist = hullR.kinetic;
        s.hullExplosiveResist = hullR.explosive;

        s.ehp = s.shieldHP / (1 - shieldR.average() / 100.0)
                + s.armorHP / (1 - armorR.average() / 100.0)
                + s.hullHP / (1 - hullR.average() / 100.0);

        s.dps = dps;
        s.alpha = alpha;
        s.repairPerSec = rep;
        s.baseMaxSpeed = h.maxVelocity * (1 + speedPct / 100.0);
        s.maxSpeed = s.baseMaxSpeed * speedMult;
        s.signatureRadius = h.signatureRadius * sigMult;
        s.mass = h.mass + massAdd;
        double agility = h.agility * (1 + agilityPct / 100.0);
        s.alignTime = Math.log(2.0) * agility * s.mass / 1_000_000.0;

        s.capacitor = h.capacitor + capFlat;
        s.capacitorRechargeTime = Math.max(h.capacitorRechargeTime * 0.2,
                h.capacitorRechargeTime * (1 - capRechargePct / 100.0));
        s.capUsePerSec = capUse;
        s.peakCapRecharge = 2.5 * s.capacitor / s.capacitorRechargeTime;

        s.pgCapacity = h.powergrid * (1 + pgPct / 100.0);
        s.cpuCapacity = h.cpu * (1 + cpuPct / 100.0);
        s.fitValid = s.pgUsed <= s.pgCapacity && s.cpuUsed <= s.cpuCapacity;
        return s;
    }
}
