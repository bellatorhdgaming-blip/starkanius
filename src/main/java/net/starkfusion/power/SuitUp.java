package net.starkfusion.power;

import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.starkfusion.SFSounds;
import net.starkfusion.StarkFusion;
import net.starkfusion.attachment.SFAttachments;
import net.starkfusion.attachment.SuitUpState;
import net.starkfusion.attachment.WornSuit;
import net.starkfusion.block.SuitGantryBlockEntity;
import net.starkfusion.item.SuitcaseItem;
import net.starkfusion.logic.SuitUpMethod;
import net.starkfusion.logic.SuitUpTimeline;
import net.threetag.palladium.item.suitset.SuitSet;
import net.threetag.palladium.item.suitset.SuitSets;
import net.threetag.palladium.registry.PalladiumRegistries;
import org.jspecify.annotations.Nullable;

/**
 * Suits going on and coming off. The server always moves all four pieces in one step, before the animation when they go
 * on and after it when they come off, so nothing can be lost on the way. (On the assembly platform the arms rise first;
 * see {@link SuitGantryBlockEntity}.) What takes time is only a state
 * ({@link SFAttachments#SUIT_UP}) that locks weapons and flight and that the plates are drawn from.
 *
 * <p>Each suit-up is bound to the four stacks it began with ({@link SFAttachments#WORN_SUIT}). A suit is ready when it is
 * worn, bound and nothing is going on, so a suit nobody has seen yet is never ready by mistake.
 */
@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class SuitUp {
    /** Someone this close helps with the bolts of a Mark I. */
    private static final double HELP_DISTANCE = 3.0;
    /** A suit that came off stays hidden until the clients have been told that the pieces are gone. */
    private static final int HIDDEN_TICKS = 2;

    private SuitUp() {
    }

    /** Starts to put on the full suit the player wears, in place of whatever went on. False without a full suit. */
    public static boolean start(Player player, SuitUpMethod method) {
        SuitSet suit = wornSet(player);
        if (suit == null || !canChange(player)) {
            return false;
        }
        return start(player, method, method.ticksOn(isMarkOne(suit), isMarkOne(suit) && !hasHelper(player)));
    }

    /** Like {@link #start(Player, SuitUpMethod)}, in the time something else has set for it. */
    public static boolean start(Player player, SuitUpMethod method, int ticks) {
        if (wornSet(player) == null || !canChange(player)) {
            return false;
        }
        begin(player, method, ticks, true);
        return true;
    }

    /** Starts to take off a suit that is ready. The pieces stay on until the end, when {@code method} moves them. */
    public static boolean startOff(Player player, SuitUpMethod method) {
        return startOff(player, method, method.ticks(false));
    }

    public static boolean startOff(Player player, SuitUpMethod method, int ticks) {
        if (!canChange(player) || !isSuitedUp(player)) {
            return false;
        }
        begin(player, method, ticks, false);
        return true;
    }

    /** Whether a suit is coming off by {@code method}, and the pieces have not moved yet. */
    public static boolean isComingOff(Player player, SuitUpMethod method) {
        SuitUpState state = player.getExistingDataOrNull(SFAttachments.SUIT_UP);
        return state != null && state.method() == method && !state.puttingOn() && player.getData(SFAttachments.WORN_SUIT).isWornBy(player);
    }

    /** Calls off a suit that is coming off by {@code method}: it stays on, and is ready. */
    public static void cancelOff(Player player, SuitUpMethod method) {
        if (isComingOff(player, method)) {
            player.removeData(SFAttachments.SUIT_UP);
        }
    }

    /** Whether a suit is going on or coming off right now. */
    public static boolean isActive(LivingEntity entity) {
        SuitUpState state = entity.getExistingDataOrNull(SFAttachments.SUIT_UP);
        return state != null && entity.level().getGameTime() < state.endTime();
    }

    /** Whether a full suit is worn and ready. The client only knows the state, the server also the pieces. */
    public static boolean isSuitedUp(LivingEntity entity) {
        return wornSet(entity) != null && entity.getExistingDataOrNull(SFAttachments.SUIT_UP) == null
            && (entity.level().isClientSide() || entity.getData(SFAttachments.WORN_SUIT).isWornBy(entity));
    }

    /**
     * The worn suit is ready at once: after a login, a respawn or a portal there is nothing to wait for. A suit that was
     * coming off stays on.
     */
    public static void finish(Player player) {
        player.removeData(SFAttachments.SUIT_UP);
        player.setData(SFAttachments.WORN_SUIT, wornSet(player) != null ? WornSuit.of(player) : WornSuit.NONE);
    }

    /** How far the plates that move from {@code start} to {@code end} of the whole suit-up have come. */
    public static float progress(LivingEntity entity, float start, float end, float partialTick, boolean shortened) {
        SuitUpState state = entity.getExistingDataOrNull(SFAttachments.SUIT_UP);
        if (state == null) {
            return 1.0F;
        }
        float position = state.position(entity.level().getGameTime(), partialTick);
        return SuitUpTimeline.progress(shortened ? SuitUpTimeline.shortened(position, state.puttingOn()) : position, 0.0F, start, end - start);
    }

    /** One server tick. Also finds suits put on by hand. */
    public static void tick(Player player) {
        long now = player.level().getGameTime();
        SuitUpState state = player.getExistingDataOrNull(SFAttachments.SUIT_UP);
        if (state != null && !state.puttingOn() && now >= state.endTime() + HIDDEN_TICKS) {
            player.removeData(SFAttachments.SUIT_UP);
            state = null;
        }
        WornSuit bound = player.getData(SFAttachments.WORN_SUIT);
        if (!bound.isWornBy(player)) {
            // Another piece, or one less: what went on is over, and a full suit begins again. Only a suit that has come
            // off, which is bound to nothing, stays hidden a little longer.
            if (state != null && (state.puttingOn() || !bound.pieces().isEmpty())) {
                player.removeData(SFAttachments.SUIT_UP);
            }
            if (!start(player, SuitUpMethod.MANUAL) && !bound.pieces().isEmpty()) {
                player.setData(SFAttachments.WORN_SUIT, WornSuit.NONE);
            }
            return;
        }
        if (state == null) {
            return;
        }
        if (!canChange(player)) {
            player.removeData(SFAttachments.SUIT_UP);
            return;
        }
        SuitUpTimeline timeline = isMark(wornSet(player), "mark_5") ? SuitUpTimeline.UNFOLD : SuitUpTimeline.BOTTOM_UP;
        if (now > state.startTime() && timeline.landsBetween(state.position(now - 1, 0.0F), state.position(now, 0.0F))) {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SFSounds.SUIT_ATTACH.get(),
                SoundSource.PLAYERS, 0.8F, 0.9F + player.getRandom().nextFloat() * 0.2F);
        }
        if (now < state.endTime()) {
            return;
        }
        if (!state.puttingOn() && takeOff(player, state.method())) {
            player.setData(SFAttachments.WORN_SUIT, WornSuit.NONE);
        } else {
            player.removeData(SFAttachments.SUIT_UP);
        }
    }

    /** Moves the pieces at the end. False when that is refused; then the suit just stays on. */
    private static boolean takeOff(Player player, SuitUpMethod method) {
        return switch (method) {
            case SUITCASE -> SuitcaseItem.pack(player);
            case GANTRY -> SuitGantryBlockEntity.takeSuitOff(player);
            case MANUAL -> false;
        };
    }

    private static void begin(Player player, SuitUpMethod method, int ticks, boolean puttingOn) {
        player.setData(SFAttachments.WORN_SUIT, WornSuit.of(player));
        player.setData(SFAttachments.SUIT_UP, new SuitUpState(method, player.level().getGameTime(), ticks, puttingOn));
    }

    private static boolean canChange(Player player) {
        return !player.level().isClientSide() && player.isAlive() && !player.isRemoved() && !player.isSpectator();
    }

    private static boolean hasHelper(Player player) {
        return player.level() instanceof ServerLevel level && level.players().stream().anyMatch(other ->
            other != player && other.isAlive() && !other.isSpectator() && other.distanceToSqr(player) <= HELP_DISTANCE * HELP_DISTANCE);
    }

    /** The Mark the entity wears all of, or {@code null}. Pieces of different Marks are no suit. */
    private static @Nullable SuitSet wornSet(LivingEntity entity) {
        List<SuitSet> sets = SuitSets.getFromItem(entity.getItemBySlot(EquipmentSlot.CHEST).getItem());
        for (SuitSet set : sets) {
            if (PalladiumRegistries.SUIT_SET.getKey(set).getNamespace().equals(StarkFusion.MOD_ID) && set.isWearing(entity)) {
                return set;
            }
        }
        return null;
    }

    /** The Mark the entity wears all four pieces of, as in the item ids ({@code mark_3}), or {@code null}. */
    public static @Nullable String wornMark(LivingEntity entity) {
        SuitSet suit = wornSet(entity);
        return suit == null ? null : PalladiumRegistries.SUIT_SET.getKey(suit).getPath();
    }

    /** The Mark this is a piece of, or {@code null}. */
    public static @Nullable String markOf(ItemStack stack) {
        for (SuitSet set : SuitSets.getFromItem(stack.getItem())) {
            Identifier id = PalladiumRegistries.SUIT_SET.getKey(set);
            if (id.getNamespace().equals(StarkFusion.MOD_ID)) {
                return id.getPath();
            }
        }
        return null;
    }

    private static boolean isMarkOne(SuitSet suit) {
        return isMark(suit, "mark_1");
    }

    private static boolean isMark(@Nullable SuitSet suit, String mark) {
        return suit != null && StarkFusion.id(mark).equals(PalladiumRegistries.SUIT_SET.getKey(suit));
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!event.getEntity().level().isClientSide()) {
            tick(event.getEntity());
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        finish(event.getEntity());
    }

    /** The clients of everyone get this too, after the state the game sends again to the new level. */
    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        finish(event.getEntity());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        finish(event.getEntity());
    }
}
