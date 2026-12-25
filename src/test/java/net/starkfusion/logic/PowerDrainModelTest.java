package net.starkfusion.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PowerDrainModelTest {
    @Test
    void heavierArmorDrainsMore() {
        assertEquals(5L, PowerDrainModel.baseDrainPerTick(20));
        assertEquals(3L, PowerDrainModel.baseDrainPerTick(12));
        assertEquals(0L, PowerDrainModel.baseDrainPerTick(0));
        assertTrue(PowerDrainModel.baseDrainPerTick(20) > PowerDrainModel.baseDrainPerTick(12));
    }

    @Test
    void ascendingCostsMore() {
        assertEquals(120L, PowerDrainModel.flightDrainPerTick(false));
        assertEquals(200L, PowerDrainModel.flightDrainPerTick(true));
    }

    @Test
    void glideIsCheap() {
        assertEquals(10L, PowerDrainModel.glideDrainPerTick());
        assertTrue(PowerDrainModel.glideDrainPerTick() < PowerDrainModel.flightDrainPerTick(false));
    }

    @Test
    void hoverCostsTwentyPerTick() {
        assertEquals(20L, PowerDrainModel.hoverDrainPerTick());
    }

    @Test
    void t1ForcesCooldownAfter200Ticks() {
        FlightLimiter limiter = FlightLimiter.IDLE;
        for (int i = 0; i < 199; i++) {
            limiter = limiter.next(true, ReactorTier.T1_CAVE);
        }
        assertTrue(limiter.canFly(ReactorTier.T1_CAVE), "199 ticks of flight should still be allowed");
        limiter = limiter.next(true, ReactorTier.T1_CAVE);
        assertFalse(limiter.canFly(ReactorTier.T1_CAVE), "200 continuous ticks should force a cooldown");
        for (int i = 0; i < 99; i++) {
            limiter = limiter.next(false, ReactorTier.T1_CAVE);
        }
        assertFalse(limiter.canFly(ReactorTier.T1_CAVE), "cooldown lasts 100 ticks");
        limiter = limiter.next(false, ReactorTier.T1_CAVE);
        assertTrue(limiter.canFly(ReactorTier.T1_CAVE), "flight allowed again after 100 ticks of cooldown");
    }

    @Test
    void landingResetsContinuousFlight() {
        FlightLimiter limiter = FlightLimiter.IDLE;
        for (int i = 0; i < 150; i++) {
            limiter = limiter.next(true, ReactorTier.T1_CAVE);
        }
        limiter = limiter.next(false, ReactorTier.T1_CAVE);
        for (int i = 0; i < 150; i++) {
            limiter = limiter.next(true, ReactorTier.T1_CAVE);
        }
        assertTrue(limiter.canFly(ReactorTier.T1_CAVE), "a landing should restart the continuous count");
    }

    @Test
    void t2NeverLimited() {
        FlightLimiter limiter = FlightLimiter.IDLE;
        for (int i = 0; i < 10_000; i++) {
            limiter = limiter.next(true, ReactorTier.T2_PALLADIUM);
            assertTrue(limiter.canFly(ReactorTier.T2_PALLADIUM));
        }
        assertEquals(FlightLimiter.IDLE, limiter);
    }

    @Test
    void groundedKeepsCoolingDown() {
        FlightLimiter cooling = new FlightLimiter(0, 100);
        assertEquals(new FlightLimiter(0, 99), cooling.grounded());
        assertEquals(FlightLimiter.IDLE, new FlightLimiter(0, 1).grounded());
        assertEquals(FlightLimiter.IDLE, new FlightLimiter(150, 0).grounded());
    }
}
