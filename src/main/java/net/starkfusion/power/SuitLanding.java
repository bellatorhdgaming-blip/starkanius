package net.starkfusion.power;

import java.util.Set;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.starkfusion.SFSounds;
import net.starkfusion.StarkFusion;
import net.starkfusion.attachment.SFAttachments;
import net.starkfusion.client.LandingMessage;
import net.starkfusion.logic.FlightMoves;
import net.starkfusion.logic.FlightMoves.Contact;
import net.threetag.palladium.entity.flight.EntityFlightHandler;

/**
 * The superhero landing: out of a steep dive in fast flight, with sneak held. {@link SuitFlightType} finds out that it
 * is one; what comes of it happens here, on the server only. The pose is a time everyone who sees the player gets
 * ({@link SFAttachments#LANDING_POSE}), and an animation of Palladium's draws it.
 */
@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class SuitLanding {
    /** The Marks that know it. The Mark V does not fly yet, so it never gets that far. */
    private static final Set<String> MARKS = Set.of("mark_2", "mark_3", "mark_5", "mark_6");
    private static final SuitPowerCost COST = new SuitPowerCost(FlightMoves.LANDING_COST);

    private SuitLanding() {
    }

    static boolean canLand(Player player) {
        return SuitUp.isSuitedUp(player) && MARKS.contains(SuitUp.wornMark(player));
    }

    /** Fluids, slime and powder snow catch a fall in their own way, and keep it. */
    static boolean isFirmGround(Player player) {
        BlockState feet = player.getInBlockState();
        BlockState ground = player.getBlockStateOn();
        return !player.isInLiquid() && feet.getFluidState().isEmpty() && !feet.is(Blocks.POWDER_SNOW)
            && !ground.is(Blocks.POWDER_SNOW) && !ground.is(Blocks.SLIME_BLOCK);
    }

    /** Settles what the ground means, if it is new. On a client it only ends the flight; the server does the rest. */
    static void touchDown(Player player, SuitFlightType.Controller flight) {
        Contact contact = flight.touch(player);
        if (player.level() instanceof ServerLevel level) {
            settle(player, level, contact, flight.lastDive());
        } else if (contact != Contact.ORDINARY) {
            LandingMessage.send();
        }
    }

    /** The client landed, with sneak held at the ground. It comes after the message that put the player there. Server only. */
    public static void onClientLanding(Player player) {
        if (player.level() instanceof ServerLevel level
            && EntityFlightHandler.get(player).getController() instanceof SuitFlightType.Controller flight) {
            settle(player, level, flight.sneakAfterAll(player), flight.lastDive());
        }
    }

    private static void settle(Player player, ServerLevel level, Contact contact, double dive) {
        if (contact == Contact.LANDING) {
            land(player, level);
        } else if (contact == Contact.FALL) {
            player.getBlockStateOn().getBlock().fallOn(level, player.getBlockStateOn(), player.getOnPos(), player, dive);
        }
    }

    /**
     * The game works out the fall when the message with the landing arrives, which is before the next tick of the flight.
     * Palladium has set the fall back in every tick, so the game knows only the last bit of it.
     */
    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof Player player) || !(player.level() instanceof ServerLevel level)
            || !(EntityFlightHandler.get(player).getController() instanceof SuitFlightType.Controller flight)) {
            return;
        }
        Contact contact = flight.touch(player);
        if (contact == Contact.LANDING) {
            event.setCanceled(true);
            land(player, level);
        } else if (contact == Contact.FALL) {
            event.setDistance(Math.max(event.getDistance(), flight.lastDive()));
        }
    }

    private static void land(Player player, ServerLevel level) {
        COST.consumeCurrency(player);
        player.resetFallDistance();
        player.setData(SFAttachments.LANDING_POSE, level.getGameTime());
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SFSounds.FLIGHT_LAND.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        BlockState ground = player.getBlockStateOn();
        if (!ground.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), player.getX(), player.getY() + 0.1, player.getZ(),
                80, 1.0, 0.1, 1.0, 0.15);
            level.sendParticles(new BlockParticleOption(ParticleTypes.DUST_PILLAR, ground), player.getX(), player.getY() + 0.1, player.getZ(),
                40, 0.8, 0.1, 0.8, 0.1);
        }
        double range = FlightMoves.LANDING_PUSH_RANGE;
        for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range),
            entity -> entity instanceof Enemy && entity.isAlive() && entity.distanceToSqr(player) <= range * range
                && player.hasLineOfSight(entity))) {
            near.knockback(FlightMoves.LANDING_PUSH, player.getX() - near.getX(), player.getZ() - near.getZ());
        }
    }

    /** Whether the pose is to be drawn now. Taking off again ends it. */
    public static boolean isPosing(LivingEntity entity) {
        Long since = entity.getExistingDataOrNull(SFAttachments.LANDING_POSE);
        if (since == null || EntityFlightHandler.get(entity).isFlying()) {
            return false;
        }
        long age = entity.level().getGameTime() - since;
        return age >= 0L && age < FlightMoves.LANDING_POSE_TICKS;
    }
}
