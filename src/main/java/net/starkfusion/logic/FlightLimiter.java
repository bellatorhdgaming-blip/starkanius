package net.starkfusion.logic;

/**
 * Limits continuous powered flight for reactors that cannot sustain it. A T1 reactor may fly
 * {@link ReactorTier#maxContinuousFlightTicks()} ticks in a row and is then grounded for
 * {@link ReactorTier#flightCooldownTicks()}; tiers without a limit (a non-positive maximum) are never limited.
 * Landing for a single tick restarts the continuous count.
 */
public record FlightLimiter(int flownTicks, int cooldownLeft) {
    public static final FlightLimiter IDLE = new FlightLimiter(0, 0);

    public FlightLimiter {
        if (flownTicks < 0 || cooldownLeft < 0) {
            throw new IllegalArgumentException("Flight limiter values must not be negative");
        }
    }

    /** State after one tick in which the entity was ({@code flying}) or was not in powered flight. */
    public FlightLimiter next(boolean flying, ReactorTier tier) {
        int max = tier.maxContinuousFlightTicks();
        if (max <= 0) {
            return IDLE;
        }
        if (cooldownLeft > 0) {
            return new FlightLimiter(0, cooldownLeft - 1);
        }
        if (!flying) {
            return IDLE;
        }
        int flown = flownTicks + 1;
        return flown >= max ? new FlightLimiter(0, tier.flightCooldownTicks()) : new FlightLimiter(flown, 0);
    }

    /** State after one tick with no suit worn: a running cooldown keeps counting down, nothing else carries over. */
    public FlightLimiter grounded() {
        return cooldownLeft > 0 ? new FlightLimiter(0, cooldownLeft - 1) : IDLE;
    }

    public boolean canFly(ReactorTier tier) {
        return tier.maxContinuousFlightTicks() <= 0 || cooldownLeft == 0;
    }
}
