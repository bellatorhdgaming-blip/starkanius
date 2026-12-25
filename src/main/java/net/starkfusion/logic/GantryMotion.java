package net.starkfusion.logic;

/**
 * One suit-up or removal on the assembly platform, in game time. First the arms rise, then the plates move while the arms
 * work, then the arms fold away. Clients draw from this alone, so everyone sees the same and a client that lagged jumps
 * ahead.
 *
 * @param stopTime when the arms begin to fold: the end, or earlier when it was called off
 * @param raisedFrom how far up the arms were at the start, when they had not folded from the last time
 */
public record GantryMotion(long startTime, int raiseTicks, int plateTicks, boolean puttingOn, long stopTime, float raisedFrom) {
    public static final int FOLD_TICKS = 12;

    /** The Mark VI was built for the arms. */
    public static boolean isQuick(String mark) {
        return mark.equals("mark_6");
    }

    /** 90 ticks in all, or 50 with {@code quick}. */
    public static GantryMotion begin(long now, boolean quick, boolean puttingOn, float raisedFrom) {
        int raise = quick ? 10 : 20;
        int plates = quick ? 40 : 70;
        return new GantryMotion(now, raise, plates, puttingOn, now + raise + plates, raisedFrom);
    }

    /** When the arms are up and the plates begin to move. */
    public long platesTime() {
        return startTime + raiseTicks;
    }

    public long endTime() {
        return platesTime() + plateTicks;
    }

    public GantryMotion stoppedAt(long now) {
        return now >= stopTime ? this : new GantryMotion(startTime, raiseTicks, plateTicks, puttingOn, now, raisedFrom);
    }

    public boolean isWorking(long now) {
        return now < stopTime;
    }

    /** Whether there is anything to see: the arms work, or are not folded yet. */
    public boolean isMoving(long now) {
        return now < stopTime + FOLD_TICKS;
    }

    /** How far up the arms are, 0 to 1. */
    public float raised(long now, float partialTick) {
        float up = Math.clamp((Math.min(now, stopTime) - startTime + (now < stopTime ? partialTick : 0.0F)) / raiseTicks, 0.0F, 1.0F);
        float folded = Math.max(0.0F, now - stopTime + partialTick) / FOLD_TICKS;
        return Math.max(0.0F, raisedFrom + (1.0F - raisedFrom) * up - (now < stopTime ? 0.0F : folded));
    }

    /** The position of {@link SuitUpTimeline}: 0 with nothing on, 1 with everything locked. It stops with the arms. */
    public float platePosition(long now, float partialTick) {
        float elapsed = Math.min(now - platesTime() + partialTick, stopTime - platesTime());
        return SuitUpTimeline.position(elapsed, plateTicks, puttingOn);
    }
}
