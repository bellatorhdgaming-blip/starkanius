package net.starkfusion.logic;

/** The ways to get into a suit, and the ticks each takes. Only {@link #SUITCASE} also takes the suit off. */
public enum SuitUpMethod {
    /** The pieces were put on by hand. Always the slowest, so the right equipment is worth building. */
    MANUAL(60, 60),
    /** The Mark V unfolds from its case, or folds back into it. */
    SUITCASE(50, 40);

    /** By hand, the bolts of a Mark I take one man this long. */
    public static final int MARK_1_ALONE_TICKS = 120;

    private final int ticksOn;
    private final int ticksOff;

    SuitUpMethod(int ticksOn, int ticksOff) {
        this.ticksOn = ticksOn;
        this.ticksOff = ticksOff;
    }

    public int ticks(boolean puttingOn) {
        return puttingOn ? ticksOn : ticksOff;
    }

    /** Putting on: {@code alone} in a Mark I takes longer, but only by hand. */
    public int ticksOn(boolean markOne, boolean alone) {
        return this == MANUAL && markOne && alone ? MARK_1_ALONE_TICKS : ticksOn;
    }
}
