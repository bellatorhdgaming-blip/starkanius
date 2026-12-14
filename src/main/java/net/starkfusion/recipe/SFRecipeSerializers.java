package net.starkfusion.recipe;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.starkfusion.StarkFusion;

public final class SFRecipeSerializers {
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, StarkFusion.MOD_ID);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<PalladiumCoreRefuelRecipe>> PALLADIUM_CORE_REFUEL =
        SERIALIZERS.register("palladium_core_refuel", () -> PalladiumCoreRefuelRecipe.SERIALIZER);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<MountReactorRecipe>> MOUNT_REACTOR =
        SERIALIZERS.register("mount_reactor", () -> MountReactorRecipe.SERIALIZER);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<UnmountReactorRecipe>> UNMOUNT_REACTOR =
        SERIALIZERS.register("unmount_reactor", () -> UnmountReactorRecipe.SERIALIZER);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<SuitUpgradeRecipe>> SUIT_UPGRADE =
        SERIALIZERS.register("suit_upgrade", () -> SuitUpgradeRecipe.SERIALIZER);

    private static final DeferredRegister<RecipeType<?>> TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, StarkFusion.MOD_ID);

    public static final DeferredHolder<RecipeType<?>, RecipeType<FabricatingRecipe>> FABRICATING_TYPE =
        TYPES.register("fabricating", () -> RecipeType.<FabricatingRecipe>simple(StarkFusion.id("fabricating")));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<FabricatingRecipe>> FABRICATING =
        SERIALIZERS.register("fabricating", () -> FabricatingRecipe.SERIALIZER);

    private SFRecipeSerializers() {
    }

    public static void register(IEventBus modBus) {
        SERIALIZERS.register(modBus);
        TYPES.register(modBus);
    }
}
