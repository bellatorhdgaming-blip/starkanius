package net.starkfusion.client;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Util;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.starkfusion.SFSounds;
import net.starkfusion.StarkFusion;
import net.starkfusion.logic.JarvisAlert;
import net.starkfusion.network.JarvisAlertPayload;
import net.starkfusion.power.JarvisAlerts;
import net.starkfusion.power.SuitPowerTicker;

/**
 * Client queue of JARVIS lines. Each line shows for {@link #DISPLAY_MILLIS} with its sound, one after another, so a big
 * drop that crosses several thresholds is still heard in order. Advanced on the client tick, so it keeps moving with
 * the HUD hidden (F1); emptied when the JARVIS suit comes off. Drawn by {@link JarvisHudOverlay}.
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

    /** The line to show now, or {@code null}. */
    public static Component current() {
        return current == null ? null : text(current);
    }

    /**
     * One client tick: empties the queue when no JARVIS suit is worn, otherwise moves on to the next queued line, and
     * plays its sound, when the current one has expired.
     */
    private static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || SuitPowerTicker.chestBattery(player) == null || !JarvisAlerts.hasJarvis(player)) {
            clear();
            return;
        }
        long now = Util.getMillis();
        if (current != null && now - shownAt >= DISPLAY_MILLIS) {
            current = null;
        }
        if (current == null && !QUEUE.isEmpty()) {
            current = QUEUE.poll();
            shownAt = now;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(sound(current.alert()), 1.0F));
        }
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

        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            tick(Minecraft.getInstance());
        }
    }
}
