package com.eveships.network;

import com.eveships.entity.ShipEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client -> server fire control commands:
 * 0 = cycle fire mode, 1 = lock/unlock target (entity id, -1 clears the lock).
 */
public class C2SFireControlPacket {
    public static final int CYCLE_MODE = 0;
    public static final int LOCK_TARGET = 1;

    private final int action;
    private final int targetId;

    public C2SFireControlPacket(int action, int targetId) {
        this.action = action;
        this.targetId = targetId;
    }

    public static void cycleMode() {
        ModPackets.CHANNEL.sendToServer(new C2SFireControlPacket(CYCLE_MODE, -1));
    }

    public static void lockTarget(int entityId) {
        ModPackets.CHANNEL.sendToServer(new C2SFireControlPacket(LOCK_TARGET, entityId));
    }

    public static void encode(C2SFireControlPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.action);
        buf.writeVarInt(msg.targetId);
    }

    public static C2SFireControlPacket decode(FriendlyByteBuf buf) {
        return new C2SFireControlPacket(buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(C2SFireControlPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sp = ctx.getSender();
            if (sp != null) {
                if (sp.getVehicle() instanceof ShipEntity ship) {
                    if (msg.action == CYCLE_MODE) {
                        ship.cycleFireMode();
                    } else if (msg.action == LOCK_TARGET) {
                        ship.lockTarget(msg.targetId);
                    }
                }
            }
        });
        ctx.setPacketHandled(true);
    }
}

