package net.starkfusion.logic;

/** The ways to get into a suit, and the ticks each takes. {@link #MANUAL} never takes a suit off. */
public enum SuitUpMethod {
    /** The pieces were put on by hand. Always the slowest for a Mark, so the right equipment is worth building. */
    MANUAL(60, 60),
    /** The Mark V unfolds from its case, or folds back into it. */
    SUITCASE(50, 40),
    /** The arms of the assembly platform. The time the plates take; {@link GantryMotion} has the whole of it. */
    GANTRY(70, 70);

    /** By hand, the bolts of a Mark I take one man this long. */
    private static final int MARK_1_ALONE_TICKS = 120;
    /** By hand, a Mark II or III, which was made for the arms of the assembly platform. */
    private static final int WITHOUT_ARMS_TICKS = 100;

    private final int ticksOn;
    private final int ticksOff;

    SuitUpMethod(int ticksOn, int ticksOff) {
        this.ticksOn = ticksOn;
        this.ticksOff = ticksOff;
    }

    public int ticks(boolean puttingOn) {
        return puttingOn ? ticksOn : ticksOff;
    }

    /** Whether a Mark, named as in the item ids ({@code mark_3}), can be put on this way. */
    public boolean fits(String mark) {
        return switch (this) {
            case MANUAL -> true;
            case SUITCASE -> mark.equals("mark_5");
            case GANTRY -> mark.equals("mark_2") || mark.equals("mark_3") || mark.equals("mark_6");
        };
    }

    /** From the start until the suit is ready. {@code alone} in a Mark I takes longer by hand. */
    public int ticksOn(String mark, boolean alone) {
        return switch (this) {
            case MANUAL -> switch (mark) {
                case "mark_1" -> alone ? MARK_1_ALONE_TICKS : ticksOn;
                case "mark_2", "mark_3" -> WITHOUT_ARMS_TICKS;
                default -> ticksOn;
            };
            case SUITCASE -> ticksOn;
            case GANTRY -> (int) GantryMotion.begin(0L, GantryMotion.isQuick(mark), true, 0.0F).endTime();
        };
    }
}
