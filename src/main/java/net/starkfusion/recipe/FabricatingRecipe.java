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
import net.starkfusion.item.ArcReactorItem;
import net.starkfusion.item.SuitcaseItem;
import net.starkfusion.logic.FabricatorMatcher;
import org.jspecify.annotations.Nullable;

/**
 * {@code stark_fusion:fabricating}: counted ingredients, a total energy cost in FE and a time in ticks. When
 * {@code keep_components_from} points at an ingredient, the result inherits that stack's component changes (mounted
 * reactor, charge, paint, modules), the way vanilla {@code crafting_transmute} does. Only changes are inherited, so a
 * suit whose modules are still its Mark's defaults gives the defaults of the new Mark. The module capacity is the
 * result's own, and no recipe may lower it: inherited modules are not trimmed.
 *
 * <p>When {@code mount_reactor_from} points at an ingredient, the result is a suitcase, and the arc reactor taken for that
 * ingredient is mounted in the suit inside, with what is left of its core. {@link #result} is the plain case.
 */
public class FabricatingRecipe implements Recipe<FabricatorInput> {
    public static final MapCodec<FabricatingRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        SizedIngredient.NESTED_CODEC.listOf(1, FabricatorInput.SLOTS).fieldOf("ingredients").forGetter(r -> r.ingredients),
        ItemStackTemplate.CODEC.fieldOf("result").forGetter(r -> r.result),
        ExtraCodecs.POSITIVE_INT.fieldOf("energy").forGetter(r -> r.energy),
        ExtraCodecs.POSITIVE_INT.fieldOf("time").forGetter(r -> r.time),
        ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("keep_components_from").forGetter(r -> r.keepComponentsFrom),
        ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("mount_reactor_from").forGetter(r -> r.mountReactorFrom)
    ).apply(i, FabricatingRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, FabricatingRecipe> STREAM_CODEC = StreamCodec.composite(
        SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()), r -> r.ingredients,
        ItemStackTemplate.STREAM_CODEC, r -> r.result,
        ByteBufCodecs.VAR_INT, r -> r.energy,
        ByteBufCodecs.VAR_INT, r -> r.time,
        ByteBufCodecs.optional(ByteBufCodecs.VAR_INT), r -> r.keepComponentsFrom,
        ByteBufCodecs.optional(ByteBufCodecs.VAR_INT), r -> r.mountReactorFrom,
        FabricatingRecipe::new);

    public static final RecipeSerializer<FabricatingRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    private final List<SizedIngredient> ingredients;
    private final ItemStackTemplate result;
    private final int energy;
    private final int time;
    private final Optional<Integer> keepComponentsFrom;
    private final Optional<Integer> mountReactorFrom;

    public FabricatingRecipe(List<SizedIngredient> ingredients, ItemStackTemplate result, int energy, int time,
                             Optional<Integer> keepComponentsFrom, Optional<Integer> mountReactorFrom) {
        checkIngredient("keep_components_from", keepComponentsFrom, ingredients);
        checkIngredient("mount_reactor_from", mountReactorFrom, ingredients);
        this.ingredients = List.copyOf(ingredients);
        this.result = result;
        this.energy = energy;
        this.time = time;
        this.keepComponentsFrom = keepComponentsFrom;
        this.mountReactorFrom = mountReactorFrom;
    }

    private static void checkIngredient(String field, Optional<Integer> index, List<SizedIngredient> ingredients) {
        if (index.isPresent() && index.get() >= ingredients.size()) {
            throw new IllegalArgumentException(field + " " + index.get() + " is outside the ingredient list");
        }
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
        ItemStack kept = taken(input, take, keepComponentsFrom);
        ItemStack made = kept.isEmpty() ? result.create() : TransmuteRecipe.createWithOriginalComponents(result, kept);
        ItemStack reactor = taken(input, take, mountReactorFrom);
        if (!reactor.isEmpty()) {
            SuitcaseItem.packNewSuit(made, ArcReactorItem.dataOf(reactor));
        }
        return made;
    }

    /** The first stack that something is taken from for this ingredient. */
    private static ItemStack taken(FabricatorInput input, int @Nullable [][] take, Optional<Integer> ingredient) {
        if (take != null && ingredient.isPresent()) {
            for (int slot = 0; slot < take.length; slot++) {
                if (take[slot][ingredient.get()] > 0) {
                    return input.getItem(slot);
                }
            }
        }
        return ItemStack.EMPTY;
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
