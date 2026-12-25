package net.starkfusion.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.starkfusion.logic.FlightMoves.Contact;
import net.starkfusion.logic.FlightMoves.Sneak;
import org.junit.jupiter.api.Test;

class FlightMovesTest {
    @Test
    void sneakBrakesFastFlight() {
        assertEquals(Sneak.BRAKE, FlightMoves.sneak(true, true, 0.0));
        assertEquals(Sneak.BRAKE, FlightMoves.sneak(true, true, 1.5), "also on the way up");
        assertEquals(Sneak.BRAKE, FlightMoves.sneak(true, true, -0.8), "0.8 is not over 0.8");
    }

    @Test
    void sneakInASteepDiveMeansLanding() {
        assertEquals(Sneak.LAND, FlightMoves.sneak(true, true, -0.81));
        assertEquals(Sneak.LAND, FlightMoves.sneak(true, true, -1.5));
    }

    @Test
    void sneakIsOrdinaryOtherwise() {
        assertEquals(Sneak.NOTHING, FlightMoves.sneak(false, true, 0.0), "slow flight");
        assertEquals(Sneak.NOTHING, FlightMoves.sneak(true, false, 0.0), "held since before, or not at all");
    }

    @Test
    void brakeStopsInFiveTicks() {
        double[] left = {0.8, 0.6, 0.4, 0.2, 0.0, 0.0};
        for (int tick = 1; tick <= left.length; tick++) {
            assertEquals(left[tick - 1], FlightMoves.speedLeft(tick), 1.0E-9, "tick " + tick);
        }
    }

    @Test
    void contactNeedsEverything() {
        assertEquals(Contact.LANDING, FlightMoves.contact(true, true, true, 0.81, true, 2_000L));
        assertEquals(Contact.ORDINARY, FlightMoves.contact(false, true, true, 1.5, true, 50_000L), "a suit that cannot, or is not ready");
        assertEquals(Contact.ORDINARY, FlightMoves.contact(true, false, true, 1.5, true, 50_000L), "not from fast flight");
        assertEquals(Contact.ORDINARY, FlightMoves.contact(true, true, false, 1.5, true, 50_000L), "without sneak");
        assertEquals(Contact.ORDINARY, FlightMoves.contact(true, true, true, 0.8, true, 50_000L), "too slow");
        assertEquals(Contact.ORDINARY, FlightMoves.contact(true, true, true, 1.5, false, 50_000L), "water or slime");
    }

    @Test
    void contactWithoutPowerIsAFall() {
        assertEquals(Contact.FALL, FlightMoves.contact(true, true, true, 1.5, true, 1_999L));
        assertEquals(Contact.ORDINARY, FlightMoves.contact(true, true, true, 0.5, true, 0L), "a slow one never costs anything");
    }

    @Test
    void hoverMovesOneWholeBlock() {
        assertEquals(65.37, FlightMoves.nextHoverHeight(64.37, true, false, true), 1.0E-9);
        assertEquals(63.37, FlightMoves.nextHoverHeight(64.37, false, true, true), 1.0E-9);
        assertEquals(64.37, FlightMoves.nextHoverHeight(64.37, true, false, false), "no room");
        assertEquals(64.37, FlightMoves.nextHoverHeight(64.37, false, false, true), "no key");
        assertEquals(64.37, FlightMoves.nextHoverHeight(64.37, true, true, true), "both keys");
    }
}
