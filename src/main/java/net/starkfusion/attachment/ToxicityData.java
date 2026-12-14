package net.starkfusion.attachment;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.starkfusion.logic.ToxicityModel;

/** A player's palladium poisoning and the ticks left of chlorophyll protection. */
public record ToxicityData(double value, int chlorophyllTicks) {
    public static final ToxicityData EMPTY = new ToxicityData(0.0, 0);

    public static final MapCodec<ToxicityData> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        Codec.DOUBLE.optionalFieldOf("value", 0.0).forGetter(ToxicityData::value),
        Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("chlorophyll_ticks", 0).forGetter(ToxicityData::chlorophyllTicks)
    ).apply(i, ToxicityData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, ToxicityData> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.DOUBLE, ToxicityData::value,
        ByteBufCodecs.VAR_INT, ToxicityData::chlorophyllTicks,
        ToxicityData::new);

    public ToxicityData {
        value = ToxicityModel.clamp(value);
        chlorophyllTicks = Math.max(0, chlorophyllTicks);
    }

    public boolean isEmpty() {
        return value == 0.0 && chlorophyllTicks == 0;
    }

    public int stage() {
        return ToxicityModel.stage(value);
    }

    public boolean chlorophyllActive() {
        return chlorophyllTicks > 0;
    }

    public ToxicityData withValue(double newValue) {
        return new ToxicityData(newValue, chlorophyllTicks);
    }

    public ToxicityData withChlorophyllTicks(int ticks) {
        return new ToxicityData(value, ticks);
    }
}
