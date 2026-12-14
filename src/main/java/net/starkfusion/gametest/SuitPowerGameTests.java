package net.starkfusion.gametest;

import java.util.List;
import java.util.function.Consumer;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInstance;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.starkfusion.StarkFusion;
import net.starkfusion.attachment.SFAttachments;
import net.starkfusion.component.ArcReactorData;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitBattery;
import net.starkfusion.item.SFItems;
import net.starkfusion.logic.FlightLimiter;
import net.starkfusion.logic.PowerDrainModel;
import net.starkfusion.logic.ReactorTier;
import net.starkfusion.logic.SuitBatteryMath;
import net.starkfusion.power.CanFlyCondition;
import net.starkfusion.power.OnBackupPowerCondition;
import net.starkfusion.power.ReactorResolver;
import net.starkfusion.power.SuitPowerCost;
import net.starkfusion.power.SuitPowerTicker;
import net.starkfusion.power.SuitPowerValue;
import net.threetag.palladium.logic.condition.Condition;
import net.threetag.palladium.logic.context.DataContext;
import net.threetag.palladium.logic.cost.Cost;
import net.threetag.palladium.logic.value.Value;

/**
 * GameTests for suit charging, drain and the suit power cost. Mock players are not ticked by the level,
 * so the tests drive {@link SuitPowerTicker#tick} directly, exactly as the player tick event does.
 */
@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class SuitPowerGameTests {
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");

    private SuitPowerGameTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(
            StarkFusion.id("suit_power"), new TestEnvironmentDefinition.AllOf(List.of()));
        TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, EMPTY_STRUCTURE, 20, 0, true);
        add(event, data, "charges_from_implant", SuitPowerGameTests::chargesFromImplant);
        add(event, data, "empty_core_stops_charging", SuitPowerGameTests::emptyCoreStopsCharging);
        add(event, data, "removing_chestplate_keeps_battery_on_item", SuitPowerGameTests::removingChestplateKeepsBatteryOnItem);
        add(event, data, "cost_blocks_ability_when_empty", SuitPowerGameTests::costBlocksAbilityWhenEmpty);
        add(event, data, "conditions_and_values_follow_battery", SuitPowerGameTests::conditionsAndValuesFollowBattery);
        add(event, data, "t1_reserve_glides_150_ticks", SuitPowerGameTests::t1ReserveGlides150Ticks);
        add(event, data, "no_reactor_keeps_stored_power", SuitPowerGameTests::noReactorKeepsStoredPower);
        add(event, data, "t2_charged_suit_on_t1_implant_keeps_energy", SuitPowerGameTests::t2ChargedSuitOnT1ImplantKeepsEnergy);
        add(event, data, "over_capacity_suit_trimmed_to_full", SuitPowerGameTests::overCapacitySuitTrimmedToFull);
        add(event, data, "removing_suit_does_not_skip_cooldown", SuitPowerGameTests::removingSuitDoesNotSkipCooldown);
        add(event, data, "palladium_ids_decode", SuitPowerGameTests::palladiumIdsDecode);
    }

    private static void add(RegisterGameTestsEvent event, TestData<Holder<TestEnvironmentDefinition<?>>> data,
                            String name, Consumer<GameTestHelper> body) {
        event.registerTest(StarkFusion.id(name), new CodeTest(data, body));
    }

    /** A test instance whose body is a Java lambda. It lives only in the code-registered registry, never in data. */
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

    private static ItemStack reactor(Item item, ReactorTier tier, int coreTicks) {
        ItemStack stack = new ItemStack(item);
        stack.set(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(tier, coreTicks));
        return stack;
    }

    /** Stand-in for a Mark suit chest piece until Task 8: a chestplate carrying a suit battery. */
    private static ItemStack suitChest(SuitBattery battery) {
        ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
        chest.set(SFDataComponents.SUIT_BATTERY.get(), battery);
        return chest;
    }

    private static SuitBattery battery(Player player) {
        return player.getItemBySlot(EquipmentSlot.CHEST).get(SFDataComponents.SUIT_BATTERY.get());
    }

    private static void run(Player player, int ticks) {
        for (int i = 0; i < ticks; i++) {
            SuitPowerTicker.tick(player);
        }
    }

    private static void check(GameTestHelper helper, boolean condition, String message) {
        helper.assertTrue(condition, message);
    }

    private static void chargesFromImplant(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ReactorResolver.setImplant(player, reactor(SFItems.ARC_REACTOR_MK1.get(), ReactorTier.T1_CAVE, 0));
        player.setItemSlot(EquipmentSlot.CHEST, suitChest(SuitBattery.EMPTY));
        run(player, 100);
        SuitBattery battery = battery(player);
        check(helper, battery.stored() > 0, "T1 implant should charge the suit, got " + battery);
        check(helper, battery.stored() <= 100L * ReactorTier.T1_CAVE.chargePerTick(), "charged faster than T1 allows: " + battery);
        helper.succeed();
    }

    private static void emptyCoreStopsCharging(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ReactorResolver.setImplant(player, reactor(SFItems.ARC_REACTOR_MK2.get(), ReactorTier.T2_PALLADIUM, 10));
        player.setItemSlot(EquipmentSlot.CHEST, suitChest(SuitBattery.EMPTY));
        run(player, 10);
        long afterFuel = battery(player).stored();
        check(helper, afterFuel > 0, "fuelled T2 core should charge, got " + afterFuel);
        ArcReactorData core = ReactorResolver.resolve(player).data();
        check(helper, core.isDepleted(), "core should have burnt its 10 ticks, got " + core);
        run(player, 50);
        check(helper, battery(player).stored() <= afterFuel, "empty core must not charge, " + afterFuel + " -> " + battery(player).stored());
        helper.succeed();
    }

    private static void removingChestplateKeepsBatteryOnItem(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ReactorResolver.setImplant(player, reactor(SFItems.ARC_REACTOR_MK1.get(), ReactorTier.T1_CAVE, 0));
        player.setItemSlot(EquipmentSlot.CHEST, suitChest(SuitBattery.EMPTY));
        run(player, 50);
        SuitBattery worn = battery(player);
        ItemStack removed = player.getItemBySlot(EquipmentSlot.CHEST).copy();
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        run(player, 50);
        check(helper, worn.equals(removed.get(SFDataComponents.SUIT_BATTERY.get())), "battery must stay on the item, got "
            + removed.get(SFDataComponents.SUIT_BATTERY.get()) + " expected " + worn);
        check(helper, player.getData(SFAttachments.LAST_SUIT_DRAIN.get()) == 0L, "no suit, no drain");
        player.setItemSlot(EquipmentSlot.CHEST, removed);
        check(helper, battery(player).equals(worn), "putting the chestplate back restores its charge");
        helper.succeed();
    }

    /** The ability-cost path Palladium calls: hasEnoughCurrency before, consumeCurrency on use. */
    private static void costBlocksAbilityWhenEmpty(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        SuitPowerCost cost = new SuitPowerCost(100);
        check(helper, !cost.hasEnoughCurrency(player), "no chestplate, no currency");

        player.setItemSlot(EquipmentSlot.CHEST, suitChest(new SuitBattery(0L, 500L)));
        check(helper, !cost.hasEnoughCurrency(player), "the reserve must never pay for abilities");
        cost.consumeCurrency(player);
        check(helper, battery(player).equals(new SuitBattery(0L, 500L)), "consume must not touch the reserve, got " + battery(player));

        player.setItemSlot(EquipmentSlot.CHEST, suitChest(new SuitBattery(150L, 500L)));
        check(helper, cost.hasEnoughCurrency(player), "150 stored pays for 100");
        cost.consumeCurrency(player);
        check(helper, battery(player).equals(new SuitBattery(50L, 500L)), "consume should take 100 from stored, got " + battery(player));
        check(helper, !cost.hasEnoughCurrency(player), "50 left is not enough for 100");
        helper.succeed();
    }

    private static void conditionsAndValuesFollowBattery(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ReactorResolver.setImplant(player, reactor(SFItems.ARC_REACTOR_MK1.get(), ReactorTier.T1_CAVE, 0));
        DataContext context = DataContext.forEntity(player);
        Condition canFly = CanFlyCondition.INSTANCE;
        Condition onBackup = OnBackupPowerCondition.INSTANCE;
        Value power = SuitPowerValue.stored();
        Value capacity = SuitPowerValue.capacity();

        player.setItemSlot(EquipmentSlot.CHEST, suitChest(new SuitBattery(1000L, 0L)));
        check(helper, canFly.test(context) && !onBackup.test(context), "charged suit flies normally");
        check(helper, power.getAsInt(context) == 1000, "power value should be 1000, got " + power.getAsInt(context));
        check(helper, capacity.getAsInt(context) == (int) ReactorTier.T1_CAVE.capacity(),
            "capacity value should be T1 capacity, got " + capacity.getAsInt(context));

        player.setData(SFAttachments.FLIGHT_LIMITER.get(), new FlightLimiter(0, 50));
        check(helper, !canFly.test(context), "T1 cooldown blocks powered flight");
        player.setData(SFAttachments.FLIGHT_LIMITER.get(), FlightLimiter.IDLE);

        player.setItemSlot(EquipmentSlot.CHEST, suitChest(new SuitBattery(0L, 300L)));
        check(helper, canFly.test(context) && onBackup.test(context), "reserve only allows glide on backup power");
        check(helper, power.getAsInt(context) == 300, "power value counts the reserve, got " + power.getAsInt(context));

        player.setItemSlot(EquipmentSlot.CHEST, suitChest(SuitBattery.EMPTY));
        check(helper, !canFly.test(context) && !onBackup.test(context), "flat battery cannot fly");

        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        check(helper, !canFly.test(context) && power.getAsInt(context) == 0, "plain chestplate has no suit power");
        helper.succeed();
    }

    /** The ids suit JSON will use resolve through Palladium's own codecs to our classes. */
    private static void palladiumIdsDecode(GameTestHelper helper) {
        Cost cost = decode(helper, Cost.CODEC, "{\"type\":\"stark_fusion:suit_power\",\"amount\":250}");
        check(helper, cost instanceof SuitPowerCost c && c.amount() == 250, "cost decoded to " + cost);
        check(helper, decode(helper, Condition.CODEC, "{\"type\":\"stark_fusion:can_fly\"}") instanceof CanFlyCondition, "can_fly");
        check(helper, decode(helper, Condition.CODEC, "{\"type\":\"stark_fusion:on_backup_power\"}") instanceof OnBackupPowerCondition,
            "on_backup_power");
        check(helper, decode(helper, Value.CODEC, "{\"type\":\"stark_fusion:suit_power\"}") instanceof SuitPowerValue, "suit_power value");
        check(helper, decode(helper, Value.CODEC, "{\"type\":\"stark_fusion:suit_power_capacity\"}") instanceof SuitPowerValue,
            "suit_power_capacity value");
        helper.succeed();
    }

    private static <T> T decode(GameTestHelper helper, Codec<T> codec, String json) {
        return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(json))
            .getOrThrow(error -> helper.assertionException(Component.literal("could not decode " + json + ": " + error)));
    }

    /**
     * Mock players cannot enter Palladium flight, so this drives the ticker's drain step with flying = true directly.
     * Armor 0 isolates the glide cost; base drain for armor comes on top.
     */
    private static void t1ReserveGlides150Ticks(GameTestHelper helper) {
        long reserve = SuitBatteryMath.reserveSize(ReactorTier.T1_CAVE.capacity());
        check(helper, reserve == 2_000L, "T1 reserve should be 2000 FE, got " + reserve);
        SuitBattery battery = new SuitBattery(0L, reserve);
        int ticks = 0;
        while (battery.reserve() > 0L) {
            battery = SuitPowerTicker.drain(battery, true, false, 0);
            ticks++;
        }
        check(helper, ticks >= 150, "T1 reserve should glide at least 150 ticks, lasted " + ticks);
        check(helper, SuitPowerTicker.drain(new SuitBattery(500L, reserve), true, false, 0).equals(
                new SuitBattery(500L - PowerDrainModel.flightDrainPerTick(false), reserve)),
            "powered flight must pay the full rate from stored power and leave the reserve alone");
        helper.succeed();
    }

    private static void noReactorKeepsStoredPower(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        // Mock players never tick, so equipment armor is not applied; set the attribute so base drain is exercised.
        player.getAttribute(Attributes.ARMOR).setBaseValue(8.0);
        check(helper, player.getArmorValue() == 8, "armor should be 8, got " + player.getArmorValue());
        player.setItemSlot(EquipmentSlot.CHEST, suitChest(new SuitBattery(5_000L, 300L)));
        run(player, 20);
        check(helper, battery(player).equals(new SuitBattery(4_960L, 300L)),
            "a suit without reactor must keep its charge minus 20 ticks of 2 FE base drain, got " + battery(player));
        helper.succeed();
    }

    private static void t2ChargedSuitOnT1ImplantKeepsEnergy(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ReactorResolver.setImplant(player, reactor(SFItems.ARC_REACTOR_MK1.get(), ReactorTier.T1_CAVE, 0));
        player.setItemSlot(EquipmentSlot.CHEST, suitChest(new SuitBattery(10_000L, 8_000L)));
        run(player, 1);
        check(helper, battery(player).equals(new SuitBattery(16_020L, 2_000L)),
            "excess reserve should move to stored and then charge 20, got " + battery(player));
        helper.succeed();
    }

    private static void overCapacitySuitTrimmedToFull(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ReactorResolver.setImplant(player, reactor(SFItems.ARC_REACTOR_MK1.get(), ReactorTier.T1_CAVE, 0));
        player.setItemSlot(EquipmentSlot.CHEST, suitChest(new SuitBattery(392_000L, 8_000L)));
        run(player, 1);
        check(helper, battery(player).equals(new SuitBattery(98_000L, 2_000L)),
            "a full T2 battery on a T1 reactor should be trimmed to a full T1 battery, got " + battery(player));
        helper.succeed();
    }

    private static void removingSuitDoesNotSkipCooldown(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ReactorResolver.setImplant(player, reactor(SFItems.ARC_REACTOR_MK1.get(), ReactorTier.T1_CAVE, 0));
        ItemStack chest = suitChest(new SuitBattery(1_000L, 0L));
        player.setData(SFAttachments.FLIGHT_LIMITER.get(), new FlightLimiter(0, 100));
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        run(player, 10);
        FlightLimiter limiter = player.getData(SFAttachments.FLIGHT_LIMITER.get());
        check(helper, limiter.equals(new FlightLimiter(0, 90)), "cooldown should keep counting down without a suit, got " + limiter);
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        check(helper, !SuitPowerTicker.canFly(player), "cooldown still blocks flight when the suit goes back on");
        run(player, 90);
        check(helper, SuitPowerTicker.canFly(player), "flight allowed once the cooldown has run out");
        helper.succeed();
    }
}
