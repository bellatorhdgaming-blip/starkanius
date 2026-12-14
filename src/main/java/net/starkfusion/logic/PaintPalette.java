package net.starkfusion.logic;

import java.util.List;
import java.util.OptionalInt;

/**
 * The colours a suit channel can be painted in: the 16 dye colours (as {@code DyeColor.getTextureDiffuseColor()},
 * plain RGB, in {@code DyeColor} order). The workbench steps through them: Mark default, colour 0, ..., colour 15,
 * Mark default again. A GameTest checks the list against {@code DyeColor}.
 */
public final class PaintPalette {
    public static final List<Integer> COLORS = List.of(
        0xF9FFFE, // white
        0xF9801D, // orange
        0xC74EBD, // magenta
        0x3AB3DA, // light blue
        0xFED83D, // yellow
        0x80C71F, // lime
        0xF38BAA, // pink
        0x474F52, // gray
        0x9D9D97, // light gray
        0x169C9C, // cyan
        0x8932B8, // purple
        0x3C44AA, // blue
        0x835432, // brown
        0x5E7C16, // green
        0xB02E26, // red
        0x1D1D21); // black

    private PaintPalette() {
    }

    /**
     * The paint after {@code current}: empty (the Mark default) goes to colour 0, the last colour back to empty. A
     * colour outside the palette starts over at colour 0.
     */
    public static OptionalInt step(OptionalInt current) {
        if (current.isEmpty()) {
            return OptionalInt.of(COLORS.getFirst());
        }
        int index = COLORS.indexOf(current.getAsInt());
        if (index == COLORS.size() - 1) {
            return OptionalInt.empty();
        }
        return OptionalInt.of(COLORS.get(index + 1));
    }

    /** Like {@link #step}, but as the colour shown: the Mark default when the channel goes back to unpainted. */
    public static int next(OptionalInt current, int defaultColor) {
        return step(current).orElse(defaultColor);
    }
}
