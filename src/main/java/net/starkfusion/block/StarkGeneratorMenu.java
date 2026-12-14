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

/** One fuel slot plus the player inventory. Buffer and burn time reach the client as synced 16-bit values. */
public class StarkGeneratorMenu extends AbstractContainerMenu {
    public static final int SLOT_X = 56;
    public static final int SLOT_Y = 53;

    private final Container generator;
    private final ContainerData data;

    /** Client side: containers are filled in by the server's sync packets. */
    public StarkGeneratorMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, new SimpleContainer(1), new SimpleContainerData(4));
    }

    public StarkGeneratorMenu(int containerId, Inventory inventory, Container generator, ContainerData data) {
        super(SFBlocks.STARK_GENERATOR_MENU.get(), containerId);
        checkContainerSize(generator, 1);
        checkContainerDataCount(data, 4);
        this.generator = generator;
        this.data = data;
        generator.startOpen(inventory.player);
        addSlot(new Slot(generator, 0, SLOT_X, SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return generator.canPlaceItem(0, stack);
            }
        });
        addStandardInventorySlots(inventory, 8, 84);
        addDataSlots(data);
    }

    /** FE currently in the buffer. */
    public int energy() {
        return (data.get(1) & 0xFFFF) << 16 | (data.get(0) & 0xFFFF);
    }

    public int burnTime() {
        return data.get(2);
    }

    public int burnTotal() {
        return data.get(3);
    }

    @Override
    public boolean stillValid(Player player) {
        return generator.stillValid(player);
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
            : generator.canPlaceItem(0, stack) && moveItemStackTo(stack, 0, 1, false);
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
        generator.stopOpen(player);
    }
}
