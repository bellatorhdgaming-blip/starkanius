package net.starkfusion.component;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.ExtraCodecs;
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

    /** Modules installed in a suit chestplate. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SuitModules>> SUIT_MODULES = COMPONENTS.registerComponentType(
        "suit_modules", builder -> builder.persistent(SuitModules.CODEC).networkSynchronized(SuitModules.STREAM_CODEC));

    /** Module budget of a suit chestplate: the most module cost it can carry. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> MODULE_CAPACITY = COMPONENTS.registerComponentType(
        "module_capacity", builder -> builder.persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** Paint of one suit piece: an RGB colour per channel, empty channels keep the Mark's colours. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SuitPaint>> SUIT_PAINT = COMPONENTS.registerComponentType(
        "suit_paint", builder -> builder.persistent(SuitPaint.CODEC).networkSynchronized(SuitPaint.STREAM_CODEC));

    private SFDataComponents() {
    }

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
    }
}
