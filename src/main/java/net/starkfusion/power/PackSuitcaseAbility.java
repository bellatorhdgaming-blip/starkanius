package net.starkfusion.power;

import java.util.List;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.starkfusion.item.SuitcaseItem;
import net.threetag.palladium.documentation.CodecDocumentationBuilder;
import net.threetag.palladium.power.ability.Ability;
import net.threetag.palladium.power.ability.AbilityInstance;
import net.threetag.palladium.power.ability.AbilityProperties;
import net.threetag.palladium.power.ability.AbilitySerializer;
import net.threetag.palladium.power.ability.AbilityStateManager;
import net.threetag.palladium.power.energybar.EnergyBarUsage;

/** Palladium ability {@code stark_fusion:pack_suitcase}: on activation the worn Mark V begins to fold into its case. */
public class PackSuitcaseAbility extends Ability {
    public static final MapCodec<PackSuitcaseAbility> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        propertiesCodec(), stateCodec(), energyBarUsagesCodec()
    ).apply(i, PackSuitcaseAbility::new));

    public PackSuitcaseAbility(AbilityProperties properties, AbilityStateManager stateManager, List<EnergyBarUsage> energyBarUsages) {
        super(properties, stateManager, energyBarUsages);
    }

    @Override
    public void firstTick(LivingEntity entity, AbilityInstance<?> abilityInstance) {
        if (entity instanceof Player player && !player.level().isClientSide()) {
            SuitcaseItem.startPacking(player);
        }
    }

    @Override
    public AbilitySerializer<?> getSerializer() {
        return SFPalladiumRegistries.PACK_SUITCASE.get();
    }

    public static class Serializer extends AbilitySerializer<PackSuitcaseAbility> {
        @Override
        public MapCodec<PackSuitcaseAbility> codec() {
            return CODEC;
        }

        @Override
        public void addDocumentation(CodecDocumentationBuilder<Ability, PackSuitcaseAbility> builder, HolderLookup.Provider provider) {
            builder.setDescription("Folds a full worn Mark V into its suitcase, with every component of the pieces kept.")
                .addExampleObject(new PackSuitcaseAbility(AbilityProperties.BASIC, AbilityStateManager.EMPTY, List.of()));
        }
    }
}
