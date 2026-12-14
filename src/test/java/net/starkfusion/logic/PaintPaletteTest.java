package net.starkfusion.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class PaintPaletteTest {
    private static final int MARK_RED = 0xC32720;

    @Test
    void paletteCyclesThroughDefault() {
        assertEquals(16, PaintPalette.COLORS.size());
        OptionalInt current = OptionalInt.empty();
        for (int i = 0; i < 16; i++) {
            int next = PaintPalette.next(current, MARK_RED);
            assertEquals(PaintPalette.COLORS.get(i), next, "step " + i);
            current = OptionalInt.of(next);
        }
        assertEquals(MARK_RED, PaintPalette.next(current, MARK_RED), "after the last colour comes the Mark default");
    }

    @Test
    void unknownColourStartsOver() {
        assertEquals(PaintPalette.COLORS.get(0), PaintPalette.next(OptionalInt.of(0x123456), MARK_RED));
    }

    @Test
    void coloursAreDistinctRgb() {
        assertEquals(16, new HashSet<>(PaintPalette.COLORS).size());
        for (int color : PaintPalette.COLORS) {
            assertTrue(color >= 0 && color <= 0xFFFFFF, "plain RGB without alpha: " + Integer.toHexString(color));
        }
    }

    @Test
    void stepEndsEmptyAfterLastColour() {
        assertEquals(OptionalInt.of(PaintPalette.COLORS.get(0)), PaintPalette.step(OptionalInt.empty()));
        assertEquals(OptionalInt.of(PaintPalette.COLORS.get(5)), PaintPalette.step(OptionalInt.of(PaintPalette.COLORS.get(4))));
        assertEquals(OptionalInt.empty(), PaintPalette.step(OptionalInt.of(PaintPalette.COLORS.get(15))));
    }
}
