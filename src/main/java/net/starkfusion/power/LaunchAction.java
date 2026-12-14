package net.starkfusion.power;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.entity.LivingEntity;
import net.threetag.palladium.documentation.CodecDocumentationBuilder;
import net.threetag.palladium.logic.action.Action;
import net.threetag.palladium.logic.action.ActionSerializer;
import net.threetag.palladium.logic.context.DataContext;
import net.threetag.palladium.logic.value.holder.FloatValueHolder;

/**
 * Palladium action {@code stark_fusion:launch}: kicks the entity straight up, whatever way it is looking (Palladium's
 * own {@code palladium:leap} follows the look direction). Used for the Mark I rocket booster.
 */
public class LaunchAction extends Action {
    public static final MapCodec<LaunchAction> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        FloatValueHolder.CODEC.fieldOf("velocity").forGetter(a -> a.velocity)
    ).apply(i, LaunchAction::new));

    private final FloatValueHolder velocity;

    public LaunchAction(FloatValueHolder velocity) {
        this.velocity = velocity;
    }

    @Override
    protected boolean execute(DataContext context) {
        LivingEntity entity = context.getLivingEntity();
        if (entity == null) {
            return false;
        }
        entity.setDeltaMovement(entity.getDeltaMovement().add(0.0, velocity.get(context), 0.0));
        entity.resetFallDistance();
        entity.hurtMarked = true;
        return true;
    }

    @Override
    public ActionSerializer<?> getSerializer() {
        return SFPalladiumRegistries.LAUNCH.get();
    }

    public static class Serializer extends ActionSerializer<LaunchAction> {
        @Override
        public MapCodec<LaunchAction> codec() {
            return CODEC;
        }

        @Override
        public void addDocumentation(CodecDocumentationBuilder<Action, LaunchAction> builder, HolderLookup.Provider provider) {
            builder.setName("Launch")
                .setDescription("Adds upward velocity to the entity, regardless of where it is looking.")
                .add("velocity", TYPE_FLOAT_VALUE, "Upward velocity added (blocks per tick).")
                .addExampleObject(new LaunchAction(new FloatValueHolder(1.2F)));
        }
    }
}
