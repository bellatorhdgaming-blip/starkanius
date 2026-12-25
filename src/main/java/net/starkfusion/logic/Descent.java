package net.starkfusion.logic;

/**
 * How fast and how far someone has come down, measured from their height once a tick. The tick that ends on the ground
 * is cut short by it, so the speed is that of the ticks before. Over a few of them, because the messages about a
 * player's movement can come late and then several at once.
 */
public final class Descent {
    private static final int WINDOW = 3;
    /** Nothing flies this far in a tick; it is a teleport. */
    private static final double TELEPORT = 10.0;

    private final double[] changes = new double[WINDOW];
    private int ticks;
    private double steepDistance;

    /** One tick in the air. */
    public void airborne(double heightChange) {
        if (Math.abs(heightChange) > TELEPORT) {
            clear();
            return;
        }
        changes[ticks++ % WINDOW] = heightChange;
        if (heightChange < 0.0 && (heightChange < -FlightMoves.FAST_FALL || isSteep())) {
            steepDistance -= heightChange;
        } else if (heightChange != 0.0) {
            steepDistance = 0.0;
        }
    }

    /** Blocks per tick downwards before the tick that ended on the ground, in which the height changed by this much. */
    public double speedAtContact(double heightChange) {
        double before = average(0.0, 0);
        return Math.max(0.0, Math.abs(heightChange) > TELEPORT ? before : Math.max(before, average(heightChange, 1)));
    }

    /** Blocks the steep part of the descent was, with the last tick. */
    public double distance(double heightChange) {
        return steepDistance + (Math.abs(heightChange) > TELEPORT ? 0.0 : Math.max(0.0, -heightChange));
    }

    /** Whether the last ticks were a steep dive. */
    public boolean isSteep() {
        return average(0.0, 0) > FlightMoves.FAST_FALL + 1.0E-9; // A sum of three times 0.8 is a little more.
    }

    public void clear() {
        ticks = 0;
        steepDistance = 0.0;
    }

    private double average(double extra, int extraTicks) {
        int known = Math.min(ticks, WINDOW);
        double sum = extra;
        for (int i = 0; i < known; i++) {
            sum += changes[i];
        }
        return known == 0 ? 0.0 : -sum / (known + extraTicks);
    }
}
