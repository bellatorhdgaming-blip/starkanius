package net.starkfusion.power;

import java.util.List;
import net.minecraft.resources.Identifier;
import net.starkfusion.StarkFusion;

/**
 * The suit styles: every Mark's look per piece, as the ids of its Palladium render layers. A piece's style is its
 * {@code palladium:render_layers} component, so the workbench changes style by setting that to
 * {@link #layers(String, String)} of another Mark. {@code tools/textures/gen_suits.py} writes the layers by the same
 * naming: {@code stark_fusion:suit/<mark>_<piece>_<layer>} for each of {@link #LAYERS}, always all four, also when a
 * layer has no pixels on that piece.
 */
public final class SuitStyles {
    /** Marks with a style, in workbench order. */
    public static final List<String> MARKS = List.of("mark_1", "mark_2", "mark_3", "mark_5", "mark_6");

    /** Suit pieces, as in the item ids {@code stark_fusion:<mark>_<piece>}. */
    public static final List<String> PIECES = List.of("helmet", "chestplate", "leggings", "boots");

    /** Render layers of one piece, drawn in this order on the same model. */
    public static final List<String> LAYERS = List.of("primary", "secondary", "detail", "glow");

    private SuitStyles() {
    }

    /** The render layer ids of {@code mark}'s style for {@code piece}. */
    public static List<Identifier> layers(String mark, String piece) {
        if (!PIECES.contains(piece)) {
            throw new IllegalArgumentException("Unknown suit piece: " + piece);
        }
        return LAYERS.stream().map(layer -> StarkFusion.id("suit/" + mark + "_" + piece + "_" + layer)).toList();
    }
}
