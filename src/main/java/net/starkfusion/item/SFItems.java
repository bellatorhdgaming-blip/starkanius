package net.starkfusion.item;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.starkfusion.StarkFusion;
import net.starkfusion.component.ArcReactorData;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.logic.ReactorTier;
import net.starkfusion.logic.SuitModule;

public final class SFItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(StarkFusion.MOD_ID);

    public static final DeferredItem<ArcReactorItem> ARC_REACTOR_MK1 = ITEMS.registerItem("arc_reactor_mk1",
        props -> new ArcReactorItem(props, ReactorTier.T1_CAVE),
        () -> new Item.Properties().stacksTo(1)
            .component(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(ReactorTier.T1_CAVE, 0)));

    public static final DeferredItem<ArcReactorItem> ARC_REACTOR_MK2 = ITEMS.registerItem("arc_reactor_mk2",
        props -> new ArcReactorItem(props, ReactorTier.T2_PALLADIUM),
        () -> new Item.Properties().stacksTo(1)
            .component(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(ReactorTier.T2_PALLADIUM, 0)));

    public static final DeferredItem<PalladiumCoreItem> PALLADIUM_CORE = ITEMS.registerItem("palladium_core", PalladiumCoreItem::new);

    public static final DeferredItem<ImplantKitItem> IMPLANT_KIT = ITEMS.registerItem("implant_kit",
        ImplantKitItem::new, () -> new Item.Properties().stacksTo(1));

    public static final DeferredItem<RemedyItem> CHLOROPHYLL_DRINK = ITEMS.registerItem("chlorophyll_drink",
        props -> new RemedyItem(props, 5.0, 6000), () -> new Item.Properties().stacksTo(16));

    public static final DeferredItem<RemedyItem> LITHIUM_DIOXIDE = ITEMS.registerItem("lithium_dioxide",
        props -> new RemedyItem(props, 20.0, 0));

    /** The element, always prefixed: {@code stark_fusion:palladium_*}. */
    public static final DeferredItem<Item> PALLADIUM_INGOT = ITEMS.registerSimpleItem("palladium_ingot");
    public static final DeferredItem<Item> PALLADIUM_NUGGET = ITEMS.registerSimpleItem("palladium_nugget");

    /** One item per suit module: {@code stark_fusion:module_<id>}. */
    public static final Map<SuitModule, DeferredItem<SuitModuleItem>> MODULES = registerModules();

    /** The Mark V. Its four pieces come from the case and have no recipes. */
    public static final DeferredItem<SuitcaseItem> MARK_5_CASE = ITEMS.registerItem("mark_5_case",
        SuitcaseItem::new, () -> new Item.Properties().stacksTo(1));

    private static Map<SuitModule, DeferredItem<SuitModuleItem>> registerModules() {
        Map<SuitModule, DeferredItem<SuitModuleItem>> modules = new EnumMap<>(SuitModule.class);
        for (SuitModule module : SuitModule.values()) {
            modules.put(module, ITEMS.registerItem("module_" + module.getSerializedName(),
                props -> new SuitModuleItem(props, module), () -> new Item.Properties().stacksTo(16)));
        }
        return Collections.unmodifiableMap(modules);
    }

    private SFItems() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }
}
