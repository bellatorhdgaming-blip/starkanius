package net.starkfusion.block;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.starkfusion.item.SuitModuleItem;
import net.threetag.palladium.item.suitset.SuitSet;
import net.threetag.palladium.item.suitset.SuitSets;

/**
 * Storage of the suit workbench: four suit slots (helmet, chestplate, leggings, boots) and one module slot. A suit slot
 * only takes the piece of a Palladium suit set for that slot; the module slot only takes module items.
 */
public class SuitWorkbenchBlockEntity extends BaseContainerBlockEntity {
    public static final int HELMET = 0;
    public static final int CHEST = 1;
    public static final int LEGS = 2;
    public static final int BOOTS = 3;
    public static final int MODULE = 4;
    public static final int PIECE_SLOTS = 4;
    public static final int SLOT_COUNT = 5;

    private static final List<ArmorType> ARMOR_TYPES = List.of(ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS, ArmorType.BOOTS);

    private NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);

    public SuitWorkbenchBlockEntity(BlockPos pos, BlockState state) {
        super(SFBlocks.SUIT_WORKBENCH_ENTITY.get(), pos, state);
    }

    /** True when {@code stack} may go into workbench slot {@code slot}. */
    public static boolean fits(int slot, ItemStack stack) {
        if (slot == MODULE) {
            return stack.getItem() instanceof SuitModuleItem;
        }
        if (slot < 0 || slot >= PIECE_SLOTS || stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        List<SuitSet> sets = SuitSets.getFromItem(item);
        if (sets == null) {
            return false;
        }
        ArmorType type = ARMOR_TYPES.get(slot);
        for (SuitSet set : sets) {
            if (set.getPieces().get(type) == item) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return fits(slot, stack);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, items);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items);
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.stark_fusion.suit_workbench");
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    public int getContainerSize() {
        return SLOT_COUNT;
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return new SuitWorkbenchMenu(containerId, inventory, this);
    }
}
