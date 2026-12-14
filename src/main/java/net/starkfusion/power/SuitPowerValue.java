package net.starkfusion.power;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.entity.LivingEntity;
import net.starkfusion.component.SuitBattery;
import net.threetag.palladium.documentation.CodecDocumentationBuilder;
import net.threetag.palladium.logic.context.DataContext;
import net.threetag.palladium.logic.value.IntegerValue;
import net.threetag.palladium.logic.value.Value;
import net.threetag.palladium.logic.value.ValueSerializer;

/**
 * Palladium values for the suit energy bar: {@code stark_fusion:suit_power} (stored plus reserve, in FE) and
 * {@code stark_fusion:suit_power_capacity} (the effective reactor's capacity). Both are 0 without a powered suit.
 */
public class SuitPowerValue extends IntegerValue {
    public enum Kind { STORED, CAPACITY }

    public static final MapCodec<SuitPowerValue> STORED_CODEC = codec(Kind.STORED);
    public static final MapCodec<SuitPowerValue> CAPACITY_CODEC = codec(Kind.CAPACITY);

    private final Kind kind;

    public SuitPowerValue(Kind kind, String molang) {
        super(molang);
        this.kind = kind;
    }

    public static SuitPowerValue stored() {
        return new SuitPowerValue(Kind.STORED, "");
    }

    public static SuitPowerValue capacity() {
        return new SuitPowerValue(Kind.CAPACITY, "");
    }

    private static MapCodec<SuitPowerValue> codec(Kind kind) {
        return RecordCodecBuilder.mapCodec(i -> i.group(modifyFunctionCodec())
            .apply(i, molang -> new SuitPowerValue(kind, molang)));
    }

    @Override
    public int getInteger(DataContext context) {
        LivingEntity entity = context.getLivingEntity();
        if (entity == null) {
            return 0;
        }
        SuitBattery battery = SuitPowerTicker.chestBattery(entity);
        if (battery == null) {
            return 0;
        }
        long value = kind == Kind.STORED
            ? battery.stored() + battery.reserve()
            : ReactorResolver.capacity(ReactorResolver.resolve(entity).data().tier());
        return (int) Math.min(Integer.MAX_VALUE, value);
    }

    @Override
    public ValueSerializer<?> getSerializer() {
        return kind == Kind.STORED ? SFPalladiumRegistries.SUIT_POWER_VALUE.get() : SFPalladiumRegistries.SUIT_POWER_CAPACITY_VALUE.get();
    }

    public static class Serializer extends IntegerValue.IntSerializer<SuitPowerValue> {
        private final Kind kind;

        public Serializer(Kind kind) {
            this.kind = kind;
        }

        @Override
        public MapCodec<SuitPowerValue> codec() {
            return kind == Kind.STORED ? STORED_CODEC : CAPACITY_CODEC;
        }

        @Override
        public void addDocumentation(CodecDocumentationBuilder<Value, SuitPowerValue> builder, HolderLookup.Provider provider) {
            builder.setName(kind == Kind.STORED ? "Suit Power" : "Suit Power Capacity")
                .setDescription(kind == Kind.STORED
                    ? "FE in the chest suit battery, reserve included. 0 without a powered suit."
                    : "Suit battery capacity in FE, set by the effective arc reactor. 0 without a powered suit.")
                .addExampleObject(new SuitPowerValue(kind, ""));
        }
    }
}
