package net.starkfusion.gametest;

import java.util.List;
import java.util.function.Consumer;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInstance;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.starkfusion.attachment.SFAttachments;
import net.starkfusion.attachment.ToxicityData;
import net.starkfusion.effect.ToxicityEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.starkfusion.StarkFusion;
import net.starkfusion.component.ArcReactorData;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.item.SFItems;
import net.starkfusion.logic.ReactorTier;
import net.starkfusion.power.ReactorResolver;

/**
 * GameTests for palladium poisoning. In 26.1 tests are test instances in a data registry;
 * NeoForge lets mods add them from code through {@link RegisterGameTestsEvent}.
 */
@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class ToxicityGameTests {
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");

    private ToxicityGameTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(
            StarkFusion.id("toxicity"), new TestEnvironmentDefinition.AllOf(List.of()));
        TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, EMPTY_STRUCTURE, 20, 0, true);
        add(event, data, "poisoned_only_when_implanted", ToxicityGameTests::poisonedOnlyWhenImplanted);
        add(event, data, "depleted_core_does_not_poison", ToxicityGameTests::depletedCoreDoesNotPoison);
        add(event, data, "stage2_reduces_max_health", ToxicityGameTests::stage2ReducesMaxHealth);
        add(event, data, "stage4_damages_on_pulse", ToxicityGameTests::stage4DamagesOnPulse);
        add(event, data, "toxicity_survives_death", ToxicityGameTests::toxicitySurvivesDeath);
        add(event, data, "remedy_floors_while_implanted", ToxicityGameTests::remedyFloorsWhileImplanted);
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

    private static void check(GameTestHelper helper, boolean condition, String message) {
        helper.assertTrue(condition, message);
    }

    private static void run(Player player, ServerLevel level, int ticks) {
        for (int age = 1; age <= ticks; age++) {
            ToxicityEffects.process(player, level, age);
        }
    }

    private static double toxicity(Player player) {
        return player.getData(SFAttachments.TOXICITY.get()).value();
    }

    private static void poisonedOnlyWhenImplanted(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player implanted = helper.makeMockPlayer(GameType.SURVIVAL);
        ReactorResolver.setImplant(implanted, reactor(SFItems.ARC_REACTOR_MK2.get(), ReactorTier.T2_PALLADIUM, 24000));
        run(implanted, level, 2400);
        check(helper, Math.abs(toxicity(implanted) - 2.0) < 0.01, "implanted T2 should gain about 2 in 2400 ticks, got " + toxicity(implanted));

        Player mounted = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
        chest.set(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(ReactorTier.T2_PALLADIUM, 24000));
        mounted.setItemSlot(EquipmentSlot.CHEST, chest);
        run(mounted, level, 2400);
        check(helper, toxicity(mounted) == 0.0, "mounted reactor must not poison, got " + toxicity(mounted));

        Player cave = helper.makeMockPlayer(GameType.SURVIVAL);
        ReactorResolver.setImplant(cave, reactor(SFItems.ARC_REACTOR_MK1.get(), ReactorTier.T1_CAVE, 0));
        run(cave, level, 2400);
        check(helper, Math.abs(toxicity(cave) - 2.0) < 0.01, "T1 implant also poisons, got " + toxicity(cave));
        helper.succeed();
    }

    private static void depletedCoreDoesNotPoison(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ReactorResolver.setImplant(player, reactor(SFItems.ARC_REACTOR_MK2.get(), ReactorTier.T2_PALLADIUM, 0));
        run(player, helper.getLevel(), 2400);
        check(helper, toxicity(player) == 0.0, "depleted core should not poison, got " + toxicity(player));
        helper.succeed();
    }

    private static void stage2ReducesMaxHealth(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        double base = player.getMaxHealth();
        player.setData(SFAttachments.TOXICITY.get(), new ToxicityData(49.0, 0));
        ToxicityEffects.process(player, level, 20);
        check(helper, player.getMaxHealth() == base, "stage 1 must not change max health, got " + player.getMaxHealth());
        check(helper, player.hasEffect(MobEffects.WEAKNESS), "stage 1 should apply weakness");
        player.setData(SFAttachments.TOXICITY.get(), new ToxicityData(50.0, 0));
        ToxicityEffects.process(player, level, 20);
        check(helper, player.getMaxHealth() == base - 4.0, "stage 2 should cut max health by 4, got " + player.getMaxHealth());
        ToxicityEffects.process(player, level, 40);
        check(helper, player.getMaxHealth() == base - 4.0, "modifier must not stack, got " + player.getMaxHealth());
        player.setData(SFAttachments.TOXICITY.get(), new ToxicityData(10.0, 0));
        ToxicityEffects.process(player, level, 60);
        check(helper, player.getMaxHealth() == base, "max health should return below stage 2, got " + player.getMaxHealth());
        helper.succeed();
    }

    private static void stage4DamagesOnPulse(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        float before = player.getHealth();
        ToxicityEffects.applyStageEffects(player, level, 4, false);
        check(helper, player.getHealth() == before, "no damage between pulses, got " + player.getHealth());
        ToxicityEffects.applyStageEffects(player, level, 3, true);
        check(helper, player.getHealth() == before, "stage 3 must not damage, got " + player.getHealth());
        ToxicityEffects.applyStageEffects(player, level, 4, true);
        check(helper, player.getHealth() < before, "stage 4 pulse should damage, health " + player.getHealth());
        helper.succeed();
    }

    /** Mock players cannot respawn, so this calls the same copyAttachmentsFrom that NeoForge's clone handler uses. */
    private static void toxicitySurvivesDeath(GameTestHelper helper) {
        Player original = helper.makeMockPlayer(GameType.SURVIVAL);
        original.setData(SFAttachments.TOXICITY.get(), new ToxicityData(63.5, 1200));
        Player respawned = helper.makeMockPlayer(GameType.SURVIVAL);
        check(helper, toxicity(respawned) == 0.0, "fresh player should start clean");
        respawned.copyAttachmentsFrom(original, true);
        var data = respawned.getData(SFAttachments.TOXICITY.get());
        check(helper, data.value() == 63.5 && data.chlorophyllTicks() == 1200, "toxicity lost on death copy: " + data);
        helper.succeed();
    }

    private static void remedyFloorsWhileImplanted(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ReactorResolver.setImplant(player, reactor(SFItems.ARC_REACTOR_MK2.get(), ReactorTier.T2_PALLADIUM, 24000));
        player.setData(SFAttachments.TOXICITY.get(), new ToxicityData(15.0, 0));
        ToxicityEffects.applyRemedy(player, 20.0, 6000);
        var data = player.getData(SFAttachments.TOXICITY.get());
        check(helper, data.value() == 10.0 && data.chlorophyllTicks() == 6000, "remedy should floor at 10, got " + data);
        ReactorResolver.removeImplant(player);
        ToxicityEffects.applyRemedy(player, 20.0, 0);
        check(helper, toxicity(player) == 0.0, "without implant remedy should reach 0, got " + toxicity(player));
        helper.succeed();
    }
}
