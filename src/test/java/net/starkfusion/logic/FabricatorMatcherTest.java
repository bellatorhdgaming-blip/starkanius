package net.starkfusion.logic;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class FabricatorMatcherTest {
    @Test
    void exactCountsAcrossTwoSlots() {
        int[][] take = FabricatorMatcher.match(new int[] {5, 3}, new boolean[][] {{true}, {true}}, new int[] {8});
        assertNotNull(take);
        assertArrayEquals(new int[] {5}, take[0]);
        assertArrayEquals(new int[] {3}, take[1]);
    }

    @Test
    void tooFewFails() {
        assertNull(FabricatorMatcher.match(new int[] {5, 2}, new boolean[][] {{true}, {true}}, new int[] {8}));
    }

    @Test
    void extraUnmatchedSlotFails() {
        assertNull(FabricatorMatcher.match(new int[] {8, 1}, new boolean[][] {{true}, {false}}, new int[] {8}));
    }

    @Test
    void slotServesOnlyOneIngredient() {
        // Both ingredients accept the one slot, but a slot may cover just one of them.
        assertNull(FabricatorMatcher.match(new int[] {4}, new boolean[][] {{true, true}}, new int[] {2, 2}));
    }

    @Test
    void takeNeverExceedsSlotCount() {
        int[][] take = FabricatorMatcher.match(new int[] {16}, new boolean[][] {{true}}, new int[] {8});
        assertNotNull(take);
        assertEquals(8, take[0][0]);
    }
}
