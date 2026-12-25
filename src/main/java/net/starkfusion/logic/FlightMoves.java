package net.starkfusion.logic;

/** What the keys and the ground mean to a flying suit. Pure Java so it can be unit tested without Minecraft. */
public final class FlightMoves {
    /** Blocks per tick straight down; only above this is a dive steep, and the end of it a landing. */
    public static final double FAST_FALL = 0.8;
    /** FE for one superhero landing. */
    public static final int LANDING_COST = 2_000;
    /** Ticks the pose of a superhero landing is drawn. */
    public static final int LANDING_POSE_TICKS = 12;
    /** Blocks around a superhero landing in which hostile monsters are pushed away. */
    public static final double LANDING_PUSH_RANGE = 3.0;
    public static final double LANDING_PUSH = 1.0;
    /** Ticks from full speed to a stop. */
    public static final int BRAKE_TICKS = 5;
    /** Blocks per tick sideways on the precision hover, half of a walk. */
    public static final double HOVER_SPEED = 0.1;
    /** Blocks per tick up or down on the precision hover, so a step of one block takes five ticks. */
    public static final double HOVER_STEP_SPEED = 0.2;

    /** Blocks in a tick from which it is a push. More than one step, so a message that comes a tick late is none. */
    private static final double HOVER_PUSH = 0.25;

    private FlightMoves() {
    }

    /** What pressing sneak in flight does. */
    public enum Sneak {
        /** What it always does in Palladium's flight: go down. */
        NOTHING,
        BRAKE,
        /** The dive goes on, and ends in a superhero landing. */
        LAND
    }

    /** What touching the ground is. */
    public enum Contact {
        /** Whatever Palladium and the game make of it. */
        ORDINARY,
        LANDING,
        /** A superhero landing nobody can pay for: the fall hurts. */
        FALL
    }

    /** {@code pressed}: the key went down in this tick. Held since before the fast flight, it is no order to brake. */
    public static Sneak sneak(boolean fast, boolean pressed, double verticalSpeed) {
        if (!fast || !pressed) {
            return Sneak.NOTHING;
        }
        return verticalSpeed < -FAST_FALL ? Sneak.LAND : Sneak.BRAKE;
    }

    /** The share of the speed that is left in tick {@code tick} (from 1) of the air brake. */
    public static double speedLeft(int tick) {
        return Math.max(0.0, 1.0 - (double) tick / BRAKE_TICKS);
    }

    /**
     * @param canLand    the suit knows how, and is ready
     * @param fast       the dive began in fast flight
     * @param fallSpeed  blocks per tick downwards before the ground, see {@link Descent}
     * @param firmGround neither a fluid nor a block that catches the fall itself
     * @param stored     FE in the battery, without the reserve
     */
    public static Contact contact(boolean canLand, boolean fast, boolean sneaking, double fallSpeed, boolean firmGround, long stored) {
        if (!canLand || !fast || !sneaking || !firmGround || fallSpeed <= FAST_FALL) {
            return Contact.ORDINARY;
        }
        return stored >= LANDING_COST ? Contact.LANDING : Contact.FALL;
    }

    /**
     * The height to hold after the keys that went down in this tick. A step is one whole block, except that a step down
     * goes to the ground when that is nearer.
     *
     * @param free blocks without anything in the way in the direction of the key, at least up to one
     */
    public static double nextHoverHeight(double height, boolean up, boolean down, double free) {
        if (up == down) {
            return height;
        }
        if (free >= 1.0 - 1.0E-6) {
            return height + (up ? 1.0 : -1.0);
        }
        return up ? height : height - Math.max(0.0, free);
    }

    /**
     * The height to hold after a tick that moved the player {@code moved} blocks up. When that is not the {@code climbed}
     * blocks of the hover itself, something else moved them, and the hover goes on from there. How far away the height
     * is says nothing: after some quick steps it is many blocks.
     */
    public static double heldHeight(double height, double moved, double climbed) {
        double push = moved - climbed;
        return Math.abs(push) > HOVER_PUSH ? height + push : height;
    }
}
