package net.starkfusion.client;

import java.util.Locale;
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
import net.starkfusion.logic.HudStartup;
import net.starkfusion.logic.HudStartup.Step;
import net.starkfusion.power.JarvisAlerts;
import net.starkfusion.power.SuitHudStatus;
import net.starkfusion.power.SuitPowerTicker;

/**
 * The JARVIS HUD of a Mark II or later suit, seen through a closed mask: a frame in the corners of the screen, and in
 * the top-left one the charge (white, yellow at 40 % and below, red at 13 % and below, where the countdown starts), or
 * "no reactor" in red when none powers the suit, then flight and weapons. {@link JarvisHudStartup} says which of them
 * are lit. The current JARVIS line is under them, also with the mask open; {@link JarvisMessages} moves the queue. Both
 * move on the client tick; this layer only reads them. Also draws the dark green vignette of toxicity stage 3+ (dark
 * veins), with or without a suit.
 */
@EventBusSubscriber(modid = StarkFusion.MOD_ID, value = Dist.CLIENT)
public final class JarvisHudOverlay {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int YELLOW = 0xFFF2C94C;
    private static final int RED = 0xFFE5484D;
    private static final int JARVIS_BLUE = 0xFF8FD3FF;
    /** The JARVIS blue, half seen through. */
    private static final int FRAME_COLOR = 0x808FD3FF;
    private static final int FRAME_LENGTH = 40;
    private static final int GREY = 0xFFA0A8B0;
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

    /** Text colour of a charge level. */
    public static int powerColor(int percent) {
        return percent <= RED_PERCENT ? RED : percent <= SuitHudStatus.YELLOW_PERCENT ? YELLOW : WHITE;
    }

    private static void renderHud(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui) {
            return;
        }
        if (SuitPowerTicker.chestBattery(player) == null || !JarvisAlerts.hasJarvis(player)) {
            return;
        }
        HudStartup hud = JarvisHudStartup.hud();
        if (hud.shows(Step.FRAME)) {
            renderFrame(graphics, hud.frameProgress(delta.getGameTimeDeltaPartialTick(false)));
        }
        if (hud.shows(Step.POWER)) {
            SuitHudStatus status = SuitHudStatus.of(player);
            if (status.percent() == SuitHudStatus.NO_REACTOR) {
                row(graphics, mc, 0, Component.translatable("hud.stark_fusion.jarvis.no_reactor"), RED);
            } else {
                row(graphics, mc, 0, Component.translatable("hud.stark_fusion.jarvis.power", status.percent()),
                    powerColor(status.percent()));
            }
            if (hud.shows(Step.FLIGHT)) {
                stateRow(graphics, mc, 1, "flight", status.flight());
            }
            if (hud.shows(Step.WEAPONS)) {
                stateRow(graphics, mc, 2, "weapons", status.weapons());
            }
        }
        // Always on the same row, so it does not jump when the mask opens.
        Component line = JarvisMessages.current();
        if (line != null) {
            row(graphics, mc, 3, line, JARVIS_BLUE);
        }
    }

    private static void row(GuiGraphicsExtractor graphics, Minecraft mc, int row, Component text, int color) {
        graphics.text(mc.font, text, MARGIN, MARGIN + row * (mc.font.lineHeight + 2), color, true);
    }

    private static void stateRow(GuiGraphicsExtractor graphics, Minecraft mc, int row, String system, SuitHudStatus.State state) {
        int color = switch (state) {
            case ABSENT -> GREY;
            case LOCKED -> RED;
            case BACKUP -> YELLOW;
            case READY -> WHITE;
        };
        row(graphics, mc, row, Component.translatable(
            "hud.stark_fusion.jarvis." + system + "." + state.name().toLowerCase(Locale.ROOT)), color);
    }

    /** An angle in each corner of the screen that grows out from the corner. */
    private static void renderFrame(GuiGraphicsExtractor graphics, float progress) {
        int length = Math.round(FRAME_LENGTH * progress);
        int right = graphics.guiWidth() - 1;
        int bottom = graphics.guiHeight() - 1;
        if (length <= 0) {
            return;
        }
        for (int y : new int[] {1, bottom - 1}) {
            graphics.fill(1, y, 1 + length, y + 1, FRAME_COLOR);
            graphics.fill(right - length, y, right, y + 1, FRAME_COLOR);
        }
        for (int x : new int[] {1, right - 1}) {
            graphics.fill(x, 2, x + 1, 1 + length / 2, FRAME_COLOR);
            graphics.fill(x, bottom - length / 2, x + 1, bottom - 1, FRAME_COLOR);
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
