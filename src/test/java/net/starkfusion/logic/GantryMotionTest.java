package net.starkfusion.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GantryMotionTest {
    @Test
    void takes90TicksAnd50ForTheMarkSix() {
        assertEquals(1090L, GantryMotion.begin(1000L, false, true, 0.0F).endTime());
        assertEquals(1050L, GantryMotion.begin(1000L, true, true, 0.0F).endTime());
        assertEquals(1090L, GantryMotion.begin(1000L, false, false, 0.0F).endTime());
    }

    @Test
    void theArmsAreUpBeforeThePlatesMove() {
        GantryMotion motion = GantryMotion.begin(1000L, false, true, 0.0F);
        assertEquals(1020L, motion.platesTime());
        assertEquals(1010L, GantryMotion.begin(1000L, true, true, 0.0F).platesTime());
        assertEquals(0.0F, motion.raised(1000L, 0.0F));
        assertEquals(0.525F, motion.raised(1010L, 0.5F), 1.0E-6F);
        assertEquals(1.0F, motion.raised(1020L, 0.0F));
        assertEquals(0.0F, motion.platePosition(1020L, 0.0F), "nothing on before the arms are up");
        assertEquals(0.5F, motion.platePosition(1055L, 0.0F));
        assertEquals(1.0F, motion.platePosition(1090L, 0.0F));
    }

    @Test
    void takingOffIsTheSameBackwards() {
        GantryMotion motion = GantryMotion.begin(1000L, false, false, 0.0F);
        assertEquals(1.0F, motion.platePosition(1020L, 0.0F));
        assertEquals(0.5F, motion.platePosition(1055L, 0.0F));
        assertEquals(0.0F, motion.platePosition(1090L, 0.0F));
    }

    @Test
    void theArmsFoldAwayAfterwards() {
        GantryMotion motion = GantryMotion.begin(1000L, false, true, 0.0F);
        assertTrue(motion.isMoving(1089L));
        assertEquals(1.0F, motion.raised(1090L, 0.0F));
        assertEquals(0.5F, motion.raised(1090L + GantryMotion.FOLD_TICKS / 2, 0.0F));
        assertEquals(0.0F, motion.raised(1090L + GantryMotion.FOLD_TICKS, 0.0F));
        assertTrue(motion.isMoving(1089L + GantryMotion.FOLD_TICKS), "still folding");
        assertFalse(motion.isMoving(1090L + GantryMotion.FOLD_TICKS));
        assertEquals(0.0F, motion.raised(5000L, 0.9F), "for good");
    }

    /** Stopped halfway up, they go down from there, and pointing where they pointed. */
    @Test
    void stoppedArmsFoldFromWhereTheyAre() {
        GantryMotion motion = GantryMotion.begin(1000L, false, true, 0.0F);
        GantryMotion early = motion.stoppedAt(1010L);
        assertEquals(0.5F, early.raised(1010L, 0.0F));
        assertEquals(0.0F, early.raised(1010L + GantryMotion.FOLD_TICKS / 2, 0.0F));
        assertFalse(early.isWorking(1010L));
        GantryMotion late = motion.stoppedAt(1055L);
        assertEquals(0.5F, late.platePosition(1060L, 0.0F), "frozen");
        assertEquals(motion, motion.stoppedAt(2000L), "it was over already");
    }

    @Test
    void aNewStartGoesOnFromHalfFoldedArms() {
        GantryMotion motion = GantryMotion.begin(1000L, false, true, 0.4F);
        assertEquals(0.4F, motion.raised(1000L, 0.0F), 1.0E-6F);
        assertEquals(0.7F, motion.raised(1010L, 0.0F), 1.0E-6F);
        assertEquals(1.0F, motion.raised(1020L, 0.0F));
    }

    @Test
    void aClientClockThatIsBehindShowsTheStart() {
        GantryMotion motion = GantryMotion.begin(1000L, false, true, 0.0F);
        assertEquals(0.0F, motion.raised(997L, 0.0F));
        assertEquals(0.0F, motion.platePosition(997L, 0.0F));
    }
}
