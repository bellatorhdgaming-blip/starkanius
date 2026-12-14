package net.starkfusion.gametest;

import java.util.List;
import java.util.function.Consumer;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInstance;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.starkfusion.StarkFusion;
import net.starkfusion.block.ChargingBenchBlockEntity;
import net.starkfusion.block.SFBlocks;
import net.starkfusion.component.ArcReactorData;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitBattery;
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
        add(event, data, "bench_accepts_fe", ChargingBenchGameTests::benchAcceptsFe);
        add(event, data, "bench_gives_no_fe_out", ChargingBenchGameTests::benchGivesNoFeOut);
        add(event, data, "bench_charges_mounted_suit", ChargingBenchGameTests::benchChargesMountedSuit);
        add(event, data, "bench_never_overfills", ChargingBenchGameTests::benchNeverOverfills);
        add(event, data, "bench_ignores_suit_without_reactor", ChargingBenchGameTests::benchIgnoresSuitWithoutReactor);
        add(event, data, "bench_survives_save_and_load", ChargingBenchGameTests::benchSurvivesSaveAndLoad);
    }

    private static void add(RegisterGameTestsEvent event, TestData<Holder<TestEnvironmentDefinition<?>>> data,
                            String name, Consumer<GameTestHelper> body) {
        event.registerTest(StarkFusion.id(name), new CodeTest(data, body));
    }

    private static final class CodeTest extends GameTestInstance {
        private final Consumer<GameTestHelper> body;

        CodeTest(TestData<Holder<TestEnvironmentDefinition<?>>> info, Consumer<GameTestHelper> body) {
            super(info);
            this.body = body;
        }

        @Override
        public void run(GameTestHelper helper) {
            body.accept(helper);
        }

        @Override
        public MapCodec<? extends GameTestInstance> codec() {
            throw new UnsupportedOperationException("code-registered test, not serializable");
        }

        @Override
        protected net.minecraft.network.chat.MutableComponent typeDescription() {
            return Component.literal("stark_fusion code test");
        }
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

    private static ItemStack chestWith(ReactorTier tier) {
        ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
        chest.set(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(tier, 0));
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
}
