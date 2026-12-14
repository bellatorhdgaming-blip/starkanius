package net.starkfusion.power;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.LivingEntity;
import net.threetag.palladium.documentation.CodecDocumentationBuilder;
import net.threetag.palladium.logic.action.Action;
import net.threetag.palladium.logic.action.ActionSerializer;
import net.threetag.palladium.logic.context.DataContext;

/**
 * Palladium action {@code stark_fusion:drain_suit_power}: pays {@code amount} FE from the chest battery's stored energy,
 * as {@link SuitPowerCost} does. Palladium only charges costs for buyables, so suit abilities pay through this action
 * (once in {@code first_tick_action}, or every tick in {@code action}). Does nothing and returns false when the battery
 * cannot pay.
 */
public class DrainSuitPowerAction extends Action {
    public static final MapCodec<DrainSuitPowerAction> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        ExtraCodecs.POSITIVE_INT.fieldOf("amount").forGetter(a -> a.cost.amount())
    ).apply(i, DrainSuitPowerAction::new));

    private final SuitPowerCost cost;

    public DrainSuitPowerAction(int amount) {
        this.cost = new SuitPowerCost(amount);
    }

    @Override
    protected boolean execute(DataContext context) {
        LivingEntity entity = context.getLivingEntity();
        if (entity == null || !cost.hasEnoughCurrency(entity)) {
            return false;
        }
        cost.consumeCurrency(entity);
        return true;
    }

    @Override
    public ActionSerializer<?> getSerializer() {
        return SFPalladiumRegistries.DRAIN_SUIT_POWER.get();
    }

    public static class Serializer extends ActionSerializer<DrainSuitPowerAction> {
        @Override
        public MapCodec<DrainSuitPowerAction> codec() {
            return CODEC;
        }

        @Override
        public void addDocumentation(CodecDocumentationBuilder<Action, DrainSuitPowerAction> builder, HolderLookup.Provider provider) {
            builder.setName("Drain Suit Power")
                .setDescription("Takes FE from the stored energy of the chest suit battery. The emergency reserve is never used.")
                .add("amount", TYPE_POSITIVE_INT, "FE taken.")
                .addExampleObject(new DrainSuitPowerAction(2_000));
        }
    }
}
