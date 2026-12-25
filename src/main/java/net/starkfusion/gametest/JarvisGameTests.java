package net.starkfusion.gametest;

import java.io.Reader;
import java.util.List;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.starkfusion.StarkFusion;
import net.starkfusion.attachment.JarvisState;
import net.starkfusion.attachment.SFAttachments;
import net.starkfusion.attachment.ToxicityData;
import net.starkfusion.component.ArcReactorData;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitBattery;
import net.starkfusion.item.SFItems;
import net.starkfusion.logic.JarvisAlert;
import net.starkfusion.logic.ReactorTier;
import net.starkfusion.logic.SuitIcing;
import net.starkfusion.network.JarvisAlertPayload;
import net.starkfusion.power.IcingTracker;
import net.starkfusion.power.JarvisAlerts;
import net.starkfusion.power.ReactorResolver;
import net.starkfusion.power.SuitStyles;
import net.threetag.palladium.logic.condition.Condition;
import net.threetag.palladium.logic.context.DataContext;

/**
 * GameTests for the server half of the JARVIS alerts. The HUD and sounds are client-only and cannot run headless, so
 * these call {@link JarvisAlerts#update} directly (as the player tick does every 10 ticks) and check the payloads it
 * returns, which are exactly the payloads sent to the owning player.
 */
@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class JarvisGameTests {
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");
    /** T2 capacity is 400 000 FE with an 8 000 FE reserve, so 4 000 FE is one percent. */
    private static final long ONE_PERCENT = ReactorTier.T2_PALLADIUM.capacity() / 100L;
    private static final long RESERVE = 8_000L;

    private JarvisGameTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(
            StarkFusion.id("jarvis"), new TestEnvironmentDefinition.AllOf(List.of()));
        TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, EMPTY_STRUCTURE, 20, 0, true);
        GameTestSupport.add(event, data, "jarvis_power_alerts_follow_battery", JarvisGameTests::powerAlertsFollowBattery);
        GameTestSupport.add(event, data, "jarvis_needs_mark2_or_later", JarvisGameTests::needsMark2OrLater);
        GameTestSupport.add(event, data, "jarvis_is_in_every_mark_but_the_first", JarvisGameTests::isInEveryMarkButTheFirst);
        GameTestSupport.add(event, data, "jarvis_icing_once", JarvisGameTests::icingOnce);
        GameTestSupport.add(event, data, "jarvis_toxicity_stage_rises", JarvisGameTests::toxicityStageRises);
        GameTestSupport.add(event, data, "jarvis_payload_round_trip", JarvisGameTests::payloadRoundTrip);
        GameTestSupport.add(event, data, "weapons_locked_under_5_percent", JarvisGameTests::weaponsLockedUnder5Percent);
        GameTestSupport.add(event, data, "icing_climb_keeps_iced_flag", JarvisGameTests::icingClimbKeepsIcedFlag);
        GameTestSupport.add(event, data, "jarvis_silent_without_reactor", JarvisGameTests::silentWithoutReactor);
    }

    private static void check(GameTestHelper helper, boolean condition, String message) {
        helper.assertTrue(condition, message);
    }

    /** Puts a T2 implant and the given mark's chest piece on the player, with a full reserve and {@code percent} % charge. */
    private static void suitUp(GameTestHelper helper, Player player, String mark, int percent) {
        ItemStack reactor = new ItemStack(SFItems.ARC_REACTOR_MK2.get());
        reactor.set(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(ReactorTier.T2_PALLADIUM, 0));
        ReactorResolver.setImplant(player, reactor);
        Identifier id = StarkFusion.id(mark + "_chestplate");
        check(helper, BuiltInRegistries.ITEM.containsKey(id), id + " is not registered");
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(BuiltInRegistries.ITEM.getValue(id)));
        charge(player, percent);
    }

    private static void charge(Player player, int percent) {
        setBattery(player, new SuitBattery(Math.max(0L, percent * ONE_PERCENT - RESERVE), RESERVE));
    }

    private static void setBattery(Player player, SuitBattery battery) {
        player.getItemBySlot(EquipmentSlot.CHEST).set(SFDataComponents.SUIT_BATTERY.get(), battery);
    }

    private static List<JarvisAlert> alerts(List<JarvisAlertPayload> payloads) {
        return payloads.stream().map(JarvisAlertPayload::alert).toList();
    }

    private static void powerAlertsFollowBattery(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        suitUp(helper, player, "mark_2", 77);
        check(helper, JarvisAlerts.update(player).isEmpty(), "the first reading is silent");

        charge(player, 39);
        List<JarvisAlertPayload> forty = JarvisAlerts.update(player);
        check(helper, forty.equals(List.of(new JarvisAlertPayload(JarvisAlert.POWER_40, 39))), "39 % should give POWER_40, got " + forty);
        check(helper, JarvisAlerts.update(player).isEmpty(), "POWER_40 must not repeat");

        setBattery(player, new SuitBattery(0L, RESERVE));
        List<JarvisAlertPayload> empty = JarvisAlerts.update(player);
        check(helper, alerts(empty).equals(List.of(JarvisAlert.POWER_20, JarvisAlert.POWER_15, JarvisAlert.COUNTDOWN,
                JarvisAlert.COUNTDOWN, JarvisAlert.COUNTDOWN, JarvisAlert.POWER_CRITICAL_5, JarvisAlert.BACKUP_POWER)),
            "dropping to the reserve should give every lower alert in order, got " + empty);
        check(helper, empty.get(2).percent() == 13 && empty.get(3).percent() == 11 && empty.get(4).percent() == 7,
            "the countdown speaks 13, 11 and 7, got " + empty);
        check(helper, JarvisAlerts.update(player).isEmpty(), "staying on backup power is silent");
        helper.succeed();
    }

    private static void needsMark2OrLater(GameTestHelper helper) {
        Player markOne = helper.makeMockPlayer(GameType.SURVIVAL);
        suitUp(helper, markOne, "mark_1", 77);
        JarvisAlerts.update(markOne);
        charge(markOne, 3);
        check(helper, JarvisAlerts.update(markOne).isEmpty(), "Mark I has no JARVIS");

        Player markThree = helper.makeMockPlayer(GameType.SURVIVAL);
        suitUp(helper, markThree, "mark_3", 77);
        JarvisAlerts.update(markThree);
        charge(markThree, 39);
        check(helper, alerts(JarvisAlerts.update(markThree)).equals(List.of(JarvisAlert.POWER_40)), "Mark III has JARVIS");

        ItemStack chest = markThree.getItemBySlot(EquipmentSlot.CHEST);
        markThree.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        check(helper, JarvisAlerts.update(markThree).isEmpty()
            && markThree.getData(SFAttachments.JARVIS.get()).equals(JarvisState.INITIAL), "taking the suit off forgets the state");
        markThree.setItemSlot(EquipmentSlot.CHEST, chest);
        check(helper, JarvisAlerts.update(markThree).isEmpty(), "putting a half-empty suit back on is silent");
        helper.succeed();
    }

    /** A new Mark must be added to the has_jarvis tag; only the cave-built Mark I is without. */
    private static void isInEveryMarkButTheFirst(GameTestHelper helper) {
        check(helper, SuitStyles.MARKS.containsAll(List.of("mark_1", "mark_2", "mark_3", "mark_5", "mark_6")), "all Marks are checked");
        for (String mark : SuitStyles.MARKS) {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            suitUp(helper, player, mark, 77);
            boolean expected = !mark.equals("mark_1");
            check(helper, JarvisAlerts.hasJarvis(player) == expected, mark + (expected ? " should have" : " must not have") + " JARVIS");
            JarvisAlerts.update(player);
            charge(player, 39);
            check(helper, alerts(JarvisAlerts.update(player)).equals(expected ? List.of(JarvisAlert.POWER_40) : List.of()),
                mark + (expected ? " should be warned" : " must stay silent") + " at 39 %");
        }
        helper.succeed();
    }

    private static void icingOnce(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        suitUp(helper, player, "mark_2", 77);
        JarvisAlerts.update(player);
        IcingTracker.set(player, new SuitIcing(0, true));
        check(helper, alerts(JarvisAlerts.update(player)).equals(List.of(JarvisAlert.ICING)), "icing should be announced");
        check(helper, JarvisAlerts.update(player).isEmpty(), "icing is announced once");
        IcingTracker.set(player, SuitIcing.CLEAR);
        JarvisAlerts.update(player);
        IcingTracker.set(player, new SuitIcing(0, true));
        check(helper, alerts(JarvisAlerts.update(player)).equals(List.of(JarvisAlert.ICING)), "icing again after a thaw");
        helper.succeed();
    }

    private static void toxicityStageRises(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        suitUp(helper, player, "mark_2", 77);
        JarvisAlerts.update(player);
        player.setData(SFAttachments.TOXICITY.get(), new ToxicityData(30.0, 0));
        List<JarvisAlertPayload> stage1 = JarvisAlerts.update(player);
        check(helper, stage1.equals(List.of(new JarvisAlertPayload(JarvisAlert.TOXICITY_STAGE, 30))),
            "stage 1 should be announced with the toxicity, got " + stage1);
        player.setData(SFAttachments.TOXICITY.get(), new ToxicityData(40.0, 0));
        check(helper, JarvisAlerts.update(player).isEmpty(), "rising within a stage is silent");
        player.setData(SFAttachments.TOXICITY.get(), new ToxicityData(55.0, 0));
        check(helper, alerts(JarvisAlerts.update(player)).equals(List.of(JarvisAlert.TOXICITY_STAGE)), "stage 2 is announced");
        player.setData(SFAttachments.TOXICITY.get(), new ToxicityData(30.0, 0));
        check(helper, JarvisAlerts.update(player).isEmpty(), "a falling stage is silent");
        player.setData(SFAttachments.TOXICITY.get(), new ToxicityData(52.0, 0));
        check(helper, alerts(JarvisAlerts.update(player)).equals(List.of(JarvisAlert.TOXICITY_STAGE)), "rising again is announced");
        helper.succeed();
    }

    private static void payloadRoundTrip(GameTestHelper helper) {
        for (JarvisAlert alert : JarvisAlert.values()) {
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
            JarvisAlertPayload sent = new JarvisAlertPayload(alert, 42);
            JarvisAlertPayload.STREAM_CODEC.encode(buf, sent);
            check(helper, JarvisAlertPayload.STREAM_CODEC.decode(buf).equals(sent), "round trip of " + alert);
        }
        RegistryFriendlyByteBuf bad = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        bad.writeVarInt(JarvisAlert.values().length);
        bad.writeVarInt(0);
        boolean rejected = false;
        try {
            JarvisAlertPayload.STREAM_CODEC.decode(bad);
        } catch (DecoderException expected) {
            rejected = true;
        }
        check(helper, rejected, "an unknown alert id must be rejected");
        helper.succeed();
    }

    /** Reads the repulsor and uni-beam key conditions from the shipped suit JSON and checks them against the battery. */
    private static void weaponsLockedUnder5Percent(GameTestHelper helper) {
        for (String mark : List.of("mark_2", "mark_3", "mark_5", "mark_6")) {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            suitUp(helper, player, mark, 77);
            DataContext context = DataContext.forEntity(player);
            for (String ability : List.of("repulsor", "unibeam")) {
                Condition condition = keyCondition(helper, ability);
                setBattery(player, new SuitBattery(5 * ONE_PERCENT, RESERVE));
                check(helper, condition.test(context), mark + " " + ability + " should work at 5 % stored");
                setBattery(player, new SuitBattery(5 * ONE_PERCENT - 1, RESERVE));
                check(helper, !condition.test(context), mark + " " + ability + " must be locked under 5 % stored");
            }
        }
        helper.succeed();
    }

    /** The key-bind condition of a weapon in the shared module power, read from its JSON. */
    private static Condition keyCondition(GameTestHelper helper, String ability) {
        Identifier file = StarkFusion.id("palladium/power/suit/modules.json");
        try (Reader reader = helper.getLevel().getServer().getResourceManager().openAsReader(file)) {
            JsonElement conditions = JsonParser.parseReader(reader).getAsJsonObject()
                .getAsJsonObject("abilities").getAsJsonObject(ability)
                .getAsJsonObject("state").getAsJsonObject("enabling").get("conditions");
            return Condition.CODEC.parse(JsonOps.INSTANCE, conditions).getOrThrow();
        } catch (java.io.IOException e) {
            throw new IllegalStateException("cannot read " + file, e);
        }
    }

    /** Climbing changes only the unsynced counter; the synced iced flag flips once. */
    private static void icingClimbKeepsIcedFlag(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        suitUp(helper, player, "mark_2", 77);
        player.setPos(player.getX(), 210.0, player.getZ());
        for (int i = 0; i < 50; i++) {
            IcingTracker.tick(player, true);
        }
        check(helper, player.getData(SFAttachments.ICING.get()).ticksHigh() == 50 && !player.getData(SFAttachments.ICED.get()),
            "50 ticks high counts in ICING without touching ICED");
        for (int i = 0; i < 50; i++) {
            IcingTracker.tick(player, true);
        }
        check(helper, player.getData(SFAttachments.ICED.get()) && IcingTracker.isIced(player), "ICED flips at 100 ticks");
        helper.succeed();
    }

    /** Without a reactor there is no percent to report: no power alerts, and no burst when a reactor comes back. */
    private static void silentWithoutReactor(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        suitUp(helper, player, "mark_2", 77);
        JarvisAlerts.update(player);
        ReactorResolver.removeImplant(player);
        for (int percent : new int[] {39, 12, 3}) {
            charge(player, percent);
            check(helper, JarvisAlerts.update(player).isEmpty(), "no reactor must be silent at " + percent + " %");
        }
        setBattery(player, new SuitBattery(0L, RESERVE));
        check(helper, JarvisAlerts.update(player).isEmpty(), "no reactor gives no backup-power alert either");
        check(helper, player.getData(SFAttachments.JARVIS.get()).power().lastPercent() == -1,
            "power readings are forgotten while there is no reactor");

        ItemStack reactor = new ItemStack(SFItems.ARC_REACTOR_MK2.get());
        reactor.set(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(ReactorTier.T2_PALLADIUM, 0));
        ReactorResolver.setImplant(player, reactor);
        check(helper, JarvisAlerts.update(player).isEmpty(), "a reactor coming back starts silent, even on the reserve");
        charge(player, 2);
        setBattery(player, new SuitBattery(0L, RESERVE));
        check(helper, JarvisAlerts.update(player).isEmpty(), "and stays silent at the level it came back to");
        helper.succeed();
    }
}
