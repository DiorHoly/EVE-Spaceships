package com.eveships.core;

import net.minecraft.network.FriendlyByteBuf;

/**
 * The derived statistics of a fitted ship, computed by FittingCalculator.
 * Mirrors the numbers an EVE Online fitting window shows: fitting usage,
 * tank, DPS, speed, signature, capacitor.
 */
public class FittingStats {
    public double pgUsed;
    public double pgCapacity;
    public double cpuUsed;
    public double cpuCapacity;
    public double shieldHP;
    public double armorHP;
    public double hullHP;
    public double ehp;
    public double dps;
    public double alpha;
    public double repairPerSec;
    /** Number of drones/fighters the fitted bays can deploy (0 = no drone bay). */
    public double droneCount;
    /** Summed DPS of all deployed drones/fighters. */
    public double droneDps;
    public double maxSpeed;
    /** Speed without an active propulsion module (afterburner / microwarpdrive). */
    public double baseMaxSpeed;
    public double signatureRadius;
    public double mass;
    public double alignTime;
    public double capacitor;
    public double capacitorRechargeTime;
    public double capUsePerSec;
    public double peakCapRecharge;
    public double shieldEmResist, shieldThermalResist, shieldKineticResist, shieldExplosiveResist;
    public double armorEmResist, armorThermalResist, armorKineticResist, armorExplosiveResist;
    public double hullEmResist, hullThermalResist, hullKineticResist, hullExplosiveResist;
    public boolean fitValid;

    public double pgUsePct() {
        return pgCapacity <= 0 ? 0 : pgUsed / pgCapacity * 100.0;
    }

    public double cpuUsePct() {
        return cpuCapacity <= 0 ? 0 : cpuUsed / cpuCapacity * 100.0;
    }

    public boolean capStable() {
        return capUsePerSec <= peakCapRecharge;
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeDouble(pgUsed);
        buf.writeDouble(pgCapacity);
        buf.writeDouble(cpuUsed);
        buf.writeDouble(cpuCapacity);
        buf.writeDouble(shieldHP);
        buf.writeDouble(armorHP);
        buf.writeDouble(hullHP);
        buf.writeDouble(ehp);
        buf.writeDouble(dps);
        buf.writeDouble(alpha);
        buf.writeDouble(repairPerSec);
        buf.writeDouble(droneCount);
        buf.writeDouble(droneDps);
        buf.writeDouble(maxSpeed);
        buf.writeDouble(baseMaxSpeed);
        buf.writeDouble(signatureRadius);
        buf.writeDouble(mass);
        buf.writeDouble(alignTime);
        buf.writeDouble(capacitor);
        buf.writeDouble(capacitorRechargeTime);
        buf.writeDouble(capUsePerSec);
        buf.writeDouble(peakCapRecharge);
        buf.writeDouble(shieldEmResist);
        buf.writeDouble(shieldThermalResist);
        buf.writeDouble(shieldKineticResist);
        buf.writeDouble(shieldExplosiveResist);
        buf.writeDouble(armorEmResist);
        buf.writeDouble(armorThermalResist);
        buf.writeDouble(armorKineticResist);
        buf.writeDouble(armorExplosiveResist);
        buf.writeDouble(hullEmResist);
        buf.writeDouble(hullThermalResist);
        buf.writeDouble(hullKineticResist);
        buf.writeDouble(hullExplosiveResist);
        buf.writeBoolean(fitValid);
    }

    public static FittingStats read(FriendlyByteBuf buf) {
        FittingStats s = new FittingStats();
        s.pgUsed = buf.readDouble();
        s.pgCapacity = buf.readDouble();
        s.cpuUsed = buf.readDouble();
        s.cpuCapacity = buf.readDouble();
        s.shieldHP = buf.readDouble();
        s.armorHP = buf.readDouble();
        s.hullHP = buf.readDouble();
        s.ehp = buf.readDouble();
        s.dps = buf.readDouble();
        s.alpha = buf.readDouble();
        s.repairPerSec = buf.readDouble();
        s.droneCount = buf.readDouble();
        s.droneDps = buf.readDouble();
        s.maxSpeed = buf.readDouble();
        s.baseMaxSpeed = buf.readDouble();
        s.signatureRadius = buf.readDouble();
        s.mass = buf.readDouble();
        s.alignTime = buf.readDouble();
        s.capacitor = buf.readDouble();
        s.capacitorRechargeTime = buf.readDouble();
        s.capUsePerSec = buf.readDouble();
        s.peakCapRecharge = buf.readDouble();
        s.shieldEmResist = buf.readDouble();
        s.shieldThermalResist = buf.readDouble();
        s.shieldKineticResist = buf.readDouble();
        s.shieldExplosiveResist = buf.readDouble();
        s.armorEmResist = buf.readDouble();
        s.armorThermalResist = buf.readDouble();
        s.armorKineticResist = buf.readDouble();
        s.armorExplosiveResist = buf.readDouble();
        s.hullEmResist = buf.readDouble();
        s.hullThermalResist = buf.readDouble();
        s.hullKineticResist = buf.readDouble();
        s.hullExplosiveResist = buf.readDouble();
        s.fitValid = buf.readBoolean();
        return s;
    }

    public double shieldResistAt(int type) {
        switch (type) {
            case 0: return shieldEmResist;
            case 1: return shieldThermalResist;
            case 2: return shieldKineticResist;
            default: return shieldExplosiveResist;
        }
    }

    public double armorResistAt(int type) {
        switch (type) {
            case 0: return armorEmResist;
            case 1: return armorThermalResist;
            case 2: return armorKineticResist;
            default: return armorExplosiveResist;
        }
    }

    public double hullResistAt(int type) {
        switch (type) {
            case 0: return hullEmResist;
            case 1: return hullThermalResist;
            case 2: return hullKineticResist;
            default: return hullExplosiveResist;
        }
    }
}
