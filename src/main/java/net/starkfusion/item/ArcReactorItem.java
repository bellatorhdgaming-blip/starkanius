package net.starkfusion.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.starkfusion.component.ArcReactorData;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.logic.ReactorTier;

public class ArcReactorItem extends Item {
    private final ReactorTier tier;

    public ArcReactorItem(Properties properties, ReactorTier tier) {
        super(properties);
        this.tier = tier;
    }

    public ReactorTier tier() {
        return tier;
    }

    /** Reactor state of a stack, defaulting to an empty reactor of this item's tier. */
    public static ArcReactorData dataOf(ItemStack stack) {
        ArcReactorData data = stack.get(SFDataComponents.ARC_REACTOR.get());
        if (data != null) {
            return data;
        }
        return new ArcReactorData(stack.getItem() instanceof ArcReactorItem item ? item.tier : ReactorTier.NONE, 0);
    }
}
