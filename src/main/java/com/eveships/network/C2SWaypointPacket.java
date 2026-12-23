package com.eveships.network;

import com.eveships.entity.ShipEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client -> server autopilot commands:
 * 0 = add waypoint (position), 1 = clear all waypoints, 2 = toggle autopilot,
 * 3 = warp to the current waypoint, 4 = select waypoint by index, 5 = remove waypoint by index.
 */
public class C2SWaypointPacket {
    public static final int ADD = 0;
    public static final int CLEAR = 1;
    public static final int TOGGLE = 2;
    public static final int WARP = 3;
    public static final int SELECT = 4;
    public static final int REMOVE = 5;

    private final int action;
    private final BlockPos pos;
    private final int index;

    public C2SWaypointPacket(int action, BlockPos pos, int index) {
        this.action = action;
        this.pos = pos;
        this.index = index;
    }

    public static void add(BlockPos pos) {
        ModPackets.CHANNEL.sendToServer(new C2SWaypointPacket(ADD, pos, 0));
    }

    public static void clear() {
        ModPackets.CHANNEL.sendToServer(new C2SWaypointPacket(CLEAR, BlockPos.ZERO, 0));
    }

    public static void toggle() {
        ModPackets.CHANNEL.sendToServer(new C2SWaypointPacket(TOGGLE, BlockPos.ZERO, 0));
    }

    public static void warp() {
        ModPackets.CHANNEL.sendToServer(new C2SWaypointPacket(WARP, BlockPos.ZERO, 0));
    }

    public static void select(int index) {
        ModPackets.CHANNEL.sendToServer(new C2SWaypointPacket(SELECT, BlockPos.ZERO, index));
    }

    public static void remove(int index) {
        ModPackets.CHANNEL.sendToServer(new C2SWaypointPacket(REMOVE, BlockPos.ZERO, index));
    }

    public static void encode(C2SWaypointPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.action);
        buf.writeBlockPos(msg.pos);
        buf.writeVarInt(msg.index);
    }

    public static C2SWaypointPacket decode(FriendlyByteBuf buf) {
        return new C2SWaypointPacket(buf.readVarInt(), buf.readBlockPos(), buf.readVarInt());
    }

    public static void handle(C2SWaypointPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sp = ctx.getSender();
            if (sp != null && sp.getVehicle() instanceof ShipEntity ship) {
                switch (msg.action) {
                    case ADD -> ship.addWaypoint(msg.pos);
                    case CLEAR -> ship.clearWaypoints();
                    case TOGGLE -> ship.toggleAutopilot();
                    case WARP -> ship.startWarp();
                    case SELECT -> ship.selectWaypoint(msg.index);
                    case REMOVE -> ship.removeWaypoint(msg.index);
                }
            }
        });
        ctx.setPacketHandled(true);
    }
}
