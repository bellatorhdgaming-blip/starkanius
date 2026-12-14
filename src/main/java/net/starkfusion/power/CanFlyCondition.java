package net.starkfusion.power;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.entity.LivingEntity;
import net.threetag.palladium.documentation.CodecDocumentationBuilder;
import net.threetag.palladium.logic.condition.Condition;
import net.threetag.palladium.logic.condition.ConditionSerializer;
import net.threetag.palladium.logic.context.DataContext;

/**
 * Palladium condition {@code stark_fusion:can_fly}.
 * True when the chest suit battery can keep the wearer in the air: a reactor, stored energy and no T1 flight
 * cooldown, or only the emergency reserve left (glide only, see {@code stark_fusion:on_backup_power}). Without a reactor
 * only the reserve glide is possible.
 */
public class CanFlyCondition implements Condition {
    public static final CanFlyCondition INSTANCE = new CanFlyCondition();
    public static final MapCodec<CanFlyCondition> CODEC = MapCodec.unit(INSTANCE);

    @Override
    public boolean test(DataContext context) {
        LivingEntity entity = context.getLivingEntity();
        return entity != null && SuitPowerTicker.canFly(entity);
    }

    @Override
    public ConditionSerializer<?> getSerializer() {
        return SFPalladiumRegistries.CAN_FLY.get();
    }

    public static class Serializer extends ConditionSerializer<CanFlyCondition> {
        @Override
        public MapCodec<CanFlyCondition> codec() {
            return CODEC;
        }

        @Override
        public void addDocumentation(CodecDocumentationBuilder<Condition, CanFlyCondition> builder, HolderLookup.Provider provider) {
            builder.setName("Can Fly")
                .setDescription("True when the chest suit battery can keep the wearer in the air: a reactor, stored energy and no T1 flight cooldown, or only the reserve left (glide only, see stark_fusion:on_backup_power). Without a reactor only the reserve glide is possible.")
                .addExampleObject(INSTANCE);
        }
    }
}
