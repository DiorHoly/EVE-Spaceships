package com.eveships.network;

import com.eveships.EveShipsMod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public final class ModPackets {
    private static final String PROTOCOL_VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            EveShipsMod.id("main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals);

    private static int nextId = 0;

    private ModPackets() {
    }

    public static void init() {
        CHANNEL.registerMessage(nextId++, S2CStatsPacket.class,
                S2CStatsPacket::encode,
                S2CStatsPacket::decode,
                S2CStatsPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, C2SFirePacket.class,
                C2SFirePacket::encode,
                C2SFirePacket::decode,
                C2SFirePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, C2SFireControlPacket.class,
                C2SFireControlPacket::encode,
                C2SFireControlPacket::decode,
                C2SFireControlPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, C2SWaypointPacket.class,
                C2SWaypointPacket::encode,
                C2SWaypointPacket::decode,
                C2SWaypointPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, S2CShipStatePacket.class,
                S2CShipStatePacket::encode,
                S2CShipStatePacket::decode,
                S2CShipStatePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, C2SOpenFittingPacket.class,
                C2SOpenFittingPacket::encode,
                C2SOpenFittingPacket::decode,
                C2SOpenFittingPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, C2SFlightAuxPacket.class,
                C2SFlightAuxPacket::encode,
                C2SFlightAuxPacket::decode,
                C2SFlightAuxPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, C2SActivateModulePacket.class,
                C2SActivateModulePacket::encode,
                C2SActivateModulePacket::decode,
                C2SActivateModulePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, C2SDronePacket.class,
                C2SDronePacket::encode,
                C2SDronePacket::decode,
                C2SDronePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, C2SJumpPacket.class,
                C2SJumpPacket::encode,
                C2SJumpPacket::decode,
                C2SJumpPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }
}
