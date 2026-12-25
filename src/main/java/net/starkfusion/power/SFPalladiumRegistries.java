package net.starkfusion.power;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.starkfusion.StarkFusion;
import net.threetag.palladium.entity.flight.FlightTypeSerializer;
import net.threetag.palladium.logic.action.ActionSerializer;
import net.threetag.palladium.logic.condition.ConditionSerializer;
import net.threetag.palladium.logic.cost.CostSerializer;
import net.threetag.palladium.logic.value.ValueSerializer;
import net.threetag.palladium.power.ability.AbilitySerializer;
import net.threetag.palladium.registry.PalladiumRegistryKeys;

/** Stark Fusion's entries in Palladium's cost, value, condition, action, ability and flight type registries. */
public final class SFPalladiumRegistries {
    private static final DeferredRegister<CostSerializer<?>> COSTS =
        DeferredRegister.create(PalladiumRegistryKeys.COST_SERIALIZER, StarkFusion.MOD_ID);
    private static final DeferredRegister<ValueSerializer<?>> VALUES =
        DeferredRegister.create(PalladiumRegistryKeys.VALUE_SERIALIZER, StarkFusion.MOD_ID);
    private static final DeferredRegister<ConditionSerializer<?>> CONDITIONS =
        DeferredRegister.create(PalladiumRegistryKeys.CONDITION_SERIALIZER, StarkFusion.MOD_ID);
    private static final DeferredRegister<ActionSerializer<?>> ACTIONS =
        DeferredRegister.create(PalladiumRegistryKeys.ACTION_SERIALIZER, StarkFusion.MOD_ID);
    private static final DeferredRegister<AbilitySerializer<?>> ABILITIES =
        DeferredRegister.create(PalladiumRegistryKeys.ABILITY_SERIALIZER, StarkFusion.MOD_ID);
    private static final DeferredRegister<FlightTypeSerializer<?>> FLIGHT_TYPES =
        DeferredRegister.create(PalladiumRegistryKeys.FLIGHT_TYPE_SERIALIZERS, StarkFusion.MOD_ID);

    public static final DeferredHolder<CostSerializer<?>, SuitPowerCost.Serializer> SUIT_POWER_COST =
        COSTS.register("suit_power", SuitPowerCost.Serializer::new);

    public static final DeferredHolder<ValueSerializer<?>, SuitPowerValue.Serializer> SUIT_POWER_VALUE =
        VALUES.register("suit_power", () -> new SuitPowerValue.Serializer(SuitPowerValue.Kind.STORED));
    public static final DeferredHolder<ValueSerializer<?>, SuitPowerValue.Serializer> SUIT_POWER_CAPACITY_VALUE =
        VALUES.register("suit_power_capacity", () -> new SuitPowerValue.Serializer(SuitPowerValue.Kind.CAPACITY));
    public static final DeferredHolder<ValueSerializer<?>, SuitPaintValue.Serializer> SUIT_PAINT_VALUE =
        VALUES.register("suit_paint", SuitPaintValue.Serializer::new);

    public static final DeferredHolder<ConditionSerializer<?>, CanFlyCondition.Serializer> CAN_FLY =
        CONDITIONS.register("can_fly", CanFlyCondition.Serializer::new);
    public static final DeferredHolder<ConditionSerializer<?>, OnBackupPowerCondition.Serializer> ON_BACKUP_POWER =
        CONDITIONS.register("on_backup_power", OnBackupPowerCondition.Serializer::new);
    public static final DeferredHolder<ConditionSerializer<?>, HasSuitPowerCondition.Serializer> HAS_SUIT_POWER =
        CONDITIONS.register("has_suit_power", HasSuitPowerCondition.Serializer::new);
    public static final DeferredHolder<ConditionSerializer<?>, HasModuleCondition.Serializer> HAS_MODULE =
        CONDITIONS.register("has_module", HasModuleCondition.Serializer::new);
    public static final DeferredHolder<ConditionSerializer<?>, SuitedUpCondition.Serializer> SUITED_UP =
        CONDITIONS.register("suited_up", SuitedUpCondition.Serializer::new);

    public static final DeferredHolder<ActionSerializer<?>, DrainSuitPowerAction.Serializer> DRAIN_SUIT_POWER =
        ACTIONS.register("drain_suit_power", DrainSuitPowerAction.Serializer::new);
    public static final DeferredHolder<ActionSerializer<?>, LaunchAction.Serializer> LAUNCH =
        ACTIONS.register("launch", LaunchAction.Serializer::new);

    public static final DeferredHolder<AbilitySerializer<?>, RerouteAbility.Serializer> REROUTE_POWER =
        ABILITIES.register("reroute_power", RerouteAbility.Serializer::new);
    public static final DeferredHolder<AbilitySerializer<?>, PackSuitcaseAbility.Serializer> PACK_SUITCASE =
        ABILITIES.register("pack_suitcase", PackSuitcaseAbility.Serializer::new);
    public static final DeferredHolder<AbilitySerializer<?>, PrecisionHoverAbility.Serializer> PRECISION_HOVER =
        ABILITIES.register("precision_hover", PrecisionHoverAbility.Serializer::new);

    public static final DeferredHolder<FlightTypeSerializer<?>, SuitFlightType.Serializer> SUIT_FLIGHT =
        FLIGHT_TYPES.register("suit_flight", SuitFlightType.Serializer::new);

    private SFPalladiumRegistries() {
    }

    public static void register(IEventBus modBus) {
        COSTS.register(modBus);
        VALUES.register(modBus);
        CONDITIONS.register(modBus);
        ACTIONS.register(modBus);
        ABILITIES.register(modBus);
        FLIGHT_TYPES.register(modBus);
    }
}
