package net.starkfusion.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DescentTest {
    private static Descent after(double... heightChanges) {
        Descent descent = new Descent();
        for (double change : heightChanges) {
            descent.airborne(change);
        }
        return descent;
    }

    @Test
    void theGroundDoesNotSlowTheMeasuredSpeed() {
        assertEquals(1.2, after(-1.2, -1.2, -1.2).speedAtContact(-0.1), 1.0E-9);
    }

    @Test
    void onlyTheLastTicksCount() {
        assertEquals(0.3, after(-1.5, -1.5, -0.3, -0.3, -0.3).speedAtContact(-0.1), 1.0E-9, "slowed down in time");
        assertEquals(0.0, after(1.0, 1.0, 1.0).speedAtContact(0.0), 1.0E-9, "on the way up");
        assertEquals(0.0, new Descent().speedAtContact(0.0), 1.0E-9, "just started");
    }

    @Test
    void lateMessagesDoNotChangeTheSpeed() {
        assertEquals(1.2, after(-1.2, 0.0, -2.4).speedAtContact(-0.5), 1.0E-9, "a fast fall in jerks is fast");
        assertEquals(1.2, after(0.0, 0.0, 0.0).speedAtContact(-4.8), 1.0E-9, "all of it with the landing");
        assertTrue(after(-0.5, 0.0, -1.0).speedAtContact(-0.5) <= FlightMoves.FAST_FALL, "a slow one in jerks is slow");
    }

    @Test
    void distanceIsThatOfTheSteepPart() {
        assertEquals(6.0, after(-0.2, -0.2, -0.2, -2.0, -2.0, -2.0).distance(0.0), 1.0E-9);
        assertEquals(6.5, after(-2.0, -2.0, -2.0).distance(-0.5), 1.0E-9);
        assertEquals(0.0, after(-2.0, -2.0, 1.0, 1.0, 1.0).distance(0.0), 1.0E-9, "climbed again");
    }

    @Test
    void aTeleportIsNoFall() {
        assertEquals(0.0, after(-1.0, -1.0, -60.0).speedAtContact(0.0), 1.0E-9);
        assertEquals(0.0, after(-1.0, -1.0, -60.0).distance(0.0), 1.0E-9);
    }

    @Test
    void steepIsOverTheLastTicks() {
        assertTrue(after(-1.2, 0.0, -2.4).isSteep(), "also in jerks");
        assertFalse(after(-1.2, -0.5, -0.3).isSteep(), "slowed down");
        assertFalse(after(-0.8, -0.8, -0.8).isSteep(), "0.8 is not over 0.8");
        assertFalse(new Descent().isSteep());
    }

    @Test
    void clearForgets() {
        Descent descent = after(-1.5, -1.5, -1.5);
        descent.clear();
        assertEquals(0.0, descent.speedAtContact(0.0), 1.0E-9);
        assertEquals(0.0, descent.distance(0.0), 1.0E-9);
    }
}
