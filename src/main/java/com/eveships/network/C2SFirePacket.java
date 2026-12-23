package com.eveships.network;

import com.eveships.entity.ShipEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: the pilot holds or releases the fire key. */
public class C2SFirePacket {
    private final boolean firing;

    public C2SFirePacket(boolean firing) {
        this.firing = firing;
    }

    public static void send(boolean firing) {
        ModPackets.CHANNEL.sendToServer(new C2SFirePacket(firing));
    }

    public static void encode(C2SFirePacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.firing);
    }

    public static C2SFirePacket decode(FriendlyByteBuf buf) {
        return new C2SFirePacket(buf.readBoolean());
    }

    public static void handle(C2SFirePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sp = ctx.getSender();
            if (sp != null) {
                if (sp.getVehicle() instanceof ShipEntity ship) {
                    ship.setFiring(msg.firing);
                }
            }
        });
        ctx.setPacketHandled(true);
    }
}
