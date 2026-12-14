package net.starkfusion.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.starkfusion.logic.SuitModule;

/** A suit module as an item, {@code stark_fusion:module_<id>}. The suit workbench installs it in a chestplate. */
public class SuitModuleItem extends Item {
    private final SuitModule module;

    public SuitModuleItem(Properties properties, SuitModule module) {
        super(properties);
        this.module = module;
    }

    public SuitModule module() {
        return module;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.accept(Component.translatable("item.stark_fusion.module.cost", module.cost()).withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("item.stark_fusion.module.reactor",
            Component.translatable("item.stark_fusion.module.tier." + module.minTier().serializedName())).withStyle(ChatFormatting.GRAY));
    }
}
