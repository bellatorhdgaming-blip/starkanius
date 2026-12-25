package net.starkfusion.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.starkfusion.StarkFusion;
import net.starkfusion.block.SuitGantryBlockEntity;
import net.threetag.palladium.client.ClientEntityDataTypes;
import net.threetag.palladium.entity.SuitStand;
import net.threetag.palladium.entity.data.PalladiumEntityData;
import org.jspecify.annotations.Nullable;

/**
 * The stored suit of each assembly platform near the player: a suit stand that is in no level, wearing the real pieces, so
 * Palladium draws them as on a player. It sinks into the floor to make room for whoever steps up.
 */
public final class GantryDisplay {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final int SINK_TICKS = 10;
    /** Someone this near the middle would stand inside the suit. */
    private static final double CLEARANCE = 1.1;

    private static final Map<SuitGantryBlockEntity, GantryDisplay> DISPLAYS = new HashMap<>();

    private final SuitStand stand;
    private int sunk;
    private int sunkBefore;

    private GantryDisplay(SuitGantryBlockEntity gantry, boolean sunk) {
        Vec3 spot = Vec3.atBottomCenterOf(gantry.getBlockPos());
        stand = new SuitStand(gantry.getLevel(), spot.x, spot.y, spot.z);
        stand.setNoBasePlate(true);
        stand.setDyeColor(DyeColor.BLACK);
        float yRot = gantry.facing().toYRot();
        stand.setYRot(yRot);
        stand.setYBodyRot(yRot);
        stand.setYHeadRot(yRot);
        stand.yRotO = stand.yBodyRotO = stand.yHeadRotO = yRot;
        this.sunk = sunkBefore = sunk ? SINK_TICKS : 0;
    }

    /** Client tick of a platform. */
    public static void tick(SuitGantryBlockEntity gantry) {
        MachineSounds.tick(gantry);
        if (gantry.suit().stream().allMatch(ItemStack::isEmpty)) {
            DISPLAYS.remove(gantry);
            return;
        }
        boolean down = inTheWay(gantry);
        // New here, or just taken off someone: then it comes up when they step away.
        DISPLAYS.computeIfAbsent(gantry, key -> new GantryDisplay(gantry, down)).tick(gantry, down);
    }

    private static boolean inTheWay(SuitGantryBlockEntity gantry) {
        Level level = gantry.getLevel();
        if (gantry.motion() != null && gantry.motion().isMoving(level.getGameTime())) {
            return true;
        }
        Vec3 middle = Vec3.atBottomCenterOf(gantry.getBlockPos());
        for (Player player : level.players()) {
            Vec3 way = player.position().subtract(middle);
            if (!player.isSpectator() && way.horizontalDistance() < CLEARANCE && way.y > -1.0 && way.y < 2.5) {
                return true;
            }
        }
        return false;
    }

    private void tick(SuitGantryBlockEntity gantry, boolean down) {
        sunkBefore = sunk;
        sunk = Mth.clamp(sunk + (down ? 1 : -1), 0, SINK_TICKS);
        List<ItemStack> suit = gantry.suit();
        for (int i = 0; i < SLOTS.length; i++) {
            if (stand.getItemBySlot(SLOTS[i]) != suit.get(i)) {
                stand.setItemSlot(SLOTS[i], suit.get(i), true);
            }
        }
        // Nothing ticks an entity that is in no level, and the layers are found in its tick.
        stand.tickCount++;
        PalladiumEntityData.opt(stand, ClientEntityDataTypes.RENDER_LAYERS).ifPresent(PalladiumEntityData::tick);
    }

    static @Nullable GantryDisplay of(SuitGantryBlockEntity gantry) {
        return DISPLAYS.get(gantry);
    }

    SuitStand stand() {
        return stand;
    }

    /** 0 when it stands on the platform, 1 when it is under the floor. */
    float sunk(float partialTick) {
        float share = Mth.lerp(partialTick, sunkBefore, sunk) / SINK_TICKS;
        return share * share * (3.0F - 2.0F * share);
    }

    @EventBusSubscriber(modid = StarkFusion.MOD_ID, value = Dist.CLIENT)
    public static final class Events {
        private Events() {
        }

        @SubscribeEvent
        public static void onUnload(LevelEvent.Unload event) {
            if (event.getLevel().isClientSide()) {
                DISPLAYS.keySet().removeIf(gantry -> gantry.getLevel() == event.getLevel());
            }
        }

        /** Broken, or its chunk is gone: nothing ticks it any more. */
        @SubscribeEvent
        public static void onTick(ClientTickEvent.Post event) {
            DISPLAYS.keySet().removeIf(SuitGantryBlockEntity::isRemoved);
        }
    }
}
