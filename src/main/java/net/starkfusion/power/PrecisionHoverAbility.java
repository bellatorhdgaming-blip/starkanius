package net.starkfusion.power;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.starkfusion.StarkFusion;
import net.threetag.palladium.component.PalladiumDataComponents;
import net.threetag.palladium.documentation.CodecDocumentationBuilder;
import net.threetag.palladium.power.PowerUtil;
import net.threetag.palladium.power.ability.Ability;
import net.threetag.palladium.power.ability.AbilityInstance;
import net.threetag.palladium.power.ability.AbilityProperties;
import net.threetag.palladium.power.ability.AbilitySerializer;
import net.threetag.palladium.power.ability.AbilityStateManager;
import net.threetag.palladium.power.ability.AbilityUtil;
import net.threetag.palladium.power.energybar.EnergyBarUsage;

/**
 * Palladium ability {@code stark_fusion:precision_hover}: while it is on, {@link SuitFlightType} holds the height and
 * moves slowly, and {@link SuitPowerTicker} takes less for it. The power JSON turns it off when the suit cannot fly,
 * does not fly or runs low (a cancelling key bind); damage, death and portals turn it off here.
 */
public class PrecisionHoverAbility extends Ability {
    public static final MapCodec<PrecisionHoverAbility> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        propertiesCodec(), stateCodec(), energyBarUsagesCodec()
    ).apply(i, PrecisionHoverAbility::new));

    public PrecisionHoverAbility(AbilityProperties properties, AbilityStateManager stateManager, List<EnergyBarUsage> energyBarUsages) {
        super(properties, stateManager, energyBarUsages);
    }

    /** Whether the entity hovers. Both sides know it. */
    public static boolean isOn(LivingEntity entity) {
        return PowerUtil.getPowerHandler(entity) != null && AbilityUtil.isTypeEnabled(entity, SFPalladiumRegistries.PRECISION_HOVER.get());
    }

    /** Turns it off as the key does, so it takes the key to turn it on again. Server only. */
    public static void turnOff(LivingEntity entity) {
        for (AbilityInstance<PrecisionHoverAbility> ability : AbilityUtil.getInstances(entity, SFPalladiumRegistries.PRECISION_HOVER.get())) {
            ability.set(PalladiumDataComponents.Abilities.KEY_PRESSED.get(), false);
            ability.disable(entity);
        }
    }

    @Override
    public AbilitySerializer<?> getSerializer() {
        return SFPalladiumRegistries.PRECISION_HOVER.get();
    }

    public static class Serializer extends AbilitySerializer<PrecisionHoverAbility> {
        @Override
        public MapCodec<PrecisionHoverAbility> codec() {
            return CODEC;
        }

        @Override
        public void addDocumentation(CodecDocumentationBuilder<Ability, PrecisionHoverAbility> builder, HolderLookup.Provider provider) {
            builder.setDescription("Holds the height in stark_fusion:suit_flight. Jump and sneak move one whole block up or down.")
                .addExampleObject(new PrecisionHoverAbility(AbilityProperties.BASIC, AbilityStateManager.EMPTY, List.of()));
        }
    }

    @EventBusSubscriber(modid = StarkFusion.MOD_ID)
    public static final class Interruptions {
        private Interruptions() {
        }

        @SubscribeEvent
        public static void onDamage(LivingDamageEvent.Post event) {
            if (event.getInflictedDamage() > 0.0F) {
                interrupt(event.getEntity());
            }
        }

        @SubscribeEvent
        public static void onDeath(LivingDeathEvent event) {
            interrupt(event.getEntity());
        }

        /** The flight itself goes on in the new dimension. */
        @SubscribeEvent
        public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
            interrupt(event.getEntity());
        }

        private static void interrupt(LivingEntity entity) {
            if (!entity.level().isClientSide() && isOn(entity)) {
                turnOff(entity);
            }
        }
    }
}
