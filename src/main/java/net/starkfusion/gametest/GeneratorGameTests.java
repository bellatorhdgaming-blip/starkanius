package net.starkfusion.gametest;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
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
import net.starkfusion.block.ChargingBenchBlockEntity;
import net.starkfusion.block.SFBlocks;
import net.starkfusion.block.StarkGeneratorBlockEntity;

/** GameTests for the Stark generator: burning fuel into FE, pushing it to neighbours and the item/energy capabilities. */
@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class GeneratorGameTests {
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");
    private static final BlockPos GENERATOR = new BlockPos(1, 1, 1);

    private GeneratorGameTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(
            StarkFusion.id("generator"), new TestEnvironmentDefinition.AllOf(List.of()));
        TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, EMPTY_STRUCTURE, 20, 0, true);
        GameTestSupport.add(event, data, "generator_burns_coal", GeneratorGameTests::generatorBurnsCoal);
        GameTestSupport.add(event, data, "generator_pushes_to_bench", GeneratorGameTests::generatorPushesToBench);
        GameTestSupport.add(event, data, "generator_shares_budget", GeneratorGameTests::generatorSharesBudgetBetweenNeighbours);
        GameTestSupport.add(event, data, "generator_idle_when_full", GeneratorGameTests::generatorIdleWhenFull);
        GameTestSupport.add(event, data, "generator_rejects_non_fuel", GeneratorGameTests::generatorRejectsNonFuel);
        GameTestSupport.add(event, data, "generator_gives_energy_but_takes_none", GeneratorGameTests::generatorGivesEnergyButTakesNone);
    }

    private static StarkGeneratorBlockEntity placeGenerator(GameTestHelper helper) {
        helper.setBlock(GENERATOR, SFBlocks.STARK_GENERATOR.get());
        return helper.getBlockEntity(GENERATOR, StarkGeneratorBlockEntity.class);
    }

    private static void tick(GameTestHelper helper, StarkGeneratorBlockEntity generator) {
        StarkGeneratorBlockEntity.serverTick(helper.getLevel(), helper.absolutePos(GENERATOR), generator.getBlockState(), generator);
    }

    /** One coal burns 1 600 ticks at 40 FE, which is far more than the 20 000 FE buffer holds. */
    private static void generatorBurnsCoal(GameTestHelper helper) {
        StarkGeneratorBlockEntity generator = placeGenerator(helper);
        generator.setItem(0, new ItemStack(Items.COAL));
        tick(helper, generator);
        helper.assertTrue(generator.storedEnergy() == 40, "first tick should make 40 FE, got " + generator.storedEnergy());
        helper.assertTrue(generator.getItem(0).isEmpty(), "the coal should be consumed when it starts burning");
        helper.assertTrue(generator.burnTimeLeft() == 1_599, "burn time should be 1 599 ticks left, is " + generator.burnTimeLeft());
        for (int i = 0; i < 9; i++) {
            tick(helper, generator);
        }
        helper.assertTrue(generator.storedEnergy() == 400, "ten ticks should make 400 FE, got " + generator.storedEnergy());
        for (int i = 0; i < 1_590; i++) {
            tick(helper, generator);
        }
        helper.assertTrue(generator.storedEnergy() == StarkGeneratorBlockEntity.BUFFER_CAPACITY,
            "the buffer should be clipped at 20 000, got " + generator.storedEnergy());
        helper.assertTrue(generator.burnTimeLeft() == 1_100, "burning must stop at a full buffer, " + generator.burnTimeLeft() + " ticks left");
        helper.succeed();
    }

    private static void generatorPushesToBench(GameTestHelper helper) {
        StarkGeneratorBlockEntity generator = placeGenerator(helper);
        BlockPos benchPos = GENERATOR.east();
        helper.setBlock(benchPos, SFBlocks.CHARGING_BENCH.get());
        ChargingBenchBlockEntity bench = helper.getBlockEntity(benchPos, ChargingBenchBlockEntity.class);
        generator.setStoredEnergy(5_000);
        tick(helper, generator);
        helper.assertTrue(bench.storedEnergy() == 200, "the bench should get 200 FE in one tick, has " + bench.storedEnergy());
        helper.assertTrue(generator.storedEnergy() == 4_800, "the generator should lose what it pushed, has " + generator.storedEnergy());
        generator.setStoredEnergy(70);
        tick(helper, generator);
        helper.assertTrue(bench.storedEnergy() == 270 && generator.storedEnergy() == 0, "a small buffer is pushed out in full");
        helper.succeed();
    }

    /** Two benches on different sides share the one 200 FE per tick budget. */
    private static void generatorSharesBudgetBetweenNeighbours(GameTestHelper helper) {
        StarkGeneratorBlockEntity generator = placeGenerator(helper);
        helper.setBlock(GENERATOR.east(), SFBlocks.CHARGING_BENCH.get());
        helper.setBlock(GENERATOR.west(), SFBlocks.CHARGING_BENCH.get());
        generator.setStoredEnergy(5_000);
        tick(helper, generator);
        int sum = helper.getBlockEntity(GENERATOR.east(), ChargingBenchBlockEntity.class).storedEnergy()
            + helper.getBlockEntity(GENERATOR.west(), ChargingBenchBlockEntity.class).storedEnergy();
        helper.assertTrue(sum == 200, "two benches share 200 FE per tick, got " + sum);
        helper.succeed();
    }

    private static void generatorIdleWhenFull(GameTestHelper helper) {
        StarkGeneratorBlockEntity generator = placeGenerator(helper);
        generator.setStoredEnergy(StarkGeneratorBlockEntity.BUFFER_CAPACITY);
        generator.setItem(0, new ItemStack(Items.COAL));
        for (int i = 0; i < 20; i++) {
            tick(helper, generator);
        }
        helper.assertTrue(generator.getItem(0).is(Items.COAL) && generator.getItem(0).getCount() == 1,
            "fuel must not be used while the buffer is full, got " + generator.getItem(0));
        helper.assertTrue(generator.burnTimeLeft() == 0, "nothing should burn, " + generator.burnTimeLeft() + " ticks left");
        helper.assertTrue(generator.storedEnergy() == StarkGeneratorBlockEntity.BUFFER_CAPACITY, "buffer should stay full");
        helper.succeed();
    }

    private static void generatorRejectsNonFuel(GameTestHelper helper) {
        StarkGeneratorBlockEntity generator = placeGenerator(helper);
        helper.assertTrue(!generator.canPlaceItem(0, new ItemStack(Items.DIRT)), "dirt is no fuel");
        helper.assertTrue(generator.canPlaceItem(0, new ItemStack(Items.COAL)), "coal is fuel");
        var handler = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(GENERATOR), Direction.UP);
        helper.assertTrue(handler != null, "generator should expose the item capability");
        try (Transaction tx = Transaction.openRoot()) {
            helper.assertTrue(handler.insert(ItemResource.of(Items.DIRT), 1, tx) == 0, "the item capability must refuse dirt");
            helper.assertTrue(handler.insert(ItemResource.of(Items.COAL), 5, tx) == 5, "the item capability takes coal");
            tx.commit();
        }
        helper.assertTrue(generator.getItem(0).is(Items.COAL) && generator.getItem(0).getCount() == 5, "coal should be in the slot");
        try (Transaction tx = Transaction.openRoot()) {
            helper.assertTrue(handler.extract(ItemResource.of(Items.COAL), 1, tx) == 0, "fuel cannot be pulled out");
        }
        generator.setItem(0, new ItemStack(Items.DIRT));
        for (int i = 0; i < 5; i++) {
            tick(helper, generator);
        }
        helper.assertTrue(generator.storedEnergy() == 0 && generator.getItem(0).is(Items.DIRT), "dirt must not burn");
        helper.succeed();
    }

    private static void generatorGivesEnergyButTakesNone(GameTestHelper helper) {
        StarkGeneratorBlockEntity generator = placeGenerator(helper);
        EnergyHandler handler = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(GENERATOR), null);
        helper.assertTrue(handler != null, "generator should expose the energy capability");
        try (Transaction tx = Transaction.openRoot()) {
            helper.assertTrue(handler.insert(1_000, tx) == 0, "the generator must not accept energy");
        }
        generator.setStoredEnergy(1_000);
        try (Transaction tx = Transaction.openRoot()) {
            helper.assertTrue(handler.extract(150, tx) == 150, "energy can be taken out");
            tx.commit();
        }
        helper.assertTrue(generator.storedEnergy() == 850, "buffer should drop, is " + generator.storedEnergy());
        helper.succeed();
    }
}
