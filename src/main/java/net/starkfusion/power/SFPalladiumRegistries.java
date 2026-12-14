package net.starkfusion.power;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.starkfusion.StarkFusion;
import net.threetag.palladium.logic.condition.ConditionSerializer;
import net.threetag.palladium.logic.cost.CostSerializer;
import net.threetag.palladium.logic.value.ValueSerializer;
import net.threetag.palladium.registry.PalladiumRegistryKeys;

/** Stark Fusion's entries in Palladium's cost, value and condition registries. */
public final class SFPalladiumRegistries {
    private static final DeferredRegister<CostSerializer<?>> COSTS =
        DeferredRegister.create(PalladiumRegistryKeys.COST_SERIALIZER, StarkFusion.MOD_ID);
    private static final DeferredRegister<ValueSerializer<?>> VALUES =
        DeferredRegister.create(PalladiumRegistryKeys.VALUE_SERIALIZER, StarkFusion.MOD_ID);
    private static final DeferredRegister<ConditionSerializer<?>> CONDITIONS =
        DeferredRegister.create(PalladiumRegistryKeys.CONDITION_SERIALIZER, StarkFusion.MOD_ID);

    public static final DeferredHolder<CostSerializer<?>, SuitPowerCost.Serializer> SUIT_POWER_COST =
        COSTS.register("suit_power", SuitPowerCost.Serializer::new);

    public static final DeferredHolder<ValueSerializer<?>, SuitPowerValue.Serializer> SUIT_POWER_VALUE =
        VALUES.register("suit_power", () -> new SuitPowerValue.Serializer(SuitPowerValue.Kind.STORED));
    public static final DeferredHolder<ValueSerializer<?>, SuitPowerValue.Serializer> SUIT_POWER_CAPACITY_VALUE =
        VALUES.register("suit_power_capacity", () -> new SuitPowerValue.Serializer(SuitPowerValue.Kind.CAPACITY));

    public static final DeferredHolder<ConditionSerializer<?>, CanFlyCondition.Serializer> CAN_FLY =
        CONDITIONS.register("can_fly", CanFlyCondition.Serializer::new);
    public static final DeferredHolder<ConditionSerializer<?>, OnBackupPowerCondition.Serializer> ON_BACKUP_POWER =
        CONDITIONS.register("on_backup_power", OnBackupPowerCondition.Serializer::new);

    private SFPalladiumRegistries() {
    }

    public static void register(IEventBus modBus) {
        COSTS.register(modBus);
        VALUES.register(modBus);
        CONDITIONS.register(modBus);
    }
}
