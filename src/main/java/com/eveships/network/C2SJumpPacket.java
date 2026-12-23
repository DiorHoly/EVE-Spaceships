package com.eveships.network;

import com.eveships.entity.ShipEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client -> server: fire the capital jump drive (J) at a chosen cynosural beacon
 * (entity id from the beacon list; -1 = nearest). The server validates hull class /
 * range / capacitor / cooldown and replies by chat.
 */
public class C2SJumpPacket {
    private final int entityId;

    public C2SJumpPacket(int entityId) {
        this.entityId = entityId;
    }

    public static void jump(int cynoEntityId) {
        ModPackets.CHANNEL.sendToServer(new C2SJumpPacket(cynoEntityId));
    }

    public static void encode(C2SJumpPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entityId);
    }

    public static C2SJumpPacket decode(FriendlyByteBuf buf) {
        return new C2SJumpPacket(buf.readVarInt());
    }

    public static void handle(C2SJumpPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sp = ctx.getSender();
            if (sp != null && sp.getVehicle() instanceof ShipEntity ship) {
                ship.jumpToCyno(sp, msg.entityId);
            }
        });
        ctx.setPacketHandled(true);
    }
}
