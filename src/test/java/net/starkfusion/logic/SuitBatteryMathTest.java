package net.starkfusion.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import net.starkfusion.logic.SuitBatteryMath.Charge;
import org.junit.jupiter.api.Test;

class SuitBatteryMathTest {
    private static final long CAP = ReactorTier.T2_PALLADIUM.capacity();

    @Test
    void chargeNeverExceedsCapacity() {
        Charge c = SuitBatteryMath.charge(Charge.EMPTY, 1_000_000L, CAP);
        assertEquals(392_000L, c.stored());
        assertEquals(8_000L, c.reserve());
    }

    @Test
    void chargeFillsStoredBeforeReserve() {
        Charge c = SuitBatteryMath.charge(Charge.EMPTY, 1_000L, CAP);
        assertEquals(new Charge(1_000L, 0L), c);
    }

    @Test
    void drainSkipsReserveUnlessAllowed() {
        Charge b = new Charge(0L, 8_000L);
        assertEquals(b, SuitBatteryMath.drain(b, 100L, false));
    }

    @Test
    void reserveUsableWhenAllowed() {
        Charge b = new Charge(50L, 8_000L);
        assertEquals(new Charge(0L, 7_950L), SuitBatteryMath.drain(b, 100L, true));
    }

    @Test
    void drainNeverGoesNegative() {
        assertEquals(Charge.EMPTY, SuitBatteryMath.drain(new Charge(10L, 5L), 1_000L, true));
        assertEquals(new Charge(0L, 5L), SuitBatteryMath.drain(new Charge(10L, 5L), 1_000L, false));
    }

    @Test
    void percentIncludesReserve() {
        assertEquals(0, SuitBatteryMath.percent(Charge.EMPTY, CAP));
        assertEquals(2, SuitBatteryMath.percent(new Charge(0L, 8_000L), CAP));
        assertEquals(50, SuitBatteryMath.percent(new Charge(192_000L, 8_000L), CAP));
        assertEquals(100, SuitBatteryMath.percent(new Charge(392_000L, 8_000L), CAP));
    }

    @Test
    void clampWhenCapacityDrops() {
        Charge c = SuitBatteryMath.clampToCapacity(new Charge(392_000L, 8_000L), 100_000L);
        assertEquals(98_000L, c.stored());
        assertEquals(2_000L, c.reserve());
    }

    @Test
    void zeroCapacityHoldsNothing() {
        assertEquals(Charge.EMPTY, SuitBatteryMath.charge(Charge.EMPTY, 1_000L, 0L));
        assertEquals(Charge.EMPTY, SuitBatteryMath.clampToCapacity(new Charge(5L, 5L), 0L));
        assertEquals(0, SuitBatteryMath.percent(new Charge(5L, 5L), 0L));
        assertEquals(0L, SuitBatteryMath.reserveSize(0L));
    }

    @Test
    void reserveSizeIsTwoPercent() {
        assertEquals(8_000L, SuitBatteryMath.reserveSize(CAP));
    }

    private static final long T1_CAP = ReactorTier.T1_CAVE.capacity();

    @Test
    void rebalanceMovesExcessReserveIntoStored() {
        // A T2-charged suit on a T1 reactor: reserve 8 000 > T1 reserve 2 000, total 18 000 fits.
        assertEquals(new Charge(16_000L, 2_000L), SuitBatteryMath.rebalance(new Charge(10_000L, 8_000L), T1_CAP));
    }

    @Test
    void rebalanceNeverLosesEnergyWithinCapacity() {
        Charge b = new Charge(97_000L, 3_000L);
        Charge r = SuitBatteryMath.rebalance(b, T1_CAP);
        assertEquals(b.total(), r.total());
        assertEquals(new Charge(98_000L, 2_000L), r);
        Charge overStored = new Charge(99_000L, 500L);
        assertEquals(new Charge(98_000L, 1_500L), SuitBatteryMath.rebalance(overStored, T1_CAP));
    }

    @Test
    void rebalanceLeavesFittingBatteryAlone() {
        Charge b = new Charge(0L, 300L);
        assertSame(b, SuitBatteryMath.rebalance(b, T1_CAP));
        assertSame(b, SuitBatteryMath.rebalance(b, 0L));
    }

    @Test
    void rebalanceTrimsOverCapacityToFull() {
        assertEquals(new Charge(98_000L, 2_000L), SuitBatteryMath.rebalance(new Charge(392_000L, 8_000L), T1_CAP));
        assertEquals(new Charge(98_000L, 2_000L), SuitBatteryMath.rebalance(new Charge(100_500L, 0L), T1_CAP));
    }
}
