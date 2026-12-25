package net.starkfusion.block;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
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
import net.starkfusion.SFSounds;
import net.starkfusion.logic.RunningLatch;
import net.starkfusion.recipe.FabricatingRecipe;
import net.starkfusion.recipe.FabricatorInput;
import net.starkfusion.recipe.SFRecipeSerializers;

/**
 * Fabricator: nine input slots, one output slot and an FE buffer. While the inputs match a {@link FabricatingRecipe}
 * and the output has room it spends {@code ceil(energy / time)} FE per tick. With too little FE for a tick it pauses and
 * keeps its progress; if the matching recipe changes or disappears the progress starts over. When the progress reaches
 * the recipe time, each input slot shrinks by exactly what the recipe takes from it and the result goes to the output.
 */
public class FabricatorBlockEntity extends BaseContainerBlockEntity implements RunningMachine {
    public static final int BUFFER_CAPACITY = 100_000;
    public static final int MAX_RECEIVE = 2_000;
    public static final int INPUT_SLOTS = FabricatorInput.SLOTS;
    public static final int OUTPUT_SLOT = INPUT_SLOTS;
    public static final int SLOT_COUNT = INPUT_SLOTS + 1;

    /** The slots as seen by automation: insertion into the nine inputs only, extraction from the output only. */
    private final class Slots extends ItemStacksResourceHandler {
        private Slots() {
            super(SLOT_COUNT);
        }

        NonNullList<ItemStack> list() {
            return stacks;
        }

        void replace(NonNullList<ItemStack> list) {
            setStacks(list);
        }

        @Override
        public boolean isValid(int index, ItemResource resource) {
            return index < INPUT_SLOTS;
        }

        @Override
        public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
            return index < INPUT_SLOTS ? super.insert(index, resource, amount, transaction) : 0;
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            return index == OUTPUT_SLOT ? super.extract(index, resource, amount, transaction) : 0;
        }

        @Override
        protected void onContentsChanged(int index, ItemStack previousContents) {
            setChanged();
        }
    }

    private final Slots inventory = new Slots();
    private final SimpleEnergyHandler energy = new SimpleEnergyHandler(BUFFER_CAPACITY, MAX_RECEIVE, 0) {
        @Override
        protected void onEnergyChanged(int previousAmount) {
            setChanged();
        }
    };
    private final RunningLatch latch = new RunningLatch();
    private int progress;
    private int total;
    private Identifier currentRecipe;

    /** Menu sync: buffer as two unsigned 16-bit halves, then progress and total time (container data travels as shorts). */
    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> energy.getAmountAsInt() & 0xFFFF;
                case 1 -> energy.getAmountAsInt() >>> 16;
                case 2 -> progress;
                default -> total;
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

    public FabricatorBlockEntity(BlockPos pos, BlockState state) {
        super(SFBlocks.FABRICATOR_ENTITY.get(), pos, state);
    }

    /** Insert-only energy view for the capability. */
    public EnergyHandler energy() {
        return energy;
    }

    public int storedEnergy() {
        return energy.getAmountAsInt();
    }

    public void setStoredEnergy(int amount) {
        energy.set(amount);
    }

    public int progress() {
        return progress;
    }

    /** Item view for the block capability. */
    public ResourceHandler<ItemResource> itemHandler() {
        return inventory;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot < INPUT_SLOTS;
    }

    public static void serverTick(ServerLevel level, BlockPos pos, BlockState state, FabricatorBlockEntity fabricator) {
        boolean worked = fabricator.work(level);
        if (fabricator.latch.update(worked) != RunningLatch.Change.NONE) {
            fabricator.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public boolean isRunning() {
        return latch.running();
    }

    @Override
    public SoundEvent loopSound() {
        return SFSounds.FABRICATOR_LOOP.get();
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

    private FabricatorInput input() {
        List<ItemStack> stacks = new ArrayList<>(INPUT_SLOTS);
        for (int i = 0; i < INPUT_SLOTS; i++) {
            stacks.add(inventory.list().get(i));
        }
        return new FabricatorInput(stacks);
    }

    private void restart() {
        if (progress != 0 || currentRecipe != null || total != 0) {
            progress = 0;
            total = 0;
            currentRecipe = null;
            setChanged();
        }
    }

    /** One tick of work; false when there is nothing to make, no room for it or too little FE. */
    private boolean work(ServerLevel level) {
        FabricatorInput input = input();
        RecipeHolder<FabricatingRecipe> holder = level.recipeAccess()
            .getRecipeFor(SFRecipeSerializers.FABRICATING_TYPE.get(), input, level).orElse(null);
        if (holder == null) {
            restart();
            return false;
        }
        FabricatingRecipe recipe = holder.value();
        Identifier id = holder.id().identifier();
        if (!id.equals(currentRecipe)) {
            progress = 0;
            currentRecipe = id;
        }
        total = recipe.time();
        ItemStack result = recipe.assemble(input);
        ItemStack output = inventory.list().get(OUTPUT_SLOT);
        if (!output.isEmpty() && !(ItemStack.isSameItemSameComponents(output, result)
            && output.getCount() + result.getCount() <= output.getMaxStackSize())) {
            return false;
        }
        int cost = (recipe.energy() + recipe.time() - 1) / recipe.time();
        if (energy.getAmountAsInt() < cost) {
            return false;
        }
        energy.set(energy.getAmountAsInt() - cost);
        progress++;
        if (progress >= recipe.time()) {
            finish(level, recipe, input, result);
        }
        setChanged();
        return true;
    }

    private void finish(ServerLevel level, FabricatingRecipe recipe, FabricatorInput input, ItemStack result) {
        int[][] take = recipe.take(input);
        if (take == null) {
            restart();
            return;
        }
        for (int slot = 0; slot < INPUT_SLOTS; slot++) {
            int used = 0;
            for (int count : take[slot]) {
                used += count;
            }
            if (used > 0) {
                inventory.list().get(slot).shrink(used);
            }
        }
        ItemStack output = inventory.list().get(OUTPUT_SLOT);
        if (output.isEmpty()) {
            inventory.list().set(OUTPUT_SLOT, result);
        } else {
            output.grow(result.getCount());
        }
        progress = 0;
        currentRecipe = null;
        level.playSound(null, worldPosition, SFSounds.MACHINE_DONE.get(), SoundSource.BLOCKS, 0.6F, 1.0F);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        NonNullList<ItemStack> loaded = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, loaded);
        inventory.replace(loaded);
        energy.deserialize(input);
        progress = input.getIntOr("Progress", 0);
        latch.restore(input.getBooleanOr("Running", false));
        currentRecipe = input.getStringOr("Recipe", "").isEmpty() ? null : Identifier.tryParse(input.getStringOr("Recipe", ""));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, inventory.list());
        energy.serialize(output);
        output.putInt("Progress", progress);
        output.putBoolean("Running", latch.running());
        if (currentRecipe != null) {
            output.putString("Recipe", currentRecipe.toString());
        }
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.stark_fusion.fabricator");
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
        return SLOT_COUNT;
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return new FabricatorMenu(containerId, inventory, this, data);
    }
}
