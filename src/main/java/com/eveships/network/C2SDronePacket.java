package com.eveships.network;

import com.eveships.entity.ShipEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: U pressed - launch all drone / fighter bays, or recall the wings. */
public class C2SDronePacket {
    public C2SDronePacket() {
    }

    public static void send() {
        ModPackets.CHANNEL.sendToServer(new C2SDronePacket());
    }

    public static void encode(C2SDronePacket msg, FriendlyByteBuf buf) {
    }

    public static C2SDronePacket decode(FriendlyByteBuf buf) {
        return new C2SDronePacket();
    }

    public static void handle(C2SDronePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sp = ctx.getSender();
            if (sp != null && sp.getVehicle() instanceof ShipEntity ship) {
                ship.toggleDrones();
            }
        });
        ctx.setPacketHandled(true);
    }
}
