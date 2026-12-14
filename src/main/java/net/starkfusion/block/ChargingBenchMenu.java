package net.starkfusion.block;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** One bench slot plus the player inventory. The FE buffer reaches the client as two synced 16-bit values. */
public class ChargingBenchMenu extends AbstractContainerMenu {
    public static final int SLOT_X = 80;
    public static final int SLOT_Y = 35;

    private final Container bench;
    private final ContainerData data;

    /** Client side: containers are filled in by the server's sync packets. */
    public ChargingBenchMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, new SimpleContainer(1), new SimpleContainerData(2));
    }

    public ChargingBenchMenu(int containerId, Inventory inventory, Container bench, ContainerData data) {
        super(SFBlocks.CHARGING_BENCH_MENU.get(), containerId);
        checkContainerSize(bench, 1);
        checkContainerDataCount(data, 2);
        this.bench = bench;
        this.data = data;
        bench.startOpen(inventory.player);
        addSlot(new Slot(bench, 0, SLOT_X, SLOT_Y));
        addStandardInventorySlots(inventory, 8, 84);
        addDataSlots(data);
    }

    /** FE currently in the bench buffer. */
    public int energy() {
        return (data.get(1) & 0xFFFF) << 16 | (data.get(0) & 0xFFFF);
    }

    @Override
    public boolean stillValid(Player player) {
        return bench.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = index == 0
            ? moveItemStackTo(stack, 1, slots.size(), true)
            : moveItemStackTo(stack, 0, 1, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        bench.stopOpen(player);
    }
}
