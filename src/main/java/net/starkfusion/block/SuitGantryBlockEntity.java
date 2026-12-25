package net.starkfusion.block;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.TriState;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.starkfusion.SFSounds;
import net.starkfusion.StarkFusion;
import net.starkfusion.attachment.WornSuit;
import net.starkfusion.item.SuitcaseItem;
import net.starkfusion.logic.GantryArm;
import net.starkfusion.logic.GantryMotion;
import net.starkfusion.logic.SuitUpMethod;
import net.starkfusion.power.SuitPowerBuffer;
import net.starkfusion.power.SuitUp;
import org.jspecify.annotations.Nullable;

/**
 * The middle of the assembly platform: one suit, a buffer of FE, and at most one player who is worked on.
 *
 * <p>The four pieces move in one step, and until that tick the one who had them still has them. Going on, that is when the
 * arms are up and the plates begin to move, because the plates are drawn from the pieces a player wears. Coming off, it is
 * when the last plate is off. Before it, whatever goes wrong calls everything off and there is nothing to give back; after
 * it, the platform has no say any more. Power and room are checked at the start and again in that tick, and power is paid
 * in it. Who is worked on is never saved: after a restart the suit is simply where it was.
 */
public class SuitGantryBlockEntity extends BlockEntity implements RunningMachine {
    public static final int CAPACITY = 100_000;
    /** FE to put a suit on or take one off. */
    public static final int COST = 20_000;
    private static final List<EquipmentSlot> SLOTS =
        List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    /** Walking for this long means that the player wants to go. */
    private static final int WALK_TICKS = 10;
    private static final double MAX_DRIFT = 0.8;
    private static final int FREE_BLOCKS_ABOVE = 3;
    private static final int WHOLE_CHECK_TICKS = 20;
    /** A session that has not been worked on for this long is over: its player went so far away that nothing ticks here. */
    private static final int FORGOTTEN_TICKS = 5;

    /** The player who is worked on. The very object: another one with the same name, after a login or a respawn, is not it. */
    private static final class Session {
        private final Player player;
        /** What is coming off, or {@code null} when a suit goes on. */
        private final @Nullable WornSuit comingOff;
        private boolean platesMove;
        private long platesMoveSince;
        private long lastWork;
        private int walked;

        private Session(Player player, @Nullable WornSuit comingOff, long now) {
            this.player = player;
            this.comingOff = comingOff;
            lastWork = now;
        }

        private boolean isForgotten(long now) {
            return now - lastWork > FORGOTTEN_TICKS;
        }

        /** Whether the pieces have changed owner. Coming off, the session is over by then. */
        private boolean hasMoved() {
            return comingOff == null && platesMove;
        }
    }

    private NonNullList<ItemStack> suit = NonNullList.withSize(SLOTS.size(), ItemStack.EMPTY);
    private final SimpleEnergyHandler energy = new SimpleEnergyHandler(CAPACITY, CAPACITY, 0) {
        @Override
        protected void onEnergyChanged(int previousAmount) {
            setChanged();
        }
    };
    private @Nullable Session session;
    private @Nullable GantryMotion motion;
    /** On the client: the entity id of the player in the arms, or 0. */
    private int heldEntity;

    public SuitGantryBlockEntity(BlockPos pos, BlockState state) {
        super(SFBlocks.SUIT_GANTRY_ENTITY.get(), pos, state);
    }

    /** The stored pieces: helmet, chestplate, leggings, boots. */
    public NonNullList<ItemStack> suit() {
        return suit;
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

    /** Server: whether it is reserved for somebody. */
    public boolean isBusy() {
        return session != null;
    }

    /** The movement that goes on, or the last one. */
    public @Nullable GantryMotion motion() {
        return motion;
    }

    /** Client: whether this player stands in the arms, and does not walk. */
    public boolean isHolding(Player player) {
        return heldEntity != 0 && heldEntity == player.getId();
    }

    private static Vec3 spot(BlockPos pos) {
        return Vec3.atBottomCenterOf(pos).add(0.0, GantryArm.PLATFORM_HEIGHT / 16.0, 0.0);
    }

    private boolean isEmpty() {
        return suit.stream().allMatch(ItemStack::isEmpty);
    }

    // ------------------------------------------------------------------------------------------------ clicks

    /** Puts the piece in {@code hand} in its place. */
    void putIn(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        String mark = SuitUp.markOf(held);
        Equippable equippable = held.get(DataComponents.EQUIPPABLE);
        if (mark == null || equippable == null || player.isSpectator()) {
            return;
        }
        stopIfForgotten();
        int index = SLOTS.indexOf(equippable.slot());
        String stored = storedMark();
        if (session != null) {
            tell(player, "busy");
        } else if (!SuitUpMethod.GANTRY.fits(mark) || index < 0) {
            tell(player, "wrong_mark");
        } else if (stored != null && !stored.equals(mark)) {
            tell(player, "other_mark");
        } else if (!suit.get(index).isEmpty()) {
            tell(player, "holds_suit");
        } else {
            // Also in creative: a suit in the platform and the same one in the hand would be two.
            suit.set(index, held.split(1));
            sync();
        }
    }

    private @Nullable String storedMark() {
        for (ItemStack stack : suit) {
            if (!stack.isEmpty()) {
                return SuitUp.markOf(stack);
            }
        }
        return null;
    }

    /** A click without a suit piece: takes the worn suit off or puts the stored one on. Sneaking gives it back by hand. */
    void use(Player player) {
        if (level == null || level.isClientSide() || player.isSpectator() || !player.isAlive()) {
            return;
        }
        stopIfForgotten();
        if (session != null) {
            tell(player, "busy");
            return;
        }
        if (player.isSecondaryUseActive()) {
            giveBack(player);
            return;
        }
        String worn = SuitUp.wornMark(player);
        if (worn == null) {
            if (isEmpty()) {
                tell(player, "empty");
            } else if (suit.stream().anyMatch(ItemStack::isEmpty)) {
                tell(player, "incomplete", 4 - suit.stream().filter(ItemStack::isEmpty).count());
            } else if (canStart(player) && canPutOn(player)) {
                begin(player, null, GantryMotion.isQuick(storedMark()));
            }
        } else if (!SuitUpMethod.GANTRY.fits(worn)) {
            tell(player, "wrong_mark");
        } else if (!isEmpty()) {
            tell(player, "holds_suit");
        } else if (!SuitUp.isSuitedUp(player)) {
            tell(player, "wait");
        } else if (canStart(player) && canTakeOff(player)) {
            begin(player, WornSuit.of(player), GantryMotion.isQuick(worn));
        }
    }

    private void giveBack(Player player) {
        if (isEmpty()) {
            tell(player, "empty");
            return;
        }
        for (int i = 0; i < suit.size(); i++) {
            ItemStack stack = suit.get(i);
            if (stack.isEmpty()) {
                continue;
            }
            List<Integer> free = freeSlots(player);
            if (!free.isEmpty()) {
                suit.set(i, ItemStack.EMPTY);
                player.getInventory().setItem(free.getFirst(), stack);
            } else if (player.drop(stack.copy(), false) != null) {
                // Another mod may refuse the drop, so the piece leaves only when it is out.
                suit.set(i, ItemStack.EMPTY);
            }
        }
        sync();
    }

    /** The one in the hand comes last: armor there would be put on by a right click held a bit long. */
    private static List<Integer> freeSlots(Player player) {
        Inventory inventory = player.getInventory();
        List<Integer> free = new ArrayList<>();
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            if (slot != inventory.getSelectedSlot() && inventory.getItem(slot).isEmpty()) {
                free.add(slot);
            }
        }
        if (player.getMainHandItem().isEmpty()) {
            free.add(inventory.getSelectedSlot());
        }
        return free;
    }

    private static void tell(Player player, String what, Object... arguments) {
        player.sendOverlayMessage(Component.translatable("block.stark_fusion.suit_gantry." + what, arguments).withStyle(ChatFormatting.RED));
    }

    // ------------------------------------------------------------------------------------------------ what it takes

    private boolean canStart(Player player) {
        if (!player.onGround() || player.isPassenger() || player.getAbilities().flying
            || level == null || SuitGantryBlock.controller(level, player.blockPosition()) != this) {
            tell(player, "step_on");
            return false;
        }
        if (!SuitGantryBlock.isWhole(level, worldPosition)) {
            level.destroyBlock(worldPosition, true);
            return false;
        }
        for (BlockPos pos : BlockPos.betweenClosed(worldPosition.offset(-1, 1, -1), worldPosition.offset(1, FREE_BLOCKS_ABOVE, 1))) {
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                tell(player, "no_room_above");
                return false;
            }
        }
        return true;
    }

    /** At the start, and again when the pieces move. */
    private boolean canPutOn(Player player) {
        if (!hasPower(player) || SuitcaseItem.refusedByCurse(player)) {
            return false;
        }
        long worn = SLOTS.stream().filter(slot -> !player.getItemBySlot(slot).isEmpty()).count();
        if (freeSlots(player).size() < worn) {
            tell(player, "no_inventory_room");
            return false;
        }
        return true;
    }

    /** At the start, and again when the pieces move. */
    private boolean canTakeOff(Player player) {
        return isEmpty() && hasPower(player) && !SuitcaseItem.refusedByCurse(player);
    }

    private boolean hasPower(Player player) {
        if (storedEnergy() < COST) {
            tell(player, "no_power", COST, storedEnergy());
            return false;
        }
        return true;
    }

    // ------------------------------------------------------------------------------------------------ the work

    private void begin(Player player, @Nullable WornSuit comingOff, boolean quick) {
        long now = level.getGameTime();
        session = new Session(player, comingOff, now);
        motion = GantryMotion.begin(now, quick, comingOff == null, motion == null ? 0.0F : motion.raised(now, 0.0F));
        Vec3 spot = spot(worldPosition);
        player.teleportTo(spot.x, spot.y, spot.z);
        player.setDeltaMovement(Vec3.ZERO);
        sync();
    }

    /** Not in the same tick for all platforms. */
    public static boolean looksForMissingParts(long now, BlockPos pos) {
        return Math.floorMod(now + pos.getX() * 7L + pos.getZ() * 11L + pos.getY(), WHOLE_CHECK_TICKS) == 0;
    }

    public static void serverTick(ServerLevel level, BlockPos pos, BlockState state, SuitGantryBlockEntity gantry) {
        if (gantry.isRemoved()) {
            return;
        }
        if (looksForMissingParts(level.getGameTime(), pos) && !SuitGantryBlock.isWhole(level, pos)) {
            level.destroyBlock(pos, true);
            return;
        }
        if (gantry.session != null && gantry.motion != null) {
            gantry.work(gantry.session, gantry.motion, level.getGameTime());
        }
    }

    private void work(Session session, GantryMotion motion, long now) {
        Player player = session.player;
        stopIfForgotten();
        if (this.session == null) {
            return;
        }
        session.lastWork = now;
        session.walked = walks(player) ? session.walked + 1 : 0;
        if (!stays(session)) {
            if (!session.hasMoved()) {
                tell(player, "cancelled");
            }
            stop();
        } else if (session.comingOff == null) {
            if (!session.platesMove && now >= motion.platesTime()) {
                if (!SuitGantryBlock.isWhole(level, worldPosition) || !putSuitOn(player, motion.plateTicks())) {
                    stop();
                    return;
                }
                session.platesMove = true;
            }
            if (now >= motion.endTime()) {
                stop();
            }
        } else if (!session.comingOff.isWornBy(player)) {
            stop();
        } else if (!session.platesMove && now >= motion.platesTime()) {
            session.platesMove = SuitUp.startOff(player, SuitUpMethod.GANTRY, motion.plateTicks());
            session.platesMoveSince = now;
            if (!session.platesMove) {
                stop();
            }
        } else if (session.platesMove && !SuitUp.isComingOff(player, SuitUpMethod.GANTRY)) {
            stop();
        }
    }

    /** Whether the player is still there and still wants to. */
    private boolean stays(Session session) {
        Player player = session.player;
        Vec3 spot = spot(worldPosition);
        if (!player.isAlive() || player.isRemoved() || player.isSpectator() || player.isPassenger() || player.getAbilities().flying
            || player.level() != level || Math.hypot(player.getX() - spot.x, player.getZ() - spot.z) > MAX_DRIFT
            || Math.abs(player.getY() - spot.y) > MAX_DRIFT) {
            return false;
        }
        return session.walked < WALK_TICKS && !(player instanceof ServerPlayer serverPlayer && serverPlayer.getLastClientInput().jump());
    }

    private static boolean walks(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        Input input = serverPlayer.getLastClientInput();
        return input.forward() != input.backward() || input.left() != input.right();
    }

    private void stopIfForgotten() {
        if (session != null && level != null && session.isForgotten(level.getGameTime())) {
            stop();
        }
    }

    /** The one step from the platform to the player. False, with nothing changed, when it is not possible any more. */
    private boolean putSuitOn(Player player, int plateTicks) {
        if (suit.stream().anyMatch(ItemStack::isEmpty) || !canPutOn(player)) {
            return false;
        }
        SuitPowerBuffer.flush(player);
        List<Integer> free = freeSlots(player);
        energy.set(storedEnergy() - COST);
        for (int i = 0; i < SLOTS.size(); i++) {
            ItemStack before = player.getItemBySlot(SLOTS.get(i));
            player.setItemSlot(SLOTS.get(i), suit.get(i), true);
            suit.set(i, ItemStack.EMPTY);
            if (!before.isEmpty()) {
                player.getInventory().setItem(free.removeFirst(), before);
            }
        }
        SuitUp.start(player, SuitUpMethod.GANTRY, plateTicks);
        player.gameEvent(GameEvent.EQUIP);
        sync();
        return true;
    }

    /**
     * The one step from the player to the platform under them, at the end of the movement; {@link SuitUp} calls it. False,
     * with nothing changed, when no platform is taking off this very suit, or it is not possible any more.
     */
    public static boolean takeSuitOff(Player player) {
        SuitGantryBlockEntity gantry = SuitGantryBlock.controller(player.level(), player.blockPosition());
        return gantry != null && gantry.takeOff(player);
    }

    private boolean takeOff(Player player) {
        if (session == null || session.player != player || session.comingOff == null || !session.comingOff.isWornBy(player)
            || session.isForgotten(level.getGameTime()) || !stays(session) || !SuitGantryBlock.isWhole(level, worldPosition) || !canTakeOff(player)) {
            return false;
        }
        SuitPowerBuffer.flush(player);
        energy.set(storedEnergy() - COST);
        for (int i = 0; i < SLOTS.size(); i++) {
            suit.set(i, player.getItemBySlot(SLOTS.get(i)));
            player.setItemSlot(SLOTS.get(i), ItemStack.EMPTY, true);
        }
        player.gameEvent(GameEvent.UNEQUIP);
        session = null;
        sync();
        return true;
    }

    /** Lets go of the player, whatever goes on. A suit that has not moved stays where it is, and the arms fold away. */
    public void stop() {
        if (session == null) {
            return;
        }
        if (session.comingOff != null) {
            SuitUp.cancelOff(session.player, SuitUpMethod.GANTRY, session.platesMoveSince);
        }
        session = null;
        if (motion != null && level != null) {
            motion = motion.stoppedAt(level.getGameTime());
        }
        sync();
    }

    /** Drops the suit. The game calls this once, when the block goes away for good. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        stop();
        super.preRemoveSideEffects(pos, state);
        for (int i = 0; i < suit.size(); i++) {
            ItemStack stack = suit.set(i, ItemStack.EMPTY);
            if (level != null && !stack.isEmpty()) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
            }
        }
    }

    /** Cables ask the outer parts, which have nothing of their own that tells them about a change. */
    @Override
    public void invalidateCapabilities() {
        super.invalidateCapabilities();
        if (level != null) {
            BlockPos.betweenClosed(worldPosition.offset(-1, 0, -1), worldPosition.offset(1, 0, 1)).forEach(level::invalidateCapabilities);
        }
    }

    // ------------------------------------------------------------------------------------------------ clients and disk

    @Override
    public boolean isRunning() {
        return level != null && motion != null && motion.isMoving(level.getGameTime());
    }

    @Override
    public SoundEvent loopSound() {
        return SFSounds.FABRICATOR_LOOP.get();
    }

    /** Which way the stored suit looks. */
    public Direction facing() {
        return getBlockState().getValue(SuitGantryBlock.FACING);
    }

    private void sync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** What is saved, and the movement, which is not. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        if (motion != null) {
            tag.putLong("Start", motion.startTime());
            tag.putInt("Raise", motion.raiseTicks());
            tag.putInt("Plates", motion.plateTicks());
            tag.putBoolean("On", motion.puttingOn());
            tag.putLong("Stop", motion.stopTime());
            tag.putFloat("RaisedFrom", motion.raisedFrom());
        }
        if (session != null) {
            tag.putInt("Held", session.player.getId());
        }
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        suit = NonNullList.withSize(SLOTS.size(), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, suit);
        energy.deserialize(input);
        int plates = input.getIntOr("Plates", 0);
        motion = plates <= 0 ? null : new GantryMotion(input.getLongOr("Start", 0L), input.getIntOr("Raise", 1), plates,
            input.getBooleanOr("On", true), input.getLongOr("Stop", 0L), input.getFloatOr("RaisedFrom", 0.0F));
        heldEntity = input.getIntOr("Held", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, suit);
        energy.serialize(output);
    }

    @EventBusSubscriber(modid = StarkFusion.MOD_ID)
    public static final class Events {
        private Events() {
        }

        /** Sneaking with something in the other hand would skip the platform, and it gives the suit back to an empty hand. */
        @SubscribeEvent
        public static void onClick(PlayerInteractEvent.RightClickBlock event) {
            Player player = event.getEntity();
            if (event.getHand() == InteractionHand.MAIN_HAND && player.isSecondaryUseActive() && player.getMainHandItem().isEmpty()
                && event.getLevel().getBlockState(event.getPos()).getBlock() instanceof SuitGantryBlock) {
                event.setUseBlock(TriState.TRUE);
            }
        }

        /** A hit calls it off, as long as the pieces have not moved. */
        @SubscribeEvent
        public static void onDamage(LivingDamageEvent.Post event) {
            Entity entity = event.getEntity();
            if (entity.level().isClientSide() || event.getOriginalDamage() <= 0.0F
                || !(SuitGantryBlock.controller(entity.level(), entity.blockPosition()) instanceof SuitGantryBlockEntity gantry)) {
                return;
            }
            Session session = gantry.session;
            if (session != null && session.player == entity && !session.hasMoved()) {
                tell(session.player, "cancelled");
                gantry.stop();
            }
        }
    }
}
