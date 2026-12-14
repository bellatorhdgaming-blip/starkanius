package net.starkfusion.network;

import io.netty.handler.codec.DecoderException;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.starkfusion.StarkFusion;
import net.starkfusion.logic.JarvisAlert;
import net.starkfusion.logic.JarvisEvent;

/** Server to client: JARVIS speaks one line to the suit's wearer. The client handler is registered client-side only. */
public record JarvisAlertPayload(JarvisAlert alert, int percent) implements CustomPacketPayload {
    public static final Type<JarvisAlertPayload> TYPE = new Type<>(StarkFusion.id("jarvis_alert"));

    private static final JarvisAlert[] ALERTS = JarvisAlert.values();

    public static final StreamCodec<RegistryFriendlyByteBuf, JarvisAlertPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.idMapper(JarvisAlertPayload::alertById, JarvisAlert::ordinal), JarvisAlertPayload::alert,
        ByteBufCodecs.VAR_INT, JarvisAlertPayload::percent,
        JarvisAlertPayload::new);

    private static JarvisAlert alertById(int id) {
        if (id < 0 || id >= ALERTS.length) {
            throw new DecoderException("Unknown JARVIS alert id " + id);
        }
        return ALERTS[id];
    }

    public static JarvisAlertPayload of(JarvisEvent event) {
        return new JarvisAlertPayload(event.alert(), event.percent());
    }

    @Override
    public Type<JarvisAlertPayload> type() {
        return TYPE;
    }

    @EventBusSubscriber(modid = StarkFusion.MOD_ID)
    public static final class Registration {
        private Registration() {
        }

        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").playToClient(TYPE, STREAM_CODEC);
        }
    }
}
