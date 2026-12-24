package net.starkfusion.logic;

/**
 * How far a helmet mask is open, 0 (closed) to 1 (open), from Palladium's open timer. The timer counts up to the
 * duration while the helmet opens and down to 0 while it closes, so {@code timer / duration} is right both ways and a
 * helmet that is toggled halfway turns around where it is.
 */
public final class HelmetOpenProgress {
    private HelmetOpenProgress() {
    }

    /** Progress at a whole tick. A helmet without a duration is either open or closed. */
    public static float of(int timer, int duration, boolean opened) {
        return of(timer, duration, opened, 0.0F);
    }

    /** Progress {@code partialTick} (0 to 1) into the next tick, moving the way {@code opened} says. */
    public static float of(int timer, int duration, boolean opened, float partialTick) {
        if (duration <= 0) {
            return opened ? 1.0F : 0.0F;
        }
        if (timer < 0) {
            return 0.0F;
        }
        float moved = opened ? timer + partialTick : timer - partialTick;
        return Math.clamp(moved / duration, 0.0F, 1.0F);
    }
}
