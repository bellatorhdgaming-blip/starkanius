package net.starkfusion.gametest;

import java.util.List;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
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
import net.starkfusion.power.ReactorSource;
import net.starkfusion.recipe.MountReactorRecipe;
import net.starkfusion.recipe.UnmountReactorRecipe;

/**
 * GameTests for implant-versus-mounted reactor resolution. In 26.1 tests are test instances in a data registry;
 * NeoForge lets mods add them from code through {@link RegisterGameTestsEvent}.
 */
@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class ReactorResolverGameTests {
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");

    private ReactorResolverGameTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(
            StarkFusion.id("reactor_resolver"), new TestEnvironmentDefinition.AllOf(List.of()));
        TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, EMPTY_STRUCTURE, 20, 0, true);
        GameTestSupport.add(event, data, "implant_wins_over_suit", ReactorResolverGameTests::implantWinsOverSuit);
        GameTestSupport.add(event, data, "suit_used_without_implant", ReactorResolverGameTests::suitUsedWithoutImplant);
        GameTestSupport.add(event, data, "none_without_either", ReactorResolverGameTests::noneWithoutEither);
        GameTestSupport.add(event, data, "implant_survives_death", ReactorResolverGameTests::implantSurvivesDeath);
        GameTestSupport.add(event, data, "remove_implant_returns_item", ReactorResolverGameTests::removeImplantReturnsItem);
        GameTestSupport.add(event, data, "mount_recipe_adds_component", ReactorResolverGameTests::mountRecipeAddsComponent);
        GameTestSupport.add(event, data, "unmount_recipe_returns_reactor", ReactorResolverGameTests::unmountRecipeReturnsReactor);
        GameTestSupport.add(event, data, "arc_reactor_codecs_reject_bad_data", ReactorResolverGameTests::arcReactorCodecsRejectBadData);
    }

    private static ItemStack reactor(Item item, ReactorTier tier, int coreTicks) {
        ItemStack stack = new ItemStack(item);
        stack.set(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(tier, coreTicks));
        return stack;
    }

    private static ItemStack chestplateWith(ReactorTier tier) {
        ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
        chest.set(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(tier, 0));
        return chest;
    }

    private static void check(GameTestHelper helper, boolean condition, String message) {
        helper.assertTrue(condition, message);
    }

    private static void implantWinsOverSuit(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ReactorResolver.setImplant(player, reactor(SFItems.ARC_REACTOR_MK1.get(), ReactorTier.T1_CAVE, 0));
        player.setItemSlot(EquipmentSlot.CHEST, chestplateWith(ReactorTier.T2_PALLADIUM));
        var resolved = ReactorResolver.resolve(player);
        check(helper, resolved.source() == ReactorSource.IMPLANT, "expected IMPLANT but got " + resolved.source());
        check(helper, resolved.data().tier() == ReactorTier.T1_CAVE, "expected T1 but got " + resolved.data().tier());
        helper.succeed();
    }

    private static void suitUsedWithoutImplant(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemSlot(EquipmentSlot.CHEST, chestplateWith(ReactorTier.T2_PALLADIUM));
        var resolved = ReactorResolver.resolve(player);
        check(helper, resolved.source() == ReactorSource.SUIT, "expected SUIT but got " + resolved.source());
        check(helper, resolved.data().tier() == ReactorTier.T2_PALLADIUM, "expected T2 but got " + resolved.data().tier());
        helper.succeed();
    }

    private static void noneWithoutEither(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        check(helper, ReactorResolver.resolve(player).source() == ReactorSource.NONE, "bare player should resolve NONE");
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        check(helper, ReactorResolver.resolve(player).source() == ReactorSource.NONE, "plain chestplate should resolve NONE");
        helper.succeed();
    }

    /**
     * Mock players cannot respawn, so this exercises the same path a respawn takes: NeoForge's PlayerEvent.Clone
     * handler calls copyAttachmentsFrom(original, wasDeath) on the new player. We call it directly.
     */
    private static void implantSurvivesDeath(GameTestHelper helper) {
        Player original = helper.makeMockPlayer(GameType.SURVIVAL);
        ReactorResolver.setImplant(original, reactor(SFItems.ARC_REACTOR_MK2.get(), ReactorTier.T2_PALLADIUM, 1234));
        Player respawned = helper.makeMockPlayer(GameType.SURVIVAL);
        check(helper, ReactorResolver.resolve(respawned).source() == ReactorSource.NONE, "fresh player should have no implant");
        respawned.copyAttachmentsFrom(original, true);
        var resolved = ReactorResolver.resolve(respawned);
        check(helper, resolved.source() == ReactorSource.IMPLANT, "implant lost on death copy");
        check(helper, resolved.data().tier() == ReactorTier.T2_PALLADIUM && resolved.data().coreTicksLeft() == 1234,
            "implant data changed on death copy: " + resolved.data());
        helper.succeed();
    }

    private static void removeImplantReturnsItem(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ReactorResolver.setImplant(player, reactor(SFItems.ARC_REACTOR_MK2.get(), ReactorTier.T2_PALLADIUM, 500));
        ItemStack removed = ReactorResolver.removeImplant(player);
        check(helper, removed.is(SFItems.ARC_REACTOR_MK2.get()), "removed stack should be the Mk II reactor");
        check(helper, removed.get(SFDataComponents.ARC_REACTOR.get()).coreTicksLeft() == 500, "core ticks should be kept");
        check(helper, ReactorResolver.resolve(player).source() == ReactorSource.NONE, "implant should be gone");
        check(helper, ReactorResolver.removeImplant(player).isEmpty(), "second removal should return empty");
        helper.succeed();
    }

    private static void mountRecipeAddsComponent(GameTestHelper helper) {
        // The reactor_mountable tag is empty until Task 8, so matching is tested through the tag-free helper.
        MountReactorRecipe recipe = new MountReactorRecipe();
        ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
        ItemStack reactor = reactor(SFItems.ARC_REACTOR_MK2.get(), ReactorTier.T2_PALLADIUM, 777);
        CraftingInput input = CraftingInput.of(2, 1, List.of(chest, reactor));
        ItemStack result = recipe.assemble(input);
        check(helper, result.is(Items.IRON_CHESTPLATE), "result should be the chestplate");
        ArcReactorData data = result.get(SFDataComponents.ARC_REACTOR.get());
        check(helper, data != null && data.tier() == ReactorTier.T2_PALLADIUM && data.coreTicksLeft() == 777,
            "chestplate should carry the reactor data, got " + data);
        check(helper, !recipe.matches(CraftingInput.of(1, 1, List.of(reactor)), helper.getLevel()), "reactor alone must not match mount");
        helper.succeed();
    }

    private static void unmountRecipeReturnsReactor(GameTestHelper helper) {
        UnmountReactorRecipe recipe = new UnmountReactorRecipe();
        ItemStack mounted = chestplateWith(ReactorTier.T1_CAVE);
        CraftingInput input = CraftingInput.of(1, 1, List.of(mounted));
        check(helper, recipe.matches(input, helper.getLevel()), "chestplate with reactor alone should match");
        ItemStack result = recipe.assemble(input);
        check(helper, result.is(Items.IRON_CHESTPLATE) && result.get(SFDataComponents.ARC_REACTOR.get()) == null,
            "result should be the chestplate without component");
        var remainders = recipe.getRemainingItems(input);
        check(helper, remainders.get(0).is(SFItems.ARC_REACTOR_MK1.get()), "remainder should be the Mk I reactor");
        check(helper, !recipe.matches(CraftingInput.of(1, 1, List.of(new ItemStack(Items.IRON_CHESTPLATE))), helper.getLevel()),
            "plain chestplate must not match unmount");
        helper.succeed();
    }

    /** Saved and network forms of reactor data round-trip, and bad data is an error result or a DecoderException, never a crash. */
    private static void arcReactorCodecsRejectBadData(GameTestHelper helper) {
        ArcReactorData data = new ArcReactorData(ReactorTier.T2_PALLADIUM, 1_234);
        String saved = ArcReactorData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow().toString();
        check(helper, saved.contains("\"t2_palladium\""), "tier should be saved in lower case, got " + saved);
        check(helper, decode("{\"tier\":\"t2_palladium\",\"core_ticks_left\":1234}").result().equals(java.util.Optional.of(data)),
            "lower-case save should decode");
        check(helper, decode("{\"tier\":\"T2_PALLADIUM\",\"core_ticks_left\":1234}").result().equals(java.util.Optional.of(data)),
            "upper-case save should still decode");
        DataResult<ArcReactorData> bogus = decode("{\"tier\":\"t9_vibranium\"}");
        check(helper, bogus.isError(), "an unknown tier must be a DataResult error, got " + bogus);

        for (ReactorTier tier : ReactorTier.values()) {
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
            ArcReactorData sent = new ArcReactorData(tier, 77);
            ArcReactorData.STREAM_CODEC.encode(buf, sent);
            check(helper, ArcReactorData.STREAM_CODEC.decode(buf).equals(sent), "stream round trip of " + tier);
        }
        check(helper, rejected(helper, ReactorTier.values().length, 0), "an unknown tier id must be rejected");
        check(helper, rejected(helper, -1, 0), "a negative tier id must be rejected");
        check(helper, rejected(helper, 1, -5), "negative core ticks must be rejected");
        helper.succeed();
    }

    private static DataResult<ArcReactorData> decode(String json) {
        return ArcReactorData.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    private static boolean rejected(GameTestHelper helper, int tierId, int coreTicks) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        buf.writeVarInt(tierId);
        buf.writeVarInt(coreTicks);
        try {
            ArcReactorData.STREAM_CODEC.decode(buf);
            return false;
        } catch (DecoderException expected) {
            return true;
        }
    }
}
