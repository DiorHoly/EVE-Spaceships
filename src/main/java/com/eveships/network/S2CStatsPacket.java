package com.eveships.network;

import com.eveships.core.FittingStats;
import com.eveships.entity.ShipEntity;
import com.eveships.menu.FittingMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Server -> client: the ship's current fitting and its computed statistics,
 * sent whenever the fitting changes and when the fitting screen opens.
 */
public class S2CStatsPacket {
    private final int entityId;
    private final List<String> moduleIds;
    private final FittingStats stats;

    public S2CStatsPacket(ShipEntity ship) {
        this.entityId = ship.getId();
        this.moduleIds = ship.fitting().toIdList();
        this.stats = ship.stats();
    }

    private S2CStatsPacket(int entityId, List<String> moduleIds, FittingStats stats) {
        this.entityId = entityId;
        this.moduleIds = moduleIds;
        this.stats = stats;
    }

    public static void send(ServerPlayer target, ShipEntity ship) {
        ModPackets.CHANNEL.send(PacketDistributor.PLAYER.with(() -> target), new S2CStatsPacket(ship));
    }

    public static void encode(S2CStatsPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entityId);
        buf.writeVarInt(msg.moduleIds.size());
        for (String id : msg.moduleIds) {
            buf.writeUtf(id);
        }
        msg.stats.write(buf);
    }

    public static S2CStatsPacket decode(FriendlyByteBuf buf) {
        int entityId = buf.readVarInt();
        int n = buf.readVarInt();
        List<String> ids = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            ids.add(buf.readUtf());
        }
        return new S2CStatsPacket(entityId, ids, FittingStats.read(buf));
    }

    public static void handle(S2CStatsPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) {
                return;
            }
            Entity entity = mc.level.getEntity(msg.entityId);
            if (entity instanceof ShipEntity ship) {
                ship.setClientFittingAndStats(msg.moduleIds, msg.stats);
                if (mc.player != null && mc.player.containerMenu instanceof FittingMenu menu) {
                    if (menu.ship() == ship) {
                        menu.setStats(msg.stats);
                    } else if (menu.ship() == null) {
                        menu.attachShip(ship, msg.stats, msg.moduleIds);
                    }
                }
            }
        });
        ctx.setPacketHandled(true);
    }
}

