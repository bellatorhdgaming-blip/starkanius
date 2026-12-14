package net.starkfusion.recipe;

import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

/** The nine input slots of the fabricator. */
public record FabricatorInput(List<ItemStack> stacks) implements RecipeInput {
    public static final int SLOTS = 9;

    public FabricatorInput {
        if (stacks.size() != SLOTS) {
            throw new IllegalArgumentException("fabricator input needs " + SLOTS + " stacks, got " + stacks.size());
        }
    }

    @Override
    public ItemStack getItem(int index) {
        return stacks.get(index);
    }

    @Override
    public int size() {
        return SLOTS;
    }
}
