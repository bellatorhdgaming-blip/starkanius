package net.starkfusion.client;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Util;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.starkfusion.SFSounds;
import net.starkfusion.StarkFusion;
import net.starkfusion.logic.JarvisAlert;
import net.starkfusion.network.JarvisAlertPayload;

/**
 * Client queue of JARVIS lines. Each line shows for {@link #DISPLAY_MILLIS} with its sound, one after another, so a big
 * drop that crosses several thresholds is still heard in order. Drawn by {@link JarvisHudOverlay}.
 */
public final class JarvisMessages {
    public static final long DISPLAY_MILLIS = 3000L;
    private static final int MAX_QUEUED = 8;

    private static final Deque<JarvisAlertPayload> QUEUE = new ArrayDeque<>();
    private static JarvisAlertPayload current;
    private static long shownAt;

    private JarvisMessages() {
    }

    public static void receive(JarvisAlertPayload alert) {
        if (QUEUE.size() < MAX_QUEUED) {
            QUEUE.add(alert);
        }
    }

    /** The line to show now, or {@code null}. Moves on to the next queued line, and plays its sound, when one expires. */
    public static Component current() {
        long now = Util.getMillis();
        if (current != null && now - shownAt >= DISPLAY_MILLIS) {
            current = null;
        }
        if (current == null && !QUEUE.isEmpty()) {
            current = QUEUE.poll();
            shownAt = now;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound(current.alert()), 1.0F));
        }
        return current == null ? null : text(current);
    }

    public static Component text(JarvisAlertPayload alert) {
        return Component.translatable("jarvis.stark_fusion." + alert.alert().name().toLowerCase(Locale.ROOT), alert.percent());
    }

    private static SoundEvent sound(JarvisAlert alert) {
        return switch (alert) {
            case POWER_CRITICAL_5, BACKUP_POWER, ICING, TOXICITY_STAGE -> SFSounds.JARVIS_WARNING.get();
            default -> SFSounds.JARVIS_NOTICE.get();
        };
    }

    private static void clear() {
        QUEUE.clear();
        current = null;
    }

    @EventBusSubscriber(modid = StarkFusion.MOD_ID, value = Dist.CLIENT)
    public static final class Events {
        private Events() {
        }

        @SubscribeEvent
        public static void registerHandler(RegisterClientPayloadHandlersEvent event) {
            event.register(JarvisAlertPayload.TYPE, (payload, context) -> receive(payload));
        }

        @SubscribeEvent
        public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
            clear();
        }
    }
}
