package net.starkfusion.logic;

import java.util.Locale;
import java.util.Optional;

/** Reactor power tiers. Pure Java so it can be unit tested without Minecraft. */
public enum ReactorTier {
    NONE(0L, 0, false, 0, 0),
    T1_CAVE(100_000L, 20, true, 200, 100),
    T2_PALLADIUM(400_000L, 80, true, -1, 0);

    private final long capacity;
    private final int chargePerTick;
    private final boolean usesPalladium;
    private final int maxContinuousFlightTicks;
    private final int flightCooldownTicks;

    ReactorTier(long capacity, int chargePerTick, boolean usesPalladium, int maxContinuousFlightTicks, int flightCooldownTicks) {
        this.capacity = capacity;
        this.chargePerTick = chargePerTick;
        this.usesPalladium = usesPalladium;
        this.maxContinuousFlightTicks = maxContinuousFlightTicks;
        this.flightCooldownTicks = flightCooldownTicks;
    }

    /** Suit battery capacity in FE. */
    public long capacity() {
        return capacity;
    }

    /** FE the reactor adds to the suit battery each tick. */
    public int chargePerTick() {
        return chargePerTick;
    }

    public boolean usesPalladium() {
        return usesPalladium;
    }

    /** Longest continuous flight in ticks; -1 means unlimited. */
    public int maxContinuousFlightTicks() {
        return maxContinuousFlightTicks;
    }

    public int flightCooldownTicks() {
        return flightCooldownTicks;
    }

    /** The name the tier is saved under: the enum name in lower case, e.g. {@code t1_cave}. */
    public String serializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The tier saved under {@code name}, in any letter case (older saves used the upper-case enum name). */
    public static Optional<ReactorTier> byName(String name) {
        for (ReactorTier tier : values()) {
            if (tier.name().equalsIgnoreCase(name)) {
                return Optional.of(tier);
            }
        }
        return Optional.empty();
    }

    /** The tier with this ordinal, used on the network. */
    public static Optional<ReactorTier> byId(int id) {
        ReactorTier[] tiers = values();
        return id >= 0 && id < tiers.length ? Optional.of(tiers[id]) : Optional.empty();
    }
}
