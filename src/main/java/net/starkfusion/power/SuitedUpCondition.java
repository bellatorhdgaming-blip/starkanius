package net.starkfusion.power;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.entity.LivingEntity;
import net.threetag.palladium.documentation.CodecDocumentationBuilder;
import net.threetag.palladium.logic.condition.Condition;
import net.threetag.palladium.logic.condition.ConditionSerializer;
import net.threetag.palladium.logic.context.DataContext;

/** Palladium condition {@code stark_fusion:suited_up}: a whole suit is on and every plate is locked. */
public class SuitedUpCondition implements Condition {
    public static final SuitedUpCondition INSTANCE = new SuitedUpCondition();
    public static final MapCodec<SuitedUpCondition> CODEC = MapCodec.unit(INSTANCE);

    @Override
    public boolean test(DataContext context) {
        LivingEntity entity = context.getLivingEntity();
        return entity != null && SuitUp.isSuitedUp(entity);
    }

    @Override
    public ConditionSerializer<?> getSerializer() {
        return SFPalladiumRegistries.SUITED_UP.get();
    }

    public static class Serializer extends ConditionSerializer<SuitedUpCondition> {
        @Override
        public MapCodec<SuitedUpCondition> codec() {
            return CODEC;
        }

        @Override
        public void addDocumentation(CodecDocumentationBuilder<Condition, SuitedUpCondition> builder, HolderLookup.Provider provider) {
            builder.setName("Suited Up")
                .setDescription("True when all four pieces of a Mark are worn and the suit-up is finished. False while the suit goes on or comes off.")
                .addExampleObject(INSTANCE);
        }
    }
}
