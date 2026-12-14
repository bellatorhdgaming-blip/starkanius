package net.starkfusion;

import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

@Mod(StarkFusion.MOD_ID)
public class StarkFusion {
    public static final String MOD_ID = "stark_fusion";

    public StarkFusion(IEventBus modBus, ModContainer container) {
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
