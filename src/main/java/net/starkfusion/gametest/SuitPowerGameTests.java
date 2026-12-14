package net.starkfusion.gametest;

import java.util.List;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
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
import net.starkfusion.power.SuitPowerBuffer;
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
        GameTestSupport.add(event, data, "charges_from_implant", SuitPowerGameTests::chargesFromImplant);
        GameTestSupport.add(event, data, "empty_core_stops_charging", SuitPowerGameTests::emptyCoreStopsCharging);
        GameTestSupport.add(event, data, "removing_chestplate_keeps_battery_on_item", SuitPowerGameTests::removingChestplateKeepsBatteryOnItem);
        GameTestSupport.add(event, data, "cost_blocks_ability_when_empty", SuitPowerGameTests::costBlocksAbilityWhenEmpty);
        GameTestSupport.add(event, data, "conditions_and_values_follow_battery", SuitPowerGameTests::conditionsAndValuesFollowBattery);
        GameTestSupport.add(event, data, "t1_reserve_glides_150_ticks", SuitPowerGameTests::t1ReserveGlides150Ticks);
        GameTestSupport.add(event, data, "no_reactor_keeps_stored_power", SuitPowerGameTests::noReactorKeepsStoredPower);
        GameTestSupport.add(event, data, "t2_charged_suit_on_t1_implant_keeps_energy", SuitPowerGameTests::t2ChargedSuitOnT1ImplantKeepsEnergy);
        GameTestSupport.add(event, data, "over_capacity_suit_keeps_energy", SuitPowerGameTests::overCapacitySuitKeepsEnergy);
        GameTestSupport.add(event, data, "removing_suit_does_not_skip_cooldown", SuitPowerGameTests::removingSuitDoesNotSkipCooldown);
        GameTestSupport.add(event, data, "palladium_ids_decode", SuitPowerGameTests::palladiumIdsDecode);
        GameTestSupport.add(event, data, "buffer_writes_item_every_20_ticks", SuitPowerGameTests::bufferWritesItemEvery20Ticks);
        GameTestSupport.add(event, data, "buffer_writes_mounted_core_every_20_ticks", SuitPowerGameTests::bufferWritesMountedCoreEvery20Ticks);
        GameTestSupport.add(event, data, "buffer_flushes_when_stored_runs_dry", SuitPowerGameTests::bufferFlushesWhenStoredRunsDry);
        GameTestSupport.add(event, data, "buffer_flushes_into_moved_suit", SuitPowerGameTests::bufferFlushesIntoMovedSuit);
        GameTestSupport.add(event, data, "equipment_change_flushes_buffer", SuitPowerGameTests::equipmentChangeFlushesBuffer);
        GameTestSupport.add(event, data, "costs_see_buffered_power", SuitPowerGameTests::costsSeeBufferedPower);
        GameTestSupport.add(event, data, "no_reactor_no_powered_flight", SuitPowerGameTests::noReactorNoPoweredFlight);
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

    /** The battery as the server sees it, buffered changes included. */
    private static SuitBattery battery(Player player) {
        return SuitPowerTicker.chestBattery(player);
    }

    /** The battery as last written into the chest item. */
    private static SuitBattery written(ItemStack chest) {
        return chest.get(SFDataComponents.SUIT_BATTERY.get());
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

    /** Taking the suit off flushes the buffered ticks into the very stack that was worn, to the last FE. */
    private static void removingChestplateKeepsBatteryOnItem(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ReactorResolver.setImplant(player, reactor(SFItems.ARC_REACTOR_MK1.get(), ReactorTier.T1_CAVE, 0));
        player.setItemSlot(EquipmentSlot.CHEST, suitChest(SuitBattery.EMPTY));
        run(player, 50);
        SuitBattery worn = battery(player);
        ItemStack removed = player.getItemBySlot(EquipmentSlot.CHEST);
        check(helper, !worn.equals(written(removed)), "the last ticks should still be buffered, item " + written(removed) + " worn " + worn);
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        run(player, 50);
        check(helper, worn.equals(written(removed)), "battery must reach the item exactly, got " + written(removed) + " expected " + worn);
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

        SuitPowerTicker.setLimiter(player, new FlightLimiter(0, 50));
        check(helper, !canFly.test(context), "T1 cooldown blocks powered flight");
        SuitPowerTicker.setLimiter(player, FlightLimiter.IDLE);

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

    /** A friend's full T2 suit on a T1 implant keeps all its energy; it just takes no charge above T1 capacity. */
    private static void overCapacitySuitKeepsEnergy(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ReactorResolver.setImplant(player, reactor(SFItems.ARC_REACTOR_MK1.get(), ReactorTier.T1_CAVE, 0));
        player.setItemSlot(EquipmentSlot.CHEST, suitChest(new SuitBattery(392_000L, 8_000L)));
        run(player, 40);
        check(helper, battery(player).equals(new SuitBattery(392_000L, 8_000L)),
            "a full T2 battery on a T1 reactor must keep its energy and not charge, got " + battery(player));
        check(helper, written(player.getItemBySlot(EquipmentSlot.CHEST)).equals(new SuitBattery(392_000L, 8_000L)),
            "the item must not be trimmed either, got " + written(player.getItemBySlot(EquipmentSlot.CHEST)));
        helper.succeed();
    }

    private static void removingSuitDoesNotSkipCooldown(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ReactorResolver.setImplant(player, reactor(SFItems.ARC_REACTOR_MK1.get(), ReactorTier.T1_CAVE, 0));
        ItemStack chest = suitChest(new SuitBattery(1_000L, 0L));
        SuitPowerTicker.setLimiter(player, new FlightLimiter(0, 100));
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

    /** A T1 implant charges 20 FE a tick; the item only learns of it on the 20th tick, readers see it at once. */
    private static void bufferWritesItemEvery20Ticks(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ReactorResolver.setImplant(player, reactor(SFItems.ARC_REACTOR_MK1.get(), ReactorTier.T1_CAVE, 0));
        SuitBattery start = new SuitBattery(10_000L, 2_000L);
        player.setItemSlot(EquipmentSlot.CHEST, suitChest(start));
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        for (int tick = 1; tick < SuitPowerBuffer.FLUSH_INTERVAL; tick++) {
            SuitPowerTicker.tick(player);
            check(helper, written(chest).equals(start), "tick " + tick + " must not touch the chest item, got " + written(chest));
            check(helper, battery(player).stored() == 10_000L + 20L * tick, "tick " + tick + " should read the buffer, got " + battery(player));
        }
        SuitPowerTicker.tick(player);
        SuitBattery expected = new SuitBattery(10_000L + 20L * SuitPowerBuffer.FLUSH_INTERVAL, 2_000L);
        check(helper, written(chest).equals(expected), "tick 20 should write the item, got " + written(chest));
        check(helper, player.getItemBySlot(EquipmentSlot.CHEST) == chest, "the worn stack itself is updated");
        check(helper, battery(player).equals(expected), "after the write the buffer and item agree, got " + battery(player));
        helper.succeed();
    }

    /** A mounted T2 core burns a tick of palladium every tick, but the item's reactor data is written once a second. */
    private static void bufferWritesMountedCoreEvery20Ticks(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack chest = suitChest(new SuitBattery(10_000L, 8_000L));
        chest.set(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(ReactorTier.T2_PALLADIUM, 1_000));
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        run(player, SuitPowerBuffer.FLUSH_INTERVAL - 1);
        check(helper, chest.get(SFDataComponents.ARC_REACTOR.get()).coreTicksLeft() == 1_000,
            "19 ticks must not touch the item's core, got " + chest.get(SFDataComponents.ARC_REACTOR.get()));
        check(helper, ReactorResolver.resolve(player).data().coreTicksLeft() == 981,
            "the resolver sees the buffered burn, got " + ReactorResolver.resolve(player).data());
        run(player, 1);
        check(helper, chest.get(SFDataComponents.ARC_REACTOR.get()).coreTicksLeft() == 980,
            "tick 20 writes the core, got " + chest.get(SFDataComponents.ARC_REACTOR.get()));
        helper.succeed();
    }

    /** Running dry is written at once, so the client switches to the glide on the same tick. */
    private static void bufferFlushesWhenStoredRunsDry(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getAttribute(Attributes.ARMOR).setBaseValue(8.0);
        ItemStack chest = suitChest(new SuitBattery(3L, 300L));
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        run(player, 1);
        check(helper, written(chest).equals(new SuitBattery(3L, 300L)), "1 FE stored left is still buffered, got " + written(chest));
        run(player, 1);
        check(helper, written(chest).equals(new SuitBattery(0L, 299L)), "running dry must be written at once, got " + written(chest));
        helper.succeed();
    }

    /** Moving the worn suit into the inventory copies the stack; the buffered ticks follow it there. */
    private static void bufferFlushesIntoMovedSuit(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ReactorResolver.setImplant(player, reactor(SFItems.ARC_REACTOR_MK1.get(), ReactorTier.T1_CAVE, 0));
        player.setItemSlot(EquipmentSlot.CHEST, suitChest(new SuitBattery(10_000L, 2_000L)));
        run(player, 10);
        SuitBattery worn = battery(player);
        // What a container click does: split the worn stack (leaving it empty) and put the copy elsewhere.
        ItemStack moved = player.getItemBySlot(EquipmentSlot.CHEST).split(1);
        player.getInventory().setItem(0, moved);
        run(player, 1);
        check(helper, worn.equals(written(moved)), "the moved suit should get the buffered charge, got " + written(moved) + " expected " + worn);
        helper.succeed();
    }

    /**
     * Taking the suit off, with the stack going somewhere the buffer cannot search (a machine slot), still keeps the
     * buffered ticks: the equipment-change event flushes at once, before any ticker has run again.
     */
    private static void equipmentChangeFlushesBuffer(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ReactorResolver.setImplant(player, reactor(SFItems.ARC_REACTOR_MK1.get(), ReactorTier.T1_CAVE, 0));
        ItemStack suit = suitChest(new SuitBattery(10_000L, 2_000L));
        player.setItemSlot(EquipmentSlot.CHEST, suit);
        run(player, 10);
        SuitBattery worn = battery(player);
        check(helper, !worn.equals(written(suit)), "ten ticks should be buffered");
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent(
            player, EquipmentSlot.CHEST, suit, ItemStack.EMPTY));
        check(helper, worn.equals(written(suit)), "the removed suit should hold the buffered charge, got " + written(suit) + " expected " + worn);
        helper.succeed();
    }

    /** Costs and the reroute read the buffer, and paying writes the item straight away. */
    private static void costsSeeBufferedPower(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ReactorResolver.setImplant(player, reactor(SFItems.ARC_REACTOR_MK1.get(), ReactorTier.T1_CAVE, 0));
        ItemStack chest = suitChest(new SuitBattery(10_000L, 2_000L));
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        run(player, 10);
        check(helper, written(chest).stored() == 10_000L, "still buffered, item has " + written(chest));
        check(helper, new SuitPowerCost(10_200).hasEnoughCurrency(player), "10 buffered ticks of charge pay for 10 200");
        check(helper, !new SuitPowerCost(10_201).hasEnoughCurrency(player), "but not for one FE more");
        new SuitPowerCost(10_000).consumeCurrency(player);
        check(helper, written(chest).equals(new SuitBattery(200L, 2_000L)), "paying writes buffer minus cost into the item, got " + written(chest));
        check(helper, battery(player).equals(new SuitBattery(200L, 2_000L)), "and the reading agrees, got " + battery(player));
        run(player, 1);
        check(helper, battery(player).equals(new SuitBattery(220L, 2_000L)), "buffering goes on from the paid value, got " + battery(player));
        helper.succeed();
    }

    /** Without a reactor the suit cannot take off on stored power; only the reserve glide is left. */
    private static void noReactorNoPoweredFlight(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        DataContext context = DataContext.forEntity(player);
        player.setItemSlot(EquipmentSlot.CHEST, suitChest(new SuitBattery(50_000L, 300L)));
        check(helper, !CanFlyCondition.INSTANCE.test(context) && !OnBackupPowerCondition.INSTANCE.test(context),
            "stored power without a reactor must not fly");
        check(helper, SuitPowerValue.capacity().getAsInt(context) == 1, "the bar maximum must never be 0, got "
            + SuitPowerValue.capacity().getAsInt(context));
        player.setItemSlot(EquipmentSlot.CHEST, suitChest(new SuitBattery(0L, 300L)));
        check(helper, CanFlyCondition.INSTANCE.test(context) && OnBackupPowerCondition.INSTANCE.test(context),
            "the reserve may still glide without a reactor");
        helper.succeed();
    }
}
