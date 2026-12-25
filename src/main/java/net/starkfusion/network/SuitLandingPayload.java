package net.starkfusion.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.starkfusion.StarkFusion;
import net.starkfusion.power.SuitLanding;

/**
 * Client to server: the wearer held sneak when their dive ended on the ground. The server looks at the keys once a tick
 * and can miss a short press. Whether there was a dive, and what it costs, is for the server to know.
 */
public record SuitLandingPayload() implements CustomPacketPayload {
    public static final SuitLandingPayload INSTANCE = new SuitLandingPayload();
    public static final Type<SuitLandingPayload> TYPE = new Type<>(StarkFusion.id("suit_landing"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SuitLandingPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<SuitLandingPayload> type() {
        return TYPE;
    }

    @EventBusSubscriber(modid = StarkFusion.MOD_ID)
    public static final class Registration {
        private Registration() {
        }

        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").playToServer(TYPE, STREAM_CODEC, (payload, context) -> SuitLanding.onClientLanding(context.player()));
        }
    }
}
