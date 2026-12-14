package net.starkfusion.power;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.starkfusion.StarkFusion;
import net.starkfusion.attachment.PendingSuitPower;
import net.starkfusion.attachment.SFAttachments;
import net.starkfusion.component.ArcReactorData;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitBattery;

/**
 * Keeps the per-tick battery and mounted-core changes of a worn suit in the player's transient
 * {@link SFAttachments#PENDING_SUIT_POWER} and writes them into the chest item at most every {@link #FLUSH_INTERVAL}
 * ticks. Changing a worn item's components every tick would re-send the equipment to every tracking player and re-sync
 * the slot, so the item only changes once a second, or at once when the battery runs dry, the reserve empties or
 * refills, or the core runs out. Readers go through {@link #battery} and {@link #mountedCore}, which include the
 * buffered values; everything that writes the battery itself calls {@link #flush} first. The buffer is also flushed when
 * the chest item changes, on death and on logout. Only the server ever buffers; the client reads the item.
 */
@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class SuitPowerBuffer {
    public static final int FLUSH_INTERVAL = 20;

    private SuitPowerBuffer() {
    }

    /** The chest battery including buffered changes, or {@code null} when the chest item has no suit battery. */
    public static SuitBattery battery(LivingEntity entity) {
        ItemStack chest = entity.getItemBySlot(EquipmentSlot.CHEST);
        SuitBattery written = chest.get(SFDataComponents.SUIT_BATTERY.get());
        PendingSuitPower pending = pending(entity);
        return written != null && pending.appliesTo(chest) ? pending.battery() : written;
    }

    /** The reactor mounted in the chest item including buffered core burn, or {@code null} when none is mounted. */
    public static ArcReactorData mountedCore(LivingEntity entity) {
        ItemStack chest = entity.getItemBySlot(EquipmentSlot.CHEST);
        ArcReactorData written = chest.get(SFDataComponents.ARC_REACTOR.get());
        PendingSuitPower pending = pending(entity);
        return written != null && pending.appliesTo(chest) ? pending.core() : written;
    }

    /** Replaces the chest battery right away, after flushing what was buffered. */
    public static void setBattery(LivingEntity entity, SuitBattery battery) {
        flush(entity);
        entity.getItemBySlot(EquipmentSlot.CHEST).set(SFDataComponents.SUIT_BATTERY.get(), battery);
    }

    /**
     * Records one tick of the worn suit: its new battery (or {@code null} to keep it) and new mounted core (or
     * {@code null} to keep it). Writes into the chest item when the buffer is {@link #FLUSH_INTERVAL} ticks old or the
     * battery or core changed state.
     */
    public static void record(Player player, SuitBattery battery, ArcReactorData core) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        PendingSuitPower pending = pending(player);
        if (!pending.appliesTo(chest)) {
            flush(player);
            pending = PendingSuitPower.start(chest);
        }
        PendingSuitPower next = pending.next(
            battery != null ? battery : pending.battery(),
            core != null ? core : pending.core());
        if (next.age() >= FLUSH_INTERVAL || changedState(pending, next)) {
            next.writeTo(chest);
            clear(player);
        } else {
            player.setData(SFAttachments.PENDING_SUIT_POWER.get(), next);
        }
    }

    /**
     * Writes buffered values into the suit they belong to and empties the buffer. Normally that is the worn chest item;
     * if it has been taken off since, the stack is looked for where an inventory move can have put it (the old stack
     * object, the inventory, the cursor or the open container). A suit that has left the player entirely, e.g. thrown
     * on the ground, keeps the values it had at the last flush.
     */
    public static void flush(LivingEntity entity) {
        PendingSuitPower pending = pending(entity);
        if (pending.isNone()) {
            return;
        }
        clear(entity);
        ItemStack chest = entity.getItemBySlot(EquipmentSlot.CHEST);
        ItemStack target = pending.appliesTo(chest) ? chest : locate(entity, pending);
        if (target != null) {
            pending.writeTo(target);
        }
    }

    /** Flushes a buffer whose chest item is no longer worn, so the next suit starts from its own values. */
    public static void reconcile(Player player) {
        PendingSuitPower pending = pending(player);
        if (!pending.isNone() && !pending.appliesTo(player.getItemBySlot(EquipmentSlot.CHEST))) {
            flush(player);
        }
    }

    /**
     * Finds the moved suit. If the worn stack is still the buffered one, something else rewrote its battery and that
     * write wins. The stack worn now is never a candidate: an identical fresh suit put on in its place is not it.
     */
    private static ItemStack locate(LivingEntity entity, PendingSuitPower pending) {
        ItemStack worn = entity.getItemBySlot(EquipmentSlot.CHEST);
        if (pending.stack() == worn && !worn.isEmpty()) {
            return null;
        }
        if (matches(pending, pending.stack(), worn)) {
            return pending.stack();
        }
        if (!(entity instanceof Player player)) {
            return null;
        }
        AbstractContainerMenu menu = player.containerMenu;
        if (matches(pending, menu.getCarried(), worn)) {
            return menu.getCarried();
        }
        for (Slot slot : menu.slots) {
            if (matches(pending, slot.getItem(), worn)) {
                return slot.getItem();
            }
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (matches(pending, stack, worn)) {
                return stack;
            }
        }
        return null;
    }

    private static boolean matches(PendingSuitPower pending, ItemStack candidate, ItemStack worn) {
        return candidate != worn && pending.holdsFlushedValues(candidate);
    }

    /** Running dry, emptying or refilling the reserve, and the core running out are seen by the client at once. */
    private static boolean changedState(PendingSuitPower before, PendingSuitPower after) {
        SuitBattery a = before.battery();
        SuitBattery b = after.battery();
        boolean battery = a != null && b != null
            && ((a.stored() == 0L) != (b.stored() == 0L) || (a.reserve() == 0L) != (b.reserve() == 0L));
        boolean core = before.core() != null && after.core() != null && before.core().isDepleted() != after.core().isDepleted();
        return battery || core;
    }

    private static PendingSuitPower pending(LivingEntity entity) {
        return entity.hasData(SFAttachments.PENDING_SUIT_POWER.get())
            ? entity.getData(SFAttachments.PENDING_SUIT_POWER.get())
            : PendingSuitPower.NONE;
    }

    private static void clear(LivingEntity entity) {
        if (entity.hasData(SFAttachments.PENDING_SUIT_POWER.get())) {
            entity.removeData(SFAttachments.PENDING_SUIT_POWER.get());
        }
    }

    /**
     * The chest item was swapped or taken off. Flushing here, in the same tick, writes the buffered ticks into the suit
     * before a bench or recipe can carry it off to a place the buffer cannot find it again.
     */
    @SubscribeEvent
    public static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (event.getSlot() == EquipmentSlot.CHEST && !event.getEntity().level().isClientSide()) {
            flush(event.getEntity());
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        flush(event.getEntity());
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        flush(event.getEntity());
    }
}
