package net.starkfusion.power;

import java.util.List;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitBattery;
import net.starkfusion.logic.RerouteMath;
import net.threetag.palladium.documentation.CodecDocumentationBuilder;
import net.threetag.palladium.power.ability.Ability;
import net.threetag.palladium.power.ability.AbilityInstance;
import net.threetag.palladium.power.ability.AbilityProperties;
import net.threetag.palladium.power.ability.AbilitySerializer;
import net.threetag.palladium.power.ability.AbilityStateManager;
import net.threetag.palladium.power.energybar.EnergyBarUsage;
import net.threetag.palladium.util.EntityUtil;

/**
 * Palladium ability {@code stark_fusion:reroute_power}, "reroute everything": on activation the whole stored charge of
 * the chest battery goes into one repulsor hit on whatever the wearer looks at, see {@link RerouteMath}. The reserve is
 * kept so the wearer can still land. The shot's look comes from a damage-free {@code palladium:blast} in the suit JSON.
 */
public class RerouteAbility extends Ability {
    public static final double RANGE = 32.0;
    public static final MapCodec<RerouteAbility> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        propertiesCodec(), stateCodec(), energyBarUsagesCodec()
    ).apply(i, RerouteAbility::new));

    public RerouteAbility(AbilityProperties properties, AbilityStateManager stateManager, List<EnergyBarUsage> energyBarUsages) {
        super(properties, stateManager, energyBarUsages);
    }

    @Override
    public void firstTick(LivingEntity entity, AbilityInstance<?> abilityInstance) {
        if (!entity.level().isClientSide()) {
            reroute(entity);
        }
    }

    /**
     * Empties the stored charge into one hit. Returns the damage dealt (also when nothing was hit), or 0 when the
     * battery holds less than {@link RerouteMath#MIN_PERCENT} % of the reactor capacity, in which case nothing changes.
     */
    public static float reroute(LivingEntity entity) {
        SuitBattery battery = SuitPowerTicker.chestBattery(entity);
        if (battery == null
            || !RerouteMath.canFire(battery.stored(), ReactorResolver.capacity(ReactorResolver.resolve(entity).data().tier()))) {
            return 0.0F;
        }
        float damage = RerouteMath.damage(battery.stored());
        entity.getItemBySlot(EquipmentSlot.CHEST).set(SFDataComponents.SUIT_BATTERY.get(), new SuitBattery(0L, battery.reserve()));

        HitResult hit = EntityUtil.rayTraceWithEntities(entity, null, null, RANGE,
            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target -> target != entity);
        if (hit instanceof EntityHitResult entityHit && entity.level() instanceof ServerLevel level) {
            DamageSource source = entity instanceof Player player
                ? entity.damageSources().playerAttack(player)
                : entity.damageSources().mobAttack(entity);
            entityHit.getEntity().hurtServer(level, source, damage);
        }
        return damage;
    }

    @Override
    public AbilitySerializer<?> getSerializer() {
        return SFPalladiumRegistries.REROUTE_POWER.get();
    }

    public static class Serializer extends AbilitySerializer<RerouteAbility> {
        @Override
        public MapCodec<RerouteAbility> codec() {
            return CODEC;
        }

        @Override
        public void addDocumentation(CodecDocumentationBuilder<Ability, RerouteAbility> builder, HolderLookup.Provider provider) {
            builder.setDescription("Empties the stored energy of the chest suit battery into one hit: damage = stored / 10 000, at most 40. Needs at least 25 % of the reactor capacity stored.")
                .addExampleObject(new RerouteAbility(AbilityProperties.BASIC, AbilityStateManager.EMPTY, List.of()));
        }
    }
}
