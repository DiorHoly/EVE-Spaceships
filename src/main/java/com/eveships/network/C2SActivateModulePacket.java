package com.eveships.network;

import com.eveships.entity.ShipEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: toggle the N-th activatable module (0-based, in fitting slot order). */
public class C2SActivateModulePacket {
    private final int index;

    public C2SActivateModulePacket(int index) {
        this.index = index;
    }

    public static void send(int index) {
        ModPackets.CHANNEL.sendToServer(new C2SActivateModulePacket(index));
    }

    public static void encode(C2SActivateModulePacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.index);
    }

    public static C2SActivateModulePacket decode(FriendlyByteBuf buf) {
        return new C2SActivateModulePacket(buf.readVarInt());
    }

    public static void handle(C2SActivateModulePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sp = ctx.getSender();
            if (sp != null && sp.getVehicle() instanceof ShipEntity ship) {
                ship.toggleActivatableModule(msg.index);
            }
        });
        ctx.setPacketHandled(true);
    }
}
