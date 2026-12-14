package net.starkfusion.power;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitPaint;
import net.threetag.palladium.documentation.CodecDocumentationBuilder;
import net.threetag.palladium.logic.context.DataContext;
import net.threetag.palladium.logic.value.IntegerValue;
import net.threetag.palladium.logic.value.Value;
import net.threetag.palladium.logic.value.ValueSerializer;

/**
 * Palladium value {@code stark_fusion:suit_paint}: the RGB colour of one paint channel of the item in the context
 * ({@code DataContextKeys.ITEM}), or {@code default} when the item has no paint on that channel or there is no item.
 * The suit render layers use it as {@code tint}, e.g.
 * {@code {"type": "stark_fusion:suit_paint", "channel": "primary", "default": "#C4271E"}}.
 */
public class SuitPaintValue extends IntegerValue {
    /** {@code "#RRGGBB"} to RGB. */
    public static final Codec<Integer> HEX_COLOR = Codec.STRING.comapFlatMap(SuitPaintValue::parseHex,
        color -> String.format("#%06X", color & 0xFFFFFF));

    public static final MapCodec<SuitPaintValue> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        SuitPaint.Channel.CODEC.fieldOf("channel").forGetter(v -> v.channel),
        HEX_COLOR.fieldOf("default").forGetter(v -> v.defaultColor),
        modifyFunctionCodec()
    ).apply(i, SuitPaintValue::new));

    private final SuitPaint.Channel channel;
    private final int defaultColor;

    public SuitPaintValue(SuitPaint.Channel channel, int defaultColor, String molang) {
        super(molang);
        this.channel = channel;
        this.defaultColor = defaultColor & 0xFFFFFF;
    }

    private static DataResult<Integer> parseHex(String text) {
        if (text.length() == 7 && text.charAt(0) == '#') {
            try {
                return DataResult.success(Integer.parseInt(text.substring(1), 16));
            } catch (NumberFormatException ignored) {
                // falls through to the error below
            }
        }
        return DataResult.error(() -> "Not a #RRGGBB colour: " + text);
    }

    @Override
    public int getInteger(DataContext context) {
        ItemStack stack = context.getItem();
        if (stack == null || stack.isEmpty()) {
            return defaultColor;
        }
        SuitPaint paint = stack.get(SFDataComponents.SUIT_PAINT.get());
        return paint == null ? defaultColor : paint.get(channel).orElse(defaultColor);
    }

    @Override
    public ValueSerializer<?> getSerializer() {
        return SFPalladiumRegistries.SUIT_PAINT_VALUE.get();
    }

    public static class Serializer extends IntegerValue.IntSerializer<SuitPaintValue> {
        @Override
        public MapCodec<SuitPaintValue> codec() {
            return CODEC;
        }

        @Override
        public void addDocumentation(CodecDocumentationBuilder<Value, SuitPaintValue> builder, HolderLookup.Provider provider) {
            builder.setName("Suit Paint")
                .setDescription("RGB colour of a paint channel (primary, secondary or glow) on the item in the context. "
                    + "Gives the default when the channel is unpainted or there is no item. Meant as render layer tint.")
                .addExampleObject(new SuitPaintValue(SuitPaint.Channel.PRIMARY, 0xC4271E, ""));
        }
    }
}
