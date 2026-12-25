package net.starkfusion.gametest;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.starkfusion.StarkFusion;
import net.starkfusion.component.ArcReactorData;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitBattery;
import net.starkfusion.component.SuitModules;
import net.starkfusion.logic.ReactorTier;
import net.starkfusion.logic.SuitModule;
import net.starkfusion.logic.SuitUpMethod;
import net.starkfusion.power.SuitHudStatus;
import net.starkfusion.power.SuitHudStatus.State;
import net.starkfusion.power.SuitUp;
import net.threetag.palladium.component.PalladiumDataComponents;
import net.threetag.palladium.power.PowerInstance;
import net.threetag.palladium.power.PowerUtil;
import net.threetag.palladium.power.ability.AbilityInstance;
import net.threetag.palladium.power.ability.enabling.KeyBindEnablingHandler;

/** GameTests for what the suit HUD reads. The order it lights up in is JUnit; the drawing is only in the game. */
@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class HudStatusGameTests {
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");

    private HudStatusGameTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(
            StarkFusion.id("hud_status"), new TestEnvironmentDefinition.AllOf(List.of()));
        TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, EMPTY_STRUCTURE, 60, 0, true);
        GameTestSupport.add(event, data, "hud_flight_and_weapons_follow_the_suit", HudStatusGameTests::flightAndWeaponsFollowTheSuit);
        GameTestSupport.add(event, data, "hud_weapons_agree_with_the_keys", HudStatusGameTests::weaponsAgreeWithTheKeys);
        GameTestSupport.add(event, data, "hud_all_ready_needs_power", HudStatusGameTests::allReadyNeedsPower);
        GameTestSupport.add(event, data, "hud_mask_is_closed_when_it_is_all_the_way_down", HudStatusGameTests::maskIsClosedWhenItIsDown);
    }

    /** A finished suit with a T2 reactor and {@code stored} of its 400 000 FE. */
    private static Player wearer(GameTestHelper helper, String mark, ReactorTier tier, long stored, long reserve, SuitModule... modules) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        wear(player, EquipmentSlot.HEAD, mark + "_helmet");
        wear(player, EquipmentSlot.LEGS, mark + "_leggings");
        wear(player, EquipmentSlot.FEET, mark + "_boots");
        ItemStack chest = wear(player, EquipmentSlot.CHEST, mark + "_chestplate");
        if (tier == ReactorTier.NONE) {
            chest.remove(SFDataComponents.ARC_REACTOR.get());
        } else {
            chest.set(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(tier, 0));
        }
        chest.set(SFDataComponents.SUIT_BATTERY.get(), new SuitBattery(stored, reserve));
        chest.set(SFDataComponents.SUIT_MODULES.get(), new SuitModules(List.of(modules)));
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            // Palladium gives a suit its powers here; a mock player does not tick, so nothing else posts it.
            NeoForge.EVENT_BUS.post(new LivingEquipmentChangeEvent(player, slot, ItemStack.EMPTY, player.getItemBySlot(slot)));
        }
        GameTestSupport.finishSuitUp(player);
        PowerUtil.getPowerHandler(player).tick();
        return player;
    }

    private static ItemStack wear(Player player, EquipmentSlot slot, String id) {
        player.setItemSlot(slot, new ItemStack(BuiltInRegistries.ITEM.getValue(StarkFusion.id(id))));
        return player.getItemBySlot(slot);
    }

    private static void check(GameTestHelper helper, Player player, String what, int percent, State flight, State weapons) {
        SuitHudStatus expected = new SuitHudStatus(percent, flight, weapons);
        SuitHudStatus actual = SuitHudStatus.of(player);
        helper.assertTrue(actual.equals(expected), what + " should be " + expected + ", got " + actual);
    }

    private static void flightAndWeaponsFollowTheSuit(GameTestHelper helper) {
        ReactorTier t2 = ReactorTier.T2_PALLADIUM;
        Player player = wearer(helper, "mark_3", t2, 200_000L, 0L, SuitModule.REPULSOR);
        check(helper, player, "Mark III", 50, State.READY, State.READY);
        SuitUp.start(player, SuitUpMethod.MANUAL);
        check(helper, player, "Mark III on its way", 50, State.LOCKED, State.LOCKED);
        check(helper, wearer(helper, "mark_3", t2, 200_000L, 0L, SuitModule.ROCKET_BOOSTER),
            "a booster", 50, State.READY, State.ABSENT);
        check(helper, wearer(helper, "mark_5", t2, 200_000L, 0L, SuitModule.REPULSOR),
            "Mark V does not fly", 50, State.ABSENT, State.READY);
        check(helper, wearer(helper, "mark_3", t2, 16_000L, 0L, SuitModule.REPULSOR),
            "4 %", 4, State.READY, State.LOCKED);
        check(helper, wearer(helper, "mark_3", t2, 0L, 8_000L, SuitModule.REPULSOR),
            "the reserve", 2, State.BACKUP, State.LOCKED);
        check(helper, wearer(helper, "mark_3", ReactorTier.T1_CAVE, ReactorTier.T1_CAVE.capacity() / 2, 0L, SuitModule.UNIBEAM),
            "a unibeam on a small reactor", 50, State.READY, State.LOCKED);
        check(helper, wearer(helper, "mark_3", t2, 16_000L, 0L, SuitModule.LASER),
            "a laser on 4 %", 4, State.READY, State.LOCKED);
        check(helper, wearer(helper, "mark_3", t2, 16_000L, 0L, SuitModule.LASER, SuitModule.FLAMETHROWER),
            "only the flamethrower works on 4 %", 4, State.READY, State.BACKUP);
        check(helper, wearer(helper, "mark_3", t2, 16_000L, 0L, SuitModule.FLAMETHROWER),
            "a flamethrower alone", 4, State.READY, State.READY);
        check(helper, wearer(helper, "mark_3", t2, 100L, 0L, SuitModule.LASER, SuitModule.FLAMETHROWER),
            "nothing works on 100 FE", 0, State.READY, State.LOCKED);
        check(helper, wearer(helper, "mark_3", ReactorTier.NONE, 200_000L, 0L, SuitModule.REPULSOR),
            "no reactor", SuitHudStatus.NO_REACTOR, State.LOCKED, State.LOCKED);
        helper.succeed();
    }

    /** One weapon at a time, at levels around every limit: the HUD says ready exactly when the key works. */
    private static void weaponsAgreeWithTheKeys(GameTestHelper helper) {
        for (ReactorTier tier : List.of(ReactorTier.T1_CAVE, ReactorTier.T2_PALLADIUM)) {
            for (SuitModule weapon : List.of(SuitModule.REPULSOR, SuitModule.UNIBEAM, SuitModule.LASER, SuitModule.FLAMETHROWER)) {
                for (long stored : new long[] {149, 150, 299, 300, 1_999, 2_000, 4_999, 5_000, 9_999, 10_000, 19_999, 20_000, 50_000}) {
                    Player player = wearer(helper, "mark_3", tier, stored, 0L, weapon);
                    PowerInstance power = PowerUtil.getPowerHandler(player).getPowerInstance(StarkFusion.id("suit/modules"));
                    AbilityInstance<?> ability = power.getAbilities().get(weapon.getSerializedName());
                    power.tick(false);
                    State shown = SuitHudStatus.of(player).weapons(); // before the shot takes its power
                    ((KeyBindEnablingHandler) ability.getAbility().getStateManager().getEnablingHandler()).onKeyPressed(player, ability);
                    power.tick(false);
                    helper.assertTrue(shown == (ability.isEnabled() ? State.READY : State.LOCKED),
                        weapon + " with " + stored + " FE on " + tier + " fires: " + ability.isEnabled() + ", HUD: " + shown);
                }
            }
        }
        helper.succeed();
    }

    private static void allReadyNeedsPower(GameTestHelper helper) {
        ReactorTier t2 = ReactorTier.T2_PALLADIUM;
        helper.assertTrue(SuitHudStatus.of(wearer(helper, "mark_3", t2, 252_000L, 0L, SuitModule.REPULSOR)).allReady(), "63 %");
        helper.assertTrue(SuitHudStatus.of(wearer(helper, "mark_5", t2, 252_000L, 0L)).allReady(), "what a suit lacks is not missing");
        helper.assertFalse(SuitHudStatus.of(wearer(helper, "mark_3", t2, 160_000L, 0L, SuitModule.REPULSOR)).allReady(), "40 %");
        helper.assertFalse(SuitHudStatus.of(wearer(helper, "mark_3", ReactorTier.NONE, 252_000L, 0L)).allReady(), "no reactor");
        helper.succeed();
    }

    private static void maskIsClosedWhenItIsDown(GameTestHelper helper) {
        Player player = wearer(helper, "mark_3", ReactorTier.T2_PALLADIUM, 200_000L, 0L);
        helper.assertTrue(SuitHudStatus.hasMask(player) && SuitHudStatus.isMaskClosed(player), "a new helmet is closed");
        setOpened(player, true);
        helper.assertFalse(SuitHudStatus.isMaskClosed(player), "open as soon as it begins to open");
        helper.runAfterDelay(10, () -> {
            setOpened(player, false);
            helper.assertTrue(SuitHudStatus.hasMask(player), "still a helmet");
            helper.assertFalse(SuitHudStatus.isMaskClosed(player), "on its way down");
        });
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(SuitHudStatus.isMaskClosed(player), "down");
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            helper.assertFalse(SuitHudStatus.hasMask(player) || SuitHudStatus.isMaskClosed(player), "no helmet");
            helper.succeed();
        });
    }

    private static void setOpened(Player player, boolean open) {
        ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        helmet.get(PalladiumDataComponents.Items.OPENABLE.get()).setOpened(player, helmet, open);
    }
}
