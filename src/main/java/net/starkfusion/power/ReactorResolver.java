package net.starkfusion.power;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.starkfusion.SFConfig;
import net.starkfusion.attachment.ImplantData;
import net.starkfusion.attachment.SFAttachments;
import net.starkfusion.component.ArcReactorData;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.item.ArcReactorItem;
import net.starkfusion.logic.ReactorTier;

/** Finds the reactor that powers an entity: the implant first, otherwise one mounted in the chestplate. */
public final class ReactorResolver {
    private ReactorResolver() {
    }

    public static ResolvedReactor resolve(LivingEntity entity) {
        if (entity instanceof Player player) {
            ItemStack implant = player.getData(SFAttachments.IMPLANT.get()).reactor();
            if (implant.getItem() instanceof ArcReactorItem) {
                return new ResolvedReactor(ReactorSource.IMPLANT, ArcReactorItem.dataOf(implant));
            }
        }
        ArcReactorData mounted = entity.getItemBySlot(EquipmentSlot.CHEST).get(SFDataComponents.ARC_REACTOR.get());
        if (mounted != null) {
            return new ResolvedReactor(ReactorSource.SUIT, mounted);
        }
        return ResolvedReactor.NONE;
    }

    /** Battery capacity of a tier on this server: the tier's base capacity scaled by the server setting. */
    public static long capacity(ReactorTier tier) {
        return Math.round(tier.capacity() * SFConfig.reactorCapacityMultiplier());
    }

    public static void setImplant(Player player, ItemStack reactor) {
        player.setData(SFAttachments.IMPLANT.get(), reactor.isEmpty() ? ImplantData.EMPTY : new ImplantData(reactor.copyWithCount(1)));
    }

    /** Removes the implant and returns it, or {@link ItemStack#EMPTY} when there was none. */
    public static ItemStack removeImplant(Player player) {
        ItemStack implant = player.getData(SFAttachments.IMPLANT.get()).reactor();
        if (implant.isEmpty()) {
            return ItemStack.EMPTY;
        }
        player.setData(SFAttachments.IMPLANT.get(), ImplantData.EMPTY);
        return implant.copy();
    }
}
