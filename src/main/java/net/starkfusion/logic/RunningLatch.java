package net.starkfusion.logic;

/**
 * Whether a machine counts as running for its sounds. It starts at the first working tick and stops after
 * {@link #GRACE_TICKS} ticks in a row without work, so a machine that is short on power, or whose buffer drains a little
 * at a time, does not start and stop its sound over and over.
 */
public final class RunningLatch {
    public static final int GRACE_TICKS = 20;

    public enum Change {
        NONE, STARTED, STOPPED
    }

    private boolean running;
    private int idleTicks;

    public boolean running() {
        return running;
    }

    /** Sets the state without a change, for a machine that is loaded from disk or synced to a client. */
    public void restore(boolean value) {
        running = value;
        idleTicks = 0;
    }

    /** One tick; {@code worked} tells whether the machine did its work in it. */
    public Change update(boolean worked) {
        if (worked) {
            idleTicks = 0;
            if (!running) {
                running = true;
                return Change.STARTED;
            }
        } else if (running && ++idleTicks >= GRACE_TICKS) {
            restore(false);
            return Change.STOPPED;
        }
        return Change.NONE;
    }
}
