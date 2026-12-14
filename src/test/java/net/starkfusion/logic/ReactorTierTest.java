package net.starkfusion.logic;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ReactorTierTest {
    @Test
    void t1HasShortFlight() {
        assertEquals(200, ReactorTier.T1_CAVE.maxContinuousFlightTicks());
        assertEquals(100, ReactorTier.T1_CAVE.flightCooldownTicks());
    }

    @Test
    void t2HasUnlimitedFlight() {
        assertEquals(-1, ReactorTier.T2_PALLADIUM.maxContinuousFlightTicks());
        assertEquals(0, ReactorTier.T2_PALLADIUM.flightCooldownTicks());
    }

    @Test
    void capacitiesMatchSpec() {
        assertEquals(100_000L, ReactorTier.T1_CAVE.capacity());
        assertEquals(400_000L, ReactorTier.T2_PALLADIUM.capacity());
        assertEquals(20, ReactorTier.T1_CAVE.chargePerTick());
        assertEquals(80, ReactorTier.T2_PALLADIUM.chargePerTick());
        assertTrue(ReactorTier.T1_CAVE.usesPalladium());
        assertTrue(ReactorTier.T2_PALLADIUM.usesPalladium());
    }

    @Test
    void noneCannotCharge() {
        assertEquals(0L, ReactorTier.NONE.capacity());
        assertEquals(0, ReactorTier.NONE.chargePerTick());
        assertFalse(ReactorTier.NONE.usesPalladium());
        assertEquals(0, ReactorTier.NONE.maxContinuousFlightTicks());
    }

    @Test
    void depletedCoreStopsAtZero() {
        // ArcReactorData needs Minecraft classes, so its tick()/isDepleted() delegate to CoreFuel, tested here.
        int left = CoreFuel.tick(ReactorTier.T2_PALLADIUM, CoreFuel.tick(ReactorTier.T2_PALLADIUM, 1));
        assertEquals(0, left);
        assertTrue(CoreFuel.isDepleted(ReactorTier.T2_PALLADIUM, left));
    }

    @Test
    void t1NeverDepletes() {
        assertEquals(0, CoreFuel.tick(ReactorTier.T1_CAVE, 0));
        assertEquals(5, CoreFuel.tick(ReactorTier.T1_CAVE, 5));
        assertFalse(CoreFuel.isDepleted(ReactorTier.T1_CAVE, 0));
    }

    @Test
    void namesDecodeInAnyCaseAndUnknownNamesAreEmpty() {
        assertEquals("t1_cave", ReactorTier.T1_CAVE.serializedName());
        assertEquals(java.util.Optional.of(ReactorTier.T2_PALLADIUM), ReactorTier.byName("t2_palladium"));
        assertEquals(java.util.Optional.of(ReactorTier.T2_PALLADIUM), ReactorTier.byName("T2_PALLADIUM"));
        assertTrue(ReactorTier.byName("t9_vibranium").isEmpty());
        assertEquals(java.util.Optional.of(ReactorTier.NONE), ReactorTier.byId(0));
        assertTrue(ReactorTier.byId(-1).isEmpty());
        assertTrue(ReactorTier.byId(ReactorTier.values().length).isEmpty());
    }
}
