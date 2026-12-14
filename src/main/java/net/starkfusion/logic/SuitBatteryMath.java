package net.starkfusion.logic;

/**
 * Suit battery arithmetic on plain longs. Pure Java so it can be unit tested without Minecraft.
 * Energy is split into a normal part ({@code stored}) and a small emergency reserve ({@code reserve}).
 */
public final class SuitBatteryMath {
    private SuitBatteryMath() {
    }

    /** Pure battery contents; the Minecraft-facing component delegates to this. */
    public record Charge(long stored, long reserve) {
        public static final Charge EMPTY = new Charge(0L, 0L);

        public Charge {
            if (stored < 0 || reserve < 0) {
                throw new IllegalArgumentException("Battery values must not be negative");
            }
        }

        public long total() {
            return stored + reserve;
        }
    }

    /** Reserve size: 2 % of capacity. */
    public static long reserveSize(long capacity) {
        return Math.max(0L, capacity) / 50L;
    }

    /** Adds {@code amount}, filling stored up to {@code capacity - reserveSize} and then the reserve. */
    public static Charge charge(Charge b, long amount, long capacity) {
        Charge c = clampToCapacity(b, capacity);
        if (amount <= 0) {
            return c;
        }
        long reserveMax = reserveSize(capacity);
        long storedMax = Math.max(0L, capacity) - reserveMax;
        long toStored = Math.min(amount, storedMax - c.stored());
        long toReserve = Math.min(amount - toStored, reserveMax - c.reserve());
        return new Charge(c.stored() + toStored, c.reserve() + toReserve);
    }

    /** Removes up to {@code amount} from stored, and from the reserve only when {@code allowReserve}. */
    public static Charge drain(Charge b, long amount, boolean allowReserve) {
        if (amount <= 0) {
            return b;
        }
        long fromStored = Math.min(amount, b.stored());
        long fromReserve = allowReserve ? Math.min(amount - fromStored, b.reserve()) : 0L;
        return new Charge(b.stored() - fromStored, b.reserve() - fromReserve);
    }

    /** Charge level 0-100 based on stored plus reserve; 0 when capacity is zero. */
    public static int percent(Charge b, long capacity) {
        if (capacity <= 0) {
            return 0;
        }
        long total = Math.min(b.total(), capacity);
        return (int) (total * 100L / capacity);
    }

    /** Trims the battery to a (possibly lower) capacity, e.g. after the reactor tier drops. */
    public static Charge clampToCapacity(Charge b, long capacity) {
        long reserveMax = reserveSize(capacity);
        long storedMax = Math.max(0L, capacity) - reserveMax;
        long stored = Math.min(b.stored(), storedMax);
        long reserve = Math.min(b.reserve(), reserveMax);
        return stored == b.stored() && reserve == b.reserve() ? b : new Charge(stored, reserve);
    }

    /**
     * Fits a battery to a (possibly different) reactor's capacity without losing energy that still fits. Within capacity,
     * reserve above the new reserve size moves into stored, and stored above its share moves into the reserve. Over
     * capacity, the battery is trimmed to full: stored at its share and the reserve topped up. Capacity 0 (no reactor)
     * leaves the battery as it is.
     */
    public static Charge rebalance(Charge b, long capacity) {
        if (capacity <= 0) {
            return b;
        }
        long reserveMax = reserveSize(capacity);
        long storedMax = capacity - reserveMax;
        if (b.total() > capacity) {
            return new Charge(storedMax, reserveMax);
        }
        long reserve = Math.min(b.reserve(), reserveMax);
        long stored = b.stored() + (b.reserve() - reserve);
        if (stored > storedMax) {
            reserve += stored - storedMax;
            stored = storedMax;
        }
        return stored == b.stored() && reserve == b.reserve() ? b : new Charge(stored, reserve);
    }
}
