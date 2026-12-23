package com.eveships.network;

import com.eveships.entity.ShipEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: the pilot pressed the "open fitting" key. */
public class C2SOpenFittingPacket {
    public C2SOpenFittingPacket() {
    }

    public static void send() {
        ModPackets.CHANNEL.sendToServer(new C2SOpenFittingPacket());
    }

    public static void encode(C2SOpenFittingPacket msg, FriendlyByteBuf buf) {
    }

    public static C2SOpenFittingPacket decode(FriendlyByteBuf buf) {
        return new C2SOpenFittingPacket();
    }

    public static void handle(C2SOpenFittingPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sp = ctx.getSender();
            if (sp != null && sp.getVehicle() instanceof ShipEntity ship) {
                ship.openFitting(sp);
            }
        });
        ctx.setPacketHandled(true);
    }
}
