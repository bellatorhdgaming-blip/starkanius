package net.starkfusion.attachment;

import java.util.Objects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.starkfusion.component.ArcReactorData;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitBattery;

/**
 * Suit power that the server has worked out but not yet written into the worn chest item. {@code stack} is the chest
 * stack it belongs to, {@code item} its item (kept apart because an emptied stack reports air), and
 * {@code flushedBattery}/{@code flushedCore} are the component values the stack held when buffering started.
 * {@code battery}/{@code core} are the current values and {@code age} counts the buffered ticks. A null battery or core
 * means the stack has no such component.
 */
public record PendingSuitPower(ItemStack stack, Item item, SuitBattery flushedBattery, ArcReactorData flushedCore,
                               SuitBattery battery, ArcReactorData core, int age) {
    public static final PendingSuitPower NONE = new PendingSuitPower(ItemStack.EMPTY, Items.AIR, null, null, null, null, 0);

    /** Starts buffering for a chest stack from the values it holds now. */
    public static PendingSuitPower start(ItemStack stack) {
        SuitBattery battery = stack.get(SFDataComponents.SUIT_BATTERY.get());
        ArcReactorData core = stack.get(SFDataComponents.ARC_REACTOR.get());
        return new PendingSuitPower(stack, stack.getItem(), battery, core, battery, core, 0);
    }

    /** Nothing buffered. Not the same as an empty {@code stack}: a container click can empty the worn stack object. */
    public boolean isNone() {
        return item == Items.AIR;
    }

    /** Whether this buffer is for {@code chest}: the same stack object, still holding the values buffering started from. */
    public boolean appliesTo(ItemStack chest) {
        return !isNone() && chest == stack && holdsFlushedValues(chest);
    }

    /** Whether a (possibly moved or copied) stack is this buffer's suit as it was when buffering started. */
    public boolean holdsFlushedValues(ItemStack candidate) {
        return !candidate.isEmpty() && candidate.is(item)
            && Objects.equals(candidate.get(SFDataComponents.SUIT_BATTERY.get()), flushedBattery)
            && Objects.equals(candidate.get(SFDataComponents.ARC_REACTOR.get()), flushedCore);
    }

    public PendingSuitPower next(SuitBattery battery, ArcReactorData core) {
        return new PendingSuitPower(stack, item, flushedBattery, flushedCore, battery, core, age + 1);
    }

    /** Writes the buffered values into {@code target}, touching only components that changed. */
    public void writeTo(ItemStack target) {
        if (battery != null && !battery.equals(target.get(SFDataComponents.SUIT_BATTERY.get()))) {
            target.set(SFDataComponents.SUIT_BATTERY.get(), battery);
        }
        if (core != null && !core.equals(target.get(SFDataComponents.ARC_REACTOR.get()))) {
            target.set(SFDataComponents.ARC_REACTOR.get(), core);
        }
    }
}
