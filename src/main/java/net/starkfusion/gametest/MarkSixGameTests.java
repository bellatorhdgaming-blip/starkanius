package net.starkfusion.gametest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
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
import net.starkfusion.block.FabricatorBlockEntity;
import net.starkfusion.block.SFBlocks;
import net.starkfusion.component.ArcReactorData;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitBattery;
import net.starkfusion.component.SuitModules;
import net.starkfusion.component.SuitPaint;
import net.starkfusion.item.SFItems;
import net.starkfusion.logic.ReactorTier;
import net.starkfusion.logic.SuitModule;
import net.starkfusion.power.IcingTracker;
import net.starkfusion.power.ReactorResolver;
import net.starkfusion.power.SuitPowerTicker;
import net.starkfusion.recipe.FabricatingRecipe;
import net.starkfusion.recipe.FabricatorInput;

/** GameTests for Mark VI: its laser, its armor, and the upgrade from Mark III in the fabricator. */
@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class MarkSixGameTests {
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");
    private static final BlockPos FABRICATOR = new BlockPos(1, 1, 1);
    private static final Map<String, EquipmentSlot> PIECES = Map.of("helmet", EquipmentSlot.HEAD,
        "chestplate", EquipmentSlot.CHEST, "leggings", EquipmentSlot.LEGS, "boots", EquipmentSlot.FEET);

    private MarkSixGameTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(
            StarkFusion.id("mark_six"), new TestEnvironmentDefinition.AllOf(List.of()));
        TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, EMPTY_STRUCTURE, 20, 0, true);
        GameTestSupport.add(event, data, "mark_six_from_mark_three_keeps_modules", MarkSixGameTests::markSixFromMarkThreeKeepsModules);
        GameTestSupport.add(event, data, "mark_two_from_mark_one", MarkSixGameTests::markTwoFromMarkOne);
        GameTestSupport.add(event, data, "mark_six_recipes_match_the_design", MarkSixGameTests::markSixRecipesMatchTheDesign);
        GameTestSupport.add(event, data, "fresh_mark_six_has_laser", MarkSixGameTests::freshMarkSixHasLaser);
        GameTestSupport.add(event, data, "mark_six_does_not_ice", MarkSixGameTests::markSixDoesNotIce);
        GameTestSupport.add(event, data, "mark_six_armor_values", MarkSixGameTests::markSixArmorValues);
    }

    private static void check(GameTestHelper helper, boolean condition, String message) {
        helper.assertTrue(condition, message);
    }

    private static Item piece(GameTestHelper helper, String mark, String piece) {
        Identifier id = StarkFusion.id(mark + "_" + piece);
        check(helper, BuiltInRegistries.ITEM.containsKey(id), id + " is not registered");
        return BuiltInRegistries.ITEM.getValue(id);
    }

    private static ItemStack fabricate(GameTestHelper helper, ItemStack markThree) {
        helper.setBlock(FABRICATOR, SFBlocks.FABRICATOR.get());
        FabricatorBlockEntity fabricator = helper.getBlockEntity(FABRICATOR, FabricatorBlockEntity.class);
        fabricator.clearContent();
        fabricator.setItem(0, markThree);
        fabricator.setItem(1, new ItemStack(Items.DIAMOND, 2));
        fabricator.setItem(2, new ItemStack(SFItems.PALLADIUM_INGOT.get(), 2));
        fabricator.setStoredEnergy(100_000);
        for (int i = 0; i < 300; i++) {
            FabricatorBlockEntity.serverTick(helper.getLevel(), helper.absolutePos(FABRICATOR),
                fabricator.getBlockState(), fabricator);
        }
        check(helper, fabricator.storedEnergy() == 40_000, "60 000 FE spent in 300 ticks, buffer is " + fabricator.storedEnergy());
        return fabricator.getItem(FabricatorBlockEntity.OUTPUT_SLOT);
    }

    /** An untouched Mark III gives a Mark VI as it leaves the factory. Modules the owner chose follow along. */
    private static void markSixFromMarkThreeKeepsModules(GameTestHelper helper) {
        ItemStack untouched = new ItemStack(piece(helper, "mark_3", "chestplate"));
        ItemStack result = fabricate(helper, untouched.copy());
        check(helper, result.is(piece(helper, "mark_6", "chestplate")), "should give a Mark VI chestplate, got " + result);
        checkModules(helper, result, SuitModule.REPULSOR, SuitModule.UNIBEAM, SuitModule.LASER);

        // A mounted reactor, a charge and new paint do not make the modules chosen.
        ItemStack used = untouched.copy();
        ArcReactorData worn = new ArcReactorData(ReactorTier.T2_PALLADIUM, 77);
        SuitBattery charge = new SuitBattery(5_000L, 300L);
        SuitPaint paint = new SuitPaint(OptionalInt.of(0x3C44AA), OptionalInt.empty(), OptionalInt.of(0x80C71F));
        used.set(SFDataComponents.ARC_REACTOR.get(), worn);
        used.set(SFDataComponents.SUIT_BATTERY.get(), charge);
        used.set(SFDataComponents.SUIT_PAINT.get(), paint);
        ItemStack usedResult = fabricate(helper, used);
        checkModules(helper, usedResult, SuitModule.REPULSOR, SuitModule.UNIBEAM, SuitModule.LASER);
        check(helper, worn.equals(usedResult.get(SFDataComponents.ARC_REACTOR.get()))
            && charge.equals(usedResult.get(SFDataComponents.SUIT_BATTERY.get()))
            && paint.equals(usedResult.get(SFDataComponents.SUIT_PAINT.get())), "reactor, charge and paint follow along");

        ItemStack changed = untouched.copy();
        SuitModules chosen = new SuitModules(List.of(SuitModule.FLAMETHROWER));
        ArcReactorData reactor = new ArcReactorData(ReactorTier.T2_PALLADIUM, 1_234);
        changed.set(SFDataComponents.SUIT_MODULES.get(), chosen);
        changed.set(SFDataComponents.ARC_REACTOR.get(), reactor);
        ItemStack upgraded = fabricate(helper, changed);
        check(helper, chosen.equals(upgraded.get(SFDataComponents.SUIT_MODULES.get())), "chosen modules follow along too");
        check(helper, reactor.equals(upgraded.get(SFDataComponents.ARC_REACTOR.get())), "and the reactor");

        ItemStack helmet = fabricate(helper, new ItemStack(piece(helper, "mark_3", "helmet")));
        check(helper, helmet.is(piece(helper, "mark_6", "helmet")) && !helmet.has(SFDataComponents.SUIT_MODULES.get()),
            "a helmet has no modules to inherit, got " + helmet);

        // A chestplate the owner emptied stays empty.
        ItemStack emptied = untouched.copy();
        emptied.set(SFDataComponents.SUIT_MODULES.get(), SuitModules.EMPTY);
        checkModules(helper, fabricate(helper, emptied));
        helper.succeed();
    }

    private static void markTwoFromMarkOne(GameTestHelper helper) {
        FabricatingRecipe toMarkTwo = recipe(helper, "mark_2_chestplate");
        ItemStack markOne = new ItemStack(piece(helper, "mark_1", "chestplate"));
        checkModules(helper, toMarkTwo(toMarkTwo, markOne), SuitModule.REPULSOR, SuitModule.UNIBEAM);

        markOne.set(SFDataComponents.SUIT_MODULES.get(), new SuitModules(List.of(SuitModule.ARMOR_PLATING)));
        ItemStack markTwo = toMarkTwo(toMarkTwo, markOne);
        checkModules(helper, markTwo, SuitModule.ARMOR_PLATING);
        check(helper, markTwo.get(SFDataComponents.MODULE_CAPACITY.get()) == 5, "but the capacity is Mark II's");
        helper.succeed();
    }

    private static ItemStack toMarkTwo(FabricatingRecipe recipe, ItemStack markOne) {
        List<ItemStack> slots = new ArrayList<>(Collections.nCopies(FabricatorInput.SLOTS, ItemStack.EMPTY));
        slots.set(0, markOne);
        slots.set(1, new ItemStack(SFItems.PALLADIUM_INGOT.get(), 4));
        return recipe.assemble(new FabricatorInput(slots));
    }

    private static void checkModules(GameTestHelper helper, ItemStack chest, SuitModule... expected) {
        SuitModules modules = chest.get(SFDataComponents.SUIT_MODULES.get());
        check(helper, new SuitModules(List.of(expected)).equals(modules), chest + " should have " + List.of(expected) + ", got " + modules);
    }

    private static FabricatingRecipe recipe(GameTestHelper helper, String name) {
        var holder = helper.getLevel().getServer().getRecipeManager()
            .byKey(ResourceKey.create(Registries.RECIPE, StarkFusion.id("fabricating/" + name))).orElse(null);
        check(helper, holder != null && holder.value() instanceof FabricatingRecipe, "recipe fabricating/" + name + " missing");
        return (FabricatingRecipe) holder.value();
    }

    private static void markSixRecipesMatchTheDesign(GameTestHelper helper) {
        for (String piece : PIECES.keySet()) {
            FabricatingRecipe recipe = recipe(helper, "mark_6_" + piece);
            check(helper, recipe.energy() == 60_000 && recipe.time() == 300 && recipe.keepComponentsFrom().orElse(-1) == 0,
                piece + ": 60 000 FE, 300 ticks, components from the Mark III piece");
            check(helper, recipe.result().create().is(piece(helper, "mark_6", piece)), piece + " gives " + recipe.result());
            List<ItemStack> needed = List.of(new ItemStack(piece(helper, "mark_3", piece)), new ItemStack(Items.DIAMOND, 2),
                new ItemStack(SFItems.PALLADIUM_INGOT.get(), 2));
            check(helper, recipe.ingredients().size() == needed.size(), piece + " takes three ingredients");
            for (int i = 0; i < needed.size(); i++) {
                check(helper, recipe.ingredients().get(i).ingredient().test(needed.get(i))
                    && recipe.ingredients().get(i).count() == needed.get(i).getCount(), piece + " needs " + needed.get(i));
            }
        }
        helper.succeed();
    }

    private static void freshMarkSixHasLaser(GameTestHelper helper) {
        ItemStack chest = new ItemStack(piece(helper, "mark_6", "chestplate"));
        SuitModules modules = chest.get(SFDataComponents.SUIT_MODULES.get());
        check(helper, modules != null
                && modules.modules().equals(List.of(SuitModule.REPULSOR, SuitModule.UNIBEAM, SuitModule.LASER)),
            "a fresh Mark VI has repulsor, uni-beam and laser, got " + modules);
        check(helper, chest.get(SFDataComponents.MODULE_CAPACITY.get()) == 7, "module capacity 7");
        helper.succeed();
    }

    private static void markSixDoesNotIce(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack reactor = new ItemStack(SFItems.ARC_REACTOR_MK2.get());
        reactor.set(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(ReactorTier.T2_PALLADIUM, 0));
        ReactorResolver.setImplant(player, reactor);
        PIECES.forEach((name, slot) -> player.setItemSlot(slot, new ItemStack(piece(helper, "mark_6", name))));
        player.getItemBySlot(EquipmentSlot.CHEST).set(SFDataComponents.SUIT_BATTERY.get(), new SuitBattery(300_000L, 8_000L));
        player.setPos(player.getX(), 250.0, player.getZ());
        for (int i = 0; i < 300; i++) {
            IcingTracker.tick(player, true);
        }
        check(helper, !IcingTracker.isIced(player), "Mark VI never ices");
        check(helper, SuitPowerTicker.canFly(player), "Mark VI keeps flying at altitude");
        helper.succeed();
    }

    private static void markSixArmorValues(GameTestHelper helper) {
        Map<String, Double> armor = Map.of("helmet", 3.0, "chestplate", 8.0, "leggings", 6.0, "boots", 3.0);
        PIECES.forEach((name, slot) -> {
            var modifiers = new ItemStack(piece(helper, "mark_6", name)).getAttributeModifiers();
            double defense = modifiers.compute(Attributes.ARMOR, 0.0, slot);
            double toughness = modifiers.compute(Attributes.ARMOR_TOUGHNESS, 0.0, slot);
            check(helper, defense == armor.get(name) && toughness == 2.5, name + " has armor " + defense + ", toughness " + toughness);
        });
        helper.succeed();
    }
}
