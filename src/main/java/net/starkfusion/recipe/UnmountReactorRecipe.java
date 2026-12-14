package net.starkfusion.recipe;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.NonNullList;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.starkfusion.component.ArcReactorData;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.item.ArcReactorItem;
import net.starkfusion.item.SFItems;

/** A chestplate with a mounted reactor, alone in the grid, gives the chestplate back without it and the reactor as remainder. */
public class UnmountReactorRecipe extends CustomRecipe {
    public static final RecipeSerializer<UnmountReactorRecipe> SERIALIZER = new RecipeSerializer<>(
        MapCodec.unit(UnmountReactorRecipe::new), StreamCodec.unit(new UnmountReactorRecipe()));

    private static ItemStack mountedStack(CraftingInput input) {
        if (input.ingredientCount() != 1) {
            return ItemStack.EMPTY;
        }
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (!stack.isEmpty()) {
                ArcReactorData data = stack.get(SFDataComponents.ARC_REACTOR.get());
                boolean isReactorItem = stack.getItem() instanceof ArcReactorItem;
                return data != null && !isReactorItem && reactorItem(data) != null ? stack : ItemStack.EMPTY;
            }
        }
        return ItemStack.EMPTY;
    }

    private static Item reactorItem(ArcReactorData data) {
        return switch (data.tier()) {
            case T1_CAVE -> SFItems.ARC_REACTOR_MK1.get();
            case T2_PALLADIUM -> SFItems.ARC_REACTOR_MK2.get();
            case NONE -> null;
        };
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !mountedStack(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack mounted = mountedStack(input);
        if (mounted.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack result = mounted.copyWithCount(1);
        result.remove(SFDataComponents.ARC_REACTOR.get());
        return result;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remainders = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            ArcReactorData data = stack.get(SFDataComponents.ARC_REACTOR.get());
            if (!stack.isEmpty() && data != null && reactorItem(data) != null) {
                ItemStack reactor = new ItemStack(reactorItem(data));
                reactor.set(SFDataComponents.ARC_REACTOR.get(), data);
                remainders.set(slot, reactor);
            }
        }
        return remainders;
    }

    @Override
    public RecipeSerializer<UnmountReactorRecipe> getSerializer() {
        return SERIALIZER;
    }
}
