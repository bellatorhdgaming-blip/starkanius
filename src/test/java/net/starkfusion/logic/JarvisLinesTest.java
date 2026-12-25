package net.starkfusion.logic;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class JarvisLinesTest {
    private static final long SHOWN = JarvisLines.DISPLAY_MILLIS;

    private final JarvisLines<String> lines = new JarvisLines<>();

    @Test
    void oneLineAtATimeInOrder() {
        lines.add("a", false);
        lines.add("b", false);
        assertEquals("a", lines.tick(0L, false));
        assertNull(lines.tick(SHOWN - 1, false), "only reported when it appears");
        assertEquals("a", lines.current());
        assertEquals("b", lines.tick(SHOWN, false));
        assertNull(lines.tick(2 * SHOWN, false));
        assertNull(lines.current());
    }

    @Test
    void theHudStartingHoldsOrdinaryLinesBack() {
        lines.add("a", false);
        assertNull(lines.tick(0L, true));
        assertNull(lines.current());
        assertEquals("a", lines.tick(50L, false));
    }

    @Test
    void urgentLinesShowAtOnceAlsoWhileTheHudStarts() {
        lines.add("a", false);
        lines.add("low", true);
        assertEquals("low", lines.tick(0L, true));
        assertNull(lines.tick(SHOWN, true));
        assertEquals("a", lines.tick(SHOWN + 50L, false));
    }

    @Test
    void urgentLinesTakeThePlaceOfAnOrdinaryOneThatReturnsAfterwards() {
        lines.add("a", false);
        lines.add("b", false);
        lines.tick(0L, false);
        lines.add("low", true);
        assertEquals("low", lines.tick(100L, false));
        assertEquals("a", lines.tick(100L + SHOWN, false));
        assertEquals("b", lines.tick(100L + 2 * SHOWN, false));
    }

    @Test
    void urgentLinesKeepTheirOwnOrder() {
        lines.add("15", true);
        lines.add("13", true);
        assertEquals("15", lines.tick(0L, false));
        assertNull(lines.tick(10L, false));
        assertEquals("13", lines.tick(SHOWN, false));
    }

    @Test
    void aFullQueueStillTakesUrgentLines() {
        for (int i = 0; i < 20; i++) {
            lines.add("line " + i, false);
        }
        lines.add("low", true);
        assertEquals("low", lines.tick(0L, false));
        int shown = 0;
        for (int i = 1; i < 30; i++) {
            shown += lines.tick(i * SHOWN, false) != null ? 1 : 0;
        }
        assertEquals(JarvisLines.MAX_QUEUED, shown);
    }

    @Test
    void onlyTheLowestPowerLineOfADropIsShown() {
        lines.add("icing", false);
        lines.addPower("40", false);
        lines.addPower("20", false);
        lines.addPower("15", true);
        lines.addPower("13", true);
        assertEquals("13", lines.tick(0L, false));
        assertEquals("icing", lines.tick(SHOWN, false), "the others are no news about power");
        assertNull(lines.tick(2 * SHOWN, false));
    }

    @Test
    void aPowerLineThatIsPushedAsideDoesNotReturn() {
        lines.addPower("40", false);
        assertEquals("40", lines.tick(0L, false));
        lines.addPower("15", true);
        assertEquals("15", lines.tick(50L, false));
        assertNull(lines.tick(50L + SHOWN, false));
    }

    @Test
    void aLaterPowerLineWaitsForTheOneOnScreen() {
        lines.addPower("13", true);
        assertEquals("13", lines.tick(0L, false));
        lines.addPower("11", true);
        assertNull(lines.tick(50L, false));
        assertEquals("11", lines.tick(SHOWN, false));
    }

    @Test
    void theClosingLineGoesBeforeOrdinaryLinesButNotUrgentOnes() {
        lines.add("a", false);
        lines.add("b", false);
        lines.tick(0L, false);
        lines.addNext("ready");
        assertEquals("ready", lines.tick(50L, false), "at once");
        assertEquals("a", lines.tick(50L + SHOWN, false), "and the one it pushed aside returns");
        lines.add("low", true);
        lines.addNext("ready");
        assertEquals("low", lines.tick(100L + SHOWN, false));
        assertEquals("ready", lines.tick(100L + 2 * SHOWN, false));
    }

    @Test
    void theClosingLineFitsInAFullQueue() {
        for (int i = 0; i < 20; i++) {
            lines.add("line " + i, false);
        }
        lines.addNext("ready");
        assertEquals("ready", lines.tick(0L, false));
    }

    @Test
    void aLineCanBeTakenBack() {
        lines.add("ready", false);
        lines.add("a", false);
        lines.remove("ready");
        assertEquals("a", lines.tick(0L, false));
        lines.remove("a");
        assertNull(lines.current());
    }

    @Test
    void clearEmptiesBoth() {
        lines.add("a", false);
        lines.tick(0L, false);
        lines.add("b", false);
        lines.add("low", true);
        lines.clear();
        assertNull(lines.current());
        assertNull(lines.tick(SHOWN, false));
    }

    @Test
    void onlyPowerUnderFifteenPercentIsUrgent() {
        for (JarvisAlert alert : JarvisAlert.values()) {
            boolean urgent = switch (alert) {
                case POWER_15, COUNTDOWN, POWER_CRITICAL_5, BACKUP_POWER -> true;
                default -> false;
            };
            assertEquals(urgent, alert.isUrgent(), alert.name());
            assertEquals(alert != JarvisAlert.ICING && alert != JarvisAlert.TOXICITY_STAGE, alert.isPower(), alert.name());
        }
    }
}
