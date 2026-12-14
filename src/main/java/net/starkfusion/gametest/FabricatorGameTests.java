package net.starkfusion.gametest;

import java.util.List;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.starkfusion.StarkFusion;
import net.starkfusion.block.FabricatorBlockEntity;
import net.starkfusion.block.SFBlocks;
import net.starkfusion.component.ArcReactorData;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitBattery;
import net.starkfusion.component.SuitModules;
import net.starkfusion.component.SuitPaint;
import net.starkfusion.logic.ReactorTier;
import net.starkfusion.logic.SuitModule;

/** GameTests for the fabricator block: progress, power, output space, component inheritance and the item capability. */
@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class FabricatorGameTests {
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");
    private static final BlockPos FABRICATOR = new BlockPos(1, 1, 1);

    private FabricatorGameTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(
            StarkFusion.id("fabricator"), new TestEnvironmentDefinition.AllOf(List.of()));
        TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, EMPTY_STRUCTURE, 20, 0, true);
        GameTestSupport.add(event, data, "fabricates_mark_one_helmet", FabricatorGameTests::fabricatesMarkOneHelmet);
        GameTestSupport.add(event, data, "fabricator_pauses_without_power", FabricatorGameTests::fabricatorPausesWithoutPower);
        GameTestSupport.add(event, data, "fabricator_resets_when_input_changes", FabricatorGameTests::fabricatorResetsWhenInputChanges);
        GameTestSupport.add(event, data, "fabricator_waits_for_output_space", FabricatorGameTests::fabricatorWaitsForOutputSpace);
        GameTestSupport.add(event, data, "upgrade_keeps_components", FabricatorGameTests::upgradeKeepsComponents);
        GameTestSupport.add(event, data, "hopper_cannot_pull_inputs", FabricatorGameTests::hopperCannotPullInputs);
    }

    private static FabricatorBlockEntity place(GameTestHelper helper) {
        helper.setBlock(FABRICATOR, SFBlocks.FABRICATOR.get());
        return helper.getBlockEntity(FABRICATOR, FabricatorBlockEntity.class);
    }

    private static void tick(GameTestHelper helper, FabricatorBlockEntity fabricator, int times) {
        for (int i = 0; i < times; i++) {
            FabricatorBlockEntity.serverTick(helper.getLevel(), helper.absolutePos(FABRICATOR), fabricator.getBlockState(), fabricator);
        }
    }

    private static Item suit(String name) {
        Item item = BuiltInRegistries.ITEM.getValue(StarkFusion.id(name));
        if (item == Items.AIR) {
            throw new IllegalStateException("item " + name + " is not registered");
        }
        return item;
    }

    /** The Mark I helmet costs 4 iron ingots and 1 iron block (5 000 FE over 100 ticks, 50 FE a tick). Surplus stays. */
    private static void fabricatesMarkOneHelmet(GameTestHelper helper) {
        FabricatorBlockEntity fabricator = place(helper);
        fabricator.setItem(0, new ItemStack(Items.IRON_INGOT, 6));
        fabricator.setItem(5, new ItemStack(Items.IRON_BLOCK));
        fabricator.setStoredEnergy(10_000);
        tick(helper, fabricator, 99);
        helper.assertTrue(fabricator.getItem(FabricatorBlockEntity.OUTPUT_SLOT).isEmpty(), "nothing is done after 99 ticks");
        helper.assertTrue(fabricator.progress() == 99, "progress should be 99, is " + fabricator.progress());
        tick(helper, fabricator, 1);
        helper.assertTrue(fabricator.getItem(FabricatorBlockEntity.OUTPUT_SLOT).is(suit("mark_1_helmet")),
            "the helmet should be done after 100 ticks, got " + fabricator.getItem(FabricatorBlockEntity.OUTPUT_SLOT));
        helper.assertTrue(fabricator.getItem(0).is(Items.IRON_INGOT) && fabricator.getItem(0).getCount() == 2,
            "only 4 of the 6 ingots are used, got " + fabricator.getItem(0));
        helper.assertTrue(fabricator.getItem(5).isEmpty(), "the iron block is used");
        helper.assertTrue(fabricator.storedEnergy() == 5_000, "5 000 FE should be spent, buffer is " + fabricator.storedEnergy());
        helper.assertTrue(fabricator.progress() == 0, "progress should start over");
        helper.succeed();
    }

    private static void fabricatorPausesWithoutPower(GameTestHelper helper) {
        FabricatorBlockEntity fabricator = place(helper);
        fabricator.setItem(0, new ItemStack(Items.IRON_INGOT, 4));
        fabricator.setItem(1, new ItemStack(Items.IRON_BLOCK));
        fabricator.setStoredEnergy(120);
        tick(helper, fabricator, 10);
        helper.assertTrue(fabricator.progress() == 2, "120 FE pays for two ticks of 50 FE, progress is " + fabricator.progress());
        helper.assertTrue(fabricator.storedEnergy() == 20, "the remaining 20 FE is kept, buffer is " + fabricator.storedEnergy());
        fabricator.setStoredEnergy(10_000);
        tick(helper, fabricator, 98);
        helper.assertTrue(fabricator.getItem(FabricatorBlockEntity.OUTPUT_SLOT).is(suit("mark_1_helmet")),
            "the progress was kept, so 98 more ticks finish it");
        helper.succeed();
    }

    private static void fabricatorResetsWhenInputChanges(GameTestHelper helper) {
        FabricatorBlockEntity fabricator = place(helper);
        fabricator.setItem(0, new ItemStack(Items.IRON_INGOT, 4));
        fabricator.setItem(1, new ItemStack(Items.IRON_BLOCK));
        fabricator.setStoredEnergy(100_000);
        tick(helper, fabricator, 30);
        helper.assertTrue(fabricator.progress() == 30, "progress should be 30, is " + fabricator.progress());
        ItemStack block = fabricator.removeItem(1, 1);
        tick(helper, fabricator, 1);
        helper.assertTrue(fabricator.progress() == 0, "taking an input out resets progress, is " + fabricator.progress());
        helper.assertTrue(fabricator.getItem(0).getCount() == 4 && block.is(Items.IRON_BLOCK), "nothing is lost");
        fabricator.setItem(1, block);
        tick(helper, fabricator, 1);
        helper.assertTrue(fabricator.progress() == 1, "it starts from scratch, progress is " + fabricator.progress());
        // swapping to a different recipe in the middle of a run also starts over
        fabricator.setItem(0, new ItemStack(Items.IRON_INGOT, 2));
        fabricator.setItem(1, new ItemStack(Items.IRON_BLOCK, 2));
        tick(helper, fabricator, 1);
        helper.assertTrue(fabricator.progress() == 1, "a different recipe starts over at one tick, is " + fabricator.progress());
        helper.succeed();
    }

    private static void fabricatorWaitsForOutputSpace(GameTestHelper helper) {
        FabricatorBlockEntity fabricator = place(helper);
        fabricator.setItem(0, new ItemStack(Items.IRON_INGOT, 4));
        fabricator.setItem(1, new ItemStack(Items.IRON_BLOCK));
        fabricator.setItem(FabricatorBlockEntity.OUTPUT_SLOT, new ItemStack(suit("mark_1_helmet")));
        fabricator.setStoredEnergy(10_000);
        tick(helper, fabricator, 5);
        helper.assertTrue(fabricator.progress() == 0, "a blocked output stops the work, progress is " + fabricator.progress());
        helper.assertTrue(fabricator.storedEnergy() == 10_000, "and uses no power, buffer is " + fabricator.storedEnergy());
        fabricator.setItem(FabricatorBlockEntity.OUTPUT_SLOT, ItemStack.EMPTY);
        tick(helper, fabricator, 1);
        helper.assertTrue(fabricator.progress() == 1, "with room again it starts, progress is " + fabricator.progress());
        helper.succeed();
    }

    private static void upgradeKeepsComponents(GameTestHelper helper) {
        FabricatorBlockEntity fabricator = place(helper);
        ArcReactorData reactor = new ArcReactorData(ReactorTier.T2_PALLADIUM, 1_234);
        SuitBattery charge = new SuitBattery(250_000L, 8_000L);
        ItemStack mark2 = new ItemStack(suit("mark_2_chestplate"));
        mark2.set(SFDataComponents.ARC_REACTOR.get(), reactor);
        mark2.set(SFDataComponents.SUIT_BATTERY.get(), charge);
        SuitPaint paint = new SuitPaint(OptionalInt.of(0x3C44AA), OptionalInt.empty(), OptionalInt.of(0x80C71F));
        SuitModules modules = new SuitModules(List.of(SuitModule.ARMOR_PLATING, SuitModule.REPULSOR));
        mark2.set(SFDataComponents.SUIT_PAINT.get(), paint);
        mark2.set(SFDataComponents.SUIT_MODULES.get(), modules);
        fabricator.setItem(4, mark2);
        fabricator.setItem(0, new ItemStack(Items.GOLD_INGOT, 4));
        fabricator.setStoredEnergy(100_000);
        tick(helper, fabricator, 200);
        ItemStack result = fabricator.getItem(FabricatorBlockEntity.OUTPUT_SLOT);
        helper.assertTrue(result.is(suit("mark_3_chestplate")), "the result should be a Mark III chestplate, got " + result);
        helper.assertTrue(reactor.equals(result.get(SFDataComponents.ARC_REACTOR.get())), "the reactor must follow along");
        helper.assertTrue(charge.equals(result.get(SFDataComponents.SUIT_BATTERY.get())), "the battery must follow along");
        helper.assertTrue(paint.equals(result.get(SFDataComponents.SUIT_PAINT.get())), "the paint must follow along");
        helper.assertTrue(modules.equals(result.get(SFDataComponents.SUIT_MODULES.get())),
            "the installed modules must follow along, got " + result.get(SFDataComponents.SUIT_MODULES.get()));
        helper.assertTrue(fabricator.getItem(4).isEmpty() && fabricator.getItem(0).isEmpty(), "inputs are used up");
        helper.assertTrue(fabricator.storedEnergy() == 70_000, "30 000 FE spent, buffer is " + fabricator.storedEnergy());
        helper.succeed();
    }

    private static void hopperCannotPullInputs(GameTestHelper helper) {
        FabricatorBlockEntity fabricator = place(helper);
        var handler = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(FABRICATOR), Direction.DOWN);
        helper.assertTrue(handler != null, "the fabricator should expose the item capability");
        try (Transaction tx = Transaction.openRoot()) {
            helper.assertTrue(handler.insert(ItemResource.of(Items.IRON_INGOT), 10, tx) == 10, "inputs can be inserted");
            tx.commit();
        }
        helper.assertTrue(fabricator.getItem(0).is(Items.IRON_INGOT) && fabricator.getItem(0).getCount() == 10, "ingots in the first slot");
        try (Transaction tx = Transaction.openRoot()) {
            helper.assertTrue(handler.extract(ItemResource.of(Items.IRON_INGOT), 5, tx) == 0, "inputs cannot be pulled out");
        }
        fabricator.setItem(FabricatorBlockEntity.OUTPUT_SLOT, new ItemStack(Items.DIAMOND, 2));
        try (Transaction tx = Transaction.openRoot()) {
            helper.assertTrue(handler.insert(FabricatorBlockEntity.OUTPUT_SLOT, ItemResource.of(Items.DIAMOND), 1, tx) == 0,
                "nothing can be inserted into the output slot");
        }
        try (Transaction tx = Transaction.openRoot()) {
            helper.assertTrue(handler.extract(ItemResource.of(Items.DIAMOND), 2, tx) == 2, "the output can be taken");
            tx.commit();
        }
        helper.assertTrue(fabricator.getItem(FabricatorBlockEntity.OUTPUT_SLOT).isEmpty(), "output slot emptied");
        EnergyHandler energy = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(FABRICATOR), null);
        helper.assertTrue(energy != null, "the fabricator should expose the energy capability");
        try (Transaction tx = Transaction.openRoot()) {
            helper.assertTrue(energy.insert(5_000, tx) == 2_000, "at most 2 000 FE per tick goes in");
            helper.assertTrue(energy.extract(1, tx) == 0, "no energy can be taken out");
        }
        helper.succeed();
    }
}
