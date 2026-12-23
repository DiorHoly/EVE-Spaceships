package com.eveships.entity;

import com.eveships.EveShipsMod;
import com.eveships.config.EveConfig;
import com.eveships.core.ModuleDef;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * A deployed combat drone (kind 0) or fighter (kind 1), launched from a ship's drone /
 * fighter bay module. EVE-mobile style controls: the pilot only presses one key
 * (U: launch / recall) and the wings handle the rest themselves:
 *   1. engage the ship's locked target (V) if there is one,
 *   2. otherwise use the fire control's automatic target selection (AUTO_HOSTILE / AUTO_ALL),
 *   3. otherwise orbit / escort the owner and wait for a target.
 * They fly out, orbit the target at their weapon range and fire on the module's cycle
 * time (tracer particles + the module's four damage types). Recalling the wings, warping,
 * dismounting or losing the ship makes them disappear.
 */
public class DroneEntity extends Entity {
    private static final EntityDataAccessor<Integer> DATA_KIND =
            SynchedEntityData.defineId(DroneEntity.class, EntityDataSerializers.INT);

    public static final int KIND_DRONE = 0;
    public static final int KIND_FIGHTER = 1;

    private UUID ownerUUID = new UUID(0L, 0L);
    private double dmgEm, dmgTh, dmgKn, dmgEx;
    private int cycleTicks = 40;
    private double attackRange = 30.0;
    private double speed = 0.5;
    private double orbitAngle;
    private double orbitHeight;
    private int fireTimer;

    // Client-only partial-tick interpolation (MC 1.20.1 does not interpolate tracked entities).
    private float clientPrevXRot;
    private float clientPrevYRot;
    private double clientPrevX;
    private double clientPrevY;
    private double clientPrevZ;
    private boolean clientInterpInit;

    public DroneEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
        this.setInvulnerable(true);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_KIND, KIND_DRONE);
    }

    public int kind() {
        return this.entityData.get(DATA_KIND);
    }

    public boolean isFighter() {
        return this.kind() == KIND_FIGHTER;
    }

    public boolean isOwnedBy(Entity e) {
        return e != null && this.ownerUUID.equals(e.getUUID());
    }

    /** Server: initialise from the bay module and place the unit next to the owner. */
    public void setup(ShipEntity owner, boolean fighter, ModuleDef bay, int index) {
        this.ownerUUID = owner.getUUID();
        this.entityData.set(DATA_KIND, fighter ? KIND_FIGHTER : KIND_DRONE);
        this.dmgEm = bay.attr("droneDamageEm");
        this.dmgTh = bay.attr("droneDamageThermal");
        this.dmgKn = bay.attr("droneDamageKinetic");
        this.dmgEx = bay.attr("droneDamageExplosive");
        this.cycleTicks = Math.max(2, (int) Math.round(bay.attr("droneCycleTime") * 20.0));
        this.attackRange = Math.max(4.0, bay.attr("droneRange") * EveShipsMod.distanceScale());
        this.speed = Math.max(0.15, bay.attr("droneSpeed") * EveShipsMod.distanceScale());
        this.orbitAngle = index * 2.399 + this.random.nextDouble() * 0.4; // golden-angle spread
        this.orbitHeight = (index % 2 == 0 ? 1.5 : 3.0) + (fighter ? 2.0 : 0.0);
        this.fireTimer = 5 + index * 7;

        Vec3 c = owner.position();
        double sr = Math.max(3.0, owner.getBbWidth() * 0.55);
        Vec3 spawn = c.add(Math.cos(this.orbitAngle) * sr, owner.getBbHeight() * 0.5 + this.orbitHeight,
                Math.sin(this.orbitAngle) * sr);
        this.moveTo(spawn.x, spawn.y, spawn.z, owner.getYRot(), 0.0f);
        this.setDeltaMovement(Vec3.ZERO);
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
    }

    @Nullable
    private ShipEntity ownerShip() {
        if (this.level() instanceof ServerLevel sl) {
            Entity e = sl.getEntity(this.ownerUUID);
            if (e instanceof ShipEntity ship) {
                return ship;
            }
        }
        return null;
    }

    @Override
    public void tick() {
        float tickXRot = this.getXRot();
        float tickYRot = this.getYRot();
        double tickX = this.getX();
        double tickY = this.getY();
        double tickZ = this.getZ();
        super.tick();
        if (this.level().isClientSide) {
            if (this.clientInterpInit) {
                this.xRotO = this.clientPrevXRot;
                this.yRotO = this.clientPrevYRot;
                this.xOld = this.clientPrevX;
                this.yOld = this.clientPrevY;
                this.zOld = this.clientPrevZ;
            }
            this.clientPrevXRot = tickXRot;
            this.clientPrevYRot = tickYRot;
            this.clientPrevX = tickX;
            this.clientPrevY = tickY;
            this.clientPrevZ = tickZ;
            this.clientInterpInit = true;
            return;
        }

        ShipEntity owner = this.ownerShip();
        if (owner == null || owner.isRemoved() || !owner.dronesDeployed()
                || owner.warpState() != ShipEntity.WarpState.NONE) {
            this.discard(); // recalled, warping, dismounted or the ship is gone
            return;
        }

        Entity target = owner.droneTarget();
        Vec3 pos = this.position();
        Vec3 goal;
        boolean inRange = false;
        boolean hasTarget = target != null && target.isAlive() && !target.isRemoved();
        if (hasTarget) {
            Vec3 tcenter = target instanceof ShipEntity ? target.position()
                    : target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
            double dist = pos.distanceTo(tcenter);
            inRange = dist <= this.attackRange;
            if (inRange) {
                // orbit the target at weapon range
                this.orbitAngle += 0.05;
                double r = Math.max(3.0, this.attackRange * 0.55);
                goal = tcenter.add(Math.cos(this.orbitAngle) * r,
                        Math.sin(this.orbitAngle * 0.7) * 2.0 + 1.0, Math.sin(this.orbitAngle) * r);
            } else {
                goal = tcenter;
            }
        } else {
            // idle: escort the owner in a slow orbit
            this.orbitAngle += 0.025;
            double r = Math.max(this.isFighter() ? 12.0 : 6.0, owner.getBbWidth() * 0.9);
            goal = owner.position().add(0.0, owner.getBbHeight() * 0.55 + this.orbitHeight, 0.0)
                    .add(Math.cos(this.orbitAngle) * r, 0.0, Math.sin(this.orbitAngle) * r);
        }

        Vec3 delta = goal.subtract(pos);
        double dlen = delta.length();
        if (dlen > 0.02) {
            double stepLen = Math.min(this.speed, dlen);
            Vec3 step = delta.scale(stepLen / dlen);
            this.setPos(pos.x + step.x, pos.y + step.y, pos.z + step.z);
            float yaw = (float) -Math.toDegrees(Math.atan2(step.x, step.z));
            float pitch = (float) Math.toDegrees(Math.asin(-step.y / Math.max(1.0E-6, stepLen)));
            this.setYRot(yaw);
            this.setXRot(pitch);
            this.yRotO = yaw;
            this.xRotO = pitch;
        }

        if (this.fireTimer > 0) {
            this.fireTimer--;
        }
        if (hasTarget && inRange && this.fireTimer <= 0) {
            this.fireTimer = this.cycleTicks;
            this.fireAt(target);
        }
    }

    private void fireAt(Entity target) {
        Vec3 from = this.position().add(0.0, this.getBbHeight() * 0.5, 0.0);
        Vec3 to = target.getEyePosition();
        if (this.level() instanceof ServerLevel sl) {
            Vec3 d = to.subtract(from);
            double len = Math.max(0.5, d.length());
            Vec3 step = d.scale(1.0 / len);
            for (double l = 0; l < len; l += 0.8) {
                Vec3 p = from.add(step.scale(l));
                sl.sendParticles(this.isFighter() ? ParticleTypes.FLAME : ParticleTypes.ELECTRIC_SPARK,
                        p.x, p.y, p.z, 1, 0.01, 0.01, 0.01, 0.0);
            }
            sl.sendParticles(ParticleTypes.CRIT, to.x, to.y, to.z, 4, 0.25, 0.25, 0.25, 0.1);
        }
        double scale = EveConfig.DAMAGE_SCALE.get();
        if (target instanceof ShipEntity ship) {
            ship.applyDamage(this.dmgEm * scale, this.dmgTh * scale, this.dmgKn * scale, this.dmgEx * scale);
        } else if (target instanceof LivingEntity le) {
            le.hurt(this.level().damageSources().generic(),
                    (float) ((this.dmgEm + this.dmgTh + this.dmgKn + this.dmgEx) * scale));
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.ownerUUID = tag.getUUID("Owner");
        this.entityData.set(DATA_KIND, tag.getInt("Kind"));
        this.dmgEm = tag.getDouble("DmgEm");
        this.dmgTh = tag.getDouble("DmgTh");
        this.dmgKn = tag.getDouble("DmgKn");
        this.dmgEx = tag.getDouble("DmgEx");
        this.cycleTicks = tag.getInt("Cycle");
        this.attackRange = tag.getDouble("Range");
        this.speed = tag.getDouble("Speed");
        this.orbitAngle = tag.getDouble("Orbit");
        this.orbitHeight = tag.getDouble("OrbitH");
        this.fireTimer = tag.getInt("Fire");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putUUID("Owner", this.ownerUUID);
        tag.putInt("Kind", this.kind());
        tag.putDouble("DmgEm", this.dmgEm);
        tag.putDouble("DmgTh", this.dmgTh);
        tag.putDouble("DmgKn", this.dmgKn);
        tag.putDouble("DmgEx", this.dmgEx);
        tag.putInt("Cycle", this.cycleTicks);
        tag.putDouble("Range", this.attackRange);
        tag.putDouble("Speed", this.speed);
        tag.putDouble("Orbit", this.orbitAngle);
        tag.putDouble("OrbitH", this.orbitHeight);
        tag.putInt("Fire", this.fireTimer);
    }
}
