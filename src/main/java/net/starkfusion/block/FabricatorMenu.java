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

/** A 3x3 input grid, one output slot and the player inventory. Buffer and progress reach the client as synced 16-bit values. */
public class FabricatorMenu extends AbstractContainerMenu {
    public static final int GRID_X = 30;
    public static final int GRID_Y = 17;
    public static final int OUTPUT_X = 124;
    public static final int OUTPUT_Y = 35;

    private static final int PLAYER_START = FabricatorBlockEntity.SLOT_COUNT;

    private final Container fabricator;
    private final ContainerData data;

    /** Client side: containers are filled in by the server's sync packets. */
    public FabricatorMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, new SimpleContainer(FabricatorBlockEntity.SLOT_COUNT), new SimpleContainerData(4));
    }

    public FabricatorMenu(int containerId, Inventory inventory, Container fabricator, ContainerData data) {
        super(SFBlocks.FABRICATOR_MENU.get(), containerId);
        checkContainerSize(fabricator, FabricatorBlockEntity.SLOT_COUNT);
        checkContainerDataCount(data, 4);
        this.fabricator = fabricator;
        this.data = data;
        fabricator.startOpen(inventory.player);
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                addSlot(new Slot(fabricator, row * 3 + column, GRID_X + column * 18, GRID_Y + row * 18));
            }
        }
        addSlot(new Slot(fabricator, FabricatorBlockEntity.OUTPUT_SLOT, OUTPUT_X, OUTPUT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });
        addStandardInventorySlots(inventory, 8, 84);
        addDataSlots(data);
    }

    /** FE currently in the buffer. */
    public int energy() {
        return (data.get(1) & 0xFFFF) << 16 | (data.get(0) & 0xFFFF);
    }

    public int progress() {
        return data.get(2);
    }

    public int total() {
        return data.get(3);
    }

    @Override
    public boolean stillValid(Player player) {
        return fabricator.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = index < PLAYER_START
            ? moveItemStackTo(stack, PLAYER_START, slots.size(), true)
            : moveItemStackTo(stack, 0, FabricatorBlockEntity.INPUT_SLOTS, false);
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
        fabricator.stopOpen(player);
    }
}
