package net.starkfusion.client;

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
import net.starkfusion.logic.JarvisLines;
import net.starkfusion.network.JarvisAlertPayload;
import net.starkfusion.power.JarvisAlerts;
import net.starkfusion.power.SuitPowerTicker;

/**
 * Client queue of JARVIS lines. Each line shows for {@link JarvisLines#DISPLAY_MILLIS} with its sound, one after
 * another. A big drop that crosses several thresholds gives one line, the lowest. Lines about too little power go first;
 * the others wait while the HUD lights up ({@link JarvisHudStartup}). Advanced on the client tick, so it keeps moving
 * with the HUD hidden (F1); emptied when the JARVIS suit comes off and when the player respawns or changes
 * dimension. Drawn by {@link JarvisHudOverlay}.
 */
public final class JarvisMessages {
    /** One line and the sound it comes with. */
    record Line(Component text, SoundEvent sound) {
    }

    private static final JarvisLines<Line> LINES = new JarvisLines<>();

    private JarvisMessages() {
    }

    public static void receive(JarvisAlertPayload alert) {
        Line line = new Line(text(alert), SFSounds.forAlert(alert.alert()));
        if (alert.alert().isPower()) {
            LINES.addPower(line, alert.alert().isUrgent());
        } else {
            LINES.add(line, alert.alert().isUrgent());
        }
    }

    /** Shows a line of the client's own now, or right after the urgent ones. */
    static void sayNext(Line line) {
        LINES.addNext(line);
    }

    /** Drops a line that no longer holds. */
    static void takeBack(Line line) {
        LINES.remove(line);
    }

    /** The line to show now, or {@code null}. */
    public static Component current() {
        Line line = LINES.current();
        return line == null ? null : line.text();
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
        Line line = LINES.tick(Util.getMillis(), JarvisHudStartup.hud().running());
        if (line != null) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(line.sound(), 1.0F));
        }
    }

    public static Component text(JarvisAlertPayload alert) {
        return Component.translatable("jarvis.stark_fusion." + alert.alert().name().toLowerCase(Locale.ROOT), alert.percent());
    }

    private static void clear() {
        LINES.clear();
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

        /** Respawn or another dimension: a new player, and what was said about the old one no longer holds. */
        @SubscribeEvent
        public static void onNewPlayer(ClientPlayerNetworkEvent.Clone event) {
            clear();
        }

        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            JarvisHudStartup.tick(mc);
            tick(mc);
            JarvisHudOverlay.tick(mc);
        }
    }
}
