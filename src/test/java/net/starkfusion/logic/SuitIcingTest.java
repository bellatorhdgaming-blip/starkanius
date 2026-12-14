package net.starkfusion.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SuitIcingTest {
    private static SuitIcing fly(SuitIcing icing, int ticks, double y) {
        for (int i = 0; i < ticks; i++) {
            icing = icing.next(true, y);
        }
        return icing;
    }

    @Test
    void icesAfter100TicksAbove200() {
        SuitIcing icing = fly(SuitIcing.CLEAR, 99, 201.0);
        assertFalse(icing.iced(), "99 ticks above y=200 is not enough");
        icing = icing.next(true, 201.0);
        assertTrue(icing.iced(), "100 ticks above y=200 should ice the suit");
    }

    @Test
    void exactly200DoesNotCount() {
        assertFalse(fly(SuitIcing.CLEAR, 500, 200.0).iced());
    }

    @Test
    void droppingBelowResetsTheCount() {
        SuitIcing icing = fly(SuitIcing.CLEAR, 99, 210.0);
        icing = icing.next(true, 190.0);
        assertEquals(SuitIcing.CLEAR, icing);
        assertFalse(fly(icing, 99, 210.0).iced(), "the count starts over after dipping below y=200");
    }

    @Test
    void onlyCountsWhileFlying() {
        SuitIcing icing = SuitIcing.CLEAR;
        for (int i = 0; i < 300; i++) {
            icing = icing.next(false, 250.0);
        }
        assertFalse(icing.iced(), "standing on a mountain does not ice the suit");
    }

    @Test
    void staysIcedUntilBelow180() {
        SuitIcing icing = fly(SuitIcing.CLEAR, 100, 210.0);
        icing = icing.next(false, 190.0).next(false, 180.0);
        assertTrue(icing.iced(), "y=190 and y=180 are not low enough to thaw");
        icing = icing.next(false, 179.9);
        assertEquals(SuitIcing.CLEAR, icing, "below y=180 the ice is gone");
    }
}
