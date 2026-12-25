package net.starkfusion.block;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.starkfusion.SFSounds;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitModules;
import net.starkfusion.component.SuitPaint;
import net.starkfusion.item.SFItems;
import net.starkfusion.item.SuitModuleItem;
import net.starkfusion.logic.ModuleBudget;
import net.starkfusion.logic.PaintPalette;
import net.starkfusion.logic.SuitModule;
import net.starkfusion.power.SuitStyles;
import net.threetag.palladium.component.PalladiumDataComponents;
import net.threetag.palladium.component.SlotDependentIdComponent;
import net.threetag.palladium.entity.PlayerSlot;

/**
 * Suit workbench menu: four suit slots, one module slot and the player inventory. All changes run on the server through
 * {@link #clickMenuButton}:
 * <ul>
 *   <li>0 installs the module in the module slot in the chestplate, using it up only when {@link ModuleBudget#canInstall}
 *   allows it;</li>
 *   <li>10–15 remove the chestplate's module number {@code id - 10}; the item goes to the module slot when empty, else the
 *   player's inventory, else it is dropped;</li>
 *   <li>20–22 step the primary/secondary/glow paint of every piece in the bench to the colour after the reference
 *   piece's (the chestplate, else the first piece present), so all pieces end up with the same colour;</li>
 *   <li>30–33 set the helmet/chestplate/leggings/boots style to the next Mark in {@link SuitStyles#MARKS}. Only the
 *   {@code palladium:render_layers} component changes.</li>
 * </ul>
 */
public class SuitWorkbenchMenu extends AbstractContainerMenu {
    public static final int INSTALL = 0;
    public static final int REMOVE = 10;
    public static final int MAX_LISTED = 6;
    public static final int PAINT = 20;
    public static final int STYLE = 30;

    public static final int PIECE_X = 8;
    public static final int PIECE_Y = 18;
    public static final int PIECE_STEP = 20;
    public static final int MODULE_X = 98;
    public static final int MODULE_Y = 18;
    public static final int INVENTORY_Y = 140;

    private static final EquipmentSlot[] EQUIPMENT = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final SuitPaint.Channel[] CHANNELS = {SuitPaint.Channel.PRIMARY, SuitPaint.Channel.SECONDARY, SuitPaint.Channel.GLOW};
    private static final int PLAYER_START = SuitWorkbenchBlockEntity.SLOT_COUNT;

    private final Container bench;

    /** Client side: the slots are filled in by the server's sync packets. */
    public SuitWorkbenchMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, new SimpleContainer(SuitWorkbenchBlockEntity.SLOT_COUNT));
    }

    public SuitWorkbenchMenu(int containerId, Inventory inventory, Container bench) {
        super(SFBlocks.SUIT_WORKBENCH_MENU.get(), containerId);
        checkContainerSize(bench, SuitWorkbenchBlockEntity.SLOT_COUNT);
        this.bench = bench;
        bench.startOpen(inventory.player);
        for (int i = 0; i < SuitWorkbenchBlockEntity.PIECE_SLOTS; i++) {
            addSlot(new BenchSlot(bench, i, PIECE_X, PIECE_Y + i * PIECE_STEP, 1));
        }
        addSlot(new BenchSlot(bench, SuitWorkbenchBlockEntity.MODULE, MODULE_X, MODULE_Y, 64));
        addStandardInventorySlots(inventory, 8, INVENTORY_Y);
    }

    private static final class BenchSlot extends Slot {
        private final int maxSize;

        BenchSlot(Container container, int index, int x, int y, int maxSize) {
            super(container, index, x, y);
            this.maxSize = maxSize;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return SuitWorkbenchBlockEntity.fits(getContainerSlot(), stack);
        }

        @Override
        public int getMaxStackSize() {
            return maxSize;
        }
    }

    /** The chestplate in the bench, or empty. */
    public ItemStack chest() {
        return bench.getItem(SuitWorkbenchBlockEntity.CHEST);
    }

    /** Modules of the chestplate in the bench. */
    public List<SuitModule> modules() {
        SuitModules modules = chest().get(SFDataComponents.SUIT_MODULES.get());
        return modules == null ? List.of() : modules.modules();
    }

    /** Module capacity of the chestplate in the bench, 0 without one. */
    public int capacity() {
        Integer capacity = chest().get(SFDataComponents.MODULE_CAPACITY.get());
        return capacity == null ? 0 : capacity;
    }

    /** The piece whose paint the paint buttons step from: the chestplate, else the first piece present. */
    public ItemStack paintReference() {
        if (!chest().isEmpty()) {
            return chest();
        }
        for (int i = 0; i < SuitWorkbenchBlockEntity.PIECE_SLOTS; i++) {
            if (!bench.getItem(i).isEmpty()) {
                return bench.getItem(i);
            }
        }
        return ItemStack.EMPTY;
    }

    /** The current paint of {@code channel} on the reference piece; empty means the Mark's own colour. */
    public OptionalInt paint(SuitPaint.Channel channel) {
        SuitPaint paint = paintReference().get(SFDataComponents.SUIT_PAINT.get());
        return paint == null ? OptionalInt.empty() : paint.get(channel);
    }

    /** The Mark whose style the piece in suit slot {@code slot} wears, if it is one of {@link SuitStyles#MARKS}. */
    public static Optional<String> style(int slot, ItemStack stack) {
        SlotDependentIdComponent layers = stack.get(PalladiumDataComponents.Items.RENDER_LAYERS.get());
        if (layers == null) {
            return Optional.empty();
        }
        List<?> current = layers.forSlot(PlayerSlot.get(EQUIPMENT[slot]));
        String piece = SuitStyles.PIECES.get(slot);
        for (String mark : SuitStyles.MARKS) {
            if (SuitStyles.layers(mark, piece).equals(current)) {
                return Optional.of(mark);
            }
        }
        return Optional.empty();
    }

    /** The bench item in {@code slot}. */
    public ItemStack piece(int slot) {
        return bench.getItem(slot);
    }

    /** True for the ids the screen may send. */
    public static boolean validButton(int id) {
        return id == INSTALL
            || id >= REMOVE && id < REMOVE + MAX_LISTED
            || id >= PAINT && id < PAINT + CHANNELS.length
            || id >= STYLE && id < STYLE + SuitWorkbenchBlockEntity.PIECE_SLOTS;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!validButton(id)) {
            return false;
        }
        if (player.level().isClientSide()) {
            return true;
        }
        if (id == INSTALL) {
            install(player);
        } else if (id < PAINT) {
            remove(player, id - REMOVE);
        } else if (id < STYLE) {
            paintAll(CHANNELS[id - PAINT]);
        } else {
            restyle(id - STYLE);
        }
        return true;
    }

    private void install(Player player) {
        ItemStack chest = chest();
        ItemStack moduleStack = bench.getItem(SuitWorkbenchBlockEntity.MODULE);
        if (chest.isEmpty() || !(moduleStack.getItem() instanceof SuitModuleItem item)) {
            return;
        }
        List<SuitModule> installed = modules();
        if (!ModuleBudget.canInstall(installed, item.module(), capacity())) {
            return;
        }
        List<SuitModule> next = new ArrayList<>(installed);
        next.add(item.module());
        ItemStack updated = chest.copy();
        updated.set(SFDataComponents.SUIT_MODULES.get(), new SuitModules(next));
        bench.setItem(SuitWorkbenchBlockEntity.CHEST, updated);
        bench.removeItem(SuitWorkbenchBlockEntity.MODULE, 1);
        BlockPos pos = bench instanceof BlockEntity entity ? entity.getBlockPos() : player.blockPosition();
        player.level().playSound(null, pos, SFSounds.SUIT_ATTACH.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    private void remove(Player player, int index) {
        List<SuitModule> installed = modules();
        if (chest().isEmpty() || index >= installed.size()) {
            return;
        }
        List<SuitModule> next = new ArrayList<>(installed);
        SuitModule removed = next.remove(index);
        ItemStack updated = chest().copy();
        updated.set(SFDataComponents.SUIT_MODULES.get(), new SuitModules(next));
        bench.setItem(SuitWorkbenchBlockEntity.CHEST, updated);

        ItemStack returned = new ItemStack(SFItems.MODULES.get(removed).get());
        if (bench.getItem(SuitWorkbenchBlockEntity.MODULE).isEmpty()) {
            bench.setItem(SuitWorkbenchBlockEntity.MODULE, returned);
            return;
        }
        player.getInventory().add(returned);
        if (!returned.isEmpty()) {
            player.drop(returned, false);
        }
    }

    private void paintAll(SuitPaint.Channel channel) {
        if (paintReference().isEmpty()) {
            return;
        }
        OptionalInt color = PaintPalette.step(paint(channel));
        for (int i = 0; i < SuitWorkbenchBlockEntity.PIECE_SLOTS; i++) {
            ItemStack stack = bench.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack updated = stack.copy();
            SuitPaint paint = updated.getOrDefault(SFDataComponents.SUIT_PAINT.get(), SuitPaint.NONE).with(channel, color);
            if (paint.isEmpty()) {
                updated.remove(SFDataComponents.SUIT_PAINT.get());
            } else {
                updated.set(SFDataComponents.SUIT_PAINT.get(), paint);
            }
            bench.setItem(i, updated);
        }
    }

    private void restyle(int slot) {
        ItemStack stack = bench.getItem(slot);
        if (stack.isEmpty()) {
            return;
        }
        int current = style(slot, stack).map(SuitStyles.MARKS::indexOf).orElse(-1);
        String next = SuitStyles.MARKS.get((current + 1) % SuitStyles.MARKS.size());
        ItemStack updated = stack.copy();
        updated.set(PalladiumDataComponents.Items.RENDER_LAYERS.get(), new SlotDependentIdComponent(
            Map.of(PlayerSlot.get(EQUIPMENT[slot]), SuitStyles.layers(next, SuitStyles.PIECES.get(slot)))));
        bench.setItem(slot, updated);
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
        boolean moved;
        if (index < PLAYER_START) {
            moved = moveItemStackTo(stack, PLAYER_START, slots.size(), true);
        } else {
            moved = false;
            for (int target = 0; target < PLAYER_START && !moved; target++) {
                if (SuitWorkbenchBlockEntity.fits(target, stack)) {
                    moved = moveItemStackTo(stack, target, target + 1, false);
                }
            }
        }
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
