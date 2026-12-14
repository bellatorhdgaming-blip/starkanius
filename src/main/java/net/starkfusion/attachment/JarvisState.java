package net.starkfusion.attachment;

import net.starkfusion.logic.JarvisAlertTracker;

/**
 * What JARVIS has already told a player: the power alert tracker, the highest toxicity stage announced since the last
 * drop ({@link #UNKNOWN_STAGE} before the first reading), and whether the suit was iced at the last reading.
 */
public record JarvisState(JarvisAlertTracker power, int toxicityStage, boolean iced) {
    public static final int UNKNOWN_STAGE = -1;
    public static final JarvisState INITIAL = new JarvisState(JarvisAlertTracker.INITIAL, UNKNOWN_STAGE, false);
}
