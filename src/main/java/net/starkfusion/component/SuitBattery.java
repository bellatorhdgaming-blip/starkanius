package net.starkfusion.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.starkfusion.logic.SuitBatteryMath;
import net.starkfusion.logic.SuitBatteryMath.Charge;

/** Energy stored in a chest plate. The math lives in {@link SuitBatteryMath}; this is the component wrapper. */
public record SuitBattery(long stored, long reserve) {
    public static final SuitBattery EMPTY = new SuitBattery(0L, 0L);

    private static final Codec<Long> NON_NEGATIVE = Codec.LONG.validate(v ->
        v >= 0 ? DataResult.success(v) : DataResult.error(() -> "Suit battery value must not be negative: " + v));

    /** Negative values are rejected by the range codecs as a DataResult error, never as an exception. */
    public static final Codec<SuitBattery> CODEC = RecordCodecBuilder.create(i -> i.group(
        NON_NEGATIVE.optionalFieldOf("stored", 0L).forGetter(SuitBattery::stored),
        NON_NEGATIVE.optionalFieldOf("reserve", 0L).forGetter(SuitBattery::reserve)
    ).apply(i, SuitBattery::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, SuitBattery> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_LONG, SuitBattery::stored,
        ByteBufCodecs.VAR_LONG, SuitBattery::reserve,
        (stored, reserve) -> {
            if (stored < 0 || reserve < 0) {
                throw new DecoderException("Suit battery values must not be negative");
            }
            return new SuitBattery(stored, reserve);
        });

    public SuitBattery {
        if (stored < 0 || reserve < 0) {
            throw new IllegalArgumentException("Suit battery values must not be negative");
        }
    }

    private static SuitBattery of(Charge c) {
        return new SuitBattery(c.stored(), c.reserve());
    }

    private Charge asCharge() {
        return new Charge(stored, reserve);
    }

    public SuitBattery charge(long amount, long capacity) {
        return of(SuitBatteryMath.charge(asCharge(), amount, capacity));
    }

    public SuitBattery drain(long amount, boolean allowReserve) {
        return of(SuitBatteryMath.drain(asCharge(), amount, allowReserve));
    }

    public int percent(long capacity) {
        return SuitBatteryMath.percent(asCharge(), capacity);
    }

    /** See {@link SuitBatteryMath#rebalance}: fits the battery to a capacity without losing energy that still fits. */
    public SuitBattery rebalance(long capacity) {
        Charge c = asCharge();
        Charge r = SuitBatteryMath.rebalance(c, capacity);
        return r == c ? this : of(r);
    }

    public SuitBattery clampToCapacity(long capacity) {
        return of(SuitBatteryMath.clampToCapacity(asCharge(), capacity));
    }
}
