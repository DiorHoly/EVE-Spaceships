package com.eveships.entity;

import com.eveships.core.ModuleDef;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * A dumb-fire EVE style missile: flies straight, explodes on contact with a
 * block or entity, and splashes its four damage types onto nearby ships with
 * distance falloff.
 */
public class MissileEntity extends Entity {
    private double dmgEm, dmgTh, dmgKn, dmgEx;
    private double scale = 1.0;
    private int life;
    private UUID owner = new UUID(0, 0);
    private double explosionRadius = 3.0;

    public MissileEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData() {
    }

    public void launch(Vec3 pos, Vec3 dir, double speed, ModuleDef launcher, UUID owner, double scale) {
        this.moveTo(pos.x, pos.y, pos.z, 0.0f, 0.0f);
        Vec3 d = dir.normalize();
        this.setDeltaMovement(d.scale(speed));
        this.setYRot((float) -Math.toDegrees(Math.atan2(d.x, d.z)));
        this.setXRot((float) Math.toDegrees(Math.asin(-d.y)));
        this.yRotO = getYRot();
        this.xRotO = getXRot();
        this.owner = owner;
        this.dmgEm = launcher.attr("damageEm");
        this.dmgTh = launcher.attr("damageThermal");
        this.dmgKn = launcher.attr("damageKinetic");
        this.dmgEx = launcher.attr("damageExplosive");
        this.scale = scale;
        this.life = (int) Math.ceil(Math.max(0.5, launcher.attr("flightTime")) * 20.0);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            if (this.random.nextInt(2) == 0) {
                this.level().addParticle(ParticleTypes.FLAME, getX(), getY(), getZ(), 0.0, 0.0, 0.0);
                this.level().addParticle(ParticleTypes.SMOKE, getX(), getY(), getZ(), 0.0, 0.0, 0.0);
            }
            return;
        }
        if (--this.life <= 0) {
            explode(null);
            return;
        }
        this.move(MoverType.SELF, this.getDeltaMovement());
        if (this.horizontalCollision || this.verticalCollision || this.isInWall()) {
            explode(null);
            return;
        }
        AABB bb = this.getBoundingBox().inflate(0.5);
        for (Entity e : this.level().getEntities(this, bb, e -> e.isPickable()
                && !e.getUUID().equals(this.owner)
                && !(e.getVehicle() instanceof ShipEntity))) {
            explode(e);
            return;
        }
    }

    private void explode(@Nullable Entity directHit) {
        if (this.level().isClientSide) {
            return;
        }
        for (Entity e : this.level().getEntities(this, this.getBoundingBox().inflate(this.explosionRadius),
                e -> e != this && e.isPickable() && !e.getUUID().equals(this.owner)
                        && !(e.getVehicle() instanceof ShipEntity))) {
            double dist = Math.max(0.5, e.distanceTo(this));
            double falloff = e == directHit ? 1.0 : Math.max(0.25, 1.0 - dist / (this.explosionRadius * 2.0));
            applyTo(e, falloff * this.scale);
        }
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 8, 0.8, 0.8, 0.8, 0.1);
            sl.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 20, 0.6, 0.6, 0.6, 0.05);
        }
        this.level().playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL, 1.2f, 1.1f);
        this.discard();
    }

    private void applyTo(Entity e, double mult) {
        if (e instanceof ShipEntity ship) {
            ship.applyDamage(this.dmgEm * mult, this.dmgTh * mult, this.dmgKn * mult, this.dmgEx * mult);
        } else if (e instanceof LivingEntity le) {
            le.hurt(this.level().damageSources().generic(),
                    (float) ((this.dmgEm + this.dmgTh + this.dmgKn + this.dmgEx) * mult));
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.dmgEm = tag.getDouble("DmgEm");
        this.dmgTh = tag.getDouble("DmgTh");
        this.dmgKn = tag.getDouble("DmgKn");
        this.dmgEx = tag.getDouble("DmgEx");
        this.scale = tag.getDouble("Scale");
        this.life = tag.getInt("Life");
        this.explosionRadius = tag.getDouble("Radius");
        this.owner = tag.getUUID("Owner");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putDouble("DmgEm", this.dmgEm);
        tag.putDouble("DmgTh", this.dmgTh);
        tag.putDouble("DmgKn", this.dmgKn);
        tag.putDouble("DmgEx", this.dmgEx);
        tag.putDouble("Scale", this.scale);
        tag.putInt("Life", this.life);
        tag.putDouble("Radius", this.explosionRadius);
        tag.putUUID("Owner", this.owner);
    }
}
