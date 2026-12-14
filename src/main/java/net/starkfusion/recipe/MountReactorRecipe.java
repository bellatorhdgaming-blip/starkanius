package net.starkfusion.recipe;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.starkfusion.StarkFusion;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.item.ArcReactorItem;

/** Shapeless: a reactor-mountable chestplate plus an arc reactor gives the chestplate with the reactor mounted. */
public class MountReactorRecipe extends CustomRecipe {
    public static final TagKey<Item> REACTOR_MOUNTABLE = TagKey.create(Registries.ITEM, StarkFusion.id("reactor_mountable"));

    public static final RecipeSerializer<MountReactorRecipe> SERIALIZER = new RecipeSerializer<>(
        MapCodec.unit(MountReactorRecipe::new), StreamCodec.unit(new MountReactorRecipe()));

    @Override
    public boolean matches(CraftingInput input, Level level) {
        if (input.ingredientCount() != 2) {
            return false;
        }
        boolean chestplate = false;
        boolean reactor = false;
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.getItem() instanceof ArcReactorItem && !reactor) {
                reactor = true;
            } else if (stack.is(REACTOR_MOUNTABLE) && !stack.has(SFDataComponents.ARC_REACTOR.get()) && !chestplate) {
                chestplate = true;
            } else {
                return false;
            }
        }
        return chestplate && reactor;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack chestplate = ItemStack.EMPTY;
        ItemStack reactor = ItemStack.EMPTY;
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (stack.getItem() instanceof ArcReactorItem) {
                reactor = stack;
            } else if (!stack.isEmpty()) {
                chestplate = stack;
            }
        }
        if (chestplate.isEmpty() || reactor.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack result = chestplate.copyWithCount(1);
        result.set(SFDataComponents.ARC_REACTOR.get(), ArcReactorItem.dataOf(reactor));
        return result;
    }

    @Override
    public RecipeSerializer<MountReactorRecipe> getSerializer() {
        return SERIALIZER;
    }
}
