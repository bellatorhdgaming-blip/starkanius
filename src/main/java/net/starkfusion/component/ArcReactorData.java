package net.starkfusion.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.starkfusion.logic.CoreFuel;
import net.starkfusion.logic.ReactorTier;

/** State of an arc reactor item: its tier and, for T2, the palladium core ticks left. */
public record ArcReactorData(ReactorTier tier, int coreTicksLeft) {
    /** Core ticks a fresh palladium core provides (20 minutes). */
    public static final int FULL_CORE_TICKS = 24000;

    /** Saved as the lower-case tier name; any letter case decodes, and an unknown name is a DataResult error. */
    private static final Codec<ReactorTier> TIER_CODEC = Codec.STRING.comapFlatMap(
        name -> ReactorTier.byName(name).map(DataResult::success)
            .orElseGet(() -> DataResult.error(() -> "Unknown reactor tier: " + name)),
        ReactorTier::serializedName);

    private static final StreamCodec<ByteBuf, ReactorTier> TIER_STREAM_CODEC = ByteBufCodecs.idMapper(
        id -> ReactorTier.byId(id).orElseThrow(() -> new DecoderException("Unknown reactor tier id: " + id)),
        ReactorTier::ordinal);

    private static final StreamCodec<ByteBuf, Integer> CORE_TICKS_STREAM_CODEC = ByteBufCodecs.VAR_INT.map(
        ticks -> {
            if (ticks < 0) {
                throw new DecoderException("Core ticks must not be negative: " + ticks);
            }
            return ticks;
        }, ticks -> ticks);

    public static final Codec<ArcReactorData> CODEC = RecordCodecBuilder.create(i -> i.group(
        TIER_CODEC.fieldOf("tier").forGetter(ArcReactorData::tier),
        Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("core_ticks_left", 0).forGetter(ArcReactorData::coreTicksLeft)
    ).apply(i, ArcReactorData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, ArcReactorData> STREAM_CODEC = StreamCodec.composite(
        TIER_STREAM_CODEC, ArcReactorData::tier,
        CORE_TICKS_STREAM_CODEC, ArcReactorData::coreTicksLeft,
        ArcReactorData::new);

    /** A T2 reactor with an empty core is depleted; other tiers never are. */
    public boolean isDepleted() {
        return CoreFuel.isDepleted(tier, coreTicksLeft);
    }

    /** One tick of palladium consumption (T2 only), never below zero. */
    public ArcReactorData tick() {
        int next = CoreFuel.tick(tier, coreTicksLeft);
        return next == coreTicksLeft ? this : new ArcReactorData(tier, next);
    }

    public ArcReactorData withCoreTicks(int ticks) {
        return new ArcReactorData(tier, Math.max(0, ticks));
    }
}
