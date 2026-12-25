package net.starkfusion.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentSync;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.starkfusion.StarkFusion;
import net.starkfusion.attachment.SFAttachments;
import net.starkfusion.component.ArcReactorData;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitBattery;
import net.starkfusion.logic.FlightMoves;
import net.starkfusion.logic.PowerDrainModel;
import net.starkfusion.logic.ReactorTier;
import net.starkfusion.logic.SuitIcing;
import net.starkfusion.logic.SuitUpMethod;
import net.starkfusion.power.IcingTracker;
import net.starkfusion.power.PrecisionHoverAbility;
import net.starkfusion.power.SuitHudStatus;
import net.starkfusion.power.SuitLanding;
import net.starkfusion.power.SuitPowerBuffer;
import net.starkfusion.power.SuitPowerTicker;
import net.starkfusion.power.SuitUp;
import net.threetag.palladium.entity.flight.DefaultFlightType;
import net.threetag.palladium.entity.flight.EntityFlightHandler;
import net.threetag.palladium.logic.molang.EntityContext;
import net.threetag.palladium.logic.molang.MoLangQueryRegistry;
import net.threetag.palladium.util.molang.ModifyFloatFunction;
import net.threetag.palladium.power.PowerUtil;
import net.threetag.palladium.power.ability.AbilityInstance;
import net.threetag.palladium.power.ability.enabling.KeyBindEnablingHandler;

/**
 * GameTests for the superhero landing, the air brake and the precision hover. Each player is a real server player whose
 * keys are set, and who is moved the way the message from their client moves them ({@link #step}). A client works out its
 * own movement with the same code, so what it does with the keys is tested here too; what it draws is not.
 */
@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class FlightMovesGameTests {
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final String[] PIECES = {"_helmet", "_chestplate", "_leggings", "_boots"};

    private static final Input NONE = Input.EMPTY;
    private static final Input SNEAK = keys(false, false, true);
    private static final Input JUMP = keys(false, true, false);
    private static final Input AHEAD = keys(true, false, false);
    private static final Input AHEAD_SNEAK = keys(true, false, true);

    /** Half the floor. The next test begins right outside it. */
    private static final int REACH = 2;
    private static final int DIVE_HEIGHT = 25;
    private static final float DOWN = 90.0F;
    private static final long CHARGE = 200_000L;

    private FlightMovesGameTests() {
    }

    private static Input keys(boolean forward, boolean jump, boolean sneak) {
        return new Input(forward, false, false, false, jump, sneak, forward);
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(
            StarkFusion.id("flight_moves"), new TestEnvironmentDefinition.AllOf(List.of()));
        TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, EMPTY_STRUCTURE, 40, 0, true);
        add(event, data, "landing_costs_once_and_does_not_hurt", FlightMovesGameTests::landingCostsOnce);
        add(event, data, "landing_without_power_is_a_fall", FlightMovesGameTests::landingWithoutPowerIsAFall);
        add(event, data, "landing_needs_speed_and_sneak", FlightMovesGameTests::landingNeedsSpeedAndSneak);
        add(event, data, "landing_leaves_soft_ground_alone", FlightMovesGameTests::landingLeavesSoftGroundAlone);
        add(event, data, "landing_pushes_only_monsters", FlightMovesGameTests::landingPushesOnlyMonsters);
        add(event, data, "landing_belongs_to_the_right_marks", FlightMovesGameTests::landingBelongsToTheRightMarks);
        add(event, data, "landing_counts_when_the_client_stops_first", FlightMovesGameTests::landingCountsWhenTheClientStopsFirst);
        add(event, data, "landing_is_found_by_the_tick_and_by_the_stop", FlightMovesGameTests::landingIsFoundByTickAndStop);
        add(event, data, "landing_takes_the_clients_word_for_the_key", FlightMovesGameTests::landingTakesTheClientsWordForTheKey);
        add(event, data, "landing_counts_when_the_server_saw_a_brake", FlightMovesGameTests::landingCountsWhenTheServerSawABrake);
        add(event, data, "landing_pays_from_the_buffered_battery", FlightMovesGameTests::landingPaysFromTheBufferedBattery);
        add(event, data, "landing_does_not_push_through_walls", FlightMovesGameTests::landingDoesNotPushThroughWalls);
        add(event, data, "landing_does_not_believe_the_client", FlightMovesGameTests::landingDoesNotBelieveTheClient);
        add(event, data, "landing_pose_lasts_12_ticks", FlightMovesGameTests::landingPoseLasts12Ticks);
        add(event, data, "landing_pose_is_sent_to_others", FlightMovesGameTests::landingPoseIsSentToOthers);
        add(event, data, "two_players_land_on_their_own", FlightMovesGameTests::twoPlayersLandOnTheirOwn);
        add(event, data, "air_brake_stops_in_five_ticks", FlightMovesGameTests::airBrakeStopsInFiveTicks);
        add(event, data, "air_brake_is_not_for_slow_flight", FlightMovesGameTests::airBrakeIsNotForSlowFlight);
        add(event, data, "hover_holds_the_height", FlightMovesGameTests::hoverHoldsTheHeight);
        add(event, data, "hover_steps_one_block_a_press", FlightMovesGameTests::hoverStepsOneBlockAPress);
        add(event, data, "hover_counts_quick_presses", FlightMovesGameTests::hoverCountsQuickPresses);
        add(event, data, "hover_holds_where_it_is_put", FlightMovesGameTests::hoverHoldsWhereItIsPut);
        add(event, data, "hover_lands_from_less_than_a_block", FlightMovesGameTests::hoverLandsFromLessThanABlock);
        add(event, data, "hover_steps_down_a_ladder", FlightMovesGameTests::hoverStepsDownALadder);
        add(event, data, "hover_steps_only_with_room", FlightMovesGameTests::hoverStepsOnlyWithRoom);
        add(event, data, "hover_step_onto_the_ground_lands", FlightMovesGameTests::hoverStepOntoTheGroundLands);
        add(event, data, "hover_costs_20", FlightMovesGameTests::hoverCosts20);
        add(event, data, "hover_belongs_to_mark_3_and_6", FlightMovesGameTests::hoverBelongsToMark3And6);
        add(event, data, "hover_goes_off_by_itself", FlightMovesGameTests::hoverGoesOffByItself);
        add(event, data, "hover_waits_for_the_suit", FlightMovesGameTests::hoverWaitsForTheSuit);
        add(event, data, "hover_does_not_mind_ice_on_mark_3", FlightMovesGameTests::hoverDoesNotMindIce);
        add(event, data, "hover_stays_off_in_a_new_suit_and_after_login", FlightMovesGameTests::hoverStaysOffInANewSuitAndAfterLogin);
        add(event, data, "hover_survives_a_double_jump", FlightMovesGameTests::hoverSurvivesADoubleJump);
        add(event, data, "hover_shows_in_the_hud", FlightMovesGameTests::hoverShowsInTheHud);
    }

    private static void add(RegisterGameTestsEvent event, TestData<Holder<TestEnvironmentDefinition<?>>> data, String name,
                            Consumer<GameTestHelper> body) {
        GameTestSupport.add(event, data, name, body);
    }

    private static void check(GameTestHelper helper, boolean condition, String message) {
        helper.assertTrue(condition, message);
    }

    // ---- players ----

    private static ServerPlayer serverPlayer(GameTestHelper helper, String name) {
        return serverPlayer(helper, name, false);
    }

    /** {@code movesItself}: the way a player is on their own client, where the game moves them. */
    private static ServerPlayer serverPlayer(GameTestHelper helper, String name, boolean movesItself) {
        return serverPlayer(helper, name, movesItself, packet -> { });
    }

    private static ServerPlayer serverPlayer(GameTestHelper helper, String name, boolean movesItself, Consumer<Packet<?>> client) {
        MinecraftServer server = helper.getLevel().getServer();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name), false);
        ServerPlayer player = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(), cookie.clientInformation()) {
            @Override
            public boolean isClientAuthoritative() {
                return !movesItself;
            }
        };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        ServerGamePacketListenerImpl listener = new ServerGamePacketListenerImpl(server, connection, player, cookie) {
            @Override
            public void send(Packet<?> packet) {
                client.accept(packet);
            }

            /** A client that knows the messages of every mod. */
            @Override
            public boolean hasChannel(CustomPacketPayload.Type<?> type) {
                return true;
            }
        };
        listener.markClientLoaded(); // Nothing hurts a player whose client is loading.
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    private static ServerPlayer wearer(GameTestHelper helper, String mark, long stored) {
        return wearer(helper, "test-pilot", mark, stored);
    }

    private static ServerPlayer wearer(GameTestHelper helper, String name, String mark, long stored) {
        return dress(serverPlayer(helper, name), mark, stored);
    }

    private static ServerPlayer dress(ServerPlayer player, String mark, long stored) {
        for (int i = 0; i < ARMOR.length; i++) {
            player.setItemSlot(ARMOR[i], new ItemStack(BuiltInRegistries.ITEM.getValue(StarkFusion.id(mark + PIECES[i]))));
        }
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        chest.set(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(ReactorTier.T2_PALLADIUM, 100_000));
        chest.set(SFDataComponents.SUIT_BATTERY.get(), new SuitBattery(stored, 0L));
        for (EquipmentSlot slot : ARMOR) {
            NeoForge.EVENT_BUS.post(new LivingEquipmentChangeEvent(player, slot, ItemStack.EMPTY, player.getItemBySlot(slot)));
        }
        GameTestSupport.finishSuitUp(player);
        PowerUtil.getPowerHandler(player).tick();
        return player;
    }

    /** In the air over a floor of {@code ground}, {@code height} blocks up, and flying. */
    private static ServerPlayer flyer(GameTestHelper helper, String mark, long stored, double height) {
        return takeOff(helper, wearer(helper, mark, stored), height);
    }

    private static <P extends Player> P takeOff(GameTestHelper helper, P player, double height) {
        player.setPos(floor(helper).add(0.0, height, 0.0));
        player.setOnGround(false);
        check(helper, EntityFlightHandler.get(player).startFlight(), "the suit flies");
        return player;
    }

    private static void ground(GameTestHelper helper, Block ground) {
        for (int x = -REACH; x <= REACH; x++) {
            for (int z = -REACH; z <= REACH; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, 1, z), ground);
            }
        }
    }

    /** Takes the floor away again; it is outside what the game clears for a test. */
    private static void done(GameTestHelper helper) {
        for (int x = -REACH; x <= REACH; x++) {
            for (int z = -REACH; z <= REACH; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.AIR);
                helper.setBlock(new BlockPos(x, 1, z), Blocks.AIR);
            }
        }
        helper.succeed();
    }

    /** The middle of the top of the floor. */
    private static Vec3 floor(GameTestHelper helper) {
        return Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(0, 2, 0)));
    }

    /** One tick: the player moves as the last one decided, and then the powers and the flight have theirs. */
    private static void step(ServerPlayer player, Input input) {
        move(player);
        tick(player, input);
    }

    /** What the server does with the message about a movement. */
    private static void move(ServerPlayer player) {
        Vec3 before = player.position();
        player.move(MoverType.PLAYER, player.getDeltaMovement());
        Vec3 moved = player.position().subtract(before);
        player.setKnownMovement(moved);
        player.doCheckFallDamage(moved.x, moved.y, moved.z, player.onGround());
        // Gravity and drag, which only matter where Palladium does not set the speed itself.
        player.setDeltaMovement(player.getDeltaMovement().subtract(0.0, 0.08, 0.0).multiply(0.91, 0.98, 0.91));
    }

    private static void tick(ServerPlayer player, Input input) {
        player.setLastClientInput(input);
        player.setSprinting(input.sprint());
        PowerUtil.getPowerHandler(player).tick();
        EntityFlightHandler.get(player).tick();
    }

    private static void steps(ServerPlayer player, Input input, int ticks) {
        for (int i = 0; i < ticks; i++) {
            step(player, input);
        }
    }

    /** Straight down in fast flight until the ground, with {@code late} from the time the dive is steep. */
    private static void dive(GameTestHelper helper, ServerPlayer player, Input late) {
        player.setXRot(DOWN);
        steps(player, AHEAD, 6);
        check(helper, player.getKnownMovement().y < -FlightMoves.FAST_FALL, "a steep dive, " + player.getKnownMovement());
        fall(helper, player, late);
    }

    private static void fall(GameTestHelper helper, ServerPlayer player, Input input) {
        for (int i = 0; i < 100 && !player.onGround(); i++) {
            step(player, input);
        }
        check(helper, player.onGround(), "reaches the ground, y " + player.getY());
    }

    private static long stored(Player player) {
        return SuitPowerTicker.chestBattery(player).stored();
    }

    private static boolean flying(Player player) {
        return EntityFlightHandler.get(player).isFlying();
    }

    private static void checkOrdinary(GameTestHelper helper, Player player, long before, String what) {
        check(helper, stored(player) == before, what + " costs nothing, " + stored(player));
        check(helper, !SuitLanding.isPosing(player), what + " has no pose");
    }

    // ---- superhero landing ----

    private static void landingCostsOnce(GameTestHelper helper) {
        ground(helper, Blocks.GRASS_BLOCK);
        ServerPlayer player = flyer(helper, "mark_3", CHARGE, DIVE_HEIGHT);
        dive(helper, player, AHEAD_SNEAK);
        check(helper, stored(player) == CHARGE - 2_000L, "2 000 FE, left " + stored(player));
        check(helper, player.getHealth() == player.getMaxHealth(), "unhurt, " + player.getHealth());
        check(helper, SuitLanding.isPosing(player), "with the pose");
        check(helper, !flying(player), "nothing holds the player on the ground");
        steps(player, SNEAK, 20);
        steps(player, NONE, 5);
        check(helper, stored(player) == CHARGE - 2_000L, "only once, left " + stored(player));
        check(helper, player.getHealth() == player.getMaxHealth(), "still unhurt");
        for (int x = -REACH; x <= REACH; x++) {
            for (int z = -REACH; z <= REACH; z++) {
                helper.assertBlockPresent(Blocks.GRASS_BLOCK, new BlockPos(x, 1, z));
            }
        }
        // Again after a new flight.
        takeOff(helper, player, DIVE_HEIGHT);
        dive(helper, player, AHEAD_SNEAK);
        check(helper, stored(player) == CHARGE - 4_000L, "and again the next time, left " + stored(player));
        done(helper);
    }

    private static void landingWithoutPowerIsAFall(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        LivingEntity zombie = still(helper, EntityType.ZOMBIE, 2);
        ServerPlayer exact = flyer(helper, "mark_3", 2_000L, DIVE_HEIGHT);
        dive(helper, exact, AHEAD_SNEAK);
        check(helper, stored(exact) == 0L && exact.getHealth() == exact.getMaxHealth(), "2 000 FE is enough");
        zombie.setDeltaMovement(Vec3.ZERO);

        ServerPlayer player = flyer(helper, "mark_3", 1_999L, 14);
        dive(helper, player, AHEAD_SNEAK);
        checkOrdinary(helper, player, 1_999L, "a landing without power");
        float lost = player.getMaxHealth() - player.getHealth();
        check(helper, lost > 0.0F && lost <= 11.0F, "hurts like a fall of at most 14 blocks, " + lost);
        check(helper, zombie.getDeltaMovement().equals(Vec3.ZERO), "and pushes nobody");
        steps(player, SNEAK, 5);
        check(helper, player.getMaxHealth() - player.getHealth() == lost, "hurts once");
        zombie.discard();
        done(helper);
    }

    private static void landingNeedsSpeedAndSneak(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        ServerPlayer player = flyer(helper, "mark_3", CHARGE, DIVE_HEIGHT);
        dive(helper, player, AHEAD);
        steps(player, NONE, 3);
        steps(player, SNEAK, 5);
        checkOrdinary(helper, player, CHARGE, "a dive without sneak, and sneak afterwards");
        check(helper, player.getHealth() == player.getMaxHealth(), "Palladium's own landing is as before");

        ServerPlayer slow = flyer(helper, "mark_3", CHARGE, 8);
        fall(helper, slow, SNEAK);
        checkOrdinary(helper, slow, CHARGE, "sinking slowly");

        ServerPlayer regret = flyer(helper, "mark_3", CHARGE, 40);
        regret.setXRot(DOWN);
        steps(regret, AHEAD, 6);
        steps(regret, AHEAD_SNEAK, 3);
        regret.setXRot(0.0F);
        steps(regret, NONE, 12);
        fall(helper, regret, SNEAK);
        checkOrdinary(helper, regret, CHARGE, "a dive that was slowed down before the ground");
        done(helper);
    }

    private static void landingLeavesSoftGroundAlone(GameTestHelper helper) {
        for (Block soft : List.of(Blocks.WATER, Blocks.LAVA, Blocks.SLIME_BLOCK, Blocks.POWDER_SNOW)) {
            ground(helper, Blocks.AIR); // Lava next to the water of the last round would turn to stone.
            ground(helper, soft);
            ServerPlayer player = flyer(helper, "mark_3", CHARGE, DIVE_HEIGHT);
            player.setXRot(DOWN);
            steps(player, AHEAD, 6);
            double lowest = player.getY();
            for (int i = 0; i < 30; i++) {
                step(player, AHEAD_SNEAK);
                lowest = Math.min(lowest, player.getY());
            }
            check(helper, helper.getBlockState(new BlockPos(0, 1, 0)).is(soft), "still " + soft);
            check(helper, lowest < floor(helper).y + 0.1, "down in " + soft);
            checkOrdinary(helper, player, CHARGE, "a landing in " + soft);
        }
        done(helper);
    }

    private static <E extends LivingEntity> E still(GameTestHelper helper, EntityType<E> type, int x) {
        E entity = helper.spawn(type, new BlockPos(x, 2, 0));
        entity.setNoGravity(true);
        entity.setDeltaMovement(Vec3.ZERO);
        return entity;
    }

    private static void landingPushesOnlyMonsters(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        LivingEntity near = still(helper, EntityType.ZOMBIE, 2);
        LivingEntity far = still(helper, EntityType.ZOMBIE, 4);
        Wolf pet = still(helper, EntityType.WOLF, 1);
        LivingEntity villager = still(helper, EntityType.VILLAGER, -1);
        LivingEntity stand = still(helper, EntityType.ARMOR_STAND, -2);
        ServerPlayer friend = serverPlayer(helper, "test-friend");
        friend.setPos(floor(helper).add(0.0, 0.0, 1.5));
        ServerPlayer player = flyer(helper, "mark_3", CHARGE, DIVE_HEIGHT);
        pet.tame(player);
        helper.getLevel().addNewPlayer(friend);
        try {
            friend.setDeltaMovement(Vec3.ZERO);
            List<LivingEntity> all = List.of(near, far, pet, villager, stand, friend);
            List<Float> health = all.stream().map(LivingEntity::getHealth).toList();
            dive(helper, player, AHEAD_SNEAK);
            check(helper, SuitLanding.isPosing(player), "landed");
            check(helper, near.getDeltaMovement().x > 0.3, "the monster is pushed away, " + near.getDeltaMovement());
            for (LivingEntity spared : List.of(far, pet, villager, stand, friend)) {
                check(helper, spared.getDeltaMovement().equals(Vec3.ZERO), spared + " stands, " + spared.getDeltaMovement());
            }
            check(helper, health.equals(all.stream().map(LivingEntity::getHealth).toList()), "nobody is hurt");
        } finally {
            friend.level().removePlayerImmediately(friend, Entity.RemovalReason.DISCARDED);
            List.of(near, far, pet, villager, stand).forEach(Entity::discard);
        }
        done(helper);
    }

    private static void landingBelongsToTheRightMarks(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        for (String mark : List.of("mark_2", "mark_3", "mark_6")) {
            ServerPlayer player = flyer(helper, mark, CHARGE, DIVE_HEIGHT);
            dive(helper, player, AHEAD_SNEAK);
            check(helper, stored(player) == CHARGE - 2_000L && SuitLanding.isPosing(player), mark + " lands");
        }
        for (String mark : List.of("mark_1", "mark_5")) {
            ServerPlayer player = wearer(helper, mark, CHARGE);
            check(helper, !EntityFlightHandler.get(player).startFlight(), mark + " does not fly, so it has no dive to land from");
            player.setPos(floor(helper).add(0.0, 10.0, 0.0));
            fall(helper, player, AHEAD_SNEAK);
            checkOrdinary(helper, player, CHARGE, mark);
            check(helper, player.getHealth() < player.getMaxHealth(), mark + " falls as always");
        }
        done(helper);
    }

    /** Both messages, about the landing and about the end of the flight, can come between two ticks. */
    private static void landingCountsWhenTheClientStopsFirst(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        ServerPlayer player = flyer(helper, "mark_3", CHARGE, DIVE_HEIGHT);
        player.setXRot(DOWN);
        steps(player, AHEAD, 6);
        while (!player.onGround()) {
            move(player);
            if (player.onGround()) {
                EntityFlightHandler.get(player).stopFlight();
            }
            tick(player, player.onGround() ? NONE : AHEAD_SNEAK);
        }
        steps(player, NONE, 3);
        check(helper, stored(player) == CHARGE - 2_000L && SuitLanding.isPosing(player), "one landing, left " + stored(player));
        check(helper, player.getHealth() == player.getMaxHealth(), "unhurt");
        done(helper);
    }

    /** Without the game's own fall event, which comes first in the other tests: only the tick, or only the stop, sees it. */
    private static void landingIsFoundByTickAndStop(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        for (boolean stop : new boolean[] {false, true}) {
            for (long stored : new long[] {CHARGE, 1_999L}) {
                String what = (stop ? "the stop" : "the tick") + " with " + stored;
                ServerPlayer player = flyer(helper, "mark_3", stored, 14);
                player.setXRot(DOWN);
                steps(player, AHEAD, 6);
                for (int i = 0; i < 40 && !player.onGround(); i++) {
                    player.move(MoverType.PLAYER, player.getDeltaMovement());
                    if (!player.onGround()) {
                        tick(player, AHEAD_SNEAK);
                    }
                }
                check(helper, player.onGround() && stored(player) == stored && flying(player), "nothing yet, " + what);
                if (stop) {
                    EntityFlightHandler.get(player).stopFlight();
                } else {
                    tick(player, AHEAD_SNEAK);
                }
                check(helper, !flying(player), "the flight is over, " + what);
                boolean paid = stored == CHARGE;
                check(helper, stored(player) == (paid ? CHARGE - 2_000L : stored), what + ", left " + stored(player));
                check(helper, SuitLanding.isPosing(player) == paid, "pose, " + what);
                check(helper, (player.getHealth() == player.getMaxHealth()) == paid, "health " + player.getHealth() + ", " + what);
            }
        }
        done(helper);
    }

    /** Down in a dive the server never saw sneak in. */
    private static ServerPlayer divedWithoutSneak(GameTestHelper helper, long stored) {
        ServerPlayer player = flyer(helper, "mark_3", stored, 14);
        dive(helper, player, AHEAD);
        checkOrdinary(helper, player, stored, "a dive without sneak");
        return player;
    }

    /** A key that goes down and up between two ticks of the server is never seen there; the client tells that it landed. */
    private static void landingTakesTheClientsWordForTheKey(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        for (int late : new int[] {0, 3}) {
            ServerPlayer player = divedWithoutSneak(helper, CHARGE);
            steps(player, NONE, late);
            SuitLanding.onClientLanding(player);
            EntityFlightHandler.get(player).stopFlight();
            check(helper, stored(player) == CHARGE - 2_000L && SuitLanding.isPosing(player), "a landing, " + late + " ticks late, left " + stored(player));
            SuitLanding.onClientLanding(player);
            steps(player, NONE, 3);
            check(helper, stored(player) == CHARGE - 2_000L && player.getHealth() == player.getMaxHealth(), "once, and unhurt");
        }
        ServerPlayer poor = divedWithoutSneak(helper, 1_999L);
        SuitLanding.onClientLanding(poor);
        checkOrdinary(helper, poor, 1_999L, "a landing without power");
        check(helper, poor.getHealth() < poor.getMaxHealth(), "which hurts");

        // The key is all the client is believed about.
        ServerPlayer slow = flyer(helper, "mark_3", CHARGE, 6);
        SuitLanding.onClientLanding(slow);
        fall(helper, slow, SNEAK);
        SuitLanding.onClientLanding(slow);
        steps(slow, NONE, 2);
        checkOrdinary(helper, slow, CHARGE, "a landing the server saw was slow");
        ServerPlayer walker = wearer(helper, "mark_3", CHARGE);
        SuitLanding.onClientLanding(walker);
        checkOrdinary(helper, walker, CHARGE, "no flight at all");
        done(helper);
    }

    /** Just at 0.8 the server can take the key for the brake while the client dives on. Where the player went decides. */
    private static void landingCountsWhenTheServerSawABrake(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        ServerPlayer player = flyer(helper, "mark_3", CHARGE, 30);
        player.setXRot(DOWN);
        steps(player, AHEAD, 6);
        DefaultFlightType.Controller flight = (DefaultFlightType.Controller) EntityFlightHandler.get(player).getController();
        flight.flightVector = new Vec3(0.0, -0.79, 0.0);
        tick(player, AHEAD_SNEAK);
        // And the message about this tick's movement is late, too.
        check(helper, flight.flightVector.y > -0.7, "the server brakes, " + flight.flightVector);
        for (int i = 0; i < 40 && !player.onGround(); i++) {
            player.setDeltaMovement(0.0, -0.9, 0.0);
            move(player);
            if (i == 6) {
                tick(player, AHEAD_SNEAK);
                check(helper, flight.getPhase() == DefaultFlightType.Phase.PROPELLED, "the server has seen that it dives, " + flight.getPhase());
            } else {
                tick(player, AHEAD_SNEAK);
            }
        }
        check(helper, stored(player) == CHARGE - 2_000L && SuitLanding.isPosing(player), "a landing, left " + stored(player));
        check(helper, player.getHealth() == player.getMaxHealth(), "unhurt");

        // A real brake is still one.
        ServerPlayer braking = flyer(helper, "mark_3", CHARGE, 6);
        braking.setXRot(25.0F);
        steps(braking, AHEAD, 8);
        steps(braking, AHEAD_SNEAK, 10);
        check(helper, flying(braking) && braking.getDeltaMovement().length() < 0.01, "stands still, " + braking.getDeltaMovement());
        checkOrdinary(helper, braking, CHARGE, "braking on the way down");
        done(helper);
    }

    /** The ticks of the last second are not in the chest item yet. */
    private static void landingPaysFromTheBufferedBattery(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        for (boolean tickAfter : new boolean[] {true, false}) {
            for (long buffered : new long[] {2_000L, 1_999L}) {
                ServerPlayer player = flyer(helper, "mark_3", 50_000L, 14);
                player.setXRot(DOWN);
                steps(player, AHEAD, 6);
                while (!player.onGround()) {
                    // Just the same number at the ground, whatever the ticker takes and charges before it.
                    SuitPowerBuffer.record(player, new SuitBattery(buffered, 0L), null);
                    if (player.getY() < floor(helper).y + 2.0) {
                        check(helper, player.getItemBySlot(EquipmentSlot.CHEST).get(SFDataComponents.SUIT_BATTERY.get()).stored() == 50_000L,
                            "the item does not know yet");
                    }
                    step(player, AHEAD_SNEAK);
                }
                boolean paid = buffered == 2_000L;
                String what = buffered + (tickAfter ? ", then a tick" : ", written at once");
                check(helper, SuitLanding.isPosing(player) == paid && stored(player) == (paid ? 0L : buffered), what + ", left " + stored(player));
                if (tickAfter) {
                    SuitPowerTicker.tick(player);
                    check(helper, stored(player) < 2_100L, what + ", nothing comes back, " + stored(player));
                }
                long before = stored(player);
                SuitPowerBuffer.flush(player);
                check(helper, player.getItemBySlot(EquipmentSlot.CHEST).get(SFDataComponents.SUIT_BATTERY.get()).stored() == before,
                    what + ", and the item gets the same");
            }
        }
        done(helper);
    }

    private static void landingDoesNotPushThroughWalls(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        helper.setBlock(new BlockPos(1, 2, 0), Blocks.STONE);
        helper.setBlock(new BlockPos(1, 3, 0), Blocks.STONE);
        LivingEntity behind = still(helper, EntityType.ZOMBIE, 2);
        LivingEntity open = still(helper, EntityType.ZOMBIE, -2);
        dive(helper, flyer(helper, "mark_3", CHARGE, DIVE_HEIGHT), AHEAD_SNEAK);
        check(helper, open.getDeltaMovement().x < -0.3, "pushed in the open, " + open.getDeltaMovement());
        check(helper, behind.getDeltaMovement().equals(Vec3.ZERO), "not behind a wall, " + behind.getDeltaMovement());
        behind.discard();
        open.discard();
        helper.setBlock(new BlockPos(1, 2, 0), Blocks.AIR);
        helper.setBlock(new BlockPos(1, 3, 0), Blocks.AIR);
        done(helper);
    }

    /** Someone who comes down slowly, whatever speed their client says they have. */
    private static void landingDoesNotBelieveTheClient(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        ServerPlayer player = flyer(helper, "mark_3", CHARGE, 6);
        player.setXRot(DOWN);
        for (int i = 0; i < 60 && !player.onGround(); i++) {
            player.setDeltaMovement(0.0, -0.3, 0.0);
            move(player);
            player.setKnownMovement(new Vec3(0.0, -3.0, 0.0));
            tick(player, AHEAD_SNEAK);
        }
        check(helper, player.onGround(), "down");
        steps(player, AHEAD_SNEAK, 2);
        checkOrdinary(helper, player, CHARGE, "a claimed dive");

        // One jump to the ground, further than anything flies in a tick.
        ServerPlayer jumper = flyer(helper, "mark_3", CHARGE, 14);
        steps(jumper, AHEAD, 1);
        jumper.setXRot(DOWN);
        jumper.setDeltaMovement(0.0, -20.0, 0.0);
        move(jumper);
        tick(jumper, AHEAD_SNEAK);
        check(helper, jumper.onGround(), "down at once");
        checkOrdinary(helper, jumper, CHARGE, "a jump in position");
        done(helper);
    }

    private static void landingPoseLasts12Ticks(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        ServerPlayer player = flyer(helper, "mark_3", CHARGE, DIVE_HEIGHT);
        // What the animation asks, compiled the way Palladium does it.
        EntityContext context = () -> player;
        ModifyFloatFunction pose = MoLangQueryRegistry.compile(MoLangQueryRegistry.create(context),
            "stark_fusion.landing_pose()", ModifyFloatFunction.class);
        check(helper, !SuitLanding.isPosing(player) && pose.modify(0.0F) == 0.0F, "not before");
        dive(helper, player, AHEAD_SNEAK);
        check(helper, pose.modify(0.0F) == 1.0F, "the animation knows");
        check(helper, AttachmentSync.SYNCED_ATTACHMENT_TYPES.containsValue(SFAttachments.LANDING_POSE.get()), "other players see it too");
        helper.runAfterDelay(11, () -> check(helper, SuitLanding.isPosing(player), "in the twelfth tick"));
        helper.runAfterDelay(12, () -> {
            check(helper, !SuitLanding.isPosing(player) && pose.modify(0.0F) == 0.0F, "over after twelve");
            done(helper);
        });
    }

    private static void landingPoseIsSentToOthers(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        ServerLevel level = helper.getLevel();
        List<SyncAttachmentsPayload> seen = new ArrayList<>();
        ServerPlayer friend = serverPlayer(helper, "test-watcher", false, packet -> collect(packet, seen));
        ServerPlayer player = wearer(helper, "test-lander", "mark_3", CHARGE);
        friend.setPos(floor(helper).add(2.0, 0.0, 0.0));
        player.setPos(floor(helper));
        level.addNewPlayer(friend);
        level.addNewPlayer(player);
        helper.runAfterDelay(3, () -> {
            for (int i = 0; i < 200; i++) {
                friend.connection.chunkSender.onChunkBatchReceivedByClient(64.0F);
                friend.connection.chunkSender.sendNextChunks(friend);
            }
        });
        helper.runAfterDelay(6, () -> {
            try {
                level.getChunkSource().move(friend);
                check(helper, level.getChunkSource().chunkMap.getPlayersWatching(player).contains(friend),
                    "the friend sees the player");
                takeOff(helper, player, DIVE_HEIGHT);
                seen.clear();
                dive(helper, player, AHEAD_SNEAK);
                check(helper, SuitLanding.isPosing(player), "landed");
                check(helper, seen.stream().anyMatch(sync -> sync.target() instanceof SyncAttachmentsPayload.EntityTarget target
                    && target.entity() == player.getId() && sync.types().contains(SFAttachments.LANDING_POSE.get())), "the friend is told, " + seen);
            } finally {
                level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
                level.removePlayerImmediately(friend, Entity.RemovalReason.DISCARDED);
            }
            done(helper);
        });
    }

    private static void collect(Packet<?> packet, List<SyncAttachmentsPayload> seen) {
        if (packet instanceof ClientboundBundlePacket bundle) {
            bundle.subPackets().forEach(part -> collect(part, seen));
        } else if (packet instanceof ClientboundCustomPayloadPacket custom && custom.payload() instanceof SyncAttachmentsPayload sync) {
            seen.add(sync);
        }
    }

    private static void twoPlayersLandOnTheirOwn(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        ServerPlayer first = flyer(helper, "mark_3", CHARGE, DIVE_HEIGHT);
        ServerPlayer second = takeOff(helper, wearer(helper, "test-wingman", "mark_6", CHARGE), DIVE_HEIGHT);
        second.setPos(second.position().add(2.0, 0.0, 0.0));
        press(second);
        first.setXRot(DOWN);
        double height = second.getY();
        for (int i = 0; i < 60 && !first.onGround(); i++) {
            step(first, i < 6 ? AHEAD : AHEAD_SNEAK);
            step(second, NONE);
        }
        check(helper, SuitLanding.isPosing(first) && stored(first) == CHARGE - 2_000L, "the first lands");
        checkOrdinary(helper, second, CHARGE, "the second");
        check(helper, flying(second) && PrecisionHoverAbility.isOn(second) && Math.abs(second.getY() - height) < 0.01, "who hovers on");
        check(helper, !PrecisionHoverAbility.isOn(first), "alone");
        press(second);
        step(second, NONE);
        dive(helper, second, AHEAD_SNEAK);
        check(helper, SuitLanding.isPosing(second) && stored(second) == CHARGE - 2_000L, "then the second lands");
        check(helper, stored(first) == CHARGE - 2_000L && first.getHealth() == first.getMaxHealth(), "and the first pays nothing for it");
        done(helper);
    }

    // ---- air brake ----

    private static void airBrakeStopsInFiveTicks(GameTestHelper helper) {
        for (String mark : List.of("mark_2", "mark_3", "mark_6")) {
            ServerPlayer player = flyer(helper, mark, CHARGE, 20);
            steps(player, AHEAD, 15);
            double speed = player.getDeltaMovement().horizontalDistance();
            check(helper, speed > 1.3, mark + " flies fast, " + speed);
            for (int i = 1; i <= 5; i++) {
                step(player, AHEAD_SNEAK);
                double left = player.getDeltaMovement().length();
                check(helper, Math.abs(left - speed * (5 - i) / 5.0) < 0.05, mark + " tick " + i + ", " + left + " of " + speed);
            }
            Vec3 stopped = player.position();
            steps(player, AHEAD_SNEAK, 10);
            check(helper, player.position().distanceTo(stopped) < 0.01 && flying(player), mark + " stands still in the air while sneak is held");
            steps(player, AHEAD, 10);
            check(helper, player.getDeltaMovement().horizontalDistance() > 1.0, mark + " flies on");
            steps(player, new Input(true, false, false, false, false, true, true), 1);
            steps(player, AHEAD, 4);
            check(helper, player.getDeltaMovement().length() < 0.05, mark + ": one press is enough for a stop, " + player.getDeltaMovement());
            checkOrdinary(helper, player, CHARGE, mark + " braking");
        }
        done(helper);
    }

    private static void airBrakeIsNotForSlowFlight(GameTestHelper helper) {
        ServerPlayer player = flyer(helper, "mark_3", CHARGE, 20);
        steps(player, keys(false, false, false), 2);
        double height = player.getY();
        steps(player, SNEAK, 10);
        check(helper, player.getY() < height - 2.0, "sneak still goes down in slow flight");

        ServerPlayer diver = flyer(helper, "mark_3", CHARGE, 40);
        diver.setXRot(DOWN);
        steps(diver, AHEAD, 6);
        steps(diver, AHEAD_SNEAK, 6);
        check(helper, diver.getDeltaMovement().y < -1.0, "and a steep dive goes on, " + diver.getDeltaMovement());
        done(helper);
    }

    // ---- precision hover ----

    private static AbilityInstance<?> hover(Player player) {
        return PowerUtil.getPowerHandler(player).getPowerInstance(StarkFusion.id("suit/" + SuitUp.wornMark(player)))
            .getAbilities().get("precision_hover");
    }

    private static void press(Player player) {
        PowerUtil.getPowerHandler(player).tick();
        ((KeyBindEnablingHandler) hover(player).getAbility().getStateManager().getEnablingHandler()).onKeyPressed(player, hover(player));
        PowerUtil.getPowerHandler(player).tick();
    }

    private static ServerPlayer hoverer(GameTestHelper helper, String mark, double height) {
        ServerPlayer player = flyer(helper, mark, CHARGE, height);
        press(player);
        check(helper, PrecisionHoverAbility.isOn(player), mark + " hovers");
        steps(player, NONE, 2);
        return player;
    }

    private static void checkHeight(GameTestHelper helper, Player player, double height, String what) {
        check(helper, Math.abs(player.getY() - height) < 0.01, what + ": should be at " + height + ", is at " + player.getY());
    }

    private static void hoverHoldsTheHeight(GameTestHelper helper) {
        ServerPlayer player = flyer(helper, "mark_3", CHARGE, 10.37);
        steps(player, AHEAD, 15);
        double height = player.getY();
        press(player);
        steps(player, AHEAD, 1);
        for (int i = 0; i < 20; i++) {
            step(player, AHEAD);
        }
        Vec3 before = player.position();
        player.setXRot(60.0F);
        steps(player, AHEAD, 40);
        double speed = player.position().subtract(before).horizontalDistance() / 40.0;
        check(helper, Math.abs(speed - FlightMoves.HOVER_SPEED) < 0.01, "slow, also with sprint: " + speed);
        check(helper, Math.abs(player.getY() - before.y) < 0.01 && Math.abs(player.getY() - height) < 1.0, "the height is held whatever way the player looks");
        steps(player, NONE, 20);
        before = player.position();
        steps(player, NONE, 60);
        check(helper, player.position().distanceTo(before) < 0.01, "and still without keys");
        check(helper, ((DefaultFlightType.Controller) EntityFlightHandler.get(player).getController()).getPhase()
            == DefaultFlightType.Phase.HOVERING, "others see it hover");
        done(helper);
    }

    private static void hoverStepsOneBlockAPress(GameTestHelper helper) {
        ServerPlayer player = hoverer(helper, "mark_6", 10.37);
        double height = player.getY();
        steps(player, JUMP, 30);
        checkHeight(helper, player, height + 1.0, "one block up, however long the key is held");
        steps(player, NONE, 3);
        steps(player, SNEAK, 30);
        checkHeight(helper, player, height, "one block down");
        steps(player, NONE, 1);
        for (int i = 0; i < 3; i++) {
            step(player, JUMP);
            step(player, NONE);
        }
        steps(player, NONE, 20);
        checkHeight(helper, player, height + 3.0, "three quick presses are three blocks");

        ServerPlayer holding = flyer(helper, "mark_6", CHARGE, 10.0);
        steps(holding, JUMP, 3);
        press(holding);
        step(holding, JUMP);
        double from = holding.getY();
        steps(holding, JUMP, 20);
        check(helper, Math.abs(holding.getY() - from) < 0.6, "a key held since before is no step, " + (holding.getY() - from));
        done(helper);
    }

    private static void tap(ServerPlayer player, Input key, int times) {
        for (int i = 0; i < times; i++) {
            step(player, key);
            step(player, NONE);
        }
    }

    private static void hoverCountsQuickPresses(GameTestHelper helper) {
        ServerPlayer player = hoverer(helper, "mark_3", 2.37);
        double height = player.getY();
        for (int times : new int[] {5, 12}) {
            tap(player, JUMP, times);
            steps(player, NONE, 5 * times);
            checkHeight(helper, player, height + times, times + " presses up");
            tap(player, SNEAK, times);
            steps(player, NONE, 5 * times);
            checkHeight(helper, player, height, times + " presses down");
        }
        tap(player, JUMP, 5);
        tap(player, SNEAK, 3);
        steps(player, NONE, 30);
        checkHeight(helper, player, height + 2.0, "five up and three down on the way");
        done(helper);
    }

    private static void hoverHoldsWhereItIsPut(GameTestHelper helper) {
        ServerPlayer player = hoverer(helper, "mark_3", 10.37);
        for (double push : new double[] {0.5, 1.0, -1.0, 4.0, -3.5}) {
            double height = player.getY() + push;
            player.setPos(player.position().add(0.0, push, 0.0));
            steps(player, NONE, 20);
            checkHeight(helper, player, height, "put " + push + " blocks away");
        }
        double height = player.getY();
        tap(player, JUMP, 5);
        player.setPos(player.position().add(0.0, 5.0, 0.0));
        steps(player, NONE, 40);
        checkHeight(helper, player, height + 10.0, "the steps that were left go on from there");
        done(helper);
    }

    private static void hoverLandsFromLessThanABlock(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        for (double height : new double[] {0.03, 0.37, 0.5, 0.95, 3.37}) {
            ServerPlayer player = hoverer(helper, "mark_3", height);
            tap(player, SNEAK, (int) Math.ceil(height));
            steps(player, NONE, 20);
            check(helper, player.onGround() && !flying(player), "on the ground from " + height + ", y " + player.getY());
            check(helper, !PrecisionHoverAbility.isOn(player), "the hover is off");
            check(helper, player.getHealth() == player.getMaxHealth(), "unhurt");
            checkOrdinary(helper, player, CHARGE, "a step down from " + height);
        }
        // Out of a dive the hover ends, no landing is left of it.
        ServerPlayer diver = flyer(helper, "mark_3", CHARGE, DIVE_HEIGHT);
        diver.setXRot(DOWN);
        while (diver.getY() > floor(helper).y + 5.0) {
            step(diver, AHEAD);
        }
        press(diver);
        steps(diver, NONE, 2);
        tap(diver, SNEAK, 6);
        steps(diver, NONE, 30);
        check(helper, diver.onGround() && diver.getHealth() == diver.getMaxHealth(), "down, y " + diver.getY());
        checkOrdinary(helper, diver, CHARGE, "stepping down after a dive");
        done(helper);
    }

    /** Vanilla lets nobody who sneaks slide down a ladder. The player moves the way they do on their own client. */
    private static void hoverStepsDownALadder(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        for (int y = 2; y < 8; y++) {
            helper.setBlock(new BlockPos(0, y, 1), Blocks.STONE);
            helper.setBlock(new BlockPos(0, y, 0), Blocks.LADDER);
        }
        ServerPlayer player = takeOff(helper, dress(serverPlayer(helper, "test-climber", true), "mark_3", CHARGE), 3.5);
        press(player);
        travel(player, NONE, 2);
        double height = player.getY();
        check(helper, player.onClimbable(), "on the ladder");
        travel(player, SNEAK, 12);
        checkHeight(helper, player, height - 1.0, "one block down with sneak held");
        travel(player, NONE, 1);
        travel(player, JUMP, 12);
        checkHeight(helper, player, height, "and up again");
        for (int i = 0; i < 4; i++) {
            travel(player, NONE, 1);
            travel(player, SNEAK, 8);
        }
        check(helper, !flying(player) && !PrecisionHoverAbility.isOn(player), "and down to the ground, y " + player.getY());
        for (int y = 2; y < 8; y++) {
            helper.setBlock(new BlockPos(0, y, 0), Blocks.AIR);
            helper.setBlock(new BlockPos(0, y, 1), Blocks.AIR);
        }
        done(helper);
    }

    private static void travel(ServerPlayer player, Input input, int ticks) {
        for (int i = 0; i < ticks; i++) {
            player.setShiftKeyDown(input.shift());
            player.travel(Vec3.ZERO);
            tick(player, input);
        }
    }

    private static void hoverStepsOnlyWithRoom(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        ServerPlayer player = hoverer(helper, "mark_3", 0.5);
        double height = player.getY();
        // Head at 2.3; a ceiling from 3 leaves less than a block.
        helper.setBlock(new BlockPos(0, 5, 0), Blocks.STONE);
        steps(player, JUMP, 10);
        checkHeight(helper, player, height, "nor is less than a block up");
        steps(player, NONE, 1);
        helper.setBlock(new BlockPos(0, 5, 0), Blocks.AIR);
        // A block that only the edge of the box would meet.
        player.setPos(player.position().add(0.35, 0.0, 0.0));
        helper.setBlock(new BlockPos(1, 5, 0), Blocks.STONE);
        steps(player, JUMP, 10);
        checkHeight(helper, player, height, "the whole box needs room");
        helper.setBlock(new BlockPos(1, 5, 0), Blocks.AIR);
        steps(player, NONE, 1);
        steps(player, JUMP, 10);
        checkHeight(helper, player, height + 1.0, "with room it goes");
        done(helper);
    }

    private static void hoverStepOntoTheGroundLands(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        ServerPlayer player = hoverer(helper, "mark_3", 1.0);
        steps(player, SNEAK, 10);
        check(helper, player.onGround() && !flying(player), "on the ground, y " + player.getY());
        steps(player, NONE, 1);
        check(helper, !PrecisionHoverAbility.isOn(player), "and the hover is off");
        checkOrdinary(helper, player, CHARGE, "a step onto the ground");
        done(helper);
    }

    private static void hoverCosts20(GameTestHelper helper) {
        ServerPlayer player = flyer(helper, "mark_3", CHARGE, 10);
        steps(player, NONE, 2);
        long base = PowerDrainModel.baseDrainPerTick(player.getArmorValue());
        SuitPowerTicker.tick(player);
        long flight = player.getData(SFAttachments.LAST_SUIT_DRAIN.get());
        check(helper, flight == base + 120L, "flight costs 120, " + flight);
        press(player);
        steps(player, NONE, 2);
        for (Input input : List.of(NONE, AHEAD, JUMP)) {
            step(player, input);
            SuitPowerTicker.tick(player);
            long drain = player.getData(SFAttachments.LAST_SUIT_DRAIN.get());
            check(helper, drain == base + 20L, "the hover costs 20 in all, " + drain);
        }
        done(helper);
    }

    private static void hoverBelongsToMark3And6(GameTestHelper helper) {
        for (String mark : List.of("mark_1", "mark_2", "mark_3", "mark_5", "mark_6")) {
            boolean has = hover(wearer(helper, mark, CHARGE)) != null;
            check(helper, has == (mark.equals("mark_3") || mark.equals("mark_6")), mark + " has the hover: " + has);
        }
        ServerPlayer glider = wearer(helper, "mark_3", 0L);
        glider.getItemBySlot(EquipmentSlot.CHEST).set(SFDataComponents.SUIT_BATTERY.get(), new SuitBattery(0L, 8_000L));
        PowerUtil.getPowerHandler(glider).tick();
        takeOff(helper, glider, 10);
        press(glider);
        check(helper, flying(glider) && !PrecisionHoverAbility.isOn(glider), "not on the reserve");
        done(helper);
    }

    private record Trouble(String name, Consumer<ServerPlayer> happens, Predicate<ServerPlayer> stillFlies) {
    }

    private static void hoverGoesOffByItself(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<Trouble> troubles = new ArrayList<>();
        troubles.add(new Trouble("damage", player -> player.hurtServer(level, level.damageSources().generic(), 2.0F), player -> true));
        troubles.add(new Trouble("too little power", player -> setStored(player, 19L), player -> true));
        troubles.add(new Trouble("no power", player -> setStored(player, 0L), player -> false));
        troubles.add(new Trouble("the key", FlightMovesGameTests::press, player -> true));
        troubles.add(new Trouble("another piece", player -> {
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(BuiltInRegistries.ITEM.getValue(StarkFusion.id("mark_3_boots"))));
            SuitUp.tick(player);
        }, player -> false));
        troubles.add(new Trouble("a piece off", player -> {
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            SuitUp.tick(player);
        }, player -> false));
        troubles.add(new Trouble("a suit-up", player -> SuitUp.start(player, SuitUpMethod.MANUAL), player -> false));
        troubles.add(new Trouble("no flight", player -> EntityFlightHandler.get(player).forceStopFlight(), player -> false));
        troubles.add(new Trouble("death", player -> {
            player.setHealth(0.0F);
            NeoForge.EVENT_BUS.post(new LivingDeathEvent(player, level.damageSources().generic()));
        }, player -> true));
        for (Trouble trouble : troubles) {
            ServerPlayer player = hoverer(helper, "mark_3", 10);
            trouble.happens.accept(player);
            steps(player, NONE, 1);
            check(helper, !PrecisionHoverAbility.isOn(player), "off after " + trouble.name);
            check(helper, flying(player) == trouble.stillFlies.test(player), "flying after " + trouble.name + ": " + flying(player));
        }
        // It takes the key to turn it on again.
        ServerPlayer again = hoverer(helper, "mark_3", 10);
        setStored(again, 19L);
        steps(again, NONE, 1);
        setStored(again, CHARGE);
        steps(again, NONE, 3);
        check(helper, !PrecisionHoverAbility.isOn(again), "it does not come back with the power");

        ServerPlayer traveller = wearer(helper, "mark_3", CHARGE);
        level.addNewPlayer(traveller);
        try {
            takeOff(helper, traveller, 10);
            press(traveller);
            check(helper, PrecisionHoverAbility.isOn(traveller), "on before the portal");
            ServerLevel nether = level.getServer().getLevel(Level.NETHER);
            traveller.teleport(new TeleportTransition(nether, traveller.position(), Vec3.ZERO, 0.0F, 0.0F, TeleportTransition.DO_NOTHING));
            check(helper, traveller.level() == nether && !PrecisionHoverAbility.isOn(traveller), "off after the portal");
            PowerUtil.getPowerHandler(traveller).tick();
            check(helper, !PrecisionHoverAbility.isOn(traveller), "and it stays off");
        } finally {
            traveller.level().removePlayerImmediately(traveller, Entity.RemovalReason.DISCARDED);
        }
        done(helper);
    }

    private static void setStored(Player player, long stored) {
        SuitPowerBuffer.setBattery(player, new SuitBattery(stored, 0L));
    }

    private static void hoverWaitsForTheSuit(GameTestHelper helper) {
        ServerPlayer standing = wearer(helper, "mark_3", CHARGE);
        press(standing);
        check(helper, !PrecisionHoverAbility.isOn(standing), "not without flying");
        takeOff(helper, standing, 10);
        steps(standing, NONE, 2);
        check(helper, !PrecisionHoverAbility.isOn(standing), "and the press is not remembered");

        ServerPlayer dressing = wearer(helper, "mark_3", CHARGE);
        SuitUp.start(dressing, SuitUpMethod.MANUAL);
        press(dressing);
        check(helper, !hover(dressing).isUnlocked() && !PrecisionHoverAbility.isOn(dressing), "not while the suit goes on");

        done(helper);
    }

    private static void hoverDoesNotMindIce(GameTestHelper helper) {
        ServerPlayer iced = hoverer(helper, "mark_3", 10);
        IcingTracker.set(iced, new SuitIcing(0, true));
        steps(iced, NONE, 2);
        check(helper, PrecisionHoverAbility.isOn(iced), "a Mark III does not mind ice");
        done(helper);
    }

    private static void hoverStaysOffInANewSuitAndAfterLogin(GameTestHelper helper) {
        ServerPlayer player = hoverer(helper, "mark_3", 10);
        for (EquipmentSlot slot : ARMOR) {
            ItemStack old = player.getItemBySlot(slot);
            player.setItemSlot(slot, old.copy());
            NeoForge.EVENT_BUS.post(new LivingEquipmentChangeEvent(player, slot, old, player.getItemBySlot(slot)));
        }
        SuitUp.tick(player);
        steps(player, NONE, 1);
        check(helper, !flying(player) && !PrecisionHoverAbility.isOn(player), "off in the same kind of suit");
        SuitUp.finish(player);
        PowerUtil.getPowerHandler(player).tick();
        check(helper, SuitUp.isSuitedUp(player), "the new suit is on");
        takeOff(helper, player, 10);
        steps(player, NONE, 3);
        check(helper, !PrecisionHoverAbility.isOn(player), "also when that is on and flies");

        ServerPlayer leaving = hoverer(helper, "mark_3", 10);
        TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        leaving.saveWithoutId(saved);
        ServerPlayer back = serverPlayer(helper, "test-pilot");
        back.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), saved.buildResult()));
        check(helper, "mark_3".equals(SuitUp.wornMark(back)), "back in the suit");
        for (EquipmentSlot slot : ARMOR) { // What the first tick of a player who joins does.
            NeoForge.EVENT_BUS.post(new LivingEquipmentChangeEvent(back, slot, ItemStack.EMPTY, back.getItemBySlot(slot)));
        }
        SuitUp.finish(back);
        PowerUtil.getPowerHandler(back).tick();
        check(helper, !PrecisionHoverAbility.isOn(back), "off after login");
        if (!flying(back)) {
            takeOff(helper, back, 10);
        }
        steps(back, NONE, 3);
        check(helper, flying(back) && !PrecisionHoverAbility.isOn(back), "and the key is not remembered");
        press(back);
        check(helper, PrecisionHoverAbility.isOn(back), "it works again");
        done(helper);
    }

    /** Palladium ends the flight at a double jump. Two steps up must not. */
    private static void hoverSurvivesADoubleJump(GameTestHelper helper) {
        ServerPlayer player = hoverer(helper, "mark_3", 10);
        EntityFlightHandler.get(player).stopFlight();
        check(helper, flying(player), "still flying on the hover");
        press(player);
        EntityFlightHandler.get(player).stopFlight();
        check(helper, !flying(player), "and a double jump works again without it");
        done(helper);
    }

    private static void hoverShowsInTheHud(GameTestHelper helper) {
        ServerPlayer player = flyer(helper, "mark_6", 252_000L, 10);
        steps(player, NONE, 1);
        check(helper, SuitHudStatus.of(player).flight() == SuitHudStatus.State.READY, "ready before");
        press(player);
        SuitHudStatus status = SuitHudStatus.of(player);
        check(helper, status.flight() == SuitHudStatus.State.HOVER && status.allReady(), "hovering, " + status);
        PrecisionHoverAbility.turnOff(player);
        check(helper, SuitHudStatus.of(player).flight() == SuitHudStatus.State.READY, "ready after");
        done(helper);
    }
}
