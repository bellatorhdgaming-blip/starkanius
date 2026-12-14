package net.starkfusion.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Locale;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.starkfusion.logic.CoreFuel;
import net.starkfusion.logic.ReactorTier;

/** State of an arc reactor item: its tier and, for T2, the palladium core ticks left. */
public record ArcReactorData(ReactorTier tier, int coreTicksLeft) {
    /** Core ticks a fresh palladium core provides (20 minutes). */
    public static final int FULL_CORE_TICKS = 24000;

    private static final Codec<ReactorTier> TIER_CODEC = Codec.STRING.xmap(
        name -> ReactorTier.valueOf(name.toUpperCase(Locale.ROOT)), tier -> tier.name().toLowerCase(Locale.ROOT));

    public static final Codec<ArcReactorData> CODEC = RecordCodecBuilder.create(i -> i.group(
        TIER_CODEC.fieldOf("tier").forGetter(ArcReactorData::tier),
        Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("core_ticks_left", 0).forGetter(ArcReactorData::coreTicksLeft)
    ).apply(i, ArcReactorData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, ArcReactorData> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT.map(ordinal -> ReactorTier.values()[ordinal], ReactorTier::ordinal), ArcReactorData::tier,
        ByteBufCodecs.VAR_INT, ArcReactorData::coreTicksLeft,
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
