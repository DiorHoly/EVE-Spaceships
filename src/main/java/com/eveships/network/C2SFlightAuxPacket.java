package com.eveships.network;

import com.eveships.entity.ShipEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client -> server flight aux state while piloting:
 *  - descend: the pilot holds sprint/Ctrl (vertical down thrust)
 *  - freeLook: the third-person free-look mode is on: the mouse rotates the camera
 *    only and must NOT change the ship's heading or its thrust direction.
 */
public class C2SFlightAuxPacket {
    private final boolean descend;
    private final boolean freeLook;

    public C2SFlightAuxPacket(boolean descend, boolean freeLook) {
        this.descend = descend;
        this.freeLook = freeLook;
    }

    public static void send(boolean descend, boolean freeLook) {
        ModPackets.CHANNEL.sendToServer(new C2SFlightAuxPacket(descend, freeLook));
    }

    public static void encode(C2SFlightAuxPacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.descend);
        buf.writeBoolean(msg.freeLook);
    }

    public static C2SFlightAuxPacket decode(FriendlyByteBuf buf) {
        return new C2SFlightAuxPacket(buf.readBoolean(), buf.readBoolean());
    }

    public static void handle(C2SFlightAuxPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sp = ctx.getSender();
            if (sp != null && sp.getVehicle() instanceof ShipEntity ship) {
                ship.setFlightAux(msg.descend, msg.freeLook);
            }
        });
        ctx.setPacketHandled(true);
    }
}
