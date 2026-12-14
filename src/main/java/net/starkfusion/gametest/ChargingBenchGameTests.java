package net.starkfusion.gametest;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.starkfusion.StarkFusion;
import net.starkfusion.block.ChargingBenchBlockEntity;
import net.starkfusion.block.SFBlocks;
import net.starkfusion.component.ArcReactorData;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitBattery;
import net.starkfusion.item.SFItems;
import net.starkfusion.logic.ReactorTier;

/** GameTests for the charging bench: FE intake through the capability and charging of the suit in its slot. */
@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class ChargingBenchGameTests {
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");
    private static final BlockPos BENCH = new BlockPos(0, 1, 0);

    private ChargingBenchGameTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(
            StarkFusion.id("charging_bench"), new TestEnvironmentDefinition.AllOf(List.of()));
        TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, EMPTY_STRUCTURE, 20, 0, true);
        GameTestSupport.add(event, data, "bench_accepts_fe", ChargingBenchGameTests::benchAcceptsFe);
        GameTestSupport.add(event, data, "bench_gives_no_fe_out", ChargingBenchGameTests::benchGivesNoFeOut);
        GameTestSupport.add(event, data, "bench_charges_mounted_suit", ChargingBenchGameTests::benchChargesMountedSuit);
        GameTestSupport.add(event, data, "bench_never_overfills", ChargingBenchGameTests::benchNeverOverfills);
        GameTestSupport.add(event, data, "bench_ignores_suit_without_reactor", ChargingBenchGameTests::benchIgnoresSuitWithoutReactor);
        GameTestSupport.add(event, data, "bench_survives_save_and_load", ChargingBenchGameTests::benchSurvivesSaveAndLoad);
        GameTestSupport.add(event, data, "bench_ignores_loose_reactor", ChargingBenchGameTests::benchIgnoresLooseReactor);
        TestData<Holder<TestEnvironmentDefinition<?>>> slow = new TestData<>(environment, EMPTY_STRUCTURE, 60, 0, true);
        GameTestSupport.add(event, slow, "hopper_inserts_chestplate", ChargingBenchGameTests::hopperInsertsChestplate);
        GameTestSupport.add(event, slow, "hopper_rejects_dirt", ChargingBenchGameTests::hopperRejectsDirt);
        GameTestSupport.add(event, data, "hopper_cannot_pull_suit_out", ChargingBenchGameTests::hopperCannotPullSuitOut);
        GameTestSupport.add(event, data, "bench_keeps_core_when_reactor_full", ChargingBenchGameTests::benchKeepsCoreWhenReactorFull);
    }

    private static ChargingBenchBlockEntity placeBench(GameTestHelper helper) {
        helper.setBlock(BENCH, SFBlocks.CHARGING_BENCH.get());
        return helper.getBlockEntity(BENCH, ChargingBenchBlockEntity.class);
    }

    private static EnergyHandler energyAt(GameTestHelper helper) {
        EnergyHandler handler = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(BENCH), null);
        helper.assertTrue(handler != null, "bench should expose the energy capability");
        return handler;
    }

    private static int insert(EnergyHandler handler, int amount) {
        try (Transaction tx = Transaction.openRoot()) {
            int inserted = handler.insert(amount, tx);
            tx.commit();
            return inserted;
        }
    }

    private static void tick(GameTestHelper helper, ChargingBenchBlockEntity bench) {
        ChargingBenchBlockEntity.serverTick(helper.getLevel(), helper.absolutePos(BENCH), bench.getBlockState(), bench);
    }

    /** A suit chest piece with a mounted reactor and an empty battery, as the mount recipe makes it. */
    private static ItemStack chestWith(ReactorTier tier) {
        ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
        chest.set(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(tier, 0));
        chest.set(SFDataComponents.SUIT_BATTERY.get(), SuitBattery.EMPTY);
        return chest;
    }

    private static long total(ItemStack stack) {
        SuitBattery battery = stack.getOrDefault(SFDataComponents.SUIT_BATTERY.get(), SuitBattery.EMPTY);
        return battery.stored() + battery.reserve();
    }

    private static void benchAcceptsFe(GameTestHelper helper) {
        ChargingBenchBlockEntity bench = placeBench(helper);
        EnergyHandler handler = energyAt(helper);
        helper.assertTrue(insert(handler, 50_000) == 50_000, "50 000 FE should fit an empty buffer");
        helper.assertTrue(bench.storedEnergy() == 50_000, "buffer should hold 50 000 FE but has " + bench.storedEnergy());
        helper.assertTrue(insert(handler, 80_000) == 50_000, "only the 50 000 FE that still fit may be accepted");
        helper.assertTrue(bench.storedEnergy() == ChargingBenchBlockEntity.BUFFER_CAPACITY, "buffer should be full");
        helper.succeed();
    }

    private static void benchGivesNoFeOut(GameTestHelper helper) {
        ChargingBenchBlockEntity bench = placeBench(helper);
        bench.setStoredEnergy(10_000);
        EnergyHandler handler = energyAt(helper);
        try (Transaction tx = Transaction.openRoot()) {
            helper.assertTrue(handler.extract(5_000, tx) == 0, "the bench must not give energy out");
        }
        helper.assertTrue(bench.storedEnergy() == 10_000, "buffer must be untouched");
        helper.succeed();
    }

    private static void benchChargesMountedSuit(GameTestHelper helper) {
        ChargingBenchBlockEntity bench = placeBench(helper);
        ItemStack suit = chestWith(ReactorTier.T2_PALLADIUM);
        bench.setItem(0, suit);
        bench.setStoredEnergy(50_000);
        tick(helper, bench);
        helper.assertTrue(total(bench.getItem(0)) == 1_000, "one tick should move 1 000 FE, got " + total(bench.getItem(0)));
        helper.assertTrue(bench.storedEnergy() == 49_000, "buffer should drop by what was moved, is " + bench.storedEnergy());
        bench.setStoredEnergy(300);
        tick(helper, bench);
        helper.assertTrue(total(bench.getItem(0)) == 1_300, "a small buffer should empty into the suit, got " + total(bench.getItem(0)));
        helper.assertTrue(bench.storedEnergy() == 0, "buffer should be empty");
        helper.succeed();
    }

    private static void benchNeverOverfills(GameTestHelper helper) {
        ChargingBenchBlockEntity bench = placeBench(helper);
        EnergyHandler handler = energyAt(helper);
        bench.setItem(0, chestWith(ReactorTier.T2_PALLADIUM));
        long accepted = 0;
        for (int i = 0; i < 600; i++) {
            accepted += insert(handler, ChargingBenchBlockEntity.BUFFER_CAPACITY);
            tick(helper, bench);
        }
        SuitBattery battery = bench.getItem(0).get(SFDataComponents.SUIT_BATTERY.get());
        long capacity = ReactorTier.T2_PALLADIUM.capacity();
        helper.assertTrue(battery != null && battery.stored() + battery.reserve() == capacity,
            "suit should be exactly full at " + capacity + " but is " + battery);
        helper.assertTrue(battery.reserve() == capacity / 50, "reserve should be topped up, is " + battery.reserve());
        helper.assertTrue(bench.storedEnergy() == ChargingBenchBlockEntity.BUFFER_CAPACITY,
            "a full suit must leave the buffer alone, is " + bench.storedEnergy());
        helper.assertTrue(accepted > capacity, "the test should have offered more FE than the suit holds");
        helper.succeed();
    }

    private static void benchIgnoresSuitWithoutReactor(GameTestHelper helper) {
        ChargingBenchBlockEntity bench = placeBench(helper);
        bench.setItem(0, new ItemStack(Items.IRON_CHESTPLATE));
        bench.setStoredEnergy(50_000);
        tick(helper, bench);
        helper.assertTrue(bench.getItem(0).get(SFDataComponents.SUIT_BATTERY.get()) == null,
            "a suit without a reactor must get no battery");
        helper.assertTrue(bench.storedEnergy() == 50_000, "no FE may leave the buffer, is " + bench.storedEnergy());
        bench.setItem(0, chestWith(ReactorTier.NONE));
        tick(helper, bench);
        helper.assertTrue(total(bench.getItem(0)) == 0L && bench.storedEnergy() == 50_000,
            "a reactor of tier NONE has capacity 0 and must not charge");
        helper.succeed();
    }

    /** A loose arc reactor carries reactor data but no battery; charging it would only throw the energy away. */
    private static void benchIgnoresLooseReactor(GameTestHelper helper) {
        ChargingBenchBlockEntity bench = placeBench(helper);
        bench.setStoredEnergy(50_000);
        for (ItemStack reactor : List.of(new ItemStack(SFItems.ARC_REACTOR_MK1.get()), new ItemStack(SFItems.ARC_REACTOR_MK2.get()))) {
            bench.setItem(0, reactor);
            tick(helper, bench);
            helper.assertTrue(!bench.getItem(0).has(SFDataComponents.SUIT_BATTERY.get()), reactor + " must get no battery");
            helper.assertTrue(bench.storedEnergy() == 50_000, "no FE may leave the buffer for " + reactor + ", is " + bench.storedEnergy());
        }
        ItemStack bare = new ItemStack(Items.IRON_CHESTPLATE);
        bare.set(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(ReactorTier.T1_CAVE, 0));
        bench.setItem(0, bare);
        tick(helper, bench);
        helper.assertTrue(bench.storedEnergy() == 50_000, "a chest piece that is neither mountable nor has a battery is no suit");
        bench.setItem(0, new ItemStack(BuiltInRegistries.ITEM.getValue(StarkFusion.id("mark_2_chestplate"))));
        bench.getItem(0).set(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(ReactorTier.T1_CAVE, 0));
        bench.getItem(0).remove(SFDataComponents.SUIT_BATTERY.get());
        tick(helper, bench);
        helper.assertTrue(total(bench.getItem(0)) == 1_000L, "a reactor-mountable suit is charged even before it has a battery");
        helper.succeed();
    }

    private static void benchSurvivesSaveAndLoad(GameTestHelper helper) {
        ChargingBenchBlockEntity bench = placeBench(helper);
        bench.setItem(0, chestWith(ReactorTier.T1_CAVE));
        bench.setStoredEnergy(42_000);
        net.minecraft.world.level.storage.TagValueOutput output = net.minecraft.world.level.storage.TagValueOutput.createWithContext(
            net.minecraft.util.ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        bench.saveCustomOnly(output);
        helper.setBlock(BENCH, net.minecraft.world.level.block.Blocks.AIR);
        ChargingBenchBlockEntity fresh = placeBench(helper);
        helper.assertTrue(fresh.storedEnergy() == 0 && fresh.getItem(0).isEmpty(), "a new bench starts empty");
        fresh.loadCustomOnly(net.minecraft.world.level.storage.TagValueInput.create(
            net.minecraft.util.ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), output.buildResult()));
        helper.assertTrue(fresh.storedEnergy() == 42_000, "buffer should survive saving, is " + fresh.storedEnergy());
        helper.assertTrue(fresh.getItem(0).is(Items.IRON_CHESTPLATE), "the stack should survive saving");
        helper.succeed();
    }

    private static void hopperAbove(GameTestHelper helper, ItemStack contents) {
        BlockPos above = BENCH.above();
        helper.setBlock(above, Blocks.HOPPER);
        helper.getBlockEntity(above, HopperBlockEntity.class).setItem(0, contents);
    }

    private static void hopperInsertsChestplate(GameTestHelper helper) {
        ChargingBenchBlockEntity bench = placeBench(helper);
        hopperAbove(helper, new ItemStack(BuiltInRegistries.ITEM.getValue(StarkFusion.id("mark_2_chestplate"))));
        helper.succeedWhen(() -> helper.assertTrue(
            bench.getItem(0).is(BuiltInRegistries.ITEM.getValue(StarkFusion.id("mark_2_chestplate"))),
            "the hopper should have put the chest plate in the bench"));
    }

    private static void hopperRejectsDirt(GameTestHelper helper) {
        ChargingBenchBlockEntity bench = placeBench(helper);
        hopperAbove(helper, new ItemStack(Items.DIRT));
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(bench.getItem(0).isEmpty(), "dirt must not enter the bench, got " + bench.getItem(0));
            helper.assertTrue(helper.getBlockEntity(BENCH.above(), HopperBlockEntity.class).getItem(0).is(Items.DIRT),
                "the hopper keeps its dirt");
            helper.succeed();
        });
    }

    private static void hopperCannotPullSuitOut(GameTestHelper helper) {
        ChargingBenchBlockEntity bench = placeBench(helper);
        bench.setItem(0, chestWith(ReactorTier.T2_PALLADIUM));
        var handler = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(BENCH), Direction.DOWN);
        helper.assertTrue(handler != null, "bench should expose the item capability");
        try (Transaction tx = Transaction.openRoot()) {
            helper.assertTrue(handler.extract(ItemResource.of(bench.getItem(0)), 1, tx) == 0, "nothing may be pulled out");
        }
        helper.assertTrue(!bench.getItem(0).isEmpty(), "the suit must stay in the bench");
        helper.succeed();
    }

    /** The bench has no use for a loose core: a full reactor never makes it disappear. */
    private static void benchKeepsCoreWhenReactorFull(GameTestHelper helper) {
        ChargingBenchBlockEntity bench = placeBench(helper);
        bench.setItem(0, new ItemStack(SFItems.PALLADIUM_CORE.get()));
        bench.setStoredEnergy(50_000);
        for (int i = 0; i < 40; i++) {
            tick(helper, bench);
        }
        helper.assertTrue(bench.getItem(0).is(SFItems.PALLADIUM_CORE.get()), "the core must be untouched, got " + bench.getItem(0));
        helper.assertTrue(bench.storedEnergy() == 50_000, "no FE may be spent on a core");
        helper.succeed();
    }
}
