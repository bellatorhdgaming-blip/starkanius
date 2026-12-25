package net.starkfusion.logic;

import org.jspecify.annotations.Nullable;

/**
 * Which parts of the suit HUD show. It lights up step by step when a suit-up is finished or the mask closes, one start
 * at a time, and goes dark when the mask opens, the helmet comes off or a suit-up begins. A suit that is simply there,
 * as when the player joins the world in it, has the finished HUD at once. Fed one reading each client tick.
 */
public final class HudStartup {
    /** Ticks from the frame to the closing JARVIS line. */
    public static final int DURATION = 30;
    /** The same with the client's short animation. */
    public static final int SHORT_DURATION = 15;
    /** The client sees the fourth piece before the server says that a suit-up began. The HUD stays dark this long. */
    public static final int SUIT_UP_WAIT = 20;

    /** The steps, in order. */
    public enum Step {
        FRAME, POWER, FLIGHT, WEAPONS, MESSAGE
    }

    /**
     * What the client sees this tick.
     *
     * @param helmetOn    a helmet with a mask is worn with a chest piece that has JARVIS
     * @param maskClosed  that mask is all the way down
     * @param suitUpGoing a suit is going on or coming off
     * @param suitedUp    the whole suit is on and nothing is going on
     * @param justJoined  the player has just come into the world, so nothing that is seen now was put on now
     * @param comingOff   the suit that is moving is coming off. If it stays on after all, nothing was put on
     */
    public record Reading(boolean helmetOn, boolean maskClosed, boolean suitUpGoing, boolean suitedUp, boolean justJoined,
                          boolean comingOff) {
        private static final Reading NOTHING = new Reading(false, false, false, false, false, false);
    }

    private enum Phase {
        DARK, STARTING, ON
    }

    private Phase phase = Phase.DARK;
    private Reading last = Reading.NOTHING;
    private int age;
    private int duration = DURATION;
    private int waited;
    private boolean waiting;

    /** One tick. Returns the step that appeared now, or {@code null}; a HUD that is shown finished has no steps. */
    public @Nullable Step tick(Reading now, int durationTicks) {
        Reading before = last;
        last = now;
        if (!now.helmetOn() || !now.maskClosed() || now.suitUpGoing()) {
            phase = Phase.DARK;
            waiting = false;
            return null;
        }
        switch (phase) {
            case DARK -> {
                boolean maskFellShut = before.helmetOn() && !before.maskClosed();
                boolean stayedOn = before.comingOff();
                boolean suitUpFinished = before.suitUpGoing() && !stayedOn && now.suitedUp();
                if (maskFellShut || suitUpFinished) {
                    phase = Phase.STARTING;
                    age = 0;
                    duration = durationTicks;
                    waiting = false;
                    return Step.FRAME;
                }
                if (now.suitedUp() && !before.suitedUp() && !now.justJoined() && !stayedOn) {
                    waiting = true;
                    waited = 0;
                }
                if (!waiting || waited++ >= SUIT_UP_WAIT) {
                    phase = Phase.ON;
                    waiting = false;
                }
                return null;
            }
            case STARTING -> {
                age++;
                if (age >= duration) {
                    phase = Phase.ON;
                }
                for (Step step : Step.values()) {
                    if (age == startOf(step)) {
                        return step;
                    }
                }
                return null;
            }
            default -> {
                return null;
            }
        }
    }

    private int startOf(Step step) {
        return step.ordinal() * duration / (Step.values().length - 1);
    }

    public boolean shows(Step step) {
        return phase == Phase.ON || phase == Phase.STARTING && age >= startOf(step);
    }

    /** Whether the HUD is lighting up right now. */
    public boolean running() {
        return phase == Phase.STARTING;
    }

    /** How far the frame has been drawn, 0 to 1. It is whole when the next step shows. */
    public float frameProgress(float partialTick) {
        return switch (phase) {
            case DARK -> 0.0F;
            case STARTING -> Math.min(1.0F, (age + partialTick) / startOf(Step.POWER));
            case ON -> 1.0F;
        };
    }

    /** Another player entity: what was seen before says nothing about it. */
    public void reset() {
        phase = Phase.DARK;
        last = Reading.NOTHING;
        waiting = false;
    }
}
