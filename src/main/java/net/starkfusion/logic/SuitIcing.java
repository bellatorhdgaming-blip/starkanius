package net.starkfusion.logic;

/**
 * Altitude icing of suits without the gold-titanium alloy (Mark II). Flying above {@link #ICE_ALTITUDE} for
 * {@link #TICKS_TO_ICE} ticks in a row ices the suit; it stays iced until the wearer is below {@link #THAW_ALTITUDE}.
 * Only ticks in flight count, and dropping to or below {@link #ICE_ALTITUDE} restarts the count.
 */
public record SuitIcing(int ticksHigh, boolean iced) {
    public static final int ICE_ALTITUDE = 200;
    public static final int THAW_ALTITUDE = 180;
    public static final int TICKS_TO_ICE = 100;
    public static final SuitIcing CLEAR = new SuitIcing(0, false);

    public SuitIcing {
        if (ticksHigh < 0) {
            throw new IllegalArgumentException("Icing tick count must not be negative");
        }
    }

    /** State after one tick at height {@code y}, flying or not. */
    public SuitIcing next(boolean flying, double y) {
        if (iced) {
            return y < THAW_ALTITUDE ? CLEAR : this;
        }
        if (!flying || y <= ICE_ALTITUDE) {
            return CLEAR;
        }
        int high = ticksHigh + 1;
        return high >= TICKS_TO_ICE ? new SuitIcing(0, true) : new SuitIcing(high, false);
    }
}
