package net.starkfusion.recipe;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.starkfusion.component.ArcReactorData;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.item.PalladiumCoreItem;
import net.starkfusion.item.ArcReactorItem;
import net.starkfusion.logic.ReactorTier;

/** Shapeless: palladium_core + arc_reactor_mk2 gives the reactor back with a full core. */
public class PalladiumCoreRefuelRecipe extends CustomRecipe {
    public static final RecipeSerializer<PalladiumCoreRefuelRecipe> SERIALIZER = new RecipeSerializer<>(
        MapCodec.unit(PalladiumCoreRefuelRecipe::new), StreamCodec.unit(new PalladiumCoreRefuelRecipe()));

    @Override
    public boolean matches(CraftingInput input, Level level) {
        if (input.ingredientCount() != 2) {
            return false;
        }
        boolean core = false;
        boolean reactor = false;
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.getItem() instanceof PalladiumCoreItem && !core) {
                core = true;
            } else if (stack.getItem() instanceof ArcReactorItem item && item.tier() == ReactorTier.T2_PALLADIUM && !reactor) {
                reactor = true;
            } else {
                return false;
            }
        }
        return core && reactor;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (stack.getItem() instanceof ArcReactorItem) {
                ItemStack result = stack.copyWithCount(1);
                result.set(SFDataComponents.ARC_REACTOR.get(), ArcReactorItem.dataOf(stack).withCoreTicks(ArcReactorData.FULL_CORE_TICKS));
                return result;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public RecipeSerializer<PalladiumCoreRefuelRecipe> getSerializer() {
        return SERIALIZER;
    }
}
