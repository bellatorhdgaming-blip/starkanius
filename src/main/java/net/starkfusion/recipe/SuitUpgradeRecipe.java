package net.starkfusion.recipe;

import java.util.List;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.NormalCraftingRecipe;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.item.crafting.TransmuteRecipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.level.Level;

/**
 * {@code stark_fusion:suit_upgrade}: a shaped recipe that upgrades one suit piece into the next Mark and keeps the
 * component changes of the {@code base} ingredient (mounted reactor, battery charge, damage, enchantments, name), the
 * way vanilla {@code crafting_transmute} does. Transmute only takes one material, so it cannot express "Mark I piece
 * surrounded by four palladium ingots".
 */
public class SuitUpgradeRecipe extends NormalCraftingRecipe {
    public static final MapCodec<SuitUpgradeRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        Recipe.CommonInfo.MAP_CODEC.forGetter(r -> r.commonInfo),
        CraftingRecipe.CraftingBookInfo.MAP_CODEC.forGetter(r -> r.bookInfo),
        ShapedRecipePattern.MAP_CODEC.forGetter(r -> r.pattern),
        Ingredient.CODEC.fieldOf("base").forGetter(r -> r.base),
        ItemStackTemplate.CODEC.fieldOf("result").forGetter(r -> r.result)
    ).apply(i, SuitUpgradeRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, SuitUpgradeRecipe> STREAM_CODEC = StreamCodec.composite(
        Recipe.CommonInfo.STREAM_CODEC, r -> r.commonInfo,
        CraftingRecipe.CraftingBookInfo.STREAM_CODEC, r -> r.bookInfo,
        ShapedRecipePattern.STREAM_CODEC, r -> r.pattern,
        Ingredient.CONTENTS_STREAM_CODEC, r -> r.base,
        ItemStackTemplate.STREAM_CODEC, r -> r.result,
        SuitUpgradeRecipe::new);

    public static final RecipeSerializer<SuitUpgradeRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    private final ShapedRecipePattern pattern;
    private final Ingredient base;
    private final ItemStackTemplate result;

    public SuitUpgradeRecipe(Recipe.CommonInfo commonInfo, CraftingRecipe.CraftingBookInfo bookInfo, ShapedRecipePattern pattern,
                             Ingredient base, ItemStackTemplate result) {
        super(commonInfo, bookInfo);
        this.pattern = pattern;
        this.base = base;
        this.result = result;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return pattern.matches(input);
    }

    /** The result with the base piece's component changes applied; without a base piece just the plain result. */
    @Override
    public ItemStack assemble(CraftingInput input) {
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (!stack.isEmpty() && base.test(stack)) {
                return TransmuteRecipe.createWithOriginalComponents(result, stack);
            }
        }
        return result.create();
    }

    @Override
    protected PlacementInfo createPlacementInfo() {
        return PlacementInfo.createFromOptionals(pattern.ingredients());
    }

    @Override
    public List<RecipeDisplay> display() {
        return List.of(new ShapedCraftingRecipeDisplay(
            pattern.width(), pattern.height(),
            pattern.ingredients().stream().map(e -> e.map(Ingredient::display).orElse(SlotDisplay.Empty.INSTANCE)).toList(),
            new SlotDisplay.ItemStackSlotDisplay(result),
            new SlotDisplay.ItemSlotDisplay(Items.CRAFTING_TABLE)));
    }

    @Override
    public RecipeSerializer<SuitUpgradeRecipe> getSerializer() {
        return SERIALIZER;
    }
}
