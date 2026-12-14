package net.starkfusion.power;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitBattery;
import net.starkfusion.item.SFItems;
import net.threetag.palladium.documentation.CodecDocumentationBuilder;
import net.threetag.palladium.icon.ItemIcon;
import net.threetag.palladium.logic.context.DataContext;
import net.threetag.palladium.logic.cost.Cost;
import net.threetag.palladium.logic.cost.CostDisplay;
import net.threetag.palladium.logic.cost.CostSerializer;

/**
 * Palladium ability cost {@code stark_fusion:suit_power}: pays {@code amount} FE from the chest battery's stored energy.
 * The emergency reserve never pays for abilities.
 */
public class SuitPowerCost extends Cost {
    public static final MapCodec<SuitPowerCost> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        ExtraCodecs.POSITIVE_INT.fieldOf("amount").forGetter(SuitPowerCost::amount)
    ).apply(i, SuitPowerCost::new));

    private final int amount;

    public SuitPowerCost(int amount) {
        this.amount = amount;
    }

    public int amount() {
        return amount;
    }

    @Override
    public boolean hasEnoughCurrency(LivingEntity entity) {
        SuitBattery battery = SuitPowerTicker.chestBattery(entity);
        return battery != null && battery.stored() >= amount;
    }

    @Override
    public void consumeCurrency(LivingEntity entity) {
        ItemStack chest = entity.getItemBySlot(EquipmentSlot.CHEST);
        SuitBattery battery = chest.get(SFDataComponents.SUIT_BATTERY.get());
        if (battery != null) {
            chest.set(SFDataComponents.SUIT_BATTERY.get(), battery.drain(amount, false));
        }
    }

    @Override
    public CostDisplay createDisplay(DataContext context) {
        return new CostDisplay(new ItemIcon(SFItems.ARC_REACTOR_MK1.get()), amount,
            Component.translatable("cost.stark_fusion.suit_power"));
    }

    @Override
    public CostSerializer<?> getSerializer() {
        return SFPalladiumRegistries.SUIT_POWER_COST.get();
    }

    public static class Serializer extends CostSerializer<SuitPowerCost> {
        @Override
        public MapCodec<SuitPowerCost> codec() {
            return CODEC;
        }

        @Override
        public void addDocumentation(CodecDocumentationBuilder<Cost, SuitPowerCost> builder, HolderLookup.Provider provider) {
            builder.setName("Suit Power")
                .setDescription("Takes FE from the suit battery in the chest slot. The emergency reserve is never used.")
                .add("amount", TYPE_POSITIVE_INT, "FE taken per use.")
                .addExampleObject(new SuitPowerCost(500));
        }
    }
}
