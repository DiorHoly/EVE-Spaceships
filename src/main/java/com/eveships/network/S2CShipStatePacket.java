package com.eveships.network;

import com.eveships.entity.FireMode;
import com.eveships.entity.ShipEntity;
import com.eveships.entity.ShipEntity.WarpState;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Server -> client ship combat/autopilot state: fire mode, locked target id,
 * autopilot flag and the waypoint list with progress index.
 */
public class S2CShipStatePacket {
    private final int entityId;
    private final int fireMode;
    private final int lockedTargetId;
    private final boolean autopilot;
    private final int waypointIndex;
    private final int warpState;
    private final List<BlockPos> waypoints;
    private final int activeMask;
    private final boolean dronesDeployed;

    public S2CShipStatePacket(ShipEntity ship) {
        this.entityId = ship.getId();
        this.fireMode = ship.fireMode().ordinal();
        this.lockedTargetId = ship.lockedTargetId();
        this.autopilot = ship.isAutopilot();
        this.waypointIndex = ship.waypointIndex();
        this.warpState = ship.warpState().ordinal();
        this.waypoints = ship.waypoints();
        this.activeMask = ship.activeMask();
        this.dronesDeployed = ship.dronesDeployed();
    }

    private S2CShipStatePacket(int entityId, int fireMode, int lockedTargetId,
                               boolean autopilot, int waypointIndex, int warpState,
                               List<BlockPos> waypoints, int activeMask, boolean dronesDeployed) {
        this.entityId = entityId;
        this.fireMode = fireMode;
        this.lockedTargetId = lockedTargetId;
        this.autopilot = autopilot;
        this.waypointIndex = waypointIndex;
        this.warpState = warpState;
        this.waypoints = waypoints;
        this.activeMask = activeMask;
        this.dronesDeployed = dronesDeployed;
    }

    public static void sendToAll(ShipEntity ship) {
        ModPackets.CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> ship), new S2CShipStatePacket(ship));
    }

    public static void sendTo(ServerPlayer target, ShipEntity ship) {
        ModPackets.CHANNEL.send(PacketDistributor.PLAYER.with(() -> target), new S2CShipStatePacket(ship));
    }

    public static void encode(S2CShipStatePacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entityId);
        buf.writeVarInt(msg.fireMode);
        buf.writeVarInt(msg.lockedTargetId);
        buf.writeBoolean(msg.autopilot);
        buf.writeVarInt(msg.waypointIndex);
        buf.writeVarInt(msg.warpState);
        buf.writeVarInt(msg.waypoints.size());
        for (BlockPos pos : msg.waypoints) {
            buf.writeBlockPos(pos);
        }
        buf.writeVarInt(msg.activeMask);
        buf.writeBoolean(msg.dronesDeployed);
    }

    public static S2CShipStatePacket decode(FriendlyByteBuf buf) {
        int entityId = buf.readVarInt();
        int fireMode = buf.readVarInt();
        int lockedTargetId = buf.readVarInt();
        boolean autopilot = buf.readBoolean();
        int waypointIndex = buf.readVarInt();
        int warpState = buf.readVarInt();
        int count = buf.readVarInt();
        List<BlockPos> waypoints = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            waypoints.add(buf.readBlockPos());
        }
        int activeMask = buf.readVarInt();
        boolean dronesDeployed = buf.readBoolean();
        return new S2CShipStatePacket(entityId, fireMode, lockedTargetId, autopilot,
                waypointIndex, warpState, waypoints, activeMask, dronesDeployed);
    }

    public static void handle(S2CShipStatePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) {
                return;
            }
            Entity entity = mc.level.getEntity(msg.entityId);
            if (entity instanceof ShipEntity ship) {
                FireMode mode = FireMode.values()[Math.min(msg.fireMode, FireMode.values().length - 1)];
                WarpState warp = WarpState.values()[Math.min(msg.warpState, WarpState.values().length - 1)];
                ship.setClientState(mode, msg.lockedTargetId, msg.autopilot,
                        msg.waypointIndex, warp, msg.waypoints, msg.activeMask, msg.dronesDeployed);
            }
        });
        ctx.setPacketHandled(true);
    }
}
