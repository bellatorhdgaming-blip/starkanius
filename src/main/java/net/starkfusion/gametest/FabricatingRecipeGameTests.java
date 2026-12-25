package net.starkfusion.gametest;

import java.util.ArrayList;
import java.util.List;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.starkfusion.StarkFusion;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.logic.ModuleBudget;
import net.starkfusion.recipe.FabricatingRecipe;
import net.starkfusion.recipe.FabricatorInput;

/** GameTests for the fabricating recipe type: JSON decoding and matching/assembly with a recipe decoded from JSON. */
@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class FabricatingRecipeGameTests {
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");
    private static final String JSON = """
        {"type":"stark_fusion:fabricating",
         "ingredients":[{"ingredient":"minecraft:diamond_chestplate","count":1},{"ingredient":"minecraft:gold_ingot","count":4}],
         "keep_components_from":0, "energy":30000, "time":200,
         "result":{"id":"minecraft:netherite_chestplate"}}""";

    private FabricatingRecipeGameTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(
            StarkFusion.id("fabricating_recipe"), new TestEnvironmentDefinition.AllOf(List.of()));
        TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, EMPTY_STRUCTURE, 20, 0, true);
        GameTestSupport.add(event, data, "fabricating_json_decodes", FabricatingRecipeGameTests::jsonDecodes);
        GameTestSupport.add(event, data, "fabricating_assembles_with_components", FabricatingRecipeGameTests::assemblesWithComponents);
        GameTestSupport.add(event, data, "upgrades_never_shrink_the_module_budget", FabricatingRecipeGameTests::upgradesNeverShrinkTheModuleBudget);
    }

    private static FabricatingRecipe decode(GameTestHelper helper) {
        RegistryOps<JsonElement> ops = helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        JsonElement json = JsonParser.parseString(JSON);
        return FabricatingRecipe.MAP_CODEC.codec().parse(ops, json).getOrThrow(message -> new IllegalStateException("decode failed: " + message));
    }

    private static void jsonDecodes(GameTestHelper helper) {
        FabricatingRecipe recipe = decode(helper);
        helper.assertTrue(recipe.ingredients().size() == 2, "should have two ingredients");
        helper.assertTrue(recipe.ingredients().get(0).count() == 1, "first ingredient count should be 1");
        helper.assertTrue(recipe.ingredients().get(1).count() == 4, "second ingredient count should be 4");
        helper.assertTrue(recipe.energy() == 30000, "energy should be 30000 but is " + recipe.energy());
        helper.assertTrue(recipe.time() == 200, "time should be 200 but is " + recipe.time());
        helper.assertTrue(recipe.keepComponentsFrom().orElse(-1) == 0, "keep_components_from should be 0");
        helper.assertTrue(recipe.result().create().is(Items.NETHERITE_CHESTPLATE), "result should be a netherite chestplate");
        helper.succeed();
    }

    private static void assemblesWithComponents(GameTestHelper helper) {
        FabricatingRecipe recipe = decode(helper);
        ItemStack chestplate = new ItemStack(Items.DIAMOND_CHESTPLATE);
        chestplate.set(DataComponents.CUSTOM_NAME, Component.literal("Kept"));
        List<ItemStack> slots = new ArrayList<>(List.of(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY,
            ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY));
        slots.set(2, new ItemStack(Items.GOLD_INGOT, 3));
        slots.set(4, chestplate);
        slots.set(7, new ItemStack(Items.GOLD_INGOT, 1));
        FabricatorInput input = new FabricatorInput(slots);
        helper.assertTrue(recipe.matches(input, helper.getLevel()), "chestplate plus 3+1 gold should match");
        ItemStack result = recipe.assemble(input);
        helper.assertTrue(result.is(Items.NETHERITE_CHESTPLATE), "result should be a netherite chestplate");
        helper.assertTrue(result.has(DataComponents.CUSTOM_NAME), "the custom name should be inherited from ingredient 0");
        slots.set(7, new ItemStack(Items.DIRT));
        helper.assertTrue(!recipe.matches(new FabricatorInput(slots), helper.getLevel()), "an unrelated item in the grid should not match");
        helper.succeed();
    }

    /**
     * Inherited modules are neither trimmed nor refunded, so no recipe may give a chassis with less room than the one it
     * keeps the components of. Then modules that fit before always fit after.
     */
    private static void upgradesNeverShrinkTheModuleBudget(GameTestHelper helper) {
        int upgrades = 0;
        for (RecipeHolder<?> holder : helper.getLevel().getServer().getRecipeManager().getRecipes()) {
            if (!(holder.value() instanceof FabricatingRecipe recipe) || recipe.keepComponentsFrom().isEmpty()) {
                continue;
            }
            ItemStack made = recipe.result().create();
            for (Holder<Item> source : recipe.ingredients().get(recipe.keepComponentsFrom().get()).ingredient().items().toList()) {
                ItemStack old = new ItemStack(source);
                if (!old.has(SFDataComponents.SUIT_MODULES.get())) {
                    continue;
                }
                Integer before = old.get(SFDataComponents.MODULE_CAPACITY.get());
                Integer after = made.get(SFDataComponents.MODULE_CAPACITY.get());
                helper.assertTrue(before != null && after != null && after >= before,
                    holder.id() + " takes the module capacity from " + before + " to " + after);
                helper.assertTrue(made.has(SFDataComponents.SUIT_MODULES.get())
                    && ModuleBudget.used(made.get(SFDataComponents.SUIT_MODULES.get()).modules()) <= after,
                    holder.id() + " gives default modules over the budget");
                upgrades++;
            }
        }
        helper.assertTrue(upgrades >= 3, "Mark I to II, II to III and III to VI should be checked, got " + upgrades);
        helper.succeed();
    }
}
