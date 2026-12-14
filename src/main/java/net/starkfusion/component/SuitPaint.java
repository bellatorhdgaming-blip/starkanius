package net.starkfusion.component;

import java.util.Optional;
import java.util.OptionalInt;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The paint of one suit piece, component {@code stark_fusion:suit_paint}: an RGB colour per channel. An empty channel
 * keeps the Mark's own colour. Saved as e.g. {@code {"primary": 3949738}}; missing keys are empty channels.
 */
public record SuitPaint(OptionalInt primary, OptionalInt secondary, OptionalInt glow) {
    public static final SuitPaint NONE = new SuitPaint(OptionalInt.empty(), OptionalInt.empty(), OptionalInt.empty());

    /** The channels a suit render layer can be tinted by. */
    public enum Channel {
        PRIMARY("primary"), SECONDARY("secondary"), GLOW("glow");

        public static final Codec<Channel> CODEC = Codec.STRING.comapFlatMap(
            name -> {
                for (Channel channel : values()) {
                    if (channel.name.equals(name)) {
                        return DataResult.success(channel);
                    }
                }
                return DataResult.error(() -> "Unknown suit paint channel: " + name);
            },
            channel -> channel.name);

        private final String name;

        Channel(String name) {
            this.name = name;
        }

        public String getSerializedName() {
            return name;
        }
    }

    private static final Codec<Integer> RGB = Codec.intRange(0, 0xFFFFFF);

    public static final Codec<SuitPaint> CODEC = RecordCodecBuilder.create(i -> i.group(
        RGB.optionalFieldOf("primary").forGetter(p -> boxed(p.primary)),
        RGB.optionalFieldOf("secondary").forGetter(p -> boxed(p.secondary)),
        RGB.optionalFieldOf("glow").forGetter(p -> boxed(p.glow))
    ).apply(i, (primary, secondary, glow) -> new SuitPaint(unboxed(primary), unboxed(secondary), unboxed(glow))));

    private static final StreamCodec<ByteBuf, Optional<Integer>> CHANNEL_STREAM_CODEC = ByteBufCodecs.optional(ByteBufCodecs.INT);

    public static final StreamCodec<ByteBuf, SuitPaint> STREAM_CODEC = StreamCodec.composite(
        CHANNEL_STREAM_CODEC, p -> boxed(p.primary),
        CHANNEL_STREAM_CODEC, p -> boxed(p.secondary),
        CHANNEL_STREAM_CODEC, p -> boxed(p.glow),
        (primary, secondary, glow) -> new SuitPaint(unboxed(primary), unboxed(secondary), unboxed(glow)));

    public SuitPaint {
        primary = rgb(primary);
        secondary = rgb(secondary);
        glow = rgb(glow);
    }

    public OptionalInt get(Channel channel) {
        return switch (channel) {
            case PRIMARY -> primary;
            case SECONDARY -> secondary;
            case GLOW -> glow;
        };
    }

    /** A copy with {@code channel} set to {@code color}, or emptied when {@code color} is empty. */
    public SuitPaint with(Channel channel, OptionalInt color) {
        return new SuitPaint(
            channel == Channel.PRIMARY ? color : primary,
            channel == Channel.SECONDARY ? color : secondary,
            channel == Channel.GLOW ? color : glow);
    }

    public boolean isEmpty() {
        return primary.isEmpty() && secondary.isEmpty() && glow.isEmpty();
    }

    private static OptionalInt rgb(OptionalInt color) {
        return color.isPresent() ? OptionalInt.of(color.getAsInt() & 0xFFFFFF) : color;
    }

    private static Optional<Integer> boxed(OptionalInt value) {
        return value.isPresent() ? Optional.of(value.getAsInt()) : Optional.empty();
    }

    private static OptionalInt unboxed(Optional<Integer> value) {
        return value.map(OptionalInt::of).orElseGet(OptionalInt::empty);
    }
}
