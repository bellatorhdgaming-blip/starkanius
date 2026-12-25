package net.starkfusion.logic;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class HudLayoutTest {
    /** The boss bars of a screen this wide start here; one bar ends at y 17, two at 36, three at 55. */
    private static int bossLeft(int screenWidth) {
        return screenWidth / 2 - 91;
    }

    @Test
    void rowsStandAtTheTopWithoutABoss() {
        assertEquals(4, HudLayout.top(4, 80, Integer.MAX_VALUE, 0));
    }

    @Test
    void aNarrowScreenMovesTheRowsUnderTheBossBar() {
        int top = HudLayout.top(4, 70, bossLeft(320), 17);
        assertTrue(top > 17, "got " + top);
        assertEquals(4, HudLayout.top(4, 70, bossLeft(480), 17), "there is room beside it");
    }

    @Test
    void rowsBelowTheBossBarsStay() {
        assertEquals(37, HudLayout.top(37, 300, bossLeft(320), 17));
        assertEquals(37, HudLayout.top(37, 300, bossLeft(320), 36));
        assertTrue(HudLayout.top(37, 300, bossLeft(320), 55) > 55);
    }

    @Test
    void openChatHidesOnlyTheRowsItReaches() {
        // Full height at GUI size 320 x 240: the chat box reaches from 20 to 200.
        int chatTop = HudLayout.chatTop(240, 180, 1.0);
        assertEquals(20, chatTop);
        assertFalse(HudLayout.isCovered(4, 9, chatTop));
        assertTrue(HudLayout.isCovered(15, 9, chatTop));
        assertTrue(HudLayout.isCovered(37, 9, chatTop));
        assertFalse(HudLayout.isCovered(37, 9, HudLayout.chatTop(540, 180, 1.0)));
        assertEquals(110, HudLayout.chatTop(240, 180, 0.5), "a smaller chat");
        assertFalse(HudLayout.isCovered(37, 9, HudLayout.NO_CHAT));
    }
}
