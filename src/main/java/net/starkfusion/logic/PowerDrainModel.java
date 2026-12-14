package net.starkfusion.logic;

/** Suit energy use per tick. Pure Java so it can be unit tested without Minecraft. */
public final class PowerDrainModel {
    /** FE per tick while flying level or descending. */
    public static final long FLIGHT_DRAIN = 120L;
    /** FE per tick while climbing. */
    public static final long ASCENDING_FLIGHT_DRAIN = 200L;

    private PowerDrainModel() {
    }

    /** Life support and servos: a quarter FE per armor point, so the heavy Mark I is the dearest to walk in. */
    public static long baseDrainPerTick(int totalArmorPoints) {
        return Math.max(0, totalArmorPoints) / 4;
    }

    public static long flightDrainPerTick(boolean ascending) {
        return ascending ? ASCENDING_FLIGHT_DRAIN : FLIGHT_DRAIN;
    }
}
