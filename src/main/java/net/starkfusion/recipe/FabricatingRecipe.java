package net.starkfusion.recipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.TransmuteRecipe;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitModules;
import net.starkfusion.logic.FabricatorMatcher;

/**
 * {@code stark_fusion:fabricating}: counted ingredients, a total energy cost in FE and a time in ticks. When
 * {@code keep_components_from} points at an ingredient, the result inherits that stack's component changes (mounted
 * reactor, charge, paint), the way vanilla {@code crafting_transmute} does, and always its modules, also when they are
 * the defaults of that suit. The module capacity is the result's own.
 */
public class FabricatingRecipe implements Recipe<FabricatorInput> {
    public static final MapCodec<FabricatingRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        SizedIngredient.NESTED_CODEC.listOf(1, FabricatorInput.SLOTS).fieldOf("ingredients").forGetter(r -> r.ingredients),
        ItemStackTemplate.CODEC.fieldOf("result").forGetter(r -> r.result),
        ExtraCodecs.POSITIVE_INT.fieldOf("energy").forGetter(r -> r.energy),
        ExtraCodecs.POSITIVE_INT.fieldOf("time").forGetter(r -> r.time),
        ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("keep_components_from").forGetter(r -> r.keepComponentsFrom)
    ).apply(i, FabricatingRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, FabricatingRecipe> STREAM_CODEC = StreamCodec.composite(
        SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()), r -> r.ingredients,
        ItemStackTemplate.STREAM_CODEC, r -> r.result,
        ByteBufCodecs.VAR_INT, r -> r.energy,
        ByteBufCodecs.VAR_INT, r -> r.time,
        ByteBufCodecs.optional(ByteBufCodecs.VAR_INT), r -> r.keepComponentsFrom,
        FabricatingRecipe::new);

    public static final RecipeSerializer<FabricatingRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    private final List<SizedIngredient> ingredients;
    private final ItemStackTemplate result;
    private final int energy;
    private final int time;
    private final Optional<Integer> keepComponentsFrom;

    public FabricatingRecipe(List<SizedIngredient> ingredients, ItemStackTemplate result, int energy, int time,
                             Optional<Integer> keepComponentsFrom) {
        if (keepComponentsFrom.isPresent() && keepComponentsFrom.get() >= ingredients.size()) {
            throw new IllegalArgumentException("keep_components_from " + keepComponentsFrom.get() + " is outside the ingredient list");
        }
        this.ingredients = List.copyOf(ingredients);
        this.result = result;
        this.energy = energy;
        this.time = time;
        this.keepComponentsFrom = keepComponentsFrom;
    }

    public List<SizedIngredient> ingredients() {
        return ingredients;
    }

    public ItemStackTemplate result() {
        return result;
    }

    /** Total energy in FE. */
    public int energy() {
        return energy;
    }

    /** Fabrication time in ticks. */
    public int time() {
        return time;
    }

    public Optional<Integer> keepComponentsFrom() {
        return keepComponentsFrom;
    }

    /** {@code take[slot][ingredient]}, or {@code null} when the input does not match. */
    public int[][] take(FabricatorInput input) {
        int[] counts = new int[input.size()];
        boolean[][] matches = new boolean[input.size()][ingredients.size()];
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            counts[slot] = stack.getCount();
            if (stack.isEmpty()) {
                continue;
            }
            for (int ingredient = 0; ingredient < ingredients.size(); ingredient++) {
                matches[slot][ingredient] = ingredients.get(ingredient).ingredient().test(stack);
            }
        }
        int[] needed = new int[ingredients.size()];
        for (int ingredient = 0; ingredient < needed.length; ingredient++) {
            needed[ingredient] = ingredients.get(ingredient).count();
        }
        return FabricatorMatcher.match(counts, matches, needed);
    }

    @Override
    public boolean matches(FabricatorInput input, Level level) {
        return take(input) != null;
    }

    @Override
    public ItemStack assemble(FabricatorInput input) {
        int[][] take = take(input);
        if (take != null && keepComponentsFrom.isPresent()) {
            int source = keepComponentsFrom.get();
            for (int slot = 0; slot < take.length; slot++) {
                if (take[slot][source] > 0) {
                    ItemStack original = input.getItem(slot);
                    ItemStack made = TransmuteRecipe.createWithOriginalComponents(result, original);
                    // Only changes are copied above, so an untouched suit would swap its own modules for the new defaults.
                    SuitModules modules = original.get(SFDataComponents.SUIT_MODULES.get());
                    if (modules != null) {
                        made.set(SFDataComponents.SUIT_MODULES.get(), modules);
                    }
                    return made;
                }
            }
        }
        return result.create();
    }

    @Override
    public RecipeSerializer<FabricatingRecipe> getSerializer() {
        return SERIALIZER;
    }

    @Override
    public RecipeType<FabricatingRecipe> getType() {
        return SFRecipeSerializers.FABRICATING_TYPE.get();
    }

    @Override
    public boolean showNotification() {
        return false;
    }

    @Override
    public String group() {
        return "";
    }

    /** The fabricator has no recipe book, so the recipe is not placeable. */
    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.NOT_PLACEABLE;
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.CRAFTING_MISC;
    }
}
