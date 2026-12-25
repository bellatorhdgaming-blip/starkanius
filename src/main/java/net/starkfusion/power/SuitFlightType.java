package net.starkfusion.power;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.starkfusion.component.SuitBattery;
import net.starkfusion.logic.Descent;
import net.starkfusion.logic.FlightMoves;
import net.starkfusion.logic.FlightMoves.Contact;
import net.starkfusion.logic.FlightMoves.Sneak;
import net.threetag.palladium.Palladium;
import net.threetag.palladium.documentation.CodecDocumentationBuilder;
import net.threetag.palladium.entity.PalladiumDimensions;
import net.threetag.palladium.entity.flight.DefaultFlightType;
import net.threetag.palladium.entity.flight.EntityFlightHandler;
import net.threetag.palladium.entity.flight.FlightType;
import net.threetag.palladium.entity.flight.FlightTypeSerializer;
import net.threetag.palladium.logic.value.StaticValue;
import net.threetag.palladium.logic.value.Value;
import net.threetag.palladium.util.ScreenShake;

/**
 * Palladium flight type {@code stark_fusion:suit_flight}: {@code palladium:flight} with the air brake, the precision
 * hover ({@link PrecisionHoverAbility}) and the superhero landing ({@link SuitLanding}).
 *
 * <p>Palladium runs the controller for the player's own client, which moves the player, and for the server, which works
 * out the same movement but takes the position from the client. So the brake and the hover are the same code on both
 * sides, while a landing is decided by the server from the positions it has accepted.
 */
public class SuitFlightType extends DefaultFlightType {
    public static final MapCodec<SuitFlightType> CODEC = RecordCodecBuilder.<Settings>mapCodec(i -> i.group(
        Value.NUMBER_CODEC.fieldOf("speed").forGetter(Settings::speed),
        Value.NUMBER_CODEC.optionalFieldOf("sprint_speed").forGetter(Settings::sprintSpeed),
        ScreenShake.CODEC.optionalFieldOf("screen_shake").forGetter(Settings::screenShake),
        Identifier.CODEC.optionalFieldOf("sound").forGetter(Settings::sound),
        Identifier.CODEC.optionalFieldOf("propelled_sound").forGetter(Settings::propelledSound),
        Identifier.CODEC.optionalFieldOf("propelled_start_sound").forGetter(Settings::propelledStartSound),
        Codec.BOOL.optionalFieldOf("landing", true).forGetter(Settings::landing)
    ).apply(i, Settings::new)).xmap(SuitFlightType::new, type -> type.settings);

    /** The fields of {@code palladium:flight}, which it has no getters for. */
    private record Settings(Value speed, Optional<Value> sprintSpeed, Optional<ScreenShake> screenShake, Optional<Identifier> sound,
                            Optional<Identifier> propelledSound, Optional<Identifier> propelledStartSound, boolean landing) {
    }

    private final Settings settings;

    private SuitFlightType(Settings settings) {
        super(settings.speed, settings.sprintSpeed.orElse(null), settings.screenShake.orElse(null), settings.sound.orElse(null),
            settings.propelledSound.orElse(null), settings.propelledStartSound.orElse(null), false, settings.landing);
        this.settings = settings;
    }

    @Override
    public FlightTypeSerializer<?> getSerializer() {
        return SFPalladiumRegistries.SUIT_FLIGHT.get();
    }

    @Override
    public Controller createController() {
        return new Controller();
    }

    public static class Controller extends DefaultFlightType.Controller {
        /** Ticks sneak still counts after it was let go: a client that lands stops sending keys in the next tick. */
        private static final int SNEAK_MEMORY = 2;
        /**
         * Ticks of the air brake after which nobody who brakes is in a steep dive any more, and ticks without a steep dive
         * after which there is none: a message about the movement can come a few ticks late.
         */
        private static final int BRAKE_SEEN = 3;
        /** Blocks to the ground from which a step down lands. */
        private static final double GROUND_REACH = 0.05;

        private final Descent descent = new Descent();
        private double lastY = Double.NaN;
        /** This is fast flight, or the dive it ended in. */
        private boolean fast;
        private int ticksSinceSteep;
        private boolean sneakHeld;
        private int ticksSinceSneak = SNEAK_MEMORY + 1;
        /** What the ground meant is settled, until the next time in the air. */
        private boolean touched;
        /** The ground ended this flight. */
        private boolean landed;
        /** It would have been a landing with sneak held. The client may know better, see {@link #sneakAfterAll}. */
        private boolean onlySneakMissing;
        private double lastDive;

        /** 0 when the air brake is off, else its tick. */
        private int brakeTick;
        private Vec3 brakeFrom = Vec3.ZERO;

        private boolean hovering;
        private double hoverHeight;
        private boolean upHeld;
        private boolean downHeld;
        private boolean steppingDown;
        /** Where the last tick of the hover left the player, and how far it meant to move them. */
        private double hoverY;
        private double hoverClimb;

        @Override
        public void tick(LivingEntity entity, DefaultFlightType flightType) {
            if (!(entity instanceof Player player) || player.level().isClientSide() && !player.isLocalPlayer() || player.getVehicle() != null) {
                super.tick(entity, flightType);
                return;
            }
            SuitLanding.touchDown(player, this);
            if (landed) {
                stopFlight(player);
                return;
            }
            Input input = input(player);
            measure(player);
            boolean sneakPressed = input.shift() && !sneakHeld;
            sneakHeld = input.shift();
            ticksSinceSneak = sneakHeld ? 0 : ticksSinceSneak + 1;

            if (PrecisionHoverAbility.isOn(player)) {
                brakeTick = 0;
                hover(player, input);
                return;
            }
            hovering = false;
            if (brakeTick == 0 && FlightMoves.sneak(getPhase() == Phase.PROPELLED, sneakPressed, flightVector.y) == Sneak.BRAKE) {
                brakeFrom = flightVector;
                brakeTick = 1;
            }
            if (brakeTick > BRAKE_SEEN && descent.isSteep()) {
                brakeTick = 0; // Only on the server: the client took the key for a landing and dives on.
                super.tick(player, flightType);
                return;
            }
            if (brakeTick > 0 && (brakeTick <= FlightMoves.BRAKE_TICKS || sneakHeld)) {
                brake(player);
                return;
            }
            brakeTick = 0;
            super.tick(player, flightType);
        }

        /** A client that flies into the ground says that its flight is over before the server's next tick. */
        @Override
        public void stop(LivingEntity entity, DefaultFlightType flightType) {
            if (entity instanceof Player player && !player.level().isClientSide()) {
                SuitLanding.touchDown(player, this);
            }
            super.stop(entity, flightType);
        }

        /** On the precision hover a double jump is two steps up, not the end of the flight. */
        @Override
        public boolean interceptStopFlight(LivingEntity entity, DefaultFlightType flightType) {
            return !entity.onGround() && entity.getVehicle() == null && PrecisionHoverAbility.isOn(entity)
                || super.interceptStopFlight(entity, flightType);
        }

        /** What the ground under the player means. Settled the first time it is asked after a time in the air. */
        Contact touch(Player player) {
            if (touched || !player.onGround()) {
                return Contact.ORDINARY;
            }
            touched = true;
            lastDive = descent.distance(lastChange(player));
            SuitBattery battery = SuitPowerTicker.chestBattery(player);
            Contact withSneak = FlightMoves.contact(SuitLanding.canLand(player), fast, true,
                descent.speedAtContact(lastChange(player)), SuitLanding.isFirmGround(player), battery == null ? 0L : battery.stored());
            boolean sneaking = input(player).shift() || ticksSinceSneak <= SNEAK_MEMORY;
            landed = sneaking && withSneak != Contact.ORDINARY;
            onlySneakMissing = !sneaking && withSneak != Contact.ORDINARY;
            return landed ? withSneak : Contact.ORDINARY;
        }

        /** The client says that sneak was held at the ground. Changes something only if nothing else was missing. */
        Contact sneakAfterAll(Player player) {
            if (!onlySneakMissing || !player.onGround()) {
                return Contact.ORDINARY;
            }
            onlySneakMissing = false;
            landed = true;
            SuitBattery battery = SuitPowerTicker.chestBattery(player);
            return FlightMoves.contact(SuitLanding.canLand(player), true, true, Double.MAX_VALUE, true, battery == null ? 0L : battery.stored());
        }

        /** Blocks the dive was that the ground has just ended. */
        double lastDive() {
            return lastDive;
        }

        private static Input input(Player player) {
            Input input = getMovementInput(player);
            return input == null ? Input.EMPTY : input;
        }

        private double lastChange(Player player) {
            return Double.isNaN(lastY) ? 0.0 : player.getY() - lastY;
        }

        /** Speeds come from where the player has been, never from what a client says about its speed. */
        private void measure(Player player) {
            if (!player.onGround()) {
                touched = false;
                onlySneakMissing = false;
                descent.airborne(lastChange(player));
                ticksSinceSteep = descent.isSteep() ? 0 : ticksSinceSteep + 1;
                Phase phase = getPhase();
                if (phase == Phase.PROPELLED) {
                    fast = true;
                } else if (phase != Phase.LANDING && phase != Phase.DESCENDING && !(fast && ticksSinceSteep <= BRAKE_SEEN)) {
                    // Near the ground Palladium turns a fast dive into a landing of its own; that one still counts. So
                    // does a dive that goes on although this side took the key for the brake.
                    fast = false;
                    descent.clear();
                }
            }
            lastY = player.getY();
        }

        private void brake(Player player) {
            if (endOnGround(player)) {
                return;
            }
            flightVector = brakeFrom.scale(FlightMoves.speedLeft(brakeTick));
            player.setDeltaMovement(flightVector);
            show(player, brakeTick < FlightMoves.BRAKE_TICKS ? Phase.MOVING : Phase.HOVERING);
            brakeTick = Math.min(brakeTick, FlightMoves.BRAKE_TICKS) + 1;
        }

        private void hover(Player player, Input input) {
            if (endOnGround(player)) {
                return;
            }
            fast = false;
            descent.clear();
            double y = player.getY();
            if (!hovering) {
                hovering = true;
                hoverHeight = y;
                hoverY = y;
                hoverClimb = 0.0;
                steppingDown = false;
                // A key held since before is no step.
                upHeld = input.jump();
                downHeld = input.shift();
            }
            hoverHeight = player.verticalCollision && hoverHeight > y ? y : FlightMoves.heldHeight(hoverHeight, y - hoverY, hoverClimb);
            boolean up = input.jump() && !upHeld;
            boolean down = input.shift() && !downHeld;
            upHeld = input.jump();
            downHeld = input.shift();
            if (up != down) {
                double next = FlightMoves.nextHoverHeight(hoverHeight, up, down, freeWay(player, up ? 1.0 : -1.0));
                steppingDown = down || next == hoverHeight && steppingDown;
                hoverHeight = next;
            }
            double left = hoverHeight - y;
            double climb = Mth.clamp(left, -FlightMoves.HOVER_STEP_SPEED, FlightMoves.HOVER_STEP_SPEED);
            if (steppingDown && Math.abs(left) < GROUND_REACH && !isFree(player, player.getBoundingBox().move(0.0, -GROUND_REACH, 0.0))) {
                climb = -GROUND_REACH; // The last bit onto the ground, so the step ends as a landing.
            }
            Vec3 wanted = sideways(player, input);
            Vec3 now = new Vec3(flightVector.x, 0.0, flightVector.z);
            flightVector = now.add(wanted.subtract(now).scale(0.4));
            hoverY = y;
            hoverClimb = climb;
            if (climb < 0.0 && player.isLocalInstanceAuthoritative() && player.onClimbable()) {
                // The game holds everyone who sneaks on a ladder where they are, so the step is taken here.
                player.move(MoverType.SELF, new Vec3(0.0, climb, 0.0));
                if (endOnGround(player)) {
                    return;
                }
                climb = 0.0;
            }
            player.setDeltaMovement(flightVector.x, climb, flightVector.z);
            show(player, wanted.lengthSqr() > 0.0 ? Phase.MOVING : Phase.HOVERING);
        }

        private static Vec3 sideways(Player player, Input input) {
            double side = (input.left() ? 1.0 : 0.0) - (input.right() ? 1.0 : 0.0);
            double ahead = (input.forward() ? 1.0 : 0.0) - (input.backward() ? 1.0 : 0.0);
            return new Vec3(side, 0.0, ahead).normalize().scale(FlightMoves.HOVER_SPEED).yRot(-player.getYRot() * Mth.DEG_TO_RAD);
        }

        /** Blocks the player's own box can go from the height held, at most {@code step}. */
        private double freeWay(Player player, double step) {
            AABB box = player.getBoundingBox().move(0.0, hoverHeight - player.getY(), 0.0).deflate(1.0E-6);
            Vec3 way = new Vec3(0.0, step, 0.0);
            return Math.abs(Entity.collideBoundingBox(player, way, box, player.level(),
                player.level().getEntityCollisions(player, box.expandTowards(way))).y);
        }

        private static boolean isFree(Player player, AABB box) {
            return player.level().noCollision(player, box.deflate(1.0E-6));
        }

        /** The parts of Palladium's own tick the brake and the hover need too. */
        private boolean endOnGround(Player player) {
            player.fallDistance = 0.0;
            if (player.onGround()) {
                stopFlight(player);
                return true;
            }
            return false;
        }

        /** Changes the phase others see, except out of the small hitbox of fast flight where a standing player has no room. */
        private void show(Player player, Phase phase) {
            if (getPhase() == phase || getPhase() == Phase.PROPELLED && !isFree(player,
                PalladiumDimensions.getAvatarDimensions(player, player.getPose()).scale(player.getScale()).makeBoundingBox(player.position()))) {
                return;
            }
            EntityFlightHandler handler = EntityFlightHandler.get(player);
            handler.setSyncedPhase(phase.getId());
            handler.markForSync();
        }
    }

    public static class Serializer extends FlightTypeSerializer<SuitFlightType> {
        @Override
        public MapCodec<SuitFlightType> codec() {
            return CODEC;
        }

        @Override
        public Identifier getFallbackAnimationController() {
            return Palladium.id("flight/propelled");
        }

        @Override
        public void addDocumentation(CodecDocumentationBuilder<FlightType, SuitFlightType> builder, HolderLookup.Provider provider) {
            builder.setName("Suit Flight")
                .setDescription("palladium:flight with the air brake, precision hover and superhero landing of the suits.")
                .add("speed", TYPE_FLOAT, "The normal flight speed.")
                .addOptional("sprint_speed", TYPE_FLOAT, "The flight speed while sprinting. If not set, there is no fast flight, and so no air brake or superhero landing.")
                .addOptional("screen_shake", ScreenShake.documentation(provider), "Screen shake in fast flight.")
                .addOptional("sound", TYPE_IDENTIFIER, "Looping sound while flying, only heard by the flying player.")
                .addOptional("propelled_sound", TYPE_IDENTIFIER, "Looping sound in fast flight, only heard by the flying player.")
                .addOptional("propelled_start_sound", TYPE_IDENTIFIER, "Sound when fast flight starts.")
                .addOptional("landing", TYPE_BOOLEAN, "Whether Palladium's own landing is played.", true)
                .addExampleObject(new SuitFlightType(new Settings(new StaticValue(1.0F), Optional.of(new StaticValue(3.0F)),
                    Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), true)));
        }
    }
}
