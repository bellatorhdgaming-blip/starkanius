package net.starkfusion.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.starkfusion.StarkFusion;
import net.starkfusion.attachment.SFAttachments;
import net.starkfusion.component.SuitBattery;
import net.starkfusion.power.JarvisAlerts;
import net.starkfusion.power.ReactorResolver;
import net.starkfusion.power.SuitPowerTicker;

/**
 * The JARVIS HUD of a Mark II or later suit: the charge in the top-left corner (white, yellow at 40 % and below, red at
 * 13 % and below, where the countdown starts), or "no reactor" in red when none powers the suit, with the current
 * JARVIS line under it. The line queue is advanced by {@link JarvisMessages} on the client tick; this layer only reads
 * it. Also draws the dark green vignette of toxicity stage 3+ (dark veins), with or without a suit.
 */
@EventBusSubscriber(modid = StarkFusion.MOD_ID, value = Dist.CLIENT)
public final class JarvisHudOverlay {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int YELLOW = 0xFFF2C94C;
    private static final int RED = 0xFFE5484D;
    private static final int JARVIS_BLUE = 0xFF8FD3FF;
    private static final int MARGIN = 4;
    /** Toxicity stage from which the veins show. */
    private static final int VEIN_STAGE = 3;
    private static final int VIGNETTE_STEPS = 8;
    /** Dark green, without alpha. */
    private static final int VEIN_RGB = 0x0B2A12;
    private static final int VEIN_MAX_ALPHA = 0x30;

    private JarvisHudOverlay() {
    }

    @SubscribeEvent
    public static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, StarkFusion.id("toxicity_veins"), JarvisHudOverlay::renderVeins);
        event.registerBelow(VanillaGuiLayers.CHAT, StarkFusion.id("jarvis_hud"), JarvisHudOverlay::renderHud);
    }

    /** Charge at and below which the HUD turns red: the 13-11-7 % countdown. */
    public static final int RED_PERCENT = 13;
    /** Charge at and below which the HUD turns yellow. */
    public static final int YELLOW_PERCENT = 40;

    /** Text colour of a charge level. */
    public static int powerColor(int percent) {
        return percent <= RED_PERCENT ? RED : percent <= YELLOW_PERCENT ? YELLOW : WHITE;
    }

    private static void renderHud(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui) {
            return;
        }
        SuitBattery battery = SuitPowerTicker.chestBattery(player);
        if (battery == null || !JarvisAlerts.hasJarvis(player)) {
            return;
        }
        long capacity = ReactorResolver.capacity(ReactorResolver.resolve(player).data().tier());
        if (capacity <= 0L) {
            graphics.text(mc.font, Component.translatable("hud.stark_fusion.jarvis.no_reactor"), MARGIN, MARGIN, RED, true);
        } else {
            int percent = battery.percent(capacity);
            graphics.text(mc.font, Component.translatable("hud.stark_fusion.jarvis.power", percent), MARGIN, MARGIN,
                powerColor(percent), true);
        }
        Component line = JarvisMessages.current();
        if (line != null) {
            graphics.text(mc.font, line, MARGIN, MARGIN + mc.font.lineHeight + 2, JARVIS_BLUE, true);
        }
    }

    /** Concentric frames, most opaque at the screen edge, as a cheap vignette made of plain fills. */
    private static void renderVeins(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.getData(SFAttachments.TOXICITY.get()).stage() < VEIN_STAGE) {
            return;
        }
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int band = Math.max(1, Math.min(width, height) / (4 * VIGNETTE_STEPS));
        for (int i = 0; i < VIGNETTE_STEPS; i++) {
            int alpha = VEIN_MAX_ALPHA * (VIGNETTE_STEPS - i) / VIGNETTE_STEPS;
            int color = alpha << 24 | VEIN_RGB;
            int in = i * band;
            int out = in + band;
            graphics.fill(in, in, width - in, out, color);
            graphics.fill(in, height - out, width - in, height - in, color);
            graphics.fill(in, out, out, height - out, color);
            graphics.fill(width - out, out, width - in, height - out, color);
        }
    }
}
