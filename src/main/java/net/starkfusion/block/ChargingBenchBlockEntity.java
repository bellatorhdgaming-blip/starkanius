package net.starkfusion.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import net.starkfusion.component.ArcReactorData;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitBattery;
import net.starkfusion.item.ArcReactorItem;
import net.starkfusion.power.ReactorResolver;
import net.starkfusion.recipe.MountReactorRecipe;
import net.starkfusion.power.SuitPowerTicker;

/**
 * Charging bench: one item slot and an internal FE buffer. The buffer takes energy from outside through the NeoForge
 * energy capability (insert only) and moves up to {@link #MAX_TRANSFER} FE per tick into the battery of the stack in the slot.
 * The stack's capacity comes from the reactor mounted in it; a stack without one, or a loose reactor, is never charged.
 */
public class ChargingBenchBlockEntity extends BaseContainerBlockEntity {
    public static final int BUFFER_CAPACITY = 100_000;
    public static final int MAX_TRANSFER = 1_000;

    /**
     * The slot as seen by automation (hoppers and pipes): it takes one suit chest piece and never gives anything back,
     * so a hopper under the bench cannot empty it. Players use the slot through the container, which is not limited.
     */
    private final class SuitSlot extends ItemStacksResourceHandler {
        private SuitSlot() {
            super(1);
        }

        NonNullList<ItemStack> list() {
            return stacks;
        }

        void replace(NonNullList<ItemStack> list) {
            setStacks(list);
        }

        @Override
        public boolean isValid(int index, ItemResource resource) {
            return isSuit(resource.toStack());
        }

        @Override
        protected int getCapacity(int index, ItemResource resource) {
            return 1;
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        protected void onContentsChanged(int index, ItemStack previousContents) {
            setChanged();
        }
    }

    private final SuitSlot inventory = new SuitSlot();
    private final SimpleEnergyHandler energy = new SimpleEnergyHandler(BUFFER_CAPACITY, BUFFER_CAPACITY, 0) {
        @Override
        protected void onEnergyChanged(int previousAmount) {
            setChanged();
        }
    };

    /** Menu sync: the buffer as two unsigned 16-bit halves, because container data travels as shorts. */
    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            int amount = energy.getAmountAsInt();
            return index == 0 ? amount & 0xFFFF : amount >>> 16;
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return 2;
        }
    };

    public ChargingBenchBlockEntity(BlockPos pos, BlockState state) {
        super(SFBlocks.CHARGING_BENCH_ENTITY.get(), pos, state);
    }

    /** Insert-only energy view for the capability; the bench never gives energy back out. */
    public EnergyHandler energy() {
        return energy;
    }

    public int storedEnergy() {
        return energy.getAmountAsInt();
    }

    public void setStoredEnergy(int amount) {
        energy.set(amount);
    }

    /** Item view for the block capability: insert-only, suits only. */
    public ResourceHandler<ItemResource> itemHandler() {
        return inventory;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return isSuit(stack);
    }

    public static void serverTick(ServerLevel level, BlockPos pos, BlockState state, ChargingBenchBlockEntity bench) {
        int available = Math.min(bench.energy.getAmountAsInt(), MAX_TRANSFER);
        if (available <= 0) {
            return;
        }
        int used = chargeStack(bench.inventory.list().get(0), available);
        if (used > 0) {
            bench.energy.set(bench.energy.getAmountAsInt() - used);
            bench.setChanged();
        }
    }

    /**
     * Adds up to {@code available} FE to the suit battery of a stack and returns how much was actually taken. Only a
     * suit is charged: a reactor-mountable chest piece or a stack that already carries a suit battery, never a loose
     * arc reactor (it carries reactor data but has nowhere to keep the energy). Capacity is the tier of the reactor
     * mounted in the stack, so a suit without a reactor takes nothing, and the battery never goes above that capacity.
     */
    public static int chargeStack(ItemStack stack, int available) {
        ArcReactorData reactor = stack.get(SFDataComponents.ARC_REACTOR.get());
        if (reactor == null || available <= 0 || !isSuit(stack)) {
            return 0;
        }
        long capacity = ReactorResolver.capacity(reactor.tier());
        if (capacity <= 0L) {
            return 0;
        }
        SuitBattery current = stack.getOrDefault(SFDataComponents.SUIT_BATTERY.get(), SuitBattery.EMPTY);
        SuitBattery fitted = current.rebalance(capacity);
        SuitBattery charged = SuitPowerTicker.charge(current, available, capacity);
        long taken = total(charged) - total(fitted);
        if (!charged.equals(current)) {
            stack.set(SFDataComponents.SUIT_BATTERY.get(), charged);
        }
        return (int) taken;
    }

    private static boolean isSuit(ItemStack stack) {
        return !(stack.getItem() instanceof ArcReactorItem)
            && (stack.is(MountReactorRecipe.REACTOR_MOUNTABLE) || stack.has(SFDataComponents.SUIT_BATTERY.get()));
    }

    private static long total(SuitBattery battery) {
        return battery.stored() + battery.reserve();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        NonNullList<ItemStack> loaded = NonNullList.withSize(1, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, loaded);
        inventory.replace(loaded);
        energy.deserialize(input);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, inventory.list());
        energy.serialize(output);
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.stark_fusion.charging_bench");
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return inventory.list();
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        inventory.replace(items);
    }

    @Override
    public int getContainerSize() {
        return 1;
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return new ChargingBenchMenu(containerId, inventory, this, data);
    }
}
