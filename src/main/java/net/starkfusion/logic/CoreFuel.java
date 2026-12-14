package net.starkfusion.logic;

/** Palladium core consumption rules, kept free of Minecraft so they can be unit tested. */
public final class CoreFuel {
    private CoreFuel() {
    }

    /** Core ticks left after one tick: only T2 burns fuel, never below zero. */
    public static int tick(ReactorTier tier, int coreTicksLeft) {
        if (tier != ReactorTier.T2_PALLADIUM || coreTicksLeft <= 0) {
            return Math.max(0, coreTicksLeft);
        }
        return coreTicksLeft - 1;
    }

    public static boolean isDepleted(ReactorTier tier, int coreTicksLeft) {
        return tier == ReactorTier.T2_PALLADIUM && coreTicksLeft <= 0;
    }
}
