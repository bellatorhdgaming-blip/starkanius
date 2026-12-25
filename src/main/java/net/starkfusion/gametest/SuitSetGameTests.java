package net.starkfusion.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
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
import net.starkfusion.item.SFItems;
import net.starkfusion.logic.ReactorTier;
import net.starkfusion.logic.SuitIcing;
import net.starkfusion.power.IcingTracker;
import net.starkfusion.power.ReactorResolver;
import net.starkfusion.power.RerouteAbility;
import net.starkfusion.power.SuitMoLangQueries;
import net.starkfusion.power.SuitPowerTicker;
import net.starkfusion.power.SuitStyles;
import net.starkfusion.recipe.FabricatingRecipe;
import net.starkfusion.recipe.FabricatorInput;
import net.starkfusion.recipe.MountReactorRecipe;
import net.threetag.palladium.component.PalladiumDataComponents;
import net.threetag.palladium.item.Openable;
import net.threetag.palladium.logic.action.Action;
import net.threetag.palladium.logic.condition.Condition;
import net.threetag.palladium.logic.context.DataContext;
import net.threetag.palladium.logic.molang.EntityContext;
import net.threetag.palladium.logic.molang.MoLangQueryRegistry;
import net.threetag.palladium.power.EntityPowerHandler;
import net.threetag.palladium.power.PowerInstance;
import net.threetag.palladium.power.PowerUtil;
import net.threetag.palladium.power.ability.Ability;
import net.threetag.palladium.power.energybar.EnergyBarInstance;
import net.threetag.palladium.registry.PalladiumRegistryKeys;
import net.threetag.palladium.util.molang.ModifyFloatFunction;

/**
 * GameTests for the Mark suit sets: Palladium grants the suit power only for the full set, Mark II ices up at
 * altitude, and "reroute everything" empties the battery. Mock players are not ticked by the level, so the tests fire
 * the equipment-change event and tick Palladium's power handler themselves, as a real player tick would.
 */
@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class SuitSetGameTests {
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final String[] PIECES = {"helmet", "chestplate", "leggings", "boots"};

    private SuitSetGameTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(
            StarkFusion.id("suit_set"), new TestEnvironmentDefinition.AllOf(List.of()));
        TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, EMPTY_STRUCTURE, 20, 0, true);
        GameTestSupport.add(event, data, "full_mark2_grants_power", SuitSetGameTests::fullMark2GrantsPower);
        GameTestSupport.add(event, data, "every_mark_grants_its_power", SuitSetGameTests::everyMarkGrantsItsPower);
        GameTestSupport.add(event, data, "partial_set_grants_nothing", SuitSetGameTests::partialSetGrantsNothing);
        GameTestSupport.add(event, data, "mark_chestplates_carry_a_battery", SuitSetGameTests::markChestplatesCarryABattery);
        GameTestSupport.add(event, data, "mark2_ices_above_y200", SuitSetGameTests::mark2IcesAboveY200);
        GameTestSupport.add(event, data, "mark3_does_not_ice", SuitSetGameTests::mark3DoesNotIce);
        GameTestSupport.add(event, data, "reroute_empties_battery", SuitSetGameTests::rerouteEmptiesBattery);
        GameTestSupport.add(event, data, "mount_recipe_matches_mark2_chestplate", SuitSetGameTests::mountRecipeMatchesMark2Chestplate);
        GameTestSupport.add(event, data, "mark1_slows_wearer", SuitSetGameTests::mark1SlowsWearer);
        GameTestSupport.add(event, data, "mark2_flight_follows_battery", SuitSetGameTests::mark2FlightFollowsBattery);
        GameTestSupport.add(event, data, "palladium_content_loads", SuitSetGameTests::palladiumContentLoads);
        GameTestSupport.add(event, data, "suit_ability_parts_decode_and_work", SuitSetGameTests::suitAbilityPartsDecodeAndWork);
        GameTestSupport.add(event, data, "upgrade_keeps_reactor_and_battery", SuitSetGameTests::upgradeKeepsReactorAndBattery);
        GameTestSupport.add(event, data, "mark_three_helmet_opens_over_time", SuitSetGameTests::markThreeHelmetOpensOverTime);
        GameTestSupport.add(event, data, "helmet_open_query_without_a_timed_helmet", SuitSetGameTests::helmetOpenQueryWithoutATimedHelmet);
        GameTestSupport.add(event, data, "mark_three_mask_ends_on_top_of_the_helmet", SuitSetGameTests::markThreeMaskEndsOnTopOfTheHelmet);
        GameTestSupport.add(event, data, "every_plate_rests_where_the_model_has_it", SuitSetGameTests::everyPlateRestsWhereTheModelHasIt);
        GameTestSupport.add(event, data, "render_layers_name_real_skin_parts", SuitSetGameTests::renderLayersNameRealSkinParts);
    }

    private static void check(GameTestHelper helper, boolean condition, String message) {
        helper.assertTrue(condition, message);
    }

    /** A suit piece registered by Palladium from {@code addon/stark_fusion/suit_set/<mark>.json}. */
    private static Item piece(GameTestHelper helper, String mark, String piece) {
        Identifier id = StarkFusion.id(mark + "_" + piece);
        Item item = BuiltInRegistries.ITEM.getValue(id);
        check(helper, item != Items.AIR, "suit piece " + id + " is not registered");
        return item;
    }

    /** Puts the pieces on and tells Palladium about it, the way a ticking player would. */
    private static void equip(Player player, EquipmentSlot slot, ItemStack stack) {
        ItemStack before = player.getItemBySlot(slot);
        player.setItemSlot(slot, stack);
        NeoForge.EVENT_BUS.post(new LivingEquipmentChangeEvent(player, slot, before, stack));
    }

    private static void wearSet(GameTestHelper helper, Player player, String mark) {
        for (int i = 0; i < ARMOR.length; i++) {
            equip(player, ARMOR[i], new ItemStack(piece(helper, mark, PIECES[i])));
        }
        GameTestSupport.finishSuitUp(player);
    }

    private static boolean hasPower(Player player, String mark) {
        EntityPowerHandler handler = PowerUtil.getPowerHandler(player);
        handler.tick();
        return handler.hasPower(StarkFusion.id("suit/" + mark));
    }

    private static ItemStack reactor(Item item, ReactorTier tier) {
        ItemStack stack = new ItemStack(item);
        stack.set(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(tier, 0));
        return stack;
    }

    private static void fullMark2GrantsPower(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        wearSet(helper, player, "mark_2");
        check(helper, hasPower(player, "mark_2"), "full Mark II set should grant stark_fusion:suit/mark_2");
        check(helper, !hasPower(player, "mark_3"), "Mark II must not grant the Mark III power");

        equip(player, EquipmentSlot.FEET, ItemStack.EMPTY);
        check(helper, !hasPower(player, "mark_2"), "taking off the boots should remove the power");
        helper.succeed();
    }

    private static void everyMarkGrantsItsPower(GameTestHelper helper) {
        for (String mark : SuitStyles.MARKS) {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            wearSet(helper, player, mark);
            check(helper, hasPower(player, mark), "full " + mark + " set should grant stark_fusion:suit/" + mark);
        }
        helper.succeed();
    }

    private static void partialSetGrantsNothing(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        equip(player, EquipmentSlot.HEAD, new ItemStack(piece(helper, "mark_2", "helmet")));
        equip(player, EquipmentSlot.CHEST, new ItemStack(piece(helper, "mark_2", "chestplate")));
        equip(player, EquipmentSlot.LEGS, new ItemStack(piece(helper, "mark_2", "leggings")));
        equip(player, EquipmentSlot.FEET, new ItemStack(piece(helper, "mark_3", "boots")));
        check(helper, !hasPower(player, "mark_2") && !hasPower(player, "mark_3"), "mixed set must grant no suit power");
        helper.succeed();
    }

    private static void markChestplatesCarryABattery(GameTestHelper helper) {
        for (String mark : SuitStyles.MARKS) {
            ItemStack chest = new ItemStack(piece(helper, mark, "chestplate"));
            check(helper, SuitBattery.EMPTY.equals(chest.get(SFDataComponents.SUIT_BATTERY.get())),
                mark + " chestplate should start with an empty suit battery, got " + chest.get(SFDataComponents.SUIT_BATTERY.get()));
            check(helper, chest.is(MountReactorRecipe.REACTOR_MOUNTABLE), mark + " chestplate should be reactor-mountable");
        }
        helper.succeed();
    }

    private static Player poweredMark(GameTestHelper helper, String mark) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ReactorResolver.setImplant(player, reactor(SFItems.ARC_REACTOR_MK2.get(), ReactorTier.T2_PALLADIUM));
        wearSet(helper, player, mark);
        player.getItemBySlot(EquipmentSlot.CHEST).set(SFDataComponents.SUIT_BATTERY.get(), new SuitBattery(300_000L, 8_000L));
        return player;
    }

    private static void flyAt(Player player, double y, int ticks) {
        player.setPos(player.getX(), y, player.getZ());
        for (int i = 0; i < ticks; i++) {
            IcingTracker.tick(player, true);
        }
    }

    private static void mark2IcesAboveY200(GameTestHelper helper) {
        Player player = poweredMark(helper, "mark_2");
        flyAt(player, 210.0, 99);
        check(helper, !IcingTracker.isIced(player) && SuitPowerTicker.canFly(player), "99 ticks above y=200 is not yet iced");
        flyAt(player, 210.0, 1);
        check(helper, IcingTracker.isIced(player), "Mark II should ice after 100 ticks above y=200");
        check(helper, !SuitPowerTicker.canFly(player), "an iced Mark II must not fly");

        flyAt(player, 185.0, 20);
        check(helper, !SuitPowerTicker.canFly(player), "still iced between y=180 and y=200");
        flyAt(player, 179.0, 1);
        check(helper, !IcingTracker.isIced(player) && SuitPowerTicker.canFly(player), "below y=180 the suit thaws and may fly again");
        helper.succeed();
    }

    private static void mark3DoesNotIce(GameTestHelper helper) {
        Player player = poweredMark(helper, "mark_3");
        flyAt(player, 250.0, 300);
        check(helper, !IcingTracker.isIced(player), "the gold-titanium Mark III never ices");
        check(helper, SuitPowerTicker.canFly(player), "Mark III keeps flying at altitude");
        helper.succeed();
    }

    private static void rerouteEmptiesBattery(GameTestHelper helper) {
        Player player = poweredMark(helper, "mark_2");
        float damage = RerouteAbility.reroute(player);
        check(helper, damage == 30.0F, "300 000 FE should give 30 damage, got " + damage);
        SuitBattery after = player.getItemBySlot(EquipmentSlot.CHEST).get(SFDataComponents.SUIT_BATTERY.get());
        check(helper, after.equals(new SuitBattery(0L, 8_000L)), "reroute empties stored power but keeps the reserve, got " + after);

        player.getItemBySlot(EquipmentSlot.CHEST).set(SFDataComponents.SUIT_BATTERY.get(), new SuitBattery(99_999L, 8_000L));
        check(helper, RerouteAbility.reroute(player) == 0.0F, "under 25 % of T2 capacity must not fire");
        check(helper, player.getItemBySlot(EquipmentSlot.CHEST).get(SFDataComponents.SUIT_BATTERY.get())
            .equals(new SuitBattery(99_999L, 8_000L)), "a refused reroute keeps the battery");
        helper.succeed();
    }

    private static void mountRecipeMatchesMark2Chestplate(GameTestHelper helper) {
        ItemStack chest = new ItemStack(piece(helper, "mark_2", "chestplate"));
        CraftingInput input = CraftingInput.of(2, 1, List.of(chest, reactor(SFItems.ARC_REACTOR_MK2.get(), ReactorTier.T2_PALLADIUM)));
        MountReactorRecipe recipe = new MountReactorRecipe();
        check(helper, recipe.matches(input, helper.getLevel()), "Mark II chestplate + arc_reactor_mk2 should match");
        ItemStack result = recipe.assemble(input);
        check(helper, result.has(SFDataComponents.ARC_REACTOR.get()) && result.has(SFDataComponents.SUIT_BATTERY.get()),
            "mounted Mark II chestplate should hold both reactor and battery");
        helper.succeed();
    }

    private static PowerInstance power(Player player, String mark) {
        EntityPowerHandler handler = PowerUtil.getPowerHandler(player);
        handler.tick();
        return handler.getPowerInstance(StarkFusion.id("suit/" + mark));
    }

    private static void mark1SlowsWearer(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        wearSet(helper, player, "mark_1");
        power(player, "mark_1");
        power(player, "mark_1");
        // Palladium suffixes the JSON id with the power and ability key.
        AttributeModifier modifier = player.getAttribute(Attributes.MOVEMENT_SPEED)
            .getModifier(StarkFusion.id("mark_1_weight/stark_fusion/suit/mark_1/heavy_suit"));
        check(helper, modifier != null && modifier.amount() == -0.15
                && modifier.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL,
            "full Mark I should cost 15 % speed, got " + modifier);
        helper.succeed();
    }

    /** Palladium's own unlock logic, fed by can_fly and on_backup_power: powered flight or the backup glide, never both. */
    private static void mark2FlightFollowsBattery(GameTestHelper helper) {
        Player player = poweredMark(helper, "mark_2");
        PowerInstance power = power(player, "mark_2");
        power.tick(false);
        check(helper, power.getAbilities().get("flight").isUnlocked() && !power.getAbilities().get("backup_glide").isUnlocked(),
            "a charged Mark II should have powered flight, not the glide");
        EnergyBarInstance bar = power.getEnergyBars().get("suit_power");
        check(helper, bar.get() == 308_000 && bar.getMax() == (int) ReactorTier.T2_PALLADIUM.capacity(),
            "energy bar should show stored + reserve of a T2 capacity, got " + bar.get() + "/" + bar.getMax());

        player.getItemBySlot(EquipmentSlot.CHEST).set(SFDataComponents.SUIT_BATTERY.get(), new SuitBattery(0L, 8_000L));
        power.tick(false);
        check(helper, !power.getAbilities().get("flight").isUnlocked() && power.getAbilities().get("backup_glide").isUnlocked(),
            "on the reserve only the backup glide is left");

        player.getItemBySlot(EquipmentSlot.CHEST).set(SFDataComponents.SUIT_BATTERY.get(), new SuitBattery(300_000L, 8_000L));
        IcingTracker.set(player, new SuitIcing(0, true));
        power.tick(false);
        check(helper, !power.getAbilities().get("flight").isUnlocked() && !power.getAbilities().get("backup_glide").isUnlocked(),
            "an iced Mark II has no flight at all");
        helper.succeed();
    }

    private static void palladiumContentLoads(GameTestHelper helper) {
        for (String recipe : List.of("fabricating/mark_1_chestplate", "fabricating/mark_2_chestplate", "fabricating/mark_3_chestplate",
            "fabricating/mark_5_case", "fabricating/mark_6_chestplate", "arc_reactor_mk1", "fabricating/arc_reactor_mk2", "fabricator", "palladium_core", "charging_bench", "palladium_ingot_from_smelting_palladium_ore", "palladium_nugget")) {
            check(helper, helper.getLevel().getServer().getRecipeManager()
                    .byKey(ResourceKey.create(Registries.RECIPE, StarkFusion.id(recipe))).isPresent(),
                "recipe stark_fusion:" + recipe + " did not load");
        }
        check(helper, helper.getLevel().registryAccess().lookupOrThrow(Registries.PLACED_FEATURE)
            .get(ResourceKey.create(Registries.PLACED_FEATURE, StarkFusion.id("ore_palladium"))).isPresent(), "palladium ore feature");
        check(helper, helper.getLevel().registryAccess().lookupOrThrow(PalladiumRegistryKeys.FLIGHT_TYPE)
            .get(ResourceKey.create(PalladiumRegistryKeys.FLIGHT_TYPE, StarkFusion.id("backup_glide"))).isPresent(), "backup glide flight type");
        helper.succeed();
    }

    private static <T> T decode(GameTestHelper helper, Codec<T> codec, String json) {
        return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(json))
            .getOrThrow(error -> helper.assertionException(Component.literal("could not decode " + json + ": " + error)));
    }

    private static SuitBattery battery(Player player) {
        return player.getItemBySlot(EquipmentSlot.CHEST).get(SFDataComponents.SUIT_BATTERY.get());
    }

    /** The pieces the suit JSON builds abilities from, decoded through Palladium's codecs and run on a T2 Mark II. */
    private static void suitAbilityPartsDecodeAndWork(GameTestHelper helper) {
        Player player = poweredMark(helper, "mark_2");
        DataContext context = DataContext.forEntity(player);

        Condition repulsorReady = decode(helper, Condition.CODEC, "{\"type\":\"stark_fusion:has_suit_power\",\"amount\":2000}");
        Condition rerouteReady = decode(helper, Condition.CODEC, "{\"type\":\"stark_fusion:has_suit_power\",\"percent\":25}");
        check(helper, repulsorReady.test(context) && rerouteReady.test(context), "300 000 FE stored covers both");

        Action drain = decode(helper, Action.CODEC, "{\"type\":\"stark_fusion:drain_suit_power\",\"amount\":2000}");
        check(helper, drain.run(context), "drain should succeed with power stored");
        check(helper, battery(player).equals(new SuitBattery(298_000L, 8_000L)), "drain takes 2000 from stored, got " + battery(player));

        player.getItemBySlot(EquipmentSlot.CHEST).set(SFDataComponents.SUIT_BATTERY.get(), new SuitBattery(1_500L, 8_000L));
        check(helper, !repulsorReady.test(context), "1 500 FE is not enough for a repulsor");
        check(helper, !rerouteReady.test(context), "1 500 FE is under 25 % of T2");
        check(helper, !drain.run(context) && battery(player).equals(new SuitBattery(1_500L, 8_000L)),
            "a drain the battery cannot pay changes nothing and never touches the reserve");

        Action launch = decode(helper, Action.CODEC, "{\"type\":\"stark_fusion:launch\",\"velocity\":1.2}");
        double before = player.getDeltaMovement().y;
        check(helper, launch.run(context) && player.getDeltaMovement().y > before + 1.1, "launch should kick the wearer up");

        check(helper, decode(helper, Ability.CODEC, "{\"type\":\"stark_fusion:reroute_power\"}") instanceof RerouteAbility,
            "reroute_power ability id");
        helper.succeed();
    }

    /** Fabricates {@code recipe} from a 3x3 input with {@code base} in the middle and four {@code material} items in a corner slot. */
    private static ItemStack upgrade(GameTestHelper helper, String recipe, ItemStack base, Item material) {
        RecipeHolder<?> holder = helper.getLevel().getServer().getRecipeManager()
            .byKey(ResourceKey.create(Registries.RECIPE, StarkFusion.id("fabricating/" + recipe))).orElse(null);
        check(helper, holder != null && holder.value() instanceof FabricatingRecipe, "recipe stark_fusion:fabricating/" + recipe + " missing");
        FabricatingRecipe fabricating = (FabricatingRecipe) holder.value();
        List<ItemStack> slots = new ArrayList<>(Collections.nCopies(FabricatorInput.SLOTS, ItemStack.EMPTY));
        slots.set(0, new ItemStack(material, 4));
        slots.set(4, base);
        FabricatorInput input = new FabricatorInput(slots);
        check(helper, fabricating.matches(input, helper.getLevel()), recipe + " should match its input");
        return fabricating.assemble(input);
    }

    private static void upgradeKeepsReactorAndBattery(GameTestHelper helper) {
        ArcReactorData reactor = new ArcReactorData(ReactorTier.T2_PALLADIUM, 1_234);
        SuitBattery charge = new SuitBattery(250_000L, 8_000L);
        ItemStack mark1 = new ItemStack(piece(helper, "mark_1", "chestplate"));
        mark1.set(SFDataComponents.ARC_REACTOR.get(), reactor);
        mark1.set(SFDataComponents.SUIT_BATTERY.get(), charge);

        ItemStack mark2 = upgrade(helper, "mark_2_chestplate", mark1, SFItems.PALLADIUM_INGOT.get());
        check(helper, mark2.is(piece(helper, "mark_2", "chestplate")), "Mark I chestplate + palladium should give Mark II, got " + mark2);
        check(helper, reactor.equals(mark2.get(SFDataComponents.ARC_REACTOR.get())), "mounted reactor must survive the upgrade, got "
            + mark2.get(SFDataComponents.ARC_REACTOR.get()));
        check(helper, charge.equals(mark2.get(SFDataComponents.SUIT_BATTERY.get())), "battery charge must survive the upgrade, got "
            + mark2.get(SFDataComponents.SUIT_BATTERY.get()));

        ItemStack mark3 = upgrade(helper, "mark_3_chestplate", mark2, Items.GOLD_INGOT);
        check(helper, mark3.is(piece(helper, "mark_3", "chestplate"))
                && reactor.equals(mark3.get(SFDataComponents.ARC_REACTOR.get()))
                && charge.equals(mark3.get(SFDataComponents.SUIT_BATTERY.get())),
            "Mark II -> III keeps reactor and battery too, got " + mark3);

        ItemStack plain = upgrade(helper, "mark_2_chestplate", new ItemStack(piece(helper, "mark_1", "chestplate")),
            SFItems.PALLADIUM_INGOT.get());
        check(helper, !plain.has(SFDataComponents.ARC_REACTOR.get()) && SuitBattery.EMPTY.equals(plain.get(SFDataComponents.SUIT_BATTERY.get())),
            "an empty Mark I gives a plain Mark II, got " + plain);
        helper.succeed();
    }

    /** MoLang compiled the way Palladium compiles the {@code overrides} of a render layer. */
    private static ModifyFloatFunction override(Entity entity, String molang) {
        EntityContext context = () -> entity;
        return MoLangQueryRegistry.compile(MoLangQueryRegistry.create(context), molang, ModifyFloatFunction.class);
    }

    private static ModifyFloatFunction helmetOpenQuery(Entity entity) {
        return override(entity, "stark_fusion.helmet_open()");
    }

    private static void checkOpen(GameTestHelper helper, ModifyFloatFunction query, float expected, String when) {
        float actual = query.modify(0.0F);
        check(helper, Math.abs(actual - expected) < 1.0E-4F, "helmet_open " + when + " should be " + expected + ", got " + actual);
    }

    /** Opens for four of eight ticks, turns around, and must close from there instead of jumping or stopping half open. */
    private static void markThreeHelmetOpensOverTime(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack helmet = new ItemStack(piece(helper, "mark_3", "helmet"));
        equip(player, EquipmentSlot.HEAD, helmet);
        Openable openable = helmet.get(PalladiumDataComponents.Items.OPENABLE.get());
        check(helper, openable != null && SuitMoLangQueries.duration(openable) == 8, "Mark III helmet should take 8 ticks to open");

        ModifyFloatFunction query = helmetOpenQuery(player);
        check(helper, !openable.isOpened(helmet), "a new helmet is closed");
        checkOpen(helper, query, 0.0F, "on a new helmet");

        openable.setOpened(player, helmet, true);
        check(helper, openable.isOpened(helmet), "setOpened(true) should open it");
        checkOpen(helper, query, 0.0F, "the tick it starts to open");
        helper.runAfterDelay(4, () -> {
            checkOpen(helper, query, 0.5F, "after 4 of 8 ticks");
            openable.setOpened(player, helmet, false);
            check(helper, !openable.isOpened(helmet), "setOpened(false) should close it");
            checkOpen(helper, query, 0.5F, "when it turns around halfway");
        });
        helper.runAfterDelay(6, () -> checkOpen(helper, query, 0.25F, "2 ticks into closing from halfway"));
        helper.runAfterDelay(9, () -> {
            checkOpen(helper, query, 0.0F, "after closing");
            openable.setOpened(player, helmet, true);
        });
        helper.runAfterDelay(18, () -> {
            checkOpen(helper, query, 1.0F, "after 9 ticks of opening");
            helper.succeed();
        });
    }

    /** Armor stands, helmets that open at once, other headgear and non-living entities all give exactly 0 or 1. */
    private static void helmetOpenQueryWithoutATimedHelmet(GameTestHelper helper) {
        ArmorStand stand = helper.spawn(EntityType.ARMOR_STAND, 0, 1, 0);
        ModifyFloatFunction query = helmetOpenQuery(stand);
        checkOpen(helper, query, 0.0F, "on a bare armor stand");
        stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        checkOpen(helper, query, 0.0F, "with an iron helmet");
        for (String mark : List.of("mark_2", "mark_3", "mark_5", "mark_6")) {
            ItemStack helmet = new ItemStack(piece(helper, mark, "helmet"));
            stand.setItemSlot(EquipmentSlot.HEAD, helmet);
            checkOpen(helper, query, 0.0F, "with a closed " + mark + " helmet on a stand");
            helmet.set(PalladiumDataComponents.Items.OPENED.get(), true);
            checkOpen(helper, query, 1.0F, "with an open " + mark + " helmet on a stand");
        }
        checkOpen(helper, helmetOpenQuery(helper.spawn(EntityType.SNOWBALL, 0, 1, 0)), 0.0F, "on an entity without equipment");
        helper.succeed();
    }

    /**
     * The mask's real {@code overrides}, given the part's own values: unchanged when closed, turned 90 degrees, lifted
     * 3.05 (model space has y down) and moved 6 back when open. The halfway values are those gen_suits.py works out.
     */
    private static void markThreeMaskEndsOnTopOfTheHelmet(GameTestHelper helper) {
        ArmorStand stand = helper.spawn(EntityType.ARMOR_STAND, 0, 1, 0);
        ItemStack helmet = new ItemStack(piece(helper, "mark_3", "helmet"));
        stand.setItemSlot(EquipmentSlot.HEAD, helmet);
        JsonObject visor = resource(helper, "/assets/stark_fusion/palladium/render_layers/suit/mark_3_helmet_primary.json")
            .getAsJsonObject("overrides").getAsJsonObject("head.visor");
        checkMask(helper, stand, visor, "closed", 0.0F, -6.0F, -4.0F);
        helmet.set(PalladiumDataComponents.Items.OPENED.get(), true);
        checkMask(helper, stand, visor, "open", -90.0F, -9.05F, 2.0F);
        helmet.set(PalladiumDataComponents.Items.OPEN_TIMER.get(), new Openable.Transition(helper.getLevel().getGameTime(), 4));
        checkMask(helper, stand, visor, "half open", -82.1563F, -9.0500F, -4.2267F);
        helper.succeed();
    }

    /** One wrong name, and Palladium skips the whole render layer: the piece is invisible. */
    private static void renderLayersNameRealSkinParts(GameTestHelper helper) {
        for (String mark : SuitStyles.MARKS) {
            for (String piece : SuitStyles.PIECES) {
                for (Identifier layer : SuitStyles.layers(mark, piece)) {
                    var parts = resource(helper, "/assets/stark_fusion/palladium/render_layers/" + layer.getPath() + ".json").get("shrink_player_parts");
                    var parsed = PlayerModelPart.CODEC.listOf().parse(JsonOps.INSTANCE, parts);
                    check(helper, parsed.isSuccess(), layer + ": " + parsed);
                }
            }
        }
        helper.succeed();
    }

    /** Palladium's own MoLang compiler takes every expression of every suit, and none of them moves a suit at rest. */
    private static void everyPlateRestsWhereTheModelHasIt(GameTestHelper helper) {
        ArmorStand stand = helper.spawn(EntityType.ARMOR_STAND, 0, 1, 0);
        for (String mark : SuitStyles.MARKS) {
            for (String piece : List.of("helmet", "chestplate", "leggings", "boots")) {
                String path = "/assets/stark_fusion/palladium/render_layers/suit/" + mark + "_" + piece + "_primary.json";
                resource(helper, path).getAsJsonObject("overrides").asMap().forEach((part, motion) ->
                    motion.getAsJsonObject().asMap().forEach((key, code) -> {
                        float rest = part.equals("head.visor") && key.equals("x_rot") ? 0.0F : 2.5F;
                        float actual = override(stand, code.getAsString()).modify(2.5F);
                        check(helper, Math.abs(actual - rest) < 1.0E-4F, mark + " " + part + " " + key + " should rest at " + rest + ", got " + actual);
                    }));
            }
        }
        helper.succeed();
    }

    private static void checkMask(GameTestHelper helper, Entity entity, JsonObject visor, String when, float xRot, float y, float z) {
        checkOverride(helper, entity, visor, when, "x_rot", 0.0F, xRot);
        checkOverride(helper, entity, visor, when, "y", -6.0F, y);
        checkOverride(helper, entity, visor, when, "z", -4.0F, z);
    }

    private static void checkOverride(GameTestHelper helper, Entity entity, JsonObject visor, String when, String key,
                                      float base, float expected) {
        float actual = override(entity, visor.get(key).getAsString()).modify(base);
        check(helper, Math.abs(actual - expected) < 1.0E-3F, when + " mask " + key + " should be " + expected + ", got " + actual);
    }

    private static JsonObject resource(GameTestHelper helper, String path) {
        try (InputStream stream = StarkFusion.class.getResourceAsStream(path)) {
            check(helper, stream != null, "missing resource " + path);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw helper.assertionException(Component.literal("could not read " + path + ": " + e));
        }
    }
}
