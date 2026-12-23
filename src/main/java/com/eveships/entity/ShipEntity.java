package com.eveships.entity;

import com.eveships.EveShipsMod;
import com.eveships.config.EveConfig;
import com.eveships.core.Fitting;
import com.eveships.core.FittingCalculator;
import com.eveships.core.HullClass;
import com.eveships.core.FittingStats;
import com.eveships.core.ModuleDef;
import com.eveships.core.ModuleGroup;
import com.eveships.core.ShipDatabase;
import com.eveships.core.ShipHull;
import com.eveships.init.ModEntities;
import com.eveships.init.ModItems;
import com.eveships.menu.FittingMenu;
import com.eveships.network.S2CShipStatePacket;
import com.eveships.network.S2CStatsPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * A pilotable spaceship. Movement is 6-DOF style; combat follows EVE Online
 * mechanics (shield/armor/hull layers with resistances, capacitor-driven
 * turrets and missiles) with four fire control modes (manual aim, auto attack
 * hostiles, auto attack all, locked target), and a waypoint autopilot.
 */
public class ShipEntity extends Entity implements IEntityAdditionalSpawnData {
    /** Maximum number of autopilot waypoints. */
    public static final int MAX_WAYPOINTS = 64;

    private static final EntityDataAccessor<String> DATA_HULL =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> DATA_SHIELD =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_ARMOR =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_HULL_HP =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_CAP =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.FLOAT);

    private Fitting fitting;
    private FittingStats stats;
    private double shieldHp;
    private double armorHp;
    private double hullHp;
    private double capacitor;
    private int[] cooldowns = new int[0];
    /** Which fitted modules are switched on (server authoritative). */
    private boolean[] moduleActive = new boolean[0];
    /** Client mirror of moduleActive, synced by S2CShipStatePacket. */
    private boolean[] clientModuleActive = new boolean[0];
    private boolean firing;
    private int webTicks;
    private int scramTicks;
    private int ewTimer;

    // Fire control (server authoritative)
    private FireMode fireMode = FireMode.MANUAL;
    @Nullable
    private Entity lockedTarget;

    // Autopilot (server authoritative)
    private final List<BlockPos> waypoints = new ArrayList<>();
    private int waypointIndex;
    private boolean autopilot;

    // Drones / fighters (server authoritative; deployed = wings are out)
    private boolean dronesDeployed;

    // Client mirrors, updated by S2CShipStatePacket
    private FireMode clientFireMode = FireMode.MANUAL;
    private int clientLockedTargetId = -1;
    private boolean clientAutopilot;
    private boolean clientDronesDeployed;
    private int clientWaypointIndex;
    private final List<BlockPos> clientWaypoints = new ArrayList<>();

    private int stateBroadcastTimer;

    /** Pilot holds the descend key (sprint/Ctrl) - synced from the client. */
    private boolean descendInput;
    /**
     * Third-person free-look mode: the mouse only rotates the camera, the ship keeps
     * its heading (the last look direction it was steering toward).
     */
    private boolean freeLook;
    /** The heading the ship is turning toward (updated from the pilot's look unless free-looking). */
    private float headingYaw;
    private float headingPitch;

    // Warp travel (server authoritative)
    private WarpState warpState = WarpState.NONE;
    /** Ticks left on the cynosural field this ship lit (server, 0 = none). */
    private int cynoTicks;
    @Nullable
    private CynoFieldEntity cynoField;
    /** Ticks until the capital jump drive can fire again. */
    private int jumpCooldown;
    @Nullable
    private Entity autoTargetCache;
    private int autoTargetCacheAge;
    private int warpTimer;
    @Nullable
    private BlockPos warpTarget;

    /** Client mirror of the warp state. */
    private WarpState clientWarpState = WarpState.NONE;

    // Client-only partial-tick interpolation. MC 1.20.1 does not interpolate tracked
    // entities: the server packet is applied in Minecraft.runAllTasks() BEFORE the tick,
    // and ClientLevel.tickNonPassenger() snapshots the already-updated values
    // (setOldPosAndRot) - so xRotO/yRotO/xOld would always equal the new value and the
    // renderer's Mth.lerp(partialTicks, xRotO, xRot) would be a constant. The hull then
    // visibly steps at 20 Hz while turning (worst on the pitch axis, where the inertia
    // makes every tick's change smaller than one 1.4-degree rotation packet step).
    // Remember the previous tick's values ourselves so the renderer interpolates again.
    private float clientPrevXRot;
    private float clientPrevYRot;
    private double clientPrevX;
    private double clientPrevY;
    private double clientPrevZ;
    private boolean clientInterpInit;

    public enum WarpState {
        NONE, ALIGNING, IN_FLIGHT
    }

    public void setFlightAux(boolean descend, boolean freeLook) {
        this.descendInput = descend;
        this.freeLook = freeLook;
    }

    /** Test hook / server API for the free-look mode. */
    public void setFreeLook(boolean freeLook) {
        this.freeLook = freeLook;
    }

    public ShipEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noCulling = true;
        this.setNoGravity(true);
        this.fitting = new Fitting(hull());
        this.stats = FittingCalculator.compute(this.fitting);
        this.resetToFullHealth();
    }

    // ---- hull & fitting -------------------------------------------------

    public String hullId() {
        return this.getEntityData().get(DATA_HULL);
    }

    public ShipHull hull() {
        ShipHull h = ShipDatabase.ship(hullId());
        if (h == null) {
            h = ShipDatabase.ships().iterator().next();
        }
        return h;
    }

    public void setHullId(String id) {
        this.getEntityData().set(DATA_HULL, id);
        this.fitting = new Fitting(hull());
        recomputeStats();
        this.resetToFullHealth();
        this.refreshDimensions();
    }

    public Fitting fitting() {
        return this.fitting;
    }

    public FittingStats stats() {
        return this.stats;
    }

    public void recomputeStats() {
        if (this.dronesDeployed) {
            this.recallDrones(); // the fitting changed while the wings are out: bring them home
        }
        this.stats = FittingCalculator.compute(this.fitting);
        this.moduleActive = new boolean[this.fitting.size()];
        this.clientModuleActive = new boolean[this.fitting.size()];
    }

    /** Client-side mirror updated by S2CStatsPacket. */
    public void setClientFittingAndStats(List<String> moduleIds, FittingStats stats) {
        this.fitting.fromIdList(moduleIds);
        this.stats = stats;
        if (this.clientModuleActive.length != this.fitting.size()) {
            this.clientModuleActive = new boolean[this.fitting.size()];
        }
    }

    // ---- active modules (EVE style per-slot activation) ------------------

    /** Groups whose modules must be switched on explicitly (active modules). */
    public static boolean isActivatable(ModuleDef m) {
        if (m == null) {
            return false;
        }
        switch (m.group()) {
            case SHIELD_BOOSTER:
            case ARMOR_REPAIRER:
            case PROPULSION:
            case ELECTRONIC_WARFARE:
            case CYNO:
            case SMARTBOMB:
                return true;
            default:
                return false;
        }
    }

    /** Slot indices of the activatable modules, in fitting-slot order. */
    public static List<Integer> activatableSlots(Fitting fitting) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < fitting.size(); i++) {
            if (isActivatable(fitting.get(i))) {
                out.add(i);
            }
        }
        return out;
    }

    public boolean isModuleActive(int slot) {
        boolean[] arr = this.level().isClientSide ? this.clientModuleActive : this.moduleActive;
        return slot >= 0 && slot < arr.length && arr[slot];
    }

    /** Server: toggle the index-th activatable module (0-based, in slot order). */
    public void toggleActivatableModule(int index) {
        if (this.level().isClientSide) {
            return;
        }
        List<Integer> slots = activatableSlots(this.fitting);
        if (index < 0 || index >= slots.size()) {
            return;
        }
        int slot = slots.get(index);
        if (this.moduleActive.length != this.fitting.size()) {
            this.moduleActive = new boolean[this.fitting.size()];
        }
        this.moduleActive[slot] = !this.moduleActive[slot];
        broadcastState();
    }

    /** Test hook: switch a module on/off by its fitting slot. */
    public void setModuleActiveForTest(int slot, boolean active) {
        if (slot < 0 || slot >= this.fitting.size()) {
            return;
        }
        if (this.moduleActive.length != this.fitting.size()) {
            this.moduleActive = new boolean[this.fitting.size()];
        }
        this.moduleActive[slot] = active;
    }

    public int activeMask() {
        int mask = 0;
        for (int i = 0; i < this.moduleActive.length && i < 32; i++) {
            if (this.moduleActive[i]) {
                mask |= 1 << i;
            }
        }
        return mask;
    }

    private void setClientActiveMask(int mask) {
        this.clientModuleActive = new boolean[this.fitting.size()];
        for (int i = 0; i < this.clientModuleActive.length && i < 32; i++) {
            this.clientModuleActive[i] = (mask & (1 << i)) != 0;
        }
    }

    /** Maximum speed taking an active propulsion module into account. */
    public double effectiveMaxSpeed() {
        boolean propActive = false;
        for (int i = 0; i < this.fitting.size(); i++) {
            ModuleDef m = this.fitting.get(i);
            if (m != null && m.group() == ModuleGroup.PROPULSION && this.moduleActive[i]) {
                propActive = true;
                break;
            }
        }
        return propActive ? this.stats.maxSpeed : this.stats.baseMaxSpeed;
    }

    public void resetToFullHealth() {
        this.shieldHp = this.stats.shieldHP;
        this.armorHp = this.stats.armorHP;
        this.hullHp = this.stats.hullHP;
        this.capacitor = this.stats.capacitor;
        syncHealth();
    }

    public double shieldHp() {
        return this.level().isClientSide ? getEntityData().get(DATA_SHIELD) : this.shieldHp;
    }

    public double armorHp() {
        return this.level().isClientSide ? getEntityData().get(DATA_ARMOR) : this.armorHp;
    }

    public double hullHp() {
        return this.level().isClientSide ? getEntityData().get(DATA_HULL_HP) : this.hullHp;
    }

    public double capacitor() {
        return this.level().isClientSide ? getEntityData().get(DATA_CAP) : this.capacitor;
    }

    private void syncHealth() {
        if (!this.level().isClientSide) {
            getEntityData().set(DATA_SHIELD, (float) this.shieldHp);
            getEntityData().set(DATA_ARMOR, (float) this.armorHp);
            getEntityData().set(DATA_HULL_HP, (float) this.hullHp);
            getEntityData().set(DATA_CAP, (float) this.capacitor);
        }
    }

    public void setFiring(boolean firing) {
        this.firing = firing;
    }

    /** Test-only hook to drain the capacitor. */
    public void setCapacitorForTest(double value) {
        this.capacitor = value;
        syncHealth();
    }

    // ---- fire control ---------------------------------------------------

    public FireMode fireMode() {
        return this.level().isClientSide ? this.clientFireMode : this.fireMode;
    }

    public void cycleFireMode() {
        this.fireMode = this.fireMode.next();
        if (this.fireMode != FireMode.TARGETED) {
            this.lockedTarget = null;
        }
        broadcastState();
    }

    public void lockTarget(int entityId) {
        if (entityId < 0) {
            this.lockedTarget = null;
        } else {
            Entity e = this.level().getEntity(entityId);
            if (e != null && !e.isRemoved() && e != this && !(e.getVehicle() instanceof ShipEntity)) {
                this.lockedTarget = e;
                this.fireMode = FireMode.TARGETED;
            } else {
                this.lockedTarget = null;
            }
        }
        broadcastState();
    }

    public int lockedTargetId() {
        return this.lockedTarget != null && !this.lockedTarget.isRemoved() ? this.lockedTarget.getId() : -1;
    }

    @Nullable
    public Entity getLockedTargetForTest() {
        return this.lockedTarget;
    }

    public void setFireModeForTest(FireMode mode) {
        this.fireMode = mode;
    }

    // ---- drones & fighters (EVE-mobile style: one button, autonomous wings) -------------

    /** Whether the fitted drone / fighter bays are currently deployed. */
    public boolean dronesDeployed() {
        return this.level().isClientSide ? this.clientDronesDeployed : this.dronesDeployed;
    }

    /** U key: launch every fitted drone/fighter bay, or recall the wings if they are already out. */
    public void toggleDrones() {
        if (this.level().isClientSide) {
            return;
        }
        if (this.dronesDeployed || !this.drones().isEmpty()) {
            this.recallDrones();
        } else {
            this.deployDrones();
        }
    }

    /** Server: spawn the wings of all fitted drone/fighter bay modules around the ship. */
    public void deployDrones() {
        if (this.level().isClientSide || !this.drones().isEmpty()) {
            return;
        }
        int spawned = 0;
        int index = 0;
        for (ModuleDef m : this.fitting.modules()) {
            if (m == null) {
                continue;
            }
            boolean fighter = m.group() == ModuleGroup.FIGHTER;
            if (!fighter && m.group() != ModuleGroup.DRONE) {
                continue;
            }
            int count = Math.max(0, (int) Math.round(m.attr("droneCount")));
            for (int i = 0; i < count; i++) {
                DroneEntity d = ModEntities.DRONE.get().create(this.level());
                if (d == null) {
                    continue;
                }
                d.setup(this, fighter, m, index++);
                this.level().addFreshEntity(d);
                spawned++;
            }
        }
        this.dronesDeployed = spawned > 0;
        broadcastState();
    }

    /** Server: recall (remove) every drone / fighter owned by this ship. */
    public void recallDrones() {
        if (this.level().isClientSide) {
            return;
        }
        for (DroneEntity d : this.drones()) {
            d.discard();
        }
        this.dronesDeployed = false;
        broadcastState();
    }

    /** All drone / fighter wings currently owned by this ship (server side). */
    public List<DroneEntity> drones() {
        if (this.level().isClientSide) {
            return List.of();
        }
        return this.level().getEntitiesOfClass(DroneEntity.class, this.getBoundingBox().inflate(160.0),
                d -> d.isOwnedBy(this));
    }

    /**
     * Target priority for the autonomous wings (the simplified EVE-mobile behaviour):
     * the locked target (V) first, otherwise the fire control's automatic pick when the
     * mode is AUTO_HOSTILE / AUTO_ALL. Manual / targeted modes without a lock -> idle.
     */
    @Nullable
    public Entity droneTarget() {
        Entity locked = this.lockedTarget;
        if (locked != null && !locked.isRemoved() && locked.isAlive()) {
            return locked;
        }
        if (this.fireMode == FireMode.AUTO_HOSTILE || this.fireMode == FireMode.AUTO_ALL) {
            return this.acquireTarget();
        }
        return null;
    }

    // ---- autopilot ------------------------------------------------------

    public void addWaypoint(BlockPos pos) {
        if (this.waypoints.size() >= MAX_WAYPOINTS) {
            return;
        }
        this.waypoints.add(pos.immutable());
        broadcastState();
    }

    public void clearWaypoints() {
        this.waypoints.clear();
        this.waypointIndex = 0;
        this.autopilot = false;
        this.warpState = WarpState.NONE;
        this.warpTarget = null;
        broadcastState();
    }

    /** Manually select the waypoint that autopilot and warp head for next. */
    public void selectWaypoint(int index) {
        if (index < 0 || index >= this.waypoints.size()) {
            return;
        }
        this.waypointIndex = index;
        broadcastState();
    }

    /** Remove one waypoint from the list (the player edits the route in the list screen). */
    public void removeWaypoint(int index) {
        if (index < 0 || index >= this.waypoints.size()) {
            return;
        }
        BlockPos removed = this.waypoints.remove(index);
        if (removed.equals(this.warpTarget)) {
            this.warpState = WarpState.NONE; // warping to a waypoint that was just deleted: abort
            this.warpTarget = null;
        }
        if (this.waypointIndex > index) {
            this.waypointIndex--;
        }
        if (this.waypointIndex >= this.waypoints.size()) {
            this.waypointIndex = Math.max(0, this.waypoints.size() - 1);
        }
        if (this.waypoints.isEmpty()) {
            this.waypointIndex = 0;
            this.autopilot = false;
        }
        broadcastState();
    }

    public void toggleAutopilot() {
        if (this.waypoints.isEmpty()) {
            return;
        }
        this.warpState = WarpState.NONE; // autopilot and warp are mutually exclusive
        this.autopilot = !this.autopilot;
        if (this.autopilot && this.waypointIndex >= this.waypoints.size()) {
            this.waypointIndex = 0;
        }
        broadcastState();
    }

    public boolean isAutopilot() {
        return this.level().isClientSide ? this.clientAutopilot : this.autopilot;
    }

    public List<BlockPos> waypoints() {
        return this.level().isClientSide ? this.clientWaypoints : this.waypoints;
    }

    public int waypointCount() {
        return waypoints().size();
    }

    public int waypointIndex() {
        return this.level().isClientSide ? this.clientWaypointIndex : this.waypointIndex;
    }

    /** EVE style warp: align for the ship's align time, then fly a straight, collision-free line. */
    public void startWarp() {
        if (this.scramTicks > 0) {
            return; // warp scrambled
        }
        if (this.warpState != WarpState.NONE || this.waypoints.isEmpty()) {
            return;
        }
        BlockPos wp = this.waypointIndex < this.waypoints.size()
                ? this.waypoints.get(this.waypointIndex) : this.waypoints.get(0);
        Vec3 target = new Vec3(wp.getX() + 0.5, wp.getY() + 1.0, wp.getZ() + 0.5);
        if (position().distanceTo(target) < EveConfig.WARP_MIN_DISTANCE.get() * EveShipsMod.distanceScale()) {
            return; // too close to warp
        }
        this.autopilot = false;
        this.warpTarget = wp;
        this.warpState = WarpState.ALIGNING;
        this.warpTimer = Math.max(20, (int) Math.ceil(this.stats.alignTime * 20.0));
        this.setDeltaMovement(Vec3.ZERO);
        broadcastState();
    }

    public WarpState warpState() {
        return this.level().isClientSide ? this.clientWarpState : this.warpState;
    }

    /** Stasis webifier: slows the ship while the effect lasts. */
    public void applyWeb(int ticks) {
        this.webTicks = Math.max(this.webTicks, ticks);
    }

    /** Warp scrambler/disruptor: prevents warping while the effect lasts. */
    public void applyScram(int ticks) {
        this.scramTicks = Math.max(this.scramTicks, ticks);
    }

    /** Server: energy neutralizer / nosferatu drains this ship's capacitor. */
    public void drainCapacitor(double amount) {
        if (amount <= 0) {
            return;
        }
        this.capacitor = Math.max(0.0, this.capacitor - amount);
        this.syncHealth();
    }

    public boolean isWebbed() {
        return this.webTicks > 0;
    }

    public boolean isScrammed() {
        return this.scramTicks > 0;
    }

    public void setClientState(FireMode mode, int lockedTargetId, boolean autopilot,
                               int waypointIndex, WarpState warpState, List<BlockPos> waypoints,
                               int activeMask, boolean dronesDeployed) {
        this.clientFireMode = mode;
        this.clientLockedTargetId = lockedTargetId;
        this.clientAutopilot = autopilot;
        this.clientDronesDeployed = dronesDeployed;
        this.clientWaypointIndex = waypointIndex;
        this.clientWarpState = warpState;
        this.clientWaypoints.clear();
        this.clientWaypoints.addAll(waypoints);
        this.setClientActiveMask(activeMask);
    }

    public int clientLockedTargetId() {
        return this.clientLockedTargetId;
    }

    private void broadcastState() {
        if (!this.level().isClientSide) {
            S2CShipStatePacket.sendToAll(this);
        }
    }

    // ---- lifecycle ------------------------------------------------------

    @Override
    protected void defineSynchedData() {
        this.getEntityData().define(DATA_HULL, "");
        this.getEntityData().define(DATA_SHIELD, 0.0f);
        this.getEntityData().define(DATA_ARMOR, 0.0f);
        this.getEntityData().define(DATA_HULL_HP, 0.0f);
        this.getEntityData().define(DATA_CAP, 0.0f);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        String hullId = tag.getString("HullId");
        if (!hullId.isEmpty()) {
            setHullId(hullId);
        }
        List<String> ids = new ArrayList<>();
        for (Tag t : tag.getList("Modules", Tag.TAG_STRING)) {
            ids.add(t.getAsString());
        }
        this.fitting.fromIdList(ids);
        recomputeStats();
        this.shieldHp = tag.getDouble("ShieldHp");
        this.armorHp = tag.getDouble("ArmorHp");
        this.hullHp = tag.getDouble("HullHp");
        this.capacitor = tag.getDouble("Capacitor");
        if (this.shieldHp <= 0 && this.armorHp <= 0 && this.hullHp <= 0) {
            resetToFullHealth();
        }
        this.fireMode = FireMode.valueOf(tag.getString("FireMode").isEmpty()
                ? "MANUAL" : tag.getString("FireMode"));
        this.waypoints.clear();
        for (long l : tag.getLongArray("Waypoints")) {
            this.waypoints.add(BlockPos.of(l));
        }
        this.waypointIndex = tag.getInt("WaypointIndex");
        this.autopilot = tag.getBoolean("Autopilot");
        int[] act = tag.getIntArray("ModuleActive");
        if (this.moduleActive.length != this.fitting.size()) {
            this.moduleActive = new boolean[this.fitting.size()];
        }
        for (int i = 0; i < act.length && i < this.moduleActive.length; i++) {
            this.moduleActive[i] = act[i] != 0;
        }
        syncHealth();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString("HullId", hullId());
        ListTag list = new ListTag();
        for (String id : this.fitting.toIdList()) {
            list.add(StringTag.valueOf(id));
        }
        tag.put("Modules", list);
        tag.putDouble("ShieldHp", this.shieldHp);
        tag.putDouble("ArmorHp", this.armorHp);
        tag.putDouble("HullHp", this.hullHp);
        tag.putDouble("Capacitor", this.capacitor);
        tag.putString("FireMode", this.fireMode.name());
        long[] wps = new long[this.waypoints.size()];
        for (int i = 0; i < wps.length; i++) {
            wps[i] = this.waypoints.get(i).asLong();
        }
        tag.putLongArray("Waypoints", wps);
        tag.putInt("WaypointIndex", this.waypointIndex);
        tag.putBoolean("Autopilot", this.autopilot);
        int[] act = new int[this.moduleActive.length];
        for (int i = 0; i < act.length; i++) {
            act[i] = this.moduleActive[i] ? 1 : 0;
        }
        tag.putIntArray("ModuleActive", act);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void writeSpawnData(net.minecraft.network.FriendlyByteBuf buf) {
        buf.writeUtf(hullId());
        this.fitting.write(buf);
        buf.writeDouble(this.shieldHp);
        buf.writeDouble(this.armorHp);
        buf.writeDouble(this.hullHp);
        buf.writeDouble(this.capacitor);
        buf.writeVarInt(this.fireMode.ordinal());
        buf.writeVarInt(this.waypoints.size());
        for (BlockPos pos : this.waypoints) {
            buf.writeBlockPos(pos);
        }
        buf.writeVarInt(this.waypointIndex);
        buf.writeBoolean(this.autopilot);
        buf.writeVarInt(this.activeMask());
    }

    @Override
    public void readSpawnData(net.minecraft.network.FriendlyByteBuf buf) {
        String hullId = buf.readUtf();
        if (!hullId.isEmpty()) {
            setHullId(hullId);
        }
        this.fitting.read(buf);
        recomputeStats();
        this.shieldHp = buf.readDouble();
        this.armorHp = buf.readDouble();
        this.hullHp = buf.readDouble();
        this.capacitor = buf.readDouble();
        this.clientFireMode = FireMode.values()[Math.min(buf.readVarInt(), FireMode.values().length - 1)];
        this.clientWaypoints.clear();
        int wpCount = buf.readVarInt();
        for (int i = 0; i < wpCount; i++) {
            this.clientWaypoints.add(buf.readBlockPos());
        }
        this.clientWaypointIndex = buf.readVarInt();
        this.clientAutopilot = buf.readBoolean();
        this.setClientActiveMask(buf.readVarInt());
        syncHealth();
    }

    // ---- movement & combat tick -----------------------------------------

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
        if (this.cooldowns.length != this.fitting.size()) {
            this.cooldowns = new int[this.fitting.size()];
        }
        if (this.moduleActive.length != this.fitting.size()) {
            this.moduleActive = new boolean[this.fitting.size()];
        }
        for (int i = 0; i < this.cooldowns.length; i++) {
            if (this.cooldowns[i] > 0) {
                this.cooldowns[i]--;
            }
        }

        // capacitor recharge (peak-rate linear approximation of the EVE curve)
        if (this.capacitor < this.stats.capacitor) {
            this.capacitor = Math.min(this.stats.capacitor,
                    this.capacitor + this.stats.peakCapRecharge / 20.0);
        }
        // EVE passive shield regeneration
        if (this.shieldHp < this.stats.shieldHP) {
            this.shieldHp = Math.min(this.stats.shieldHP,
                    this.shieldHp + this.stats.shieldHP / Math.max(1.0, hull().shieldRechargeTime) / 20.0);
        }
        runActiveModules();
        runSmartbombs();
        if (++this.ewTimer >= 10) {
            this.ewTimer = 0;
            runElectronicWarfare();
        }
        if (this.webTicks > 0) {
            this.webTicks--;
        }
        if (this.scramTicks > 0) {
            this.scramTicks--;
        }
        syncHealth();
        if (this.jumpCooldown > 0) {
            this.jumpCooldown--;
        }
        this.tickCyno();

        Player rider = getControllingPassenger() instanceof Player p ? p : null;
        if (this.dronesDeployed && this.warpState != WarpState.NONE) {
            this.recallDrones(); // warping leaves the wings behind: recall them first
        }
        if (this.warpState == WarpState.ALIGNING) {
            if (this.scramTicks > 0) {
                this.warpState = WarpState.NONE; // scrambled ships cannot warp
                broadcastState();
            } else {
                this.setDeltaMovement(Vec3.ZERO);
                if (--this.warpTimer <= 0) {
                    this.warpState = WarpState.IN_FLIGHT;
                    if (this.warpTarget != null) {
                        Vec3 dir = new Vec3(this.warpTarget.getX() + 0.5, this.warpTarget.getY() + 1.0,
                                this.warpTarget.getZ() + 0.5).subtract(position()).normalize();
                        this.setYRot((float) -Math.toDegrees(Math.atan2(dir.x, dir.z)));
                        this.setXRot((float) Math.toDegrees(Math.asin(-dir.y)));
                        this.yRotO = getYRot();
                        this.xRotO = getXRot();
                    }
                    broadcastState();
                }
            }
        } else if (this.warpState == WarpState.IN_FLIGHT) {
            if (this.warpTarget == null || this.scramTicks > 0) {
                this.warpState = WarpState.NONE;
                broadcastState();
            } else {
                Vec3 target = new Vec3(this.warpTarget.getX() + 0.5, this.warpTarget.getY() + 1.0,
                        this.warpTarget.getZ() + 0.5);
                Vec3 to = target.subtract(position());
                if (to.length() < this.warpArriveRadius()) {
                    this.warpState = WarpState.NONE;
                    this.setDeltaMovement(Vec3.ZERO);
                    broadcastState();
                } else {
                    // Warp tunnels through terrain, EVE style.
                    this.setPos(position().add(to.normalize().scale(EveConfig.WARP_SPEED.get())));
                    this.setDeltaMovement(Vec3.ZERO);
                }
            }
        } else if (this.autopilot) {
            steerAutopilot();
        } else if (rider != null) {
            // unstuck() does a full noCollision() walk of the (10x) hull box: only run it
            // when we hit something last tick, or as a periodic safety net.
            if (this.horizontalCollision || this.verticalCollision || this.tickCount % 20 == 0) {
                this.unstuck();
            }
            controlShip(rider);
            fireWeapons();
        } else {
            this.firing = false;
            this.descendInput = false;
            this.freeLook = false;
            if (this.dronesDeployed) {
                this.recallDrones(); // pilot left: recall the wings
            }
            this.warpState = WarpState.NONE; // warp ends when the pilot leaves
            this.setDeltaMovement(this.getDeltaMovement().scale(0.9));
            if (this.getDeltaMovement().lengthSqr() < 1.0E-4) {
                this.setDeltaMovement(Vec3.ZERO);
            }
            // Level the hull back out once the pilot has left.
            if (Math.abs(this.getXRot()) > 0.05f) {
                this.setXRot(this.getXRot() * 0.9f);
            }
        }
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().scale(0.985));
        if (this.horizontalCollision) {
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.4, 1.0, 0.4));
        }

        if (++this.stateBroadcastTimer >= 20) {
            this.stateBroadcastTimer = 0;
            broadcastState();
        }
    }

    /**
     * EVE style active modules: a module only runs while the pilot has switched
     * it on (per-slot activation keys). Shield boosters / armor repairers repair
     * their layer every cycle and consume capacitor; propulsion modules drain
     * capacitor while running.
     */
    private void runActiveModules() {
        if (this.moduleActive.length != this.fitting.size()) {
            this.moduleActive = new boolean[this.fitting.size()];
        }
        for (int i = 0; i < this.fitting.size(); i++) {
            ModuleDef m = this.fitting.get(i);
            if (m == null || !this.moduleActive[i] || m.capacitorUse <= 0 || m.cycleTime <= 0) {
                continue;
            }
            switch (m.group()) {
                case SHIELD_BOOSTER:
                case ARMOR_REPAIRER: {
                    if (this.capacitor < m.capacitorUse) {
                        continue; // need a full cycle's worth of capacitor, EVE style
                    }
                    double perTickCap = m.capacitorUse / m.cycleTime / 20.0;
                    double perTickRepair;
                    double current;
                    double max;
                    if (m.group() == ModuleGroup.SHIELD_BOOSTER) {
                        perTickRepair = m.attr("shieldBoostPerCycle") / m.cycleTime / 20.0;
                        current = this.shieldHp;
                        max = this.stats.shieldHP;
                    } else {
                        perTickRepair = m.attr("armorRepairPerCycle") / m.cycleTime / 20.0;
                        current = this.armorHp;
                        max = this.stats.armorHP;
                    }
                    if (perTickRepair <= 0 || current >= max - 0.01) {
                        continue;
                    }
                    if (m.group() == ModuleGroup.SHIELD_BOOSTER) {
                        this.shieldHp = Math.min(max, current + perTickRepair);
                    } else {
                        this.armorHp = Math.min(max, current + perTickRepair);
                    }
                    this.capacitor -= perTickCap;
                    break;
                }
                case PROPULSION: {
                    // afterburners / microwarpdrives drain capacitor while active
                    double perTickCap = m.capacitorUse / m.cycleTime / 20.0;
                    if (this.capacitor <= perTickCap) {
                        this.moduleActive[i] = false; // cap dry: the module drops out
                        break;
                    }
                    this.capacitor -= perTickCap;
                    break;
                }
                default:
                    break;
            }
        }
    }

    /**
     * Manual flight (original scheme, now with EVE-like turning inertia):
     *   mouse   steers: the ship turns toward the pilot's look (yaw + pitch)
     *   W/S     thrust forward/back along the view direction
     *   A/D     strafe sideways
     *   Space/Ctrl  vertical thrust
     * Turning is smoothed by a per-tick turn factor derived from the align time, so the
     * hull lags a little behind the mouse and heavy ships visibly turn slower/coast.
     * In the third-person FREE-LOOK mode the mouse only moves the camera: the heading
     * target is frozen (the ship keeps its course) and thrust stays along its nose.
     */
    private void controlShip(Player rider) {
        // EVE inertia: alignTime = ln2 * mass * inertiaModifier / 1e6 (see FittingCalculator),
        // so everything below scales with the ship's MASS (hull mass + plate/extender/AB mass).
        double alignTime = Math.max(0.35, this.stats.alignTime > 0 ? this.stats.alignTime : hull().agility);

        if (!this.freeLook) {
            this.headingYaw = rider.getYRot();
            this.headingPitch = rider.getXRot();
        }
        // Turning inertia: exponential approach toward the heading target; a heavier ship
        // (longer align time) turns slower: frigate 0.17, cruiser 0.135, battleship 0.056,
        // carrier 0.025, titan 0.012 per tick.
        float turn = (float) Mth.clamp(1.5 / (alignTime * 3.0), 0.01, 0.45);
        this.setYRot(Mth.rotLerp(turn, getYRot(), this.headingYaw));
        this.setXRot(Mth.rotLerp(turn, getXRot(), this.headingPitch));
        this.yRotO = getYRot();
        this.xRotO = getXRot();

        double evSpeed = this.effectiveMaxSpeed() > 0 ? this.effectiveMaxSpeed() : 250.0;
        // EVE m/s mapped to Minecraft blocks/s: frigates fly fast, battleships lumber.
        double mcSpeed = Mth.clamp(evSpeed / EveConfig.SPEED_DIVISOR.get(), 0.15, 3.5) * 1.15;
        if (this.webTicks > 0) {
            mcSpeed *= EveConfig.WEB_FACTOR.get(); // stasis webified
        }

        float forward = rider.zza;
        float strafe = -rider.xxa;
        float up = (rider.jumping ? 1.0f : 0.0f) - (this.descendInput ? 1.0f : 0.0f);

        Vec3 view = getViewVector(1.0f); // the ship's actual nose direction (lags behind the look)
        Vec3 horiz = new Vec3(view.x, 0.0, view.z);
        if (horiz.lengthSqr() < 1.0E-4) {
            float yawRad = this.getYRot() * ((float) Math.PI / 180.0f);
            horiz = new Vec3(-Mth.sin(yawRad), 0.0, Mth.cos(yawRad));
        } else {
            horiz = horiz.normalize();
        }
        Vec3 right = new Vec3(-horiz.z, 0.0, horiz.x);
        Vec3 dir = view.scale(forward).add(right.scale(strafe)).add(0.0, up, 0.0);
        Vec3 target = dir.lengthSqr() < 1.0E-6 ? Vec3.ZERO : dir.normalize().scale(mcSpeed);

        // Linear inertia: heavy hulls accelerate slower AND coast much longer when you
        // release the thrust key (EVE ships keep drifting; a titan glides for seconds).
        double accel = Mth.clamp(0.9 / alignTime, 0.03, 0.6);
        double coast = Mth.clamp(0.25 / alignTime, 0.006, 0.2);
        boolean thrusting = dir.lengthSqr() > 1.0E-6;
        Vec3 next = getDeltaMovement().add(target.subtract(getDeltaMovement())
                .scale(thrusting ? accel : coast));
        if (dir.lengthSqr() < 1.0E-6 && next.lengthSqr() < 0.002) {
            next = Vec3.ZERO;
        }
        this.setDeltaMovement(next);
    }

    /** Warp ends when the hull centre is this close to the waypoint. */
    private double warpArriveRadius() {
        return Math.max(4.0, bbLength() * 0.5);
    }

    /** Autopilot advances to the next waypoint when this close to it. */
    private double autopilotArriveRadius() {
        return Math.max(3.5, bbLength() * 0.4);
    }

    private void steerAutopilot() {
        if (this.waypoints.isEmpty()) {
            this.autopilot = false;
            broadcastState();
            return;
        }
        if (this.waypointIndex >= this.waypoints.size()) {
            this.autopilot = false;
            broadcastState();
            return;
        }
        BlockPos wp = this.waypoints.get(this.waypointIndex);
        Vec3 target = new Vec3(wp.getX() + 0.5, wp.getY() + 1.0, wp.getZ() + 0.5);
        // Terrain avoidance: if the path ahead is blocked, aim above the obstacle.
        Vec3 probe = position().add(getViewVector(1.0f).scale(5.0 * EveShipsMod.distanceScale()));
        BlockPos probePos = new BlockPos((int) Math.floor(probe.x), (int) Math.floor(probe.y + 0.5),
                (int) Math.floor(probe.z));
        if (!this.level().getBlockState(probePos).isAir()) {
            target = target.add(0.0, 10.0, 0.0);
        }
        Vec3 to = target.subtract(position());
        double dist = to.length();
        if (dist < this.autopilotArriveRadius()) {
            this.waypointIndex++;
            if (this.waypointIndex >= this.waypoints.size()) {
                this.autopilot = false;
            }
            broadcastState();
            return;
        }
        Vec3 dir = to.normalize();
        double agility = Math.max(0.35, this.stats.alignTime > 0 ? this.stats.alignTime : hull().agility);
        float turn = (float) Mth.clamp(1.5 / (agility * 3.0), 0.08, 0.4);
        // Minecraft yaw 0 faces +Z; atan2(dx, dz) must be negated to match.
        float targetYaw = (float) -Math.toDegrees(Math.atan2(dir.x, dir.z));
        float targetPitch = (float) Math.toDegrees(Math.asin(-dir.y));
        this.setYRot(Mth.rotLerp(turn, getYRot(), targetYaw));
        this.setXRot(Mth.rotLerp(turn, getXRot(), targetPitch));
        this.yRotO = getYRot();
        this.xRotO = getXRot();
        // cruise at 75% of max speed
        double cruise = Math.min(2.5,
                Math.max(0.4, this.effectiveMaxSpeed() / EveConfig.SPEED_DIVISOR.get()) * 0.75);
        if (this.webTicks > 0) {
            cruise *= EveConfig.WEB_FACTOR.get();
        }
        this.setDeltaMovement(getViewVector(1.0f).normalize().scale(cruise));
    }

    /**
     * EVE style electronic warfare: single-target modules applied to the locked
     * target. Stasis webifiers slow it down, warp scramblers and disruptors
     * block its warp drive. Effects refresh every half second and drain
     * capacitor while active.
     */
    private void runElectronicWarfare() {
        if (this.fireMode != FireMode.TARGETED || !(this.lockedTarget instanceof ShipEntity target)) {
            return;
        }
        if (target.isRemoved()) {
            return;
        }
        for (int i = 0; i < this.fitting.size(); i++) {
            ModuleDef m = this.fitting.get(i);
            if (m == null || m.group() != ModuleGroup.ELECTRONIC_WARFARE || !this.moduleActive[i]) {
                continue;
            }
            if (m.attr("neutAmount") > 0) {
                // energy neutralizer / nosferatu: drain the locked target's capacitor
                double nrange = m.attr("neutRange") / EveConfig.RANGE_SCALE.get() / EveShipsMod.distanceScale();
                if (nrange <= 0 || target.distanceTo(this) > nrange) {
                    continue;
                }
                double amt = m.attr("neutAmount") / Math.max(1.0, m.cycleTime) / 2.0;
                double drained = Math.min(target.capacitor(), amt);
                target.drainCapacitor(drained);
                if (m.id.contains("nosferatu")) {
                    this.capacitor = Math.min(this.stats.capacitor, this.capacitor + drained);
                }
                if (this.capacitor >= m.capacitorUse) {
                    this.capacitor -= m.capacitorUse / Math.max(1.0, m.cycleTime) / 2.0;
                } else {
                    this.moduleActive[i] = false;
                }
                continue;
            }
            double range;
            boolean scram;
            if (m.attr("scramStrength") > 0) {
                range = m.attr("scramRange") / EveConfig.RANGE_SCALE.get() / EveShipsMod.distanceScale();
                scram = true;
            } else if (m.attr("disruptStrength") > 0) {
                range = m.attr("disruptRange") / EveConfig.RANGE_SCALE.get() / EveShipsMod.distanceScale();
                scram = true;
            } else {
                range = m.attr("webRange") / EveConfig.RANGE_SCALE.get() / EveShipsMod.distanceScale();
                scram = false;
            }
            if (range <= 0) {
                continue;
            }
            if (target.distanceTo(this) > range) {
                continue;
            }
            if (scram) {
                target.applyScram(20);
            } else {
                target.applyWeb(20);
            }
            if (this.capacitor >= m.capacitorUse) {
                this.capacitor -= m.capacitorUse / Math.max(1.0, m.cycleTime) / 2.0;
            } else {
                this.moduleActive[i] = false; // cap dry: the module drops out
            }
        }
    }

    /**
     * Smart bombs: while switched on, burst area damage around the ship once per
     * cycle (costs capacitor, hits every pickable entity in range except our crew).
     */
    private void runSmartbombs() {
        if (this.level().isClientSide) {
            return;
        }
        for (int i = 0; i < this.fitting.size(); i++) {
            ModuleDef m = this.fitting.get(i);
            if (m == null || m.group() != ModuleGroup.SMARTBOMB || !this.moduleActive[i]
                    || this.cooldowns[i] > 0) {
                continue;
            }
            if (this.capacitor < m.capacitorUse) {
                continue;
            }
            double range = m.attr("smartbombRange") / EveConfig.RANGE_SCALE.get() / EveShipsMod.distanceScale();
            if (range <= 0) {
                continue;
            }
            this.capacitor -= m.capacitorUse;
            this.cooldowns[i] = (int) Math.ceil(m.cycleTime * 20.0);
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY(), this.getZ(),
                        1, range * 0.25, 0.2, range * 0.25, 0.0);
                sl.playSound(null, this.blockPosition(), net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE,
                        net.minecraft.sounds.SoundSource.BLOCKS, 2.0f, 1.0f);
            }
            for (Entity e : this.level().getEntities(this, this.getBoundingBox().inflate(range),
                    e -> e.isPickable() && e != this && !(e.getVehicle() instanceof ShipEntity)
                            && this.isHostileTo(e))) {
                if (e.distanceToSqr(this) > range * range) {
                    continue;
                }
                this.applyWeaponDamage(e, m, EveConfig.DAMAGE_SCALE.get());
            }
        }
    }

    // ---- weapons --------------------------------------------------------

    private void fireWeapons() {
        FireMode mode = this.fireMode;
        if (mode == FireMode.MANUAL && !this.firing) {
            return; // manual mode requires the fire key held
        }
        Entity autoTarget = null;
        if (mode != FireMode.MANUAL) {
            autoTarget = acquireTarget();
            if (autoTarget == null) {
                return;
            }
        }
        Fitting fitting = fitting();
        for (int i = 0; i < fitting.size(); i++) {
            ModuleDef m = fitting.get(i);
            if (m == null || this.cooldowns[i] > 0) {
                continue;
            }
            if (this.capacitor < m.capacitorUse) {
                continue; // capacitor dry, EVE-style
            }
            boolean fired = false;
            if (m.group() == ModuleGroup.TURRET) {
                fired = mode == FireMode.MANUAL ? fireTurretManual(m) : fireTurretAt(m, autoTarget);
            } else if (m.group() == ModuleGroup.MISSILE_LAUNCHER) {
                if (mode == FireMode.MANUAL) {
                    launchMissile(m, aimDirection());
                    fired = true;
                } else {
                    Vec3 dir = autoTarget.getEyePosition()
                            .subtract(position()).normalize();
                    launchMissile(m, dir);
                    fired = true;
                }
            }
            if (fired) {
                this.cooldowns[i] = (int) Math.ceil(this.upgradeCycleTime(m) * 20.0);
                this.capacitor -= m.capacitorUse;
            }
        }
    }

    // ---- weapon upgrade modules (damage mods) --------------------------------

    /** Weapon family used to match weapon-upgrade modules: 0 hybrid, 1 energy, 2 projectile, 3 missile. */
    private static int weaponFamily(ModuleDef m) {
        if (m.group() == ModuleGroup.MISSILE_LAUNCHER) {
            return 3;
        }
        if (m.attr("damageEm") > 0) {
            return 1;
        }
        if (m.attr("damageExplosive") > 0) {
            return 2;
        }
        return 0;
    }

    private static int upgradeFamily(ModuleDef m) {
        String id = m.id;
        if (id.startsWith("magnetic_field_stabilizer")) {
            return 0;
        }
        if (id.startsWith("heat_sink")) {
            return 1;
        }
        if (id.startsWith("gyrostabilizer")) {
            return 2;
        }
        if (id.startsWith("ballistic_control_system")) {
            return 3;
        }
        return -1;
    }

    /** Damage multiplier from the fitted weapon-upgrade modules that match this weapon. */
    private double upgradeDamageMultiplier(ModuleDef weapon) {
        double mult = 1.0;
        int fam = weaponFamily(weapon);
        for (ModuleDef d : this.fitting.modules()) {
            if (d != null && d.group() == ModuleGroup.DAMAGE_MOD && upgradeFamily(d) == fam) {
                mult *= 1.0 + d.attr("damageBonusPct") / 100.0;
            }
        }
        return mult;
    }

    /** Effective cycle time after the fitted weapon-upgrade rate-of-fire bonuses. */
    private double upgradeCycleTime(ModuleDef weapon) {
        double rof = 0.0;
        int fam = weaponFamily(weapon);
        for (ModuleDef d : this.fitting.modules()) {
            if (d != null && d.group() == ModuleGroup.DAMAGE_MOD && upgradeFamily(d) == fam) {
                rof += d.attr("rofBonusPct");
            }
        }
        return weapon.cycleTime / Math.max(0.2, 1.0 + rof / 100.0);
    }

    /** Test hook: firing-cycle length (ticks) of the module in a fitting slot, after upgrades. */
    public int cycleTicksForTest(int slot) {
        ModuleDef m = this.fitting.get(slot);
        return m == null ? 0 : (int) Math.ceil(this.upgradeCycleTime(m) * 20.0);
    }

    /** Test hook: weapon-upgrade damage multiplier applied to the module in a fitting slot. */
    public double upgradeDamageForTest(int slot) {
        ModuleDef m = this.fitting.get(slot);
        return m == null ? 1.0 : this.upgradeDamageMultiplier(m);
    }

    /** Pilot's own view direction (free-look camera aim), or the ship facing when unmanned. */
    private Vec3 aimDirection() {
        if (getControllingPassenger() instanceof Player p) {
            return Vec3.directionFromRotation(p.getXRot(), p.getYRot());
        }
        return getViewVector(1.0f);
    }

    /** Manual mode: shoot along the pilot's aim direction (where the crosshair points). */
    private boolean fireTurretManual(ModuleDef m) {
        double optimal = m.attr("optimalRange") / EveConfig.RANGE_SCALE.get() / EveShipsMod.distanceScale();
        double falloff = m.attr("falloffRange") / EveConfig.RANGE_SCALE.get() / EveShipsMod.distanceScale();
        double maxRange = optimal + 2.0 * falloff;
        Vec3 shipCenter = position();
        // free-look: the aim ray follows the pilot's own view; it starts at the ship centre,
        // which lies exactly on the third-person orbit camera's crosshair ray.
        Vec3 origin = shipCenter;
        Vec3 dir = aimDirection();

        Entity target = null;
        double dist = maxRange;
        AABB scan = new AABB(origin, origin.add(dir.scale(maxRange))).inflate(2.0);
        for (Entity e : level().getEntities(this, scan,
                e -> e.isPickable() && e != this && !(e.getVehicle() instanceof ShipEntity))) {
            double t = e.getBoundingBox().inflate(0.4).clip(origin, origin.add(dir.scale(maxRange)))
                    .map(v -> v.distanceTo(origin)).orElse(-1.0);
            if (t >= 0.0 && t < dist) {
                dist = t;
                target = e;
            }
        }

        // EVE hit chance: falloff penalty (tracking simplified away).
        double hitChance = Math.pow(0.5, Math.pow(Math.max(0.0, dist - optimal) / falloff, 2.0));
        boolean hit = target != null && this.level().random.nextDouble() < hitChance;

        Vec3 end = origin.add(dir.scale(Math.min(dist, maxRange)));
        spawnBeam(shipCenter, end, hit);

        if (target != null && hit) {
            double rng = 0.8 + this.level().random.nextDouble() * 0.4; // 80-120% damage quality
            applyWeaponDamage(target, m, rng * EveConfig.DAMAGE_SCALE.get() * this.upgradeDamageMultiplier(m));
        }
        return true;
    }

    /** Auto/targeted modes: engage the given target; false when out of range. */
    private boolean fireTurretAt(ModuleDef m, Entity target) {
        double optimal = m.attr("optimalRange") / EveConfig.RANGE_SCALE.get() / EveShipsMod.distanceScale();
        double falloff = m.attr("falloffRange") / EveConfig.RANGE_SCALE.get() / EveShipsMod.distanceScale();
        double maxRange = optimal + 2.0 * falloff;
        Vec3 origin = position();
        double dist = target.getEyePosition().distanceTo(origin);
        if (dist > maxRange) {
            return false; // do not waste capacitor out of range
        }
        double angVel = target.getDeltaMovement().subtract(getDeltaMovement()).length() / Math.max(1.0, dist);
        double tracking = Math.max(0.001, m.attr("trackingSpeed"));
        double sigRatio = Math.max(1.0, target.getBbWidth() * 16.0) / 40.0;
        double factor = Math.pow(Math.max(0.0, dist - optimal) / falloff, 2.0)
                + 0.25 * Math.pow(angVel / (tracking * sigRatio), 2.0);
        boolean hit = this.level().random.nextDouble() < Math.pow(0.5, factor);

        Vec3 end = target.getEyePosition();
        spawnBeam(origin, end, hit);

        if (hit) {
            double rng = 0.8 + this.level().random.nextDouble() * 0.4;
            applyWeaponDamage(target, m, rng * EveConfig.DAMAGE_SCALE.get() * this.upgradeDamageMultiplier(m));
        }
        return true;
    }

    @Nullable
    private Entity acquireTarget() {
        if (this.fireMode == FireMode.TARGETED) {
            Entity t = this.lockedTarget;
            if (t != null && !t.isRemoved() && t != this && t.distanceToSqr(this) <= 100.0 * 100.0 * EveShipsMod.distanceScale() * EveShipsMod.distanceScale()) {
                return t;
            }
            return null;
        }
        boolean hostileOnly = this.fireMode == FireMode.AUTO_HOSTILE;
        if (this.autoTargetCacheAge > 0 && this.autoTargetCache != null
                && !this.autoTargetCache.isRemoved() && this.autoTargetCache.isAlive()) {
            this.autoTargetCacheAge--;
            return this.autoTargetCache;
        }
        Entity best = null;
        double bestDist = Double.MAX_VALUE;
        for (Entity e : level().getEntities(this,
                getBoundingBox().inflate(EveConfig.AUTO_ACQUIRE_RANGE.get() * EveShipsMod.distanceScale()), e -> {
            // a player riding a ship is crew, not a target: only the hull can be attacked
            if (!e.isPickable() || e == this || e.getVehicle() instanceof ShipEntity) {
                return false;
            }
            return !hostileOnly || isHostileTo(e);
        })) {
            double d = e.distanceToSqr(this);
            if (d < bestDist) {
                bestDist = d;
                best = e;
            }
        }
        this.autoTargetCache = best;
        this.autoTargetCacheAge = 4;
        return best;
    }

    private boolean isHostileTo(Entity e) {
        Player pilot = getControllingPassenger() instanceof Player p ? p : null;
        if (pilot == null) {
            return e instanceof Enemy;
        }
        return e instanceof Enemy || (e instanceof Player other && !other.isAlliedTo(pilot));
    }

    // ---- cynosural fields & capital jump drive ---------------------------------

    /** Range (blocks) of the capital jump drive. */
    public static final double JUMP_RANGE = 1000.0;
    /** Cooldown after a jump, in ticks (30 s). */
    public static final int JUMP_COOLDOWN_TICKS = 600;

    /** True for hulls fitted with a capital jump drive (dreadnought and above). */
    public boolean hasJumpDrive() {
        HullClass hc = hull().hullClass();
        return hc == HullClass.DREADNOUGHT || hc == HullClass.CARRIER
                || hc == HullClass.SUPERCARRIER || hc == HullClass.TITAN;
    }

    /**
     * Runs the cynosural field: a switched-on CYNO module keeps a beacon lit where it
     * was switched on. It burns for its lifetime, then the module drops out.
     */
    private void tickCyno() {
        if (this.level().isClientSide) {
            return;
        }
        boolean want = false;
        for (int i = 0; i < this.fitting.size(); i++) {
            ModuleDef m = this.fitting.get(i);
            if (m != null && m.group() == ModuleGroup.CYNO && this.moduleActive[i]) {
                want = true;
                break;
            }
        }
        if (want) {
            if (this.cynoField == null || this.cynoField.isRemoved()) {
                CynoFieldEntity f = ModEntities.CYNO_FIELD.get().create(this.level());
                if (f != null) {
                    f.light(this, CynoFieldEntity.LIFETIME_TICKS);
                    this.level().addFreshEntity(f);
                    this.cynoField = f;
                    this.cynoTicks = CynoFieldEntity.LIFETIME_TICKS;
                    this.announce("msg.eveships.cyno_lit", this.getDisplayName(),
                            (int) Math.floor(getX()), (int) Math.floor(getY()), (int) Math.floor(getZ()));
                }
            }
        } else if (this.cynoField != null) {
            if (!this.cynoField.isRemoved()) {
                this.cynoField.discard();
                this.announce("msg.eveships.cyno_out");
            }
            this.cynoField = null;
            this.cynoTicks = 0;
        }
        if (this.cynoTicks > 0) {
            this.cynoTicks--;
            if (this.cynoTicks == 0) {
                for (int i = 0; i < this.fitting.size(); i++) {
                    ModuleDef m = this.fitting.get(i);
                    if (m != null && m.group() == ModuleGroup.CYNO) {
                        this.moduleActive[i] = false;
                    }
                }
                this.cynoField = null;
                this.announce("msg.eveships.cyno_out");
                broadcastState();
            }
        }
    }

    private void announce(String key, Object... args) {
        if (this.level() instanceof ServerLevel sl && sl.getServer() != null) {
            sl.getServer().getPlayerList().broadcastSystemMessage(Component.translatable(key, args), false);
        }
    }

    /**
     * Server: fire the capital jump drive — teleport to the nearest lit cynosural
     * field within {@link #JUMP_RANGE}, spending half the capacitor and starting the
     * jump cooldown. Returns true when the jump happened.
     */
    public boolean jumpToCyno(@Nullable Player pilot) {
        return this.jumpToCyno(pilot, -1);
    }

    /** @param targetId the chosen cyno field entity id, or -1 for the nearest one. */
    public boolean jumpToCyno(@Nullable Player pilot, int targetId) {
        if (this.level().isClientSide) {
            return false;
        }
        if (!this.hasJumpDrive()) {
            this.jumpMessage(pilot, "msg.eveships.jump_no_drive");
            return false;
        }
        if (this.warpState != WarpState.NONE) {
            this.jumpMessage(pilot, "msg.eveships.jump_warping");
            return false;
        }
        if (this.scramTicks > 0) {
            this.jumpMessage(pilot, "msg.eveships.jump_scrambled");
            return false;
        }
        if (this.jumpCooldown > 0) {
            if (pilot != null) {
                pilot.displayClientMessage(Component.translatable("msg.eveships.jump_cooldown",
                        (this.jumpCooldown + 19) / 20), true);
            }
            return false;
        }
        double capCost = this.stats.capacitor * 0.5;
        if (this.capacitor < capCost) {
            this.jumpMessage(pilot, "msg.eveships.jump_cap");
            return false;
        }
        CynoFieldEntity best = null;
        double bestD = JUMP_RANGE * JUMP_RANGE;
        if (this.level() instanceof ServerLevel sl) {
            if (targetId >= 0) {
                Entity picked = sl.getEntity(targetId);
                if (picked instanceof CynoFieldEntity f && !f.isRemoved()
                        && f.distanceToSqr(this) <= bestD) {
                    best = f;
                }
            } else {
                for (Entity e : sl.getAllEntities()) {
                    if (e instanceof CynoFieldEntity f && !f.isRemoved()) {
                        double d = f.distanceToSqr(this);
                        if (d < bestD) {
                            bestD = d;
                            best = f;
                        }
                    }
                }
            }
        }
        if (best == null) {
            this.jumpMessage(pilot, "msg.eveships.jump_no_cyno");
            return false;
        }
        Vec3 from = this.position();
        Vec3 dest = best.position();
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.PORTAL, from.x, from.y, from.z, 60, 4.0, 4.0, 4.0, 0.4);
            sl.sendParticles(ParticleTypes.END_ROD, dest.x, dest.y, dest.z, 60, 4.0, 4.0, 4.0, 0.2);
            sl.playSound(null, best.blockPosition(), net.minecraft.sounds.SoundEvents.END_PORTAL_SPAWN,
                    net.minecraft.sounds.SoundSource.BLOCKS, 2.0f, 1.2f);
        }
        this.setPos(dest.x, dest.y, dest.z);
        this.setDeltaMovement(Vec3.ZERO);
        this.unstuck();
        this.capacitor = Math.max(0.0, this.capacitor - capCost);
        this.jumpCooldown = JUMP_COOLDOWN_TICKS;
        this.warpState = WarpState.NONE;
        this.warpTarget = null;
        this.broadcastState();
        if (pilot != null) {
            pilot.displayClientMessage(Component.translatable("msg.eveships.jump_done",
                    (int) Math.floor(dest.x), (int) Math.floor(dest.y), (int) Math.floor(dest.z)), false);
        }
        return true;
    }

    private void jumpMessage(@Nullable Player pilot, String key) {
        if (pilot != null) {
            pilot.displayClientMessage(Component.translatable(key), true);
        }
    }

    private void launchMissile(ModuleDef m, Vec3 dir) {
        MissileEntity missile = ModEntities.MISSILE.get().create(level());
        if (missile == null) {
            return;
        }
        double speed = 1.2 + m.attr("missileVelocity") / 3000.0;
        Vec3 pos = position().add(dir.normalize().scale(Math.max(1.5, bbLength() * 0.15)));
        missile.launch(pos, dir, speed, m, this.getUUID(),
                EveConfig.DAMAGE_SCALE.get() * this.upgradeDamageMultiplier(m));
        level().addFreshEntity(missile);
    }

    private void applyWeaponDamage(Entity target, ModuleDef m, double scale) {
        double em = m.attr("damageEm") * scale;
        double th = m.attr("damageThermal") * scale;
        double kn = m.attr("damageKinetic") * scale;
        double ex = m.attr("damageExplosive") * scale;
        if (target instanceof ShipEntity ship) {
            ship.applyDamage(em, th, kn, ex);
        } else if (target instanceof LivingEntity le) {
            le.hurt(level().damageSources().generic(), (float) (em + th + kn + ex));
        }
    }

    private void spawnBeam(Vec3 from, Vec3 to, boolean hit) {
        if (!(level() instanceof ServerLevel sl)) {
            return;
        }
        Vec3 d = to.subtract(from);
        double len = d.length();
        Vec3 step = d.normalize().scale(0.75);
        for (double l = 0; l < len; l += 0.75) {
            Vec3 p = from.add(step.scale(l / 0.75));
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0.0);
        }
        if (hit) {
            sl.sendParticles(ParticleTypes.CRIT, to.x, to.y, to.z, 6, 0.3, 0.3, 0.3, 0.1);
        }
    }

    /**
     * EVE damage model: the four damage types are resisted per layer; damage
     * spills into armor once shields collapse, then into hull.
     */
    public boolean applyDamage(double em, double th, double kn, double ex) {
        if (this.level().isClientSide || this.isRemoved()) {
            return false;
        }
        double[] dmg = {em, th, kn, ex};
        double[] hp = {this.shieldHp, this.armorHp, this.hullHp};
        for (int layer = 0; layer < 3; layer++) {
            if (hp[layer] <= 0) {
                continue;
            }
            for (int type = 0; type < 4; type++) {
                if (dmg[type] <= 0) {
                    continue;
                }
                double resist = layer == 0 ? stats.shieldResistAt(type)
                        : layer == 1 ? stats.armorResistAt(type) : stats.hullResistAt(type);
                double mult = 1.0 - resist / 100.0;
                double applied = dmg[type] * mult;
                if (hp[layer] >= applied) {
                    hp[layer] -= applied;
                    dmg[type] = 0.0;
                } else {
                    dmg[type] -= hp[layer] / mult;
                    hp[layer] = 0.0;
                }
            }
        }
        this.shieldHp = hp[0];
        this.armorHp = hp[1];
        this.hullHp = hp[2];
        syncHealth();
        if (this.hullHp <= 0) {
            destroyShip();
        }
        return true;
    }

    /** Vanilla damage sources hit the ship as an even split of all four types. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide || this.isRemoved()) {
            return false;
        }
        double q = amount / 4.0;
        return applyDamage(q, q, q, q);
    }

    private void destroyShip() {
        if (this.level().isClientSide) {
            return;
        }
        for (DroneEntity d : this.drones()) {
            d.discard(); // the wings die with their carrier
        }
        this.dronesDeployed = false;
        for (Entity passenger : new ArrayList<>(this.getPassengers())) {
            passenger.stopRiding();
        }
        for (ItemStack stack : contents()) {
            this.level().addFreshEntity(new ItemEntity(this.level(), getX(), getY() + 0.5, getZ(), stack));
        }
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(), getZ(),
                    3, getBbWidth() * 0.5, getBbHeight() * 0.5, getBbWidth() * 0.5, 0.0);
        }
        this.level().playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL,
                2.0f, 0.8f);
        this.discard();
    }

    /** The ship and everything fitted to it, as item stacks. */
    public List<ItemStack> contents() {
        List<ItemStack> out = new ArrayList<>();
        out.add(new ItemStack(ModItems.shipItem(hullId())));
        for (ModuleDef m : this.fitting.modules()) {
            if (m != null) {
                out.add(ModItems.moduleStack(m.id));
            }
        }
        return out;
    }

    // ---- interaction ----------------------------------------------------

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (player.isPassenger()) {
            if (player.isSecondaryUseActive()) {
                return InteractionResult.PASS; // shift already dismounts (vanilla)
            }
            if (!this.level().isClientSide && player instanceof ServerPlayer sp) {
                openFitting(sp);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        if (player.isSecondaryUseActive()) {
            // Sneak + interact: pack the ship back into items.
            if (!this.level().isClientSide) {
                pickup(player);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        if (!this.level().isClientSide) {
            this.unstuck();
            player.startRiding(this);
            if (player instanceof ServerPlayer sp) {
                S2CShipStatePacket.sendTo(sp, this);
                S2CStatsPacket.send(sp, this);
                sp.displayClientMessage(Component.translatable("hud.eveships.mount_hint"), true);
            }
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    /** If the hull is buried in terrain, lift it until it is free. */
    public void unstuck() {
        if (this.level().isClientSide || this.level().noCollision(this, this.getBoundingBox())) {
            return;
        }
        for (int i = 0; i < 100 && !this.level().noCollision(this, this.getBoundingBox()); i++) {
            this.setPos(this.getX(), this.getY() + 0.5, this.getZ());
        }
        this.setDeltaMovement(Vec3.ZERO);
        this.setOnGround(false);
        this.xRotO = this.getXRot();
        this.yRotO = this.getYRot();
    }

    public void openFitting(ServerPlayer sp) {
        NetworkHooks.openScreen(sp, new net.minecraft.world.SimpleMenuProvider(
                        (id, inv, p) -> new FittingMenu(id, inv, p, this),
                        Component.translatable("container.eveships.fitting")),
                buf -> buf.writeUtf(hullId()));
        S2CStatsPacket.send(sp, this);
    }

    private void pickup(Player player) {
        for (ItemStack stack : contents()) {
            if (!player.getInventory().add(stack)) {
                this.level().addFreshEntity(new ItemEntity(this.level(), getX(), getY() + 0.5, getZ(), stack));
            }
        }
        this.discard();
    }

    // ---- passenger & physics plumbing ----------------------------------

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return passenger instanceof Player && this.getPassengers().isEmpty();
    }

    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof LivingEntity le ? le : null;
    }

    @Override
    public double getPassengersRidingOffset() {
        return getBbHeight() * 0.5;
    }

    /**
     * The pilot is NOT a target: while riding, collapse the player's hitbox to a point.
     * Without this the person sitting inside the hull keeps a normal 0.6 x 1.8 box, so
     * arrows / melee / auto-targeting could hit (or show with F3+B) the pilot instead of
     * the ship. The real box is restored automatically on dismount (the next setPos).
     */
    @Override
    protected void positionRider(Entity passenger, MoveFunction moveFunction) {
        super.positionRider(passenger, moveFunction);
        if (passenger instanceof Player) {
            passenger.setBoundingBox(new AABB(passenger.getX(), passenger.getY(), passenger.getZ(),
                    passenger.getX(), passenger.getY(), passenger.getZ()));
        }
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        float f = EveShipsMod.shipScale();
        ShipHull h = hull();
        if (h.boxWidth > 0) {
            return EntityDimensions.scalable((float) (h.boxWidth * f), (float) (h.boxHeight * f));
        }
        return super.getDimensions(pose).scale(h.hullClass().scale * f);
    }

    /** Aim point sits on top of the hull (the box is centred on the model). */
    @Override
    protected float getEyeHeight(Pose pose, EntityDimensions dims) {
        return dims.height * 0.5f;
    }

    /** Length of the hull collision box (blocks, current size). */
    public double bbLength() {
        ShipHull h = hull();
        return (h.boxLength > 0 ? h.boxLength : h.hullClass().scale) * EveShipsMod.shipScale();
    }

    /**
     * Collision box fitted to the rendered hull and ROTATED with the ship: the box
     * (long along the model's Z axis, slim across) follows the current yaw and pitch,
     * and we return the tightest axis-aligned box around it. (It used to stay aligned
     * to world Z no matter where the ship pointed.)
     */
    @Override
    protected AABB makeBoundingBox() {
        float f = EveShipsMod.shipScale();
        ShipHull h = hull();
        double hx, hy, hz;
        if (h.boxWidth > 0) {
            hx = h.boxWidth * f * 0.5;
            hy = h.boxHeight * f * 0.5;
            hz = h.boxLength * f * 0.5;
        } else {
            hx = hz = h.hullClass().scale * f * 0.5;
            hy = 0.275 * h.hullClass().scale * f;
        }
        // Fixed-size collision box that follows the bow. The hull is a cuboid with
        // CONSTANT dimensions (15% smaller than the model); instead of the tight AABB
        // of the rotated box (which inflates by up to sqrt(2) diagonally), the long and
        // short sides are swapped as the ship turns or pitches:
        //   yaw   -> long axis lies along X once the nose passes 45 degrees
        //   pitch -> beyond 45 degrees the long axis becomes vertical (nose up/down)
        // The box volume never grows with the angle, yet it still turns/flips with the nose.
        double yaw = Math.toRadians(getYRot());
        double pitch = Math.toRadians(getXRot());
        boolean alongX = Math.abs(Math.sin(yaw)) > Math.abs(Math.cos(yaw));
        boolean vertical = Math.abs(pitch) >= Math.toRadians(45.0) - 1.0e-6;
        double ex, ey, ez;
        if (vertical) {
            ex = hx;
            ey = hz;
            ez = hy;
        } else if (alongX) {
            ex = hz;
            ey = hy;
            ez = hx;
        } else {
            ex = hx;
            ey = hy;
            ez = hz;
        }
        return new AABB(getX() - ex, getY() - ey, getZ() - ez,
                getX() + ex, getY() + ey, getZ() + ez);
    }

    /** Every yaw/pitch change in the mod goes through these setters: keep the box in step. */
    @Override
    public void setYRot(float yaw) {
        super.setYRot(yaw);
        this.setBoundingBox(this.makeBoundingBox());
    }

    @Override
    public void setXRot(float pitch) {
        super.setXRot(pitch);
        this.setBoundingBox(this.makeBoundingBox());
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isPushable() {
        // Entity.canRide requires isPushable() to be true or players cannot mount
        // the ship. The no-op push() override below keeps it immovable instead.
        return true;
    }

    @Override
    public boolean isControlledByLocalInstance() {
        // The ship is simulated on the server. Vanilla treats a vehicle controlled by
        // the local player as client-simulated: the client would ignore the server's
        // position/rotation packets (ClientPacketListener.handleMoveEntity) and send
        // ServerboundMoveVehiclePacket with stale state instead. Keeping this false
        // makes the client follow the server-authoritative ship (camera, hull, HUD).
        return false;
    }

    @Override
    public void push(Entity other) {
        // A 100kt battleship does not get out of your way.
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("ship.eveships." + hullId(), hull().name);
    }

    @Override
    public boolean shouldRender(double camX, double camY, double camZ) {
        return true;
    }
}
