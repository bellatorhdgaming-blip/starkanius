package net.starkfusion.block;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.starkfusion.StarkFusion;

@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class SFBlocks {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(StarkFusion.MOD_ID);
    private static final DeferredRegister.Items BLOCK_ITEMS = DeferredRegister.createItems(StarkFusion.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, StarkFusion.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, StarkFusion.MOD_ID);

    public static final DeferredBlock<ChargingBenchBlock> CHARGING_BENCH = BLOCKS.registerBlock("charging_bench",
        ChargingBenchBlock::new, () -> BlockBehaviour.Properties.of().strength(3.5F, 6.0F).requiresCorrectToolForDrops());

    public static final DeferredItem<BlockItem> CHARGING_BENCH_ITEM = BLOCK_ITEMS.registerSimpleBlockItem(CHARGING_BENCH);

    /** Palladium ore, as common as copper between y -32 and 32 (see worldgen). Drops itself; smelts to an ingot. */
    public static final DeferredBlock<Block> PALLADIUM_ORE = BLOCKS.registerBlock("palladium_ore", Block::new,
        () -> BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(3.0F, 3.0F).requiresCorrectToolForDrops());

    public static final DeferredBlock<Block> DEEPSLATE_PALLADIUM_ORE = BLOCKS.registerBlock("deepslate_palladium_ore", Block::new,
        () -> BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).strength(4.5F, 3.0F).sound(SoundType.DEEPSLATE)
            .requiresCorrectToolForDrops());

    public static final DeferredItem<BlockItem> PALLADIUM_ORE_ITEM = BLOCK_ITEMS.registerSimpleBlockItem(PALLADIUM_ORE);
    public static final DeferredItem<BlockItem> DEEPSLATE_PALLADIUM_ORE_ITEM = BLOCK_ITEMS.registerSimpleBlockItem(DEEPSLATE_PALLADIUM_ORE);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChargingBenchBlockEntity>> CHARGING_BENCH_ENTITY =
        BLOCK_ENTITIES.register("charging_bench",
            () -> new BlockEntityType<>(ChargingBenchBlockEntity::new, CHARGING_BENCH.get()));

    public static final DeferredHolder<MenuType<?>, MenuType<ChargingBenchMenu>> CHARGING_BENCH_MENU =
        MENUS.register("charging_bench", () -> new MenuType<>(ChargingBenchMenu::new, FeatureFlags.DEFAULT_FLAGS));

    private SFBlocks() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
    }

    @SubscribeEvent
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Energy.BLOCK, CHARGING_BENCH_ENTITY.get(),
            (bench, side) -> bench.energy());
        event.registerBlockEntity(Capabilities.Item.BLOCK, CHARGING_BENCH_ENTITY.get(),
            (bench, side) -> bench.itemHandler());
    }
}
