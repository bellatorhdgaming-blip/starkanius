package net.starkfusion.logic;

import static org.junit.jupiter.api.Assertions.*;

import net.starkfusion.logic.RunningLatch.Change;
import org.junit.jupiter.api.Test;

class RunningLatchTest {
    @Test
    void startsOnceAndStaysOnWhileWorking() {
        RunningLatch latch = new RunningLatch();
        assertEquals(Change.NONE, latch.update(false));
        assertFalse(latch.running());
        assertEquals(Change.STARTED, latch.update(true));
        for (int i = 0; i < 100; i++) {
            assertEquals(Change.NONE, latch.update(true));
        }
        assertTrue(latch.running());
    }

    /** A machine that is short on power works every few ticks; that must not restart its sound each time. */
    @Test
    void shortPausesDoNotStopIt() {
        RunningLatch latch = new RunningLatch();
        latch.update(true);
        for (int round = 0; round < 10; round++) {
            for (int i = 0; i < RunningLatch.GRACE_TICKS - 1; i++) {
                assertEquals(Change.NONE, latch.update(false));
            }
            assertEquals(Change.NONE, latch.update(true));
        }
        assertTrue(latch.running());
    }

    @Test
    void stopsOnceAfterTheGraceTime() {
        RunningLatch latch = new RunningLatch();
        latch.update(true);
        for (int i = 0; i < RunningLatch.GRACE_TICKS - 1; i++) {
            assertEquals(Change.NONE, latch.update(false));
        }
        assertEquals(Change.STOPPED, latch.update(false));
        assertFalse(latch.running());
        assertEquals(Change.NONE, latch.update(false));
        assertEquals(Change.STARTED, latch.update(true));
    }

    @Test
    void aRestoredMachineGoesOnWithoutANewStart() {
        RunningLatch latch = new RunningLatch();
        latch.restore(true);
        assertTrue(latch.running());
        assertEquals(Change.NONE, latch.update(true));
    }
}
