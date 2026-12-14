package net.starkfusion.logic;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ToxicityModelTest {
    private static final double BASE = 1.0 / 1200;

    @Test
    void noGainWithSuitMountedReactor() {
        assertEquals(0.0, ToxicityModel.gainPerTick(false, 500, false));
    }

    @Test
    void baseGainWhenImplanted() {
        assertEquals(BASE, ToxicityModel.gainPerTick(true, 0, false), 1e-12);
        assertEquals(BASE, ToxicityModel.gainPerTick(true, 100, false), 1e-12);
    }

    @Test
    void heavyUseTriples() {
        assertEquals(BASE * 3, ToxicityModel.gainPerTick(true, 101, false), 1e-12);
    }

    @Test
    void chlorophyllHalves() {
        assertEquals(BASE / 2, ToxicityModel.gainPerTick(true, 0, true), 1e-12);
        assertEquals(BASE * 1.5, ToxicityModel.gainPerTick(true, 500, true), 1e-12);
    }

    @Test
    void remedyFloorsAtTenWhileImplanted() {
        assertEquals(10.0, ToxicityModel.applyRemedy(15, 20, true));
    }

    @Test
    void remedyDoesNotRaiseBelowFloor() {
        assertEquals(5.0, ToxicityModel.applyRemedy(5, 20, true));
    }

    @Test
    void remedyCanReachZeroWithoutImplant() {
        assertEquals(0.0, ToxicityModel.applyRemedy(15, 20, false));
    }

    @Test
    void stagesAtThresholds() {
        assertEquals(0, ToxicityModel.stage(24.9));
        assertEquals(1, ToxicityModel.stage(25));
        assertEquals(2, ToxicityModel.stage(50));
        assertEquals(3, ToxicityModel.stage(75));
        assertEquals(4, ToxicityModel.stage(100));
    }

    @Test
    void clampsAt200() {
        assertEquals(200.0, ToxicityModel.clamp(250));
        assertEquals(0.0, ToxicityModel.clamp(-3));
        assertEquals(4, ToxicityModel.stage(999));
        assertEquals(0, ToxicityModel.stage(-5));
    }
}
