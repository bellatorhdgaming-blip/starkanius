package net.starkfusion;

import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.starkfusion.attachment.SFAttachments;
import net.starkfusion.block.SFBlocks;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.item.SFItems;
import net.starkfusion.power.SFPalladiumRegistries;
import net.starkfusion.recipe.SFRecipeSerializers;

@Mod(StarkFusion.MOD_ID)
public class StarkFusion {
    public static final String MOD_ID = "stark_fusion";

    public StarkFusion(IEventBus modBus, ModContainer container) {
        SFAttachments.register(modBus);
        SFDataComponents.register(modBus);
        SFItems.register(modBus);
        SFBlocks.register(modBus);
        SFRecipeSerializers.register(modBus);
        SFPalladiumRegistries.register(modBus);
        SFSounds.register(modBus);
        container.registerConfig(ModConfig.Type.SERVER, SFConfig.SERVER);
        container.registerConfig(ModConfig.Type.CLIENT, SFConfig.CLIENT);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
