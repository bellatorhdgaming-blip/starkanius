package net.starkfusion.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RerouteMathTest {
    @Test
    void damageIsStoredOver10000CappedAt40() {
        assertEquals(30.0F, RerouteMath.damage(300_000L));
        assertEquals(2.5F, RerouteMath.damage(25_000L));
        assertEquals(40.0F, RerouteMath.damage(400_000L));
        assertEquals(40.0F, RerouteMath.damage(10_000_000L));
        assertEquals(0.0F, RerouteMath.damage(0L));
    }

    @Test
    void needsAQuarterOfCapacity() {
        long t2 = ReactorTier.T2_PALLADIUM.capacity();
        assertTrue(RerouteMath.canFire(t2 / 4, t2), "exactly 25 % is enough");
        assertFalse(RerouteMath.canFire(t2 / 4 - 1, t2), "just under 25 % is not");
        assertFalse(RerouteMath.canFire(0L, 0L), "no reactor, no reroute");
        assertFalse(RerouteMath.canFire(50_000L, 0L), "stored power without a reactor has no percentage to meet");
    }
}
