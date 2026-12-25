package net.starkfusion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.starkfusion.SFConfig;
import net.starkfusion.SFSounds;
import net.starkfusion.attachment.SFAttachments;
import net.starkfusion.attachment.SuitUpState;
import net.starkfusion.logic.HudStartup;
import net.starkfusion.logic.HudStartup.Reading;
import net.starkfusion.logic.HudStartup.Step;
import net.starkfusion.power.JarvisAlerts;
import net.starkfusion.power.SuitHudStatus;
import net.starkfusion.power.SuitPowerTicker;
import net.starkfusion.power.SuitUp;

/**
 * Feeds {@link HudStartup} from the player on the client tick, and gives its steps their sounds and closing line. It
 * runs the same in every view and with the HUD hidden (F1), so the HUD is right when it is shown again.
 */
final class JarvisHudStartup {
    /** A new player entity (login, respawn, another dimension) gets its suit from the server within this time. */
    private static final int JOIN_TICKS = 20;

    private static final HudStartup HUD = new HudStartup();
    private static LocalPlayer seen;
    private static JarvisMessages.Line closingLine;

    private JarvisHudStartup() {
    }

    static HudStartup hud() {
        return HUD;
    }

    static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player != seen) {
            seen = player;
            HUD.reset();
        }
        if (player == null || mc.isPaused()) {
            return;
        }
        boolean helmetOn = SuitPowerTicker.chestBattery(player) != null && JarvisAlerts.hasJarvis(player)
            && SuitHudStatus.hasMask(player);
        SuitUpState suitUp = player.getExistingDataOrNull(SFAttachments.SUIT_UP);
        Step step = HUD.tick(new Reading(helmetOn, helmetOn && SuitHudStatus.isMaskClosed(player),
                suitUp != null, SuitUp.isSuitedUp(player),
                player.tickCount <= JOIN_TICKS, suitUp != null && !suitUp.puttingOn()),
            SFConfig.shortSuitUp() ? HudStartup.SHORT_DURATION : HudStartup.DURATION);
        if (closingLine != null && !HUD.shows(Step.FRAME)) {
            JarvisMessages.takeBack(closingLine);
            closingLine = null;
        }
        if (step == Step.MESSAGE) {
            closingLine = new JarvisMessages.Line(closingText(SuitHudStatus.of(player)), SFSounds.JARVIS_NOTICE.get());
            JarvisMessages.sayNext(closingLine);
        } else if (step != null && !mc.options.hideGui) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.8F, 0.08F));
        }
    }

    private static Component closingText(SuitHudStatus status) {
        if (status.allReady()) {
            return Component.translatable("jarvis.stark_fusion.systems_ready");
        }
        return status.percent() == SuitHudStatus.NO_REACTOR
            ? Component.translatable("hud.stark_fusion.jarvis.no_reactor")
            : Component.translatable("jarvis.stark_fusion.systems_power", status.percent());
    }
}
