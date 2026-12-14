package net.starkfusion.power;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.LivingEntity;
import net.starkfusion.component.SuitBattery;
import net.threetag.palladium.documentation.CodecDocumentationBuilder;
import net.threetag.palladium.logic.condition.Condition;
import net.threetag.palladium.logic.condition.ConditionSerializer;
import net.threetag.palladium.logic.context.DataContext;

/**
 * Palladium condition {@code stark_fusion:has_suit_power}: the chest battery holds at least {@code amount} FE of stored
 * energy and at least {@code percent} % of the reactor's capacity. The emergency reserve never counts. Suit JSON uses it
 * to keep an ability's key unusable until the suit can pay for it.
 */
public record HasSuitPowerCondition(int amount, int percent) implements Condition {
    public static final MapCodec<HasSuitPowerCondition> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("amount", 0).forGetter(HasSuitPowerCondition::amount),
        Codec.intRange(0, 100).optionalFieldOf("percent", 0).forGetter(HasSuitPowerCondition::percent)
    ).apply(i, HasSuitPowerCondition::new));

    @Override
    public boolean test(DataContext context) {
        LivingEntity entity = context.getLivingEntity();
        SuitBattery battery = entity == null ? null : SuitPowerTicker.chestBattery(entity);
        if (battery == null || battery.stored() < amount) {
            return false;
        }
        long capacity = ReactorResolver.capacity(ReactorResolver.resolve(entity).data().tier());
        return percent == 0 || capacity > 0L && battery.stored() * 100L >= capacity * percent;
    }

    @Override
    public ConditionSerializer<?> getSerializer() {
        return SFPalladiumRegistries.HAS_SUIT_POWER.get();
    }

    public static class Serializer extends ConditionSerializer<HasSuitPowerCondition> {
        @Override
        public MapCodec<HasSuitPowerCondition> codec() {
            return CODEC;
        }

        @Override
        public void addDocumentation(CodecDocumentationBuilder<Condition, HasSuitPowerCondition> builder, HolderLookup.Provider provider) {
            builder.setName("Has Suit Power")
                .setDescription("True when the chest suit battery has at least the given stored FE and percentage of the reactor capacity. The emergency reserve does not count.")
                .addOptional("amount", TYPE_NON_NEGATIVE_INT, "Stored FE needed.", 0)
                .addOptional("percent", TYPE_NON_NEGATIVE_INT, "Percentage (0-100) of the reactor capacity that must be stored.", 0)
                .addExampleObject(new HasSuitPowerCondition(2_000, 0));
        }
    }
}
