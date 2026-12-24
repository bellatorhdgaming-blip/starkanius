package net.starkfusion.gametest;

import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.starkfusion.StarkFusion;
import net.starkfusion.block.SFBlocks;
import net.starkfusion.block.SuitWorkbenchBlockEntity;
import net.starkfusion.block.SuitWorkbenchMenu;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitBattery;
import net.starkfusion.component.SuitModules;
import net.starkfusion.component.SuitPaint;
import net.starkfusion.item.SFItems;
import net.starkfusion.logic.PaintPalette;
import net.starkfusion.logic.SuitModule;
import net.starkfusion.power.SuitStyles;
import net.threetag.palladium.component.PalladiumDataComponents;
import net.threetag.palladium.component.SlotDependentIdComponent;
import net.threetag.palladium.entity.PlayerSlot;

/**
 * GameTests for the suit workbench. Every change goes through the menu's {@code clickMenuButton}, as the screen's
 * buttons do: 0 installs, 10–15 remove, 20–22 paint, 30–33 change style.
 */
@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class WorkbenchGameTests {
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");
    private static final BlockPos BENCH = new BlockPos(1, 1, 1);
    private static final String[] PIECES = {"helmet", "chestplate", "leggings", "boots"};

    private WorkbenchGameTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(
            StarkFusion.id("workbench"), new TestEnvironmentDefinition.AllOf(List.of()));
        TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, EMPTY_STRUCTURE, 20, 0, true);
        GameTestSupport.add(event, data, "install_module_consumes_item", WorkbenchGameTests::installModuleConsumesItem);
        GameTestSupport.add(event, data, "over_budget_keeps_item", WorkbenchGameTests::overBudgetKeepsItem);
        GameTestSupport.add(event, data, "duplicate_keeps_item", WorkbenchGameTests::duplicateKeepsItem);
        GameTestSupport.add(event, data, "remove_module_returns_item", WorkbenchGameTests::removeModuleReturnsItem);
        GameTestSupport.add(event, data, "remove_module_drops_when_inventory_full", WorkbenchGameTests::removeModuleDropsWhenInventoryFull);
        GameTestSupport.add(event, data, "paint_applies_to_all_pieces", WorkbenchGameTests::paintAppliesToAllPieces);
        GameTestSupport.add(event, data, "style_changes_render_layers_only", WorkbenchGameTests::styleChangesRenderLayersOnly);
        GameTestSupport.add(event, data, "modules_stay_on_item_when_taken_out", WorkbenchGameTests::modulesStayOnItemWhenTakenOut);
        GameTestSupport.add(event, data, "workbench_slots_take_only_suit_pieces", WorkbenchGameTests::workbenchSlotsTakeOnlySuitPieces);
    }

    private static void check(GameTestHelper helper, boolean condition, String message) {
        helper.assertTrue(condition, message);
    }

    private static Item piece(GameTestHelper helper, String mark, String piece) {
        Identifier id = StarkFusion.id(mark + "_" + piece);
        Item item = BuiltInRegistries.ITEM.getValue(id);
        check(helper, item != Items.AIR, "suit piece " + id + " is not registered");
        return item;
    }

    private static ItemStack module(SuitModule module, int count) {
        return new ItemStack(SFItems.MODULES.get(module).get(), count);
    }

    private record Bench(SuitWorkbenchBlockEntity entity, SuitWorkbenchMenu menu, Player player) {
    }

    private static Bench place(GameTestHelper helper) {
        helper.setBlock(BENCH, SFBlocks.SUIT_WORKBENCH.get());
        SuitWorkbenchBlockEntity entity = helper.getBlockEntity(BENCH, SuitWorkbenchBlockEntity.class);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        return new Bench(entity, new SuitWorkbenchMenu(0, player.getInventory(), entity), player);
    }

    private static ItemStack markThreeChest(GameTestHelper helper, SuitModule... modules) {
        ItemStack chest = new ItemStack(piece(helper, "mark_3", "chestplate"));
        chest.set(SFDataComponents.SUIT_MODULES.get(), new SuitModules(List.of(modules)));
        return chest;
    }

    private static List<SuitModule> modules(ItemStack chest) {
        SuitModules modules = chest.get(SFDataComponents.SUIT_MODULES.get());
        return modules == null ? List.of() : modules.modules();
    }

    private static void installModuleConsumesItem(GameTestHelper helper) {
        Bench bench = place(helper);
        bench.entity().setItem(SuitWorkbenchBlockEntity.CHEST, markThreeChest(helper, SuitModule.REPULSOR));
        bench.entity().setItem(SuitWorkbenchBlockEntity.MODULE, module(SuitModule.LASER, 2));
        bench.menu().clickMenuButton(bench.player(), 0);
        List<SuitModule> after = modules(bench.entity().getItem(SuitWorkbenchBlockEntity.CHEST));
        check(helper, after.equals(List.of(SuitModule.REPULSOR, SuitModule.LASER)), "laser is installed, got " + after);
        check(helper, bench.entity().getItem(SuitWorkbenchBlockEntity.MODULE).getCount() == 1, "one laser module is used up");
        helper.succeed();
    }

    private static void overBudgetKeepsItem(GameTestHelper helper) {
        Bench bench = place(helper);
        bench.entity().setItem(SuitWorkbenchBlockEntity.CHEST, new ItemStack(piece(helper, "mark_3", "chestplate")));
        bench.entity().setItem(SuitWorkbenchBlockEntity.MODULE, module(SuitModule.FLAMETHROWER, 1));
        bench.menu().clickMenuButton(bench.player(), 0);
        List<SuitModule> after = modules(bench.entity().getItem(SuitWorkbenchBlockEntity.CHEST));
        check(helper, after.equals(List.of(SuitModule.REPULSOR, SuitModule.UNIBEAM, SuitModule.ARMOR_PLATING)),
            "a full Mark III takes no flamethrower, got " + after);
        ItemStack left = bench.entity().getItem(SuitWorkbenchBlockEntity.MODULE);
        check(helper, left.is(SFItems.MODULES.get(SuitModule.FLAMETHROWER).get()) && left.getCount() == 1,
            "the rejected module stays in its slot");
        helper.succeed();
    }

    private static void duplicateKeepsItem(GameTestHelper helper) {
        Bench bench = place(helper);
        bench.entity().setItem(SuitWorkbenchBlockEntity.CHEST, markThreeChest(helper, SuitModule.REPULSOR));
        bench.entity().setItem(SuitWorkbenchBlockEntity.MODULE, module(SuitModule.REPULSOR, 1));
        bench.menu().clickMenuButton(bench.player(), 0);
        List<SuitModule> after = modules(bench.entity().getItem(SuitWorkbenchBlockEntity.CHEST));
        check(helper, after.equals(List.of(SuitModule.REPULSOR)), "a second repulsor is refused, got " + after);
        check(helper, bench.entity().getItem(SuitWorkbenchBlockEntity.MODULE).getCount() == 1, "the repulsor module stays");
        helper.succeed();
    }

    private static int count(Player player, Item item) {
        int sum = 0;
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (stack.is(item)) {
                sum += stack.getCount();
            }
        }
        return sum;
    }

    private static void removeModuleReturnsItem(GameTestHelper helper) {
        Bench bench = place(helper);
        bench.entity().setItem(SuitWorkbenchBlockEntity.CHEST, new ItemStack(piece(helper, "mark_3", "chestplate")));
        bench.menu().clickMenuButton(bench.player(), 11);
        ItemStack chest = bench.entity().getItem(SuitWorkbenchBlockEntity.CHEST);
        check(helper, modules(chest).equals(List.of(SuitModule.REPULSOR, SuitModule.ARMOR_PLATING)),
            "module 1 (uni-beam) is removed, got " + modules(chest));
        ItemStack slot = bench.entity().getItem(SuitWorkbenchBlockEntity.MODULE);
        check(helper, slot.is(SFItems.MODULES.get(SuitModule.UNIBEAM).get()) && slot.getCount() == 1,
            "the uni-beam goes to the empty module slot");

        bench.menu().clickMenuButton(bench.player(), 10);
        check(helper, modules(bench.entity().getItem(SuitWorkbenchBlockEntity.CHEST)).equals(List.of(SuitModule.ARMOR_PLATING)),
            "module 0 (repulsor) is removed");
        check(helper, count(bench.player(), SFItems.MODULES.get(SuitModule.REPULSOR).get()) == 1,
            "with the module slot taken the repulsor goes to the inventory");

        bench.menu().clickMenuButton(bench.player(), 15);
        check(helper, modules(bench.entity().getItem(SuitWorkbenchBlockEntity.CHEST)).equals(List.of(SuitModule.ARMOR_PLATING)),
            "removing a module that is not there changes nothing");
        helper.succeed();
    }

    private static void removeModuleDropsWhenInventoryFull(GameTestHelper helper) {
        Bench bench = place(helper);
        Player player = bench.player();
        BlockPos pos = helper.absolutePos(BENCH.above());
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        for (int i = 0; i < player.getInventory().getNonEquipmentItems().size(); i++) {
            player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
        }
        bench.entity().setItem(SuitWorkbenchBlockEntity.CHEST, markThreeChest(helper, SuitModule.REPULSOR));
        bench.entity().setItem(SuitWorkbenchBlockEntity.MODULE, module(SuitModule.LASER, 1));
        bench.menu().clickMenuButton(player, 10);
        Item repulsor = SFItems.MODULES.get(SuitModule.REPULSOR).get();
        int dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3.0)).stream()
            .map(ItemEntity::getItem).filter(stack -> stack.is(repulsor)).mapToInt(ItemStack::getCount).sum();
        check(helper, dropped == 1, "with no room anywhere the repulsor is dropped, found " + dropped);
        check(helper, bench.entity().getItem(SuitWorkbenchBlockEntity.MODULE).is(SFItems.MODULES.get(SuitModule.LASER).get()),
            "the laser stays in the module slot");
        helper.succeed();
    }

    private static void paintAppliesToAllPieces(GameTestHelper helper) {
        Bench bench = place(helper);
        for (int i = 0; i < PIECES.length; i++) {
            bench.entity().setItem(i, new ItemStack(piece(helper, "mark_3", PIECES[i])));
        }
        int lime = PaintPalette.COLORS.get(5);
        ItemStack helmet = bench.entity().getItem(SuitWorkbenchBlockEntity.HELMET).copy();
        helmet.set(SFDataComponents.SUIT_PAINT.get(), SuitPaint.NONE.with(SuitPaint.Channel.PRIMARY, OptionalInt.of(lime)));
        bench.entity().setItem(SuitWorkbenchBlockEntity.HELMET, helmet);

        bench.menu().clickMenuButton(bench.player(), 20);
        bench.menu().clickMenuButton(bench.player(), 22);
        bench.menu().clickMenuButton(bench.player(), 22);
        int first = PaintPalette.COLORS.get(0);
        int second = PaintPalette.COLORS.get(1);
        for (int i = 0; i < PIECES.length; i++) {
            SuitPaint paint = bench.entity().getItem(i).get(SFDataComponents.SUIT_PAINT.get());
            check(helper, paint != null, PIECES[i] + " should be painted");
            check(helper, paint.primary().equals(OptionalInt.of(first)),
                PIECES[i] + " primary follows the chestplate: unpainted to the first colour, got " + paint);
            check(helper, paint.secondary().isEmpty(), PIECES[i] + " secondary is untouched");
            check(helper, paint.glow().equals(OptionalInt.of(second)), PIECES[i] + " glow stepped twice, got " + paint);
        }
        helper.succeed();
    }

    private static void styleChangesRenderLayersOnly(GameTestHelper helper) {
        Bench bench = place(helper);
        ItemStack chest = markThreeChest(helper, SuitModule.REPULSOR, SuitModule.LASER);
        chest.set(SFDataComponents.SUIT_BATTERY.get(), new SuitBattery(1234L, 56L));
        chest.set(SFDataComponents.SUIT_PAINT.get(), SuitPaint.NONE.with(SuitPaint.Channel.GLOW, OptionalInt.of(0x3C44AA)));
        bench.entity().setItem(SuitWorkbenchBlockEntity.CHEST, chest.copy());
        bench.entity().setItem(SuitWorkbenchBlockEntity.HELMET, new ItemStack(piece(helper, "mark_1", "helmet")));

        bench.menu().clickMenuButton(bench.player(), 31);
        int index = SuitStyles.MARKS.indexOf("mark_3");
        String next = SuitStyles.MARKS.get((index + 1) % SuitStyles.MARKS.size());
        ItemStack expected = chest.copy();
        expected.set(PalladiumDataComponents.Items.RENDER_LAYERS.get(), new SlotDependentIdComponent(
            Map.of(PlayerSlot.get(EquipmentSlot.CHEST), SuitStyles.layers(next, "chestplate"))));
        ItemStack after = bench.entity().getItem(SuitWorkbenchBlockEntity.CHEST);
        check(helper, ItemStack.isSameItemSameComponents(expected, after),
            "the chestplate should get the " + next + " style and nothing else, got " + after.getComponents());
        check(helper, modules(after).equals(List.of(SuitModule.REPULSOR, SuitModule.LASER)), "modules unchanged");
        check(helper, new SuitBattery(1234L, 56L).equals(after.get(SFDataComponents.SUIT_BATTERY.get())), "battery unchanged");

        bench.menu().clickMenuButton(bench.player(), 30);
        SlotDependentIdComponent helmetLayers = bench.entity().getItem(SuitWorkbenchBlockEntity.HELMET)
            .get(PalladiumDataComponents.Items.RENDER_LAYERS.get());
        check(helper, helmetLayers != null && helmetLayers.forSlot(PlayerSlot.get(EquipmentSlot.HEAD))
                .equals(SuitStyles.layers(SuitStyles.MARKS.get(1), "helmet")),
            "a Mark I helmet steps to the next Mark's style, got " + helmetLayers);
        check(helper, bench.entity().getItem(SuitWorkbenchBlockEntity.HELMET).is(piece(helper, "mark_1", "helmet")),
            "the helmet stays a Mark I helmet (armour and abilities unchanged)");
        helper.succeed();
    }

    private static void modulesStayOnItemWhenTakenOut(GameTestHelper helper) {
        Bench bench = place(helper);
        bench.entity().setItem(SuitWorkbenchBlockEntity.CHEST, markThreeChest(helper, SuitModule.REPULSOR));
        bench.entity().setItem(SuitWorkbenchBlockEntity.MODULE, module(SuitModule.LASER, 1));
        bench.menu().clickMenuButton(bench.player(), 0);
        bench.menu().quickMoveStack(bench.player(), SuitWorkbenchBlockEntity.CHEST);
        check(helper, bench.entity().getItem(SuitWorkbenchBlockEntity.CHEST).isEmpty(), "the chestplate left the bench");
        ItemStack taken = ItemStack.EMPTY;
        for (ItemStack stack : bench.player().getInventory().getNonEquipmentItems()) {
            if (stack.is(piece(helper, "mark_3", "chestplate"))) {
                taken = stack;
            }
        }
        check(helper, !taken.isEmpty(), "the chestplate is in the player's inventory");
        check(helper, modules(taken).equals(List.of(SuitModule.REPULSOR, SuitModule.LASER)),
            "the modules follow the item, got " + modules(taken));
        helper.succeed();
    }

    private static void workbenchSlotsTakeOnlySuitPieces(GameTestHelper helper) {
        Bench bench = place(helper);
        SuitWorkbenchMenu menu = bench.menu();
        check(helper, menu.getSlot(SuitWorkbenchBlockEntity.CHEST).mayPlace(new ItemStack(piece(helper, "mark_2", "chestplate"))),
            "a suit chestplate fits the chest slot");
        check(helper, !menu.getSlot(SuitWorkbenchBlockEntity.CHEST).mayPlace(new ItemStack(piece(helper, "mark_2", "helmet"))),
            "a suit helmet does not fit the chest slot");
        check(helper, !menu.getSlot(SuitWorkbenchBlockEntity.CHEST).mayPlace(new ItemStack(Items.IRON_CHESTPLATE)),
            "a plain chestplate is no suit piece");
        check(helper, menu.getSlot(SuitWorkbenchBlockEntity.BOOTS).mayPlace(new ItemStack(piece(helper, "mark_1", "boots"))),
            "suit boots fit the boots slot");
        check(helper, menu.getSlot(SuitWorkbenchBlockEntity.MODULE).mayPlace(module(SuitModule.LASER, 1)),
            "a module fits the module slot");
        check(helper, !menu.getSlot(SuitWorkbenchBlockEntity.MODULE).mayPlace(new ItemStack(Items.IRON_INGOT)),
            "an ingot does not fit the module slot");
        helper.succeed();
    }
}
