package net.starkfusion.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import net.starkfusion.SFSounds;
import net.starkfusion.logic.RunningLatch;

/**
 * Stark generator: burns ordinary furnace fuel into FE. One fuel slot and an internal buffer. While it burns it makes
 * {@link #PRODUCTION} FE per tick; it does not burn (and the burn time stands still) when the buffer is full. Each tick
 * it pushes up to {@link #MAX_PUSH} FE in total to neighbours that take energy. Others can only take energy out of it.
 */
public class StarkGeneratorBlockEntity extends BaseContainerBlockEntity implements RunningMachine {
    public static final int BUFFER_CAPACITY = 20_000;
    public static final int PRODUCTION = 40;
    public static final int MAX_PUSH = 200;

    /** The fuel slot as seen by automation: takes valid fuel only and never gives anything back. */
    private final class FuelSlot extends ItemStacksResourceHandler {
        private FuelSlot() {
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
            return isFuel(resource.toStack());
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

    private final FuelSlot inventory = new FuelSlot();
    private final SimpleEnergyHandler energy = new SimpleEnergyHandler(BUFFER_CAPACITY, 0, MAX_PUSH) {
        @Override
        protected void onEnergyChanged(int previousAmount) {
            setChanged();
        }
    };
    private final RunningLatch latch = new RunningLatch();
    private int burnTime;
    private int burnTotal;

    /** Menu sync: buffer as two unsigned 16-bit halves, then remaining and total burn time (container data travels as shorts). */
    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> energy.getAmountAsInt() & 0xFFFF;
                case 1 -> energy.getAmountAsInt() >>> 16;
                case 2 -> Math.min(burnTime, 0xFFFF);
                default -> Math.min(burnTotal, 0xFFFF);
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return 4;
        }
    };

    public StarkGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(SFBlocks.STARK_GENERATOR_ENTITY.get(), pos, state);
    }

    /** Extract-only energy view for the capability. */
    public EnergyHandler energy() {
        return energy;
    }

    public int storedEnergy() {
        return energy.getAmountAsInt();
    }

    public void setStoredEnergy(int amount) {
        energy.set(amount);
    }

    public int burnTimeLeft() {
        return burnTime;
    }

    /** Item view for the block capability: insert-only, fuel only. */
    public ResourceHandler<ItemResource> itemHandler() {
        return inventory;
    }

    private boolean isFuel(ItemStack stack) {
        return level != null && level.fuelValues().burnDuration(stack) > 0;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return isFuel(stack);
    }

    public static void serverTick(ServerLevel level, BlockPos pos, BlockState state, StarkGeneratorBlockEntity generator) {
        boolean burned = generator.burn(level);
        generator.push(level, pos);
        RunningLatch.Change change = generator.latch.update(burned);
        if (change != RunningLatch.Change.NONE) {
            SoundEvent sound = change == RunningLatch.Change.STARTED ? SFSounds.REACTOR_START.get() : SFSounds.REACTOR_STOP.get();
            level.playSound(null, pos, sound, SoundSource.BLOCKS, 0.6F, 1.0F);
            generator.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public boolean isRunning() {
        return latch.running();
    }

    @Override
    public SoundEvent loopSound() {
        return SFSounds.REACTOR_LOOP.get();
    }

    /** Clients only need to know whether it runs, for the sound; the menu syncs the rest. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Running", latch.running());
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** One tick of burning; false when the buffer is full or there is no fuel. */
    private boolean burn(ServerLevel level) {
        if (energy.getAmountAsInt() >= BUFFER_CAPACITY) {
            return false;
        }
        if (burnTime <= 0) {
            ItemStack fuel = inventory.list().get(0);
            int duration = fuel.isEmpty() ? 0 : level.fuelValues().burnDuration(fuel);
            if (duration <= 0) {
                return false;
            }
            ItemStackTemplate remainder = fuel.getCraftingRemainder();
            fuel.shrink(1);
            if (fuel.isEmpty()) {
                inventory.list().set(0, remainder != null ? remainder.create() : ItemStack.EMPTY);
            }
            burnTime = duration;
            burnTotal = duration;
        }
        energy.set(Math.min(BUFFER_CAPACITY, energy.getAmountAsInt() + PRODUCTION));
        burnTime--;
        setChanged();
        return true;
    }

    /** Offers energy to each of the six neighbours until the per-tick budget is spent. */
    private void push(Level level, BlockPos pos) {
        int budget = Math.min(MAX_PUSH, energy.getAmountAsInt());
        for (Direction direction : Direction.values()) {
            if (budget <= 0) {
                return;
            }
            EnergyHandler neighbour = level.getCapability(Capabilities.Energy.BLOCK, pos.relative(direction), direction.getOpposite());
            if (neighbour == null) {
                continue;
            }
            try (Transaction tx = Transaction.openRoot()) {
                int inserted = neighbour.insert(budget, tx);
                if (inserted > 0) {
                    tx.commit();
                    energy.set(energy.getAmountAsInt() - inserted);
                    budget -= inserted;
                }
            }
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        NonNullList<ItemStack> loaded = NonNullList.withSize(1, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, loaded);
        inventory.replace(loaded);
        energy.deserialize(input);
        burnTime = input.getIntOr("BurnTime", 0);
        burnTotal = input.getIntOr("BurnTotal", 0);
        latch.restore(input.getBooleanOr("Running", false));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, inventory.list());
        energy.serialize(output);
        output.putInt("BurnTime", burnTime);
        output.putInt("BurnTotal", burnTotal);
        output.putBoolean("Running", latch.running());
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.stark_fusion.stark_generator");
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
        return new StarkGeneratorMenu(containerId, inventory, this, data);
    }
}
