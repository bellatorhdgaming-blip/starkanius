package net.starkfusion.item;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.starkfusion.SFSounds;
import net.starkfusion.StarkFusion;
import net.starkfusion.component.ArcReactorData;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.logic.SuitUpMethod;
import net.starkfusion.power.SuitPowerBuffer;
import net.starkfusion.power.SuitUp;

/**
 * The Mark V as a suitcase. {@link #deploy} turns the case in a hand into the four worn pieces and {@link #pack} turns
 * the worn pieces into a case. Both run on the server and move everything in one step, so there is never a moment with
 * two suits or none. The time it takes is in {@link SuitUp}: the suit unfolds after {@code deploy}, and
 * {@link #startPacking} folds it up before {@code pack}. A packed suit is kept in the case's
 * {@code minecraft:container}, and so is the new suit of a case from the fabricator, with the reactor that went into it.
 * A case without that component holds a new suit.
 */
public class SuitcaseItem extends Item {
    /** The worn pieces, in the order they are kept in the case. */
    private static final Map<EquipmentSlot, String> PIECES = new EnumMap<>(Map.of(EquipmentSlot.HEAD, "helmet",
        EquipmentSlot.CHEST, "chestplate", EquipmentSlot.LEGS, "leggings", EquipmentSlot.FEET, "boots"));

    public SuitcaseItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        // The hand is read again: without it, the game would put this used-up stack back over whatever is there now.
        return deploy(player, hand)
            ? InteractionResult.SUCCESS.heldItemTransformedTo(player.getItemInHand(hand))
            : InteractionResult.FAIL;
    }

    /**
     * Puts on the suit from the case in {@code hand} and uses up the case, also in creative. What the player wore goes to
     * the inventory, or on the ground when that is full. Returns false, with nothing changed, when there is no case in
     * the hand, the player is dead or a spectator, or something worn cannot be taken off.
     */
    public static boolean deploy(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!canChange(player) || !(held.getItem() instanceof SuitcaseItem)) {
            return false;
        }
        Map<EquipmentSlot, ItemStack> suit = new EnumMap<>(EquipmentSlot.class);
        List<ItemStack> leftOver = new ArrayList<>();
        for (ItemStack stack : contents(held)) {
            Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
            if (equippable == null || !PIECES.containsKey(equippable.slot()) || suit.putIfAbsent(equippable.slot(), stack) != null) {
                leftOver.add(stack);
            }
        }
        if (suit.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("item.stark_fusion.mark_5_case.no_suit").withStyle(ChatFormatting.RED));
            return false;
        }
        if (refusedByCurse(player)) {
            return false;
        }

        boolean emptyMainHand = player.getMainHandItem().isEmpty();
        SuitPowerBuffer.flush(player);
        player.awardStat(Stats.ITEM_USED.get(held.getItem()));
        suit.forEach((slot, stack) -> {
            leftOver.add(player.getItemBySlot(slot));
            wear(player, slot, stack);
        });
        // Old armor in a hand would be swapped back on by a right click held a bit long, so the case goes last.
        leftOver.forEach(stack -> giveBack(player, stack));
        held.shrink(1);
        if (held.isEmpty()) {
            player.setItemInHand(hand, ItemStack.EMPTY);
        }
        if (emptyMainHand) {
            clearMainHand(player);
        }
        playSound(player);
        player.gameEvent(GameEvent.EQUIP);
        SuitUp.start(player, SuitUpMethod.SUITCASE);
        return true;
    }

    /**
     * Folds the worn Mark V into a case that keeps every component of the pieces. The case goes to the main hand if that
     * is empty, else to the inventory, else on the ground. Returns false, with nothing changed, unless all four pieces
     * are worn and can be taken off by a living player.
     */
    public static boolean pack(Player player) {
        if (!canPack(player)) {
            return false;
        }

        SuitPowerBuffer.flush(player);
        List<ItemStack> suit = new ArrayList<>();
        for (EquipmentSlot slot : PIECES.keySet()) {
            suit.add(player.getItemBySlot(slot));
            wear(player, slot, ItemStack.EMPTY);
        }
        ItemStack packed = new ItemStack(SFItems.MARK_5_CASE.get());
        packed.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(suit));
        if (player.getMainHandItem().isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, packed);
        } else {
            giveBack(player, packed);
        }
        player.gameEvent(GameEvent.UNEQUIP);
        return true;
    }

    /**
     * Begins to fold up a Mark V that is ready. The pieces stay on until {@link SuitUp} calls {@link #pack}, which checks
     * everything again.
     */
    public static boolean startPacking(Player player) {
        if (!SuitUp.isSuitedUp(player) || !canPack(player) || !SuitUp.startOff(player, SuitUpMethod.SUITCASE)) {
            return false;
        }
        playSound(player);
        return true;
    }

    private static boolean canPack(Player player) {
        return canChange(player) && PIECES.keySet().stream().allMatch(slot -> player.getItemBySlot(slot).is(piece(slot)))
            && !refusedByCurse(player);
    }

    private static boolean canChange(Player player) {
        return !player.level().isClientSide() && player.isAlive() && !player.isRemoved() && !player.isSpectator();
    }

    private static Item piece(EquipmentSlot slot) {
        return BuiltInRegistries.ITEM.getValue(StarkFusion.id("mark_5_" + PIECES.get(slot)));
    }

    /** Packs a new suit in a new case, with this reactor mounted. The recipe of the case uses it for the one it takes. */
    public static void packNewSuit(ItemStack suitcase, ArcReactorData reactor) {
        suitcase.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(newSuit(reactor)));
    }

    /**
     * Copies of what is in the case. One that nothing was ever packed in, from the creative menu or a command, holds a
     * new suit with a new reactor.
     */
    private static List<ItemStack> contents(ItemStack suitcase) {
        ItemContainerContents packed = suitcase.get(DataComponents.CONTAINER);
        if (packed != null) {
            return packed.nonEmptyItemCopyStream().toList();
        }
        return newSuit(ArcReactorItem.dataOf(new ItemStack(SFItems.ARC_REACTOR_MK2.get())));
    }

    private static List<ItemStack> newSuit(ArcReactorData reactor) {
        List<ItemStack> suit = new ArrayList<>();
        for (EquipmentSlot slot : PIECES.keySet()) {
            ItemStack stack = new ItemStack(piece(slot));
            if (slot == EquipmentSlot.CHEST) {
                stack.set(SFDataComponents.ARC_REACTOR.get(), reactor);
            }
            suit.add(stack);
        }
        return suit;
    }

    /** Curse of Binding holds: the player is told which piece it is, and the suit stays as it was. */
    private static boolean refusedByCurse(Player player) {
        for (EquipmentSlot slot : PIECES.keySet()) {
            ItemStack worn = player.getItemBySlot(slot);
            if (EnchantmentHelper.has(worn, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)) {
                player.sendOverlayMessage(Component.translatable("item.stark_fusion.mark_5_case.cursed", worn.getHoverName())
                    .withStyle(ChatFormatting.RED));
                return true;
            }
        }
        return false;
    }

    /** Changes a worn piece without its own equip sound; the case has one sound for all four. */
    private static void wear(Player player, EquipmentSlot slot, ItemStack stack) {
        player.setItemSlot(slot, stack, true);
    }

    /** Not {@code Inventory.add}: that deletes what does not fit for a player in creative. */
    private static void giveBack(Player player, ItemStack stack) {
        if (!stack.isEmpty()) {
            player.getInventory().placeItemBackInInventory(stack);
        }
    }

    /** Moves what landed in the selected slot to another free one, or on the ground when there is none and that is allowed. */
    private static void clearMainHand(Player player) {
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty()) {
            return;
        }
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            if (slot != inventory.getSelectedSlot() && inventory.getItem(slot).isEmpty()) {
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                inventory.setItem(slot, stack);
                return;
            }
        }
        // Another mod may refuse the drop, so the hand is emptied only when the stack is out.
        if (player.drop(stack.copy(), false) != null) {
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }
    }

    private static void playSound(Player player) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SFSounds.CASE_UNFOLD.get(), SoundSource.PLAYERS,
            1.0F, 1.0F);
    }

    /** Like a shulker box: no case with a suit inside another container item. */
    @Override
    public boolean canFitInsideContainerItems(ItemStack stack) {
        return false;
    }

    /** Like a shulker box: when the case burns or blows up, the suit is left on the ground. */
    @Override
    public void onDestroyed(ItemEntity entity, DamageSource source) {
        ItemContainerContents packed = entity.getItem().set(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        if (packed != null) {
            ItemUtils.onContainerDestroyed(entity, packed.nonEmptyItemCopyStream());
        }
    }
}
