package net.starkfusion.client;

import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.starkfusion.network.SuitLandingPayload;

/** Tells the server that the local player ended a dive with sneak held. Only called on a client. */
public final class LandingMessage {
    private LandingMessage() {
    }

    public static void send() {
        ClientPacketDistributor.sendToServer(SuitLandingPayload.INSTANCE);
    }
}
