package net.starkfusion.logic;

/** The JARVIS lines the suit HUD can show. The power ones come from {@link JarvisAlertTracker}. */
public enum JarvisAlert {
    POWER_40,
    POWER_20,
    POWER_15,
    /** One step of the 13 % / 11 % / 7 % countdown; the event's percent is the step. */
    COUNTDOWN,
    POWER_CRITICAL_5,
    /** Stored energy is gone and the suit runs on its emergency reserve. */
    BACKUP_POWER,
    /** A Mark II has iced up at altitude. */
    ICING,
    /** Palladium poisoning reached a higher stage; the event's percent is the blood toxicity. */
    TOXICITY_STAGE;

    /** Says something about the charge, so a later one makes it old news. */
    public boolean isPower() {
        return this != ICING && this != TOXICITY_STAGE;
    }

    /** Too little power (under 15 %) to wait for other lines, or for the HUD to start. */
    public boolean isUrgent() {
        return switch (this) {
            case POWER_15, COUNTDOWN, POWER_CRITICAL_5, BACKUP_POWER -> true;
            default -> false;
        };
    }
}
