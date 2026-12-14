package net.starkfusion.component;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.starkfusion.StarkFusion;

public final class SFDataComponents {
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, StarkFusion.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ArcReactorData>> ARC_REACTOR = COMPONENTS.registerComponentType(
        "arc_reactor", builder -> builder.persistent(ArcReactorData.CODEC).networkSynchronized(ArcReactorData.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SuitBattery>> SUIT_BATTERY = COMPONENTS.registerComponentType(
        "suit_battery", builder -> builder.persistent(SuitBattery.CODEC).networkSynchronized(SuitBattery.STREAM_CODEC));

    private SFDataComponents() {
    }

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
    }
}
