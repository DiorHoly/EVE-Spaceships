package com.eveships.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * A lit cynosural field (诱导力场 / 诱导信标).
 *
 * A ship running a Cynosural Field Generator lights this beacon at its position;
 * it burns for {@link #LIFETIME_TICKS} (120 s) and capital ships can jump their
 * jump drive to it while it is up.
 */
public class CynoFieldEntity extends Entity {
    public static final int LIFETIME_TICKS = 2400; // 120 s

    private int life = LIFETIME_TICKS;
    private UUID ownerUuid = new UUID(0L, 0L);
    private String ownerName = "";

    public CynoFieldEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    /** Lights the beacon at the owner's position (server). */
    public void light(@Nullable Entity owner, int ticks) {
        this.life = ticks;
        if (owner != null) {
            this.ownerUuid = owner.getUUID();
            this.ownerName = owner.getName().getString();
            this.moveTo(owner.getX(), owner.getY(), owner.getZ(), 0.0f, 0.0f);
        }
        this.setDeltaMovement(0.0, 0.0, 0.0);
    }

    public int life() {
        return this.life;
    }

    public UUID ownerUuid() {
        return this.ownerUuid;
    }

    public String ownerName() {
        return ownerName;
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            if (this.random.nextInt(2) == 0) {
                this.level().addParticle(ParticleTypes.END_ROD,
                        this.getX() + (this.random.nextDouble() - 0.5) * 3.0,
                        this.getY() + this.random.nextDouble() * 8.0,
                        this.getZ() + (this.random.nextDouble() - 0.5) * 3.0,
                        0.0, 0.04, 0.0);
            }
            return;
        }
        if (--this.life <= 0) {
            this.discard();
            return;
        }
        if (this.life == LIFETIME_TICKS - 1) {
            this.level().playSound(null, this.blockPosition(), SoundEvents.BEACON_ACTIVATE,
                    SoundSource.BLOCKS, 2.0f, 1.0f);
        }
        if (this.life % 20 == 0) {
            ServerLevel sl = (ServerLevel) this.level();
            sl.sendParticles(ParticleTypes.PORTAL, this.getX(), this.getY() + 1.0, this.getZ(),
                    16, 1.6, 1.6, 1.6, 0.05);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.life = tag.getInt("Life");
        if (tag.hasUUID("Owner")) {
            this.ownerUuid = tag.getUUID("Owner");
        }
        this.ownerName = tag.getString("OwnerName");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Life", this.life);
        tag.putUUID("Owner", this.ownerUuid);
        tag.putString("OwnerName", this.ownerName);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }
}
