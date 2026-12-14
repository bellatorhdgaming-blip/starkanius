package net.starkfusion.logic;

/**
 * "Reroute everything": the whole stored charge goes into one repulsor shot. Damage is {@code stored / 10 000},
 * capped at {@link #MAX_DAMAGE}, and the shot needs at least {@link #MIN_PERCENT} % of the reactor's capacity stored.
 */
public final class RerouteMath {
    public static final long FE_PER_DAMAGE = 10_000L;
    public static final float MAX_DAMAGE = 40.0F;
    public static final int MIN_PERCENT = 25;

    private RerouteMath() {
    }

    public static float damage(long stored) {
        return Math.min((float) stored / FE_PER_DAMAGE, MAX_DAMAGE);
    }

    /** At least {@link #MIN_PERCENT} % of {@code capacity} stored; without a reactor (capacity 0) never. */
    public static boolean canFire(long stored, long capacity) {
        return capacity > 0L && stored > 0L && stored * 100L >= capacity * MIN_PERCENT;
    }
}
