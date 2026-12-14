package net.starkfusion.gametest;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.starkfusion.SFConfig;
import net.starkfusion.StarkFusion;
import net.starkfusion.block.ChargingBenchBlockEntity;
import net.starkfusion.component.ArcReactorData;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.effect.ToxicityEffects;
import net.starkfusion.item.SFItems;
import net.starkfusion.logic.ReactorTier;
import net.starkfusion.power.ReactorResolver;
import net.starkfusion.power.SuitPowerTicker;

/** GameTests for the server settings: the empty-implant penalty, hardcore damage and the two multipliers. */
@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class ConfigGameTests {
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");

    private ConfigGameTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(
            StarkFusion.id("config"), new TestEnvironmentDefinition.AllOf(List.of()));
        TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, EMPTY_STRUCTURE, 20, 0, true);
        GameTestSupport.add(event, data, "empty_implant_slows_by_default", withDefaults(ConfigGameTests::emptyImplantSlowsByDefault));
        GameTestSupport.add(event, data, "hardcore_implant_damages", withDefaults(ConfigGameTests::hardcoreImplantDamages));
        GameTestSupport.add(event, data, "capacity_multiplier_scales", withDefaults(ConfigGameTests::capacityMultiplierScales));
        GameTestSupport.add(event, data, "toxicity_multiplier_scales", withDefaults(ConfigGameTests::toxicityMultiplierScales));
    }

    /** Runs a test and always puts the settings back to their defaults, so tests cannot leak into each other. */
    private static Consumer<GameTestHelper> withDefaults(Consumer<GameTestHelper> body) {
        return helper -> {
            try {
                body.accept(helper);
            } finally {
                SFConfig.setForTest(false, 1.0, 1.0);
            }
        };
    }

    private static ItemStack reactor(Item item, ReactorTier tier, int coreTicks) {
        ItemStack stack = new ItemStack(item);
        stack.set(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(tier, coreTicks));
        return stack;
    }

    private static Player playerWithImplant(GameTestHelper helper, int coreTicks) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ReactorResolver.setImplant(player, reactor(SFItems.ARC_REACTOR_MK2.get(), ReactorTier.T2_PALLADIUM, coreTicks));
        return player;
    }

    private static void run(Player player, ServerLevel level, int ticks) {
        for (int age = 1; age <= ticks; age++) {
            SuitPowerTicker.implantPenalty(player, level, age);
        }
    }

    private static void emptyImplantSlowsByDefault(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SFConfig.setForTest(false, 1.0, 1.0);
        Player empty = playerWithImplant(helper, 0);
        float health = empty.getHealth();
        run(empty, level, 80);
        helper.assertTrue(empty.hasEffect(MobEffects.SLOWNESS) && empty.getEffect(MobEffects.SLOWNESS).getAmplifier() == 1,
            "empty implant should give slowness II");
        helper.assertTrue(empty.hasEffect(MobEffects.WEAKNESS) && empty.getEffect(MobEffects.WEAKNESS).getAmplifier() == 1,
            "empty implant should give weakness II");
        helper.assertTrue(empty.getHealth() == health, "without hardcore the empty implant must not damage");

        Player running = playerWithImplant(helper, 24000);
        run(running, level, 80);
        helper.assertTrue(!running.hasEffect(MobEffects.SLOWNESS) && !running.hasEffect(MobEffects.WEAKNESS),
            "a running implant has no penalty");

        Player none = helper.makeMockPlayer(GameType.SURVIVAL);
        run(none, level, 80);
        helper.assertTrue(!none.hasEffect(MobEffects.SLOWNESS), "no implant means no penalty");

        Player mounted = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
        chest.set(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(ReactorTier.T2_PALLADIUM, 0));
        mounted.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, chest);
        run(mounted, level, 80);
        helper.assertTrue(!mounted.hasEffect(MobEffects.SLOWNESS), "an empty mounted reactor gives no penalty");
        helper.succeed();
    }

    private static void hardcoreImplantDamages(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SFConfig.setForTest(true, 1.0, 1.0);
        Player player = playerWithImplant(helper, 0);
        float health = player.getHealth();
        run(player, level, 39);
        helper.assertTrue(player.getHealth() == health, "no damage before the 40th tick, health " + player.getHealth());
        SuitPowerTicker.implantPenalty(player, level, 40);
        helper.assertTrue(player.getHealth() < health, "hardcore should damage on the 40th tick, health " + player.getHealth());
        Player running = playerWithImplant(helper, 24000);
        float runningHealth = running.getHealth();
        run(running, level, 80);
        helper.assertTrue(running.getHealth() == runningHealth, "a running implant takes no hardcore damage");
        helper.succeed();
    }

    private static void capacityMultiplierScales(GameTestHelper helper) {
        SFConfig.setForTest(false, 1.0, 0.5);
        helper.assertTrue(ReactorResolver.capacity(ReactorTier.T2_PALLADIUM) == 200_000L,
            "half multiplier should halve T2 capacity, got " + ReactorResolver.capacity(ReactorTier.T2_PALLADIUM));
        helper.assertTrue(ReactorResolver.capacity(ReactorTier.NONE) == 0L, "no reactor stays at 0");
        ItemStack suit = new ItemStack(Items.IRON_CHESTPLATE);
        suit.set(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(ReactorTier.T2_PALLADIUM, 24000));
        suit.set(SFDataComponents.SUIT_BATTERY.get(), net.starkfusion.component.SuitBattery.EMPTY);
        ChargingBenchBlockEntity.chargeStack(suit, Integer.MAX_VALUE);
        var battery = suit.get(SFDataComponents.SUIT_BATTERY.get());
        helper.assertTrue(battery != null && battery.stored() + battery.reserve() == 200_000L,
            "the bench should fill the suit to the scaled capacity, got " + battery);
        helper.succeed();
    }

    private static void toxicityMultiplierScales(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SFConfig.setForTest(false, 2.0, 1.0);
        Player player = playerWithImplant(helper, 24000);
        for (int age = 1; age <= 2400; age++) {
            ToxicityEffects.process(player, level, age);
        }
        double value = player.getData(net.starkfusion.attachment.SFAttachments.TOXICITY.get()).value();
        helper.assertTrue(Math.abs(value - 4.0) < 0.01, "double multiplier should give about 4 in 2400 ticks, got " + value);
        helper.succeed();
    }
}
