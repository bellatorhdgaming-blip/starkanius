package net.starkfusion.power;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.starkfusion.StarkFusion;
import net.starkfusion.attachment.SFAttachments;
import net.starkfusion.logic.SuitIcing;

/**
 * Server-side altitude icing for suits whose chest piece is in {@link #ICES_AT_ALTITUDE} (Mark II). Driven by
 * {@link SuitPowerTicker} once per player tick; the state lives in the never-saved {@link SFAttachments#ICING}, and only
 * the iced flag ({@link SFAttachments#ICED}) is synced to the owner.
 */
public final class IcingTracker {
    /** Chest pieces that ice up at altitude. Mark III's gold-titanium alloy is deliberately not in it. */
    public static final TagKey<Item> ICES_AT_ALTITUDE = TagKey.create(Registries.ITEM, StarkFusion.id("ices_at_altitude"));

    private IcingTracker() {
    }

    /** One tick of icing. Only flight in a susceptible suit counts towards icing; thawing happens in any suit. */
    public static void tick(Player player, boolean flying) {
        SuitIcing before = player.getData(SFAttachments.ICING.get());
        set(player, before.next(flying && susceptible(player), player.getY()));
    }

    /** Stores the icing state, and re-syncs the iced flag only when it flips. */
    public static void set(Player player, SuitIcing icing) {
        if (!player.getData(SFAttachments.ICING.get()).equals(icing)) {
            player.setData(SFAttachments.ICING.get(), icing);
        }
        if (player.getData(SFAttachments.ICED.get()) != icing.iced()) {
            player.setData(SFAttachments.ICED.get(), icing.iced());
        }
    }

    /** Whether the entity's suit has iced up. Stays true until the entity is below y=180. */
    public static boolean isIced(LivingEntity entity) {
        return entity.getData(SFAttachments.ICED.get());
    }

    /** Ice grounds only a suit that can ice; switching to a Mark III while iced flies again. */
    public static boolean blocksFlight(LivingEntity entity) {
        return isIced(entity) && susceptible(entity);
    }

    private static boolean susceptible(LivingEntity entity) {
        return entity.getItemBySlot(EquipmentSlot.CHEST).is(ICES_AT_ALTITUDE);
    }
}
