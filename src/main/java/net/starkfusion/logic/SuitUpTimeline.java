package net.starkfusion.logic;

/**
 * When the plates of a suit move. A suit-up has a position from 0 (nothing on) to 1 (everything locked); each plate moves
 * in a part of it, given as a start and an end in the render layers that tools/textures/gen_suits.py writes. Taking a suit
 * off is the same movement played backwards.
 */
public enum SuitUpTimeline {
    /** Mark V out of its case: chest, arms and hips, legs, boots, helmet, mask. */
    UNFOLD(0.3F, 0.52F, 0.66F, 0.78F, 0.88F, 1.0F),
    /** Every other suit, from the ground up: boots, legs, chest, arms, helmet, mask. */
    BOTTOM_UP(0.2F, 0.4F, 0.6F, 0.76F, 0.88F, 1.0F);

    private final float[] landings;

    SuitUpTimeline(float... landings) {
        this.landings = landings;
    }

    /** Where the last plate of each group locks, in order. */
    public float[] landings() {
        return landings.clone();
    }

    /** Whether a group locks, or lets go, when the position goes from one value to the other. */
    public boolean landsBetween(float from, float to) {
        float low = Math.min(from, to);
        float high = Math.max(from, to);
        for (float landing : landings) {
            if (landing > low && landing <= high) {
                return true;
            }
        }
        return false;
    }

    /** The position {@code elapsedTicks} into a suit-up of {@code durationTicks}, from 1 to 0 when the suit comes off. */
    public static float position(float elapsedTicks, int durationTicks, boolean puttingOn) {
        float done = durationTicks <= 0 ? 1.0F : Math.clamp(elapsedTicks / durationTicks, 0.0F, 1.0F);
        return puttingOn ? done : 1.0F - done;
    }

    /**
     * The short animation: the plates move in half the time, from the first moment, on and off alike. It never changes
     * when the suit is ready.
     */
    public static float shortened(float position, boolean puttingOn) {
        return puttingOn ? Math.min(1.0F, 2.0F * position) : Math.max(0.0F, 2.0F * position - 1.0F);
    }

    /** How far a movement has come, 0 to 1. It starts at once and slows down before it stops. */
    public static float progress(float elapsedTicks, float partialTick, float startTick, float durationTicks) {
        float since = elapsedTicks + partialTick - startTick;
        if (durationTicks <= 0.0F) {
            return since >= 0.0F ? 1.0F : 0.0F;
        }
        float left = 1.0F - Math.clamp(since / durationTicks, 0.0F, 1.0F);
        return 1.0F - left * left;
    }
}
