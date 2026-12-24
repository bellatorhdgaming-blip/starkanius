package net.starkfusion.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class HelmetOpenProgressTest {
    @Test
    void halfwayIsHalfInBothDirections() {
        assertEquals(0.5F, HelmetOpenProgress.of(4, 8, true));
        assertEquals(0.5F, HelmetOpenProgress.of(4, 8, false), "a closing helmet counts down, so 4 of 8 is still half open");
    }

    @Test
    void endsAreExact() {
        assertEquals(0.0F, HelmetOpenProgress.of(0, 8, false));
        assertEquals(1.0F, HelmetOpenProgress.of(8, 8, true));
    }

    @Test
    void timerOutsideTheDurationIsClamped() {
        assertEquals(1.0F, HelmetOpenProgress.of(20, 8, true));
        assertEquals(0.0F, HelmetOpenProgress.of(-3, 8, false));
        assertEquals(0.0F, HelmetOpenProgress.of(-3, 8, true));
    }

    @Test
    void withoutDurationItIsOpenOrClosed() {
        assertEquals(1.0F, HelmetOpenProgress.of(0, 0, true));
        assertEquals(0.0F, HelmetOpenProgress.of(1, 0, false));
        assertEquals(1.0F, HelmetOpenProgress.of(0, -1, true));
    }

    @Test
    void partialTicksFollowTheDirection() {
        assertEquals(4.5F / 8.0F, HelmetOpenProgress.of(4, 8, true, 0.5F));
        assertEquals(3.5F / 8.0F, HelmetOpenProgress.of(4, 8, false, 0.5F));
        assertEquals(1.0F, HelmetOpenProgress.of(8, 8, true, 0.5F), "a settled open mask does not move");
        assertEquals(0.0F, HelmetOpenProgress.of(0, 8, false, 0.5F), "a settled closed mask does not move");
        assertEquals(1.0F, HelmetOpenProgress.of(0, 0, true, 0.5F));
    }
}
