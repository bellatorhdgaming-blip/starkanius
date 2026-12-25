package net.starkfusion.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.starkfusion.StarkFusion;
import net.starkfusion.attachment.SFAttachments;
import net.starkfusion.attachment.SuitUpState;
import net.starkfusion.block.FabricatorBlockEntity;
import net.starkfusion.block.SFBlocks;
import net.starkfusion.block.SuitGantryBlock;
import net.starkfusion.block.SuitGantryBlockEntity;
import net.starkfusion.component.ArcReactorData;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitBattery;
import net.starkfusion.component.SuitModules;
import net.starkfusion.item.SFItems;
import net.starkfusion.logic.GantryMotion;
import net.starkfusion.logic.ReactorTier;
import net.starkfusion.logic.SuitModule;
import net.starkfusion.logic.SuitUpMethod;
import net.starkfusion.power.SuitPowerBuffer;
import net.starkfusion.power.SuitUp;
import org.jspecify.annotations.Nullable;

/**
 * GameTests for the assembly platform. Nearly all of them follow the four pieces of a suit: whatever happens, each must be
 * in exactly one place, counted over the platform, the player and the ground.
 */
@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class GantryGameTests {
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final String[] PIECES = {"helmet", "chestplate", "leggings", "boots"};
    private static final BlockPos CENTER = new BlockPos(1, 1, 1);
    /** Always the same id: Palladium looks up its web profile for every new player id that joins. */
    private static final UUID VISITOR = new UUID(0L, 0x5EL);
    private static final int COST = SuitGantryBlockEntity.COST;
    private static final int FULL = SuitGantryBlockEntity.CAPACITY;
    private static final Map<GameTestHelper, List<Runnable>> FOLLOWED = new WeakHashMap<>();
    private static final Input WALKING = new Input(true, false, false, false, false, false, false);
    private static final Input JUMPING = new Input(false, false, false, false, true, false, false);

    private GantryGameTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(
            StarkFusion.id("gantry"), new TestEnvironmentDefinition.AllOf(List.of()));
        TestData<Holder<TestEnvironmentDefinition<?>>> data = data(environment, 160);
        TestData<Holder<TestEnvironmentDefinition<?>>> slow = data(environment, 400);
        GameTestSupport.add(event, data, "gantry_item_places_nine_parts", GantryGameTests::itemPlacesNineParts);
        GameTestSupport.add(event, data, "gantry_needs_room_to_be_placed", GantryGameTests::needsRoomToBePlaced);
        GameTestSupport.add(event, data, "gantry_refused_placement_leaves_nothing", GantryGameTests::refusedPlacementLeavesNothing);
        GameTestSupport.add(event, data, "gantry_any_part_breaks_it_all_once", GantryGameTests::anyPartBreaksItAllOnce);
        GameTestSupport.add(event, data, "gantry_wrong_tool_still_drops_the_suit", GantryGameTests::wrongToolStillDropsTheSuit);
        GameTestSupport.add(event, data, "gantry_explosion_drops_everything_once", GantryGameTests::explosionDropsEverythingOnce);
        GameTestSupport.add(event, data, "gantry_suit_drops_without_block_drops", GantryGameTests::suitDropsWithoutBlockDrops);
        GameTestSupport.add(event, data, "gantry_cannot_be_pushed", GantryGameTests::cannotBePushed);
        GameTestSupport.add(event, data, "gantry_half_a_platform_goes_away", GantryGameTests::halfAPlatformGoesAway);
        GameTestSupport.add(event, data, "gantry_puts_the_suit_on", GantryGameTests::putsTheSuitOn);
        GameTestSupport.add(event, data, "gantry_takes_the_suit_off", GantryGameTests::takesTheSuitOff);
        GameTestSupport.add(event, data, "gantry_worn_armor_goes_to_the_inventory", GantryGameTests::wornArmorGoesToTheInventory);
        GameTestSupport.add(event, data, "gantry_full_inventory_refuses", GantryGameTests::fullInventoryRefuses);
        GameTestSupport.add(event, data, "gantry_checks_again_when_the_pieces_move", GantryGameTests::checksAgainWhenThePiecesMove);
        GameTestSupport.add(event, slow, "gantry_stops_putting_on_without_loss", GantryGameTests::stopsPuttingOnWithoutLoss);
        GameTestSupport.add(event, slow, "gantry_stops_taking_off_without_loss", GantryGameTests::stopsTakingOffWithoutLoss);
        GameTestSupport.add(event, data, "gantry_lets_go_after_the_pieces_moved", GantryGameTests::letsGoAfterThePiecesMoved);
        GameTestSupport.add(event, data, "gantry_logout_and_portal", GantryGameTests::logoutAndPortal);
        GameTestSupport.add(event, data, "gantry_serves_one_at_a_time", GantryGameTests::servesOneAtATime);
        GameTestSupport.add(event, slow, "gantry_nothing_moves_after_the_last_moment", GantryGameTests::nothingMovesAfterTheLastMoment);
        GameTestSupport.add(event, data, "gantry_a_forgotten_session_is_over", GantryGameTests::aForgottenSessionIsOver);
        GameTestSupport.add(event, data, "gantry_stops_only_its_own_removal", GantryGameTests::stopsOnlyItsOwnRemoval);
        GameTestSupport.add(event, data, "gantry_a_broken_platform_moves_nothing", GantryGameTests::aBrokenPlatformMovesNothing);
        GameTestSupport.add(event, data, "gantry_real_clicks_in_creative", GantryGameTests::realClicksInCreative);
        GameTestSupport.add(event, data, "gantry_gives_back_past_an_offhand_item", GantryGameTests::givesBackPastAnOffhandItem);
        GameTestSupport.add(event, data, "gantry_breaks_while_it_works", GantryGameTests::breaksWhileItWorks);
        GameTestSupport.add(event, data, "gantry_takes_pieces_by_hand", GantryGameTests::takesPiecesByHand);
        GameTestSupport.add(event, data, "gantry_gives_the_suit_back_without_power", GantryGameTests::givesTheSuitBackWithoutPower);
        GameTestSupport.add(event, data, "gantry_refuses_other_suits", GantryGameTests::refusesOtherSuits);
        GameTestSupport.add(event, data, "gantry_binding_curse", GantryGameTests::bindingCurse);
        GameTestSupport.add(event, data, "gantry_needs_the_player_on_it_and_room_above", GantryGameTests::needsThePlayerOnItAndRoomAbove);
        GameTestSupport.add(event, data, "gantry_hoppers_get_nothing", GantryGameTests::hoppersGetNothing);
        GameTestSupport.add(event, data, "gantry_every_part_takes_power", GantryGameTests::everyPartTakesPower);
        GameTestSupport.add(event, data, "gantry_saves_and_loads_while_it_works", GantryGameTests::savesAndLoadsWhileItWorks);
        GameTestSupport.add(event, data, "gantry_tells_clients_what_to_draw", GantryGameTests::tellsClientsWhatToDraw);
        GameTestSupport.add(event, data, "gantry_is_made_in_the_fabricator", GantryGameTests::isMadeInTheFabricator);
    }

    /** With room around it: a platform is larger than the empty structure. */
    private static TestData<Holder<TestEnvironmentDefinition<?>>> data(Holder<TestEnvironmentDefinition<?>> environment, int maxTicks) {
        return new TestData<>(environment, EMPTY_STRUCTURE, maxTicks, 0, true, Rotation.NONE, false, 1, 1, false, 4);
    }

    // ------------------------------------------------------------------------------------------------ helpers

    private static void check(GameTestHelper helper, boolean condition, String message) {
        helper.assertTrue(condition, message);
    }

    private static Item item(String mark, int index) {
        return BuiltInRegistries.ITEM.getValue(StarkFusion.id(mark + "_" + PIECES[index]));
    }

    /** A worn-in piece: the chestplate has a reactor, power and a module, the others are scratched. */
    private static ItemStack piece(String mark, int index) {
        ItemStack stack = new ItemStack(item(mark, index));
        if (ARMOR[index] == EquipmentSlot.CHEST) {
            stack.set(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(ReactorTier.T2_PALLADIUM, 7));
            stack.set(SFDataComponents.SUIT_BATTERY.get(), new SuitBattery(123_456L, 789L));
            stack.set(SFDataComponents.SUIT_MODULES.get(), new SuitModules(List.of(SuitModule.REPULSOR)));
        } else {
            stack.setDamageValue(index + 3);
        }
        return stack;
    }

    private static SuitGantryBlockEntity gantry(GameTestHelper helper) {
        SuitGantryBlock.place(helper.getLevel(), helper.absolutePos(CENTER), Direction.NORTH);
        SuitGantryBlockEntity gantry = helper.getBlockEntity(CENTER, SuitGantryBlockEntity.class);
        gantry.setStoredEnergy(FULL);
        return gantry;
    }

    private static SuitGantryBlockEntity gantryWith(GameTestHelper helper, String mark) {
        SuitGantryBlockEntity gantry = gantry(helper);
        for (int i = 0; i < ARMOR.length; i++) {
            gantry.suit().set(i, piece(mark, i));
        }
        return gantry;
    }

    private static Vec3 top(GameTestHelper helper) {
        return Vec3.atBottomCenterOf(helper.absolutePos(CENTER)).add(0.0, 0.375, 0.0);
    }

    private static <P extends Player> P stand(GameTestHelper helper, P player) {
        player.setPos(top(helper).add(0.6, 0.0, 0.3));
        player.setOnGround(true);
        return player;
    }

    private static Player player(GameTestHelper helper) {
        return stand(helper, helper.makeMockPlayer(GameType.SURVIVAL));
    }

    /** A real server player who remembers the last message, in no level until someone puts them there. */
    private static ServerPlayer serverPlayer(GameTestHelper helper, GameType mode, List<String> messages) {
        MinecraftServer server = helper.getLevel().getServer();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(VISITOR, "suit-visitor"), false);
        ServerPlayer player = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        ServerGamePacketListenerImpl listening = new ServerGamePacketListenerImpl(server, connection, player, cookie) {
            @Override
            public void send(Packet<?> packet, @Nullable ChannelFutureListener listener) {
                if (packet instanceof ClientboundSystemChatPacket chat && chat.content().getContents() instanceof TranslatableContents text) {
                    messages.add(text.getKey().replace("block.stark_fusion.suit_gantry.", ""));
                }
            }
        };
        listening.markClientLoaded(); // Nothing hurts a player whose client is loading.
        player.setGameMode(mode);
        messages.clear();
        return stand(helper, player);
    }

    private static ServerPlayer serverPlayer(GameTestHelper helper) {
        return serverPlayer(helper, GameType.SURVIVAL, new ArrayList<>());
    }

    private static <P extends Player> P wear(P player, String mark) {
        for (int i = 0; i < ARMOR.length; i++) {
            player.setItemSlot(ARMOR[i], piece(mark, i));
        }
        SuitUp.finish(player);
        return player;
    }

    private static InteractionResult use(GameTestHelper helper, Player player, BlockPos part) {
        BlockPos pos = helper.absolutePos(part);
        BlockState state = helper.getLevel().getBlockState(pos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        InteractionResult result = state.useItemOn(player.getMainHandItem(), helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        return result instanceof InteractionResult.TryEmptyHandInteraction ? state.useWithoutItem(helper.getLevel(), player, hit) : result;
    }

    private static void use(GameTestHelper helper, Player player) {
        use(helper, player, CENTER);
    }

    private static void sneakUse(GameTestHelper helper, Player player) {
        player.setShiftKeyDown(true);
        use(helper, player);
        player.setShiftKeyDown(false);
    }

    private static List<ItemStack> onGround(GameTestHelper helper) {
        return drops(helper).stream().map(ItemEntity::getItem).toList();
    }

    /** Also far below: the platform stands in the air, so what it drops falls until it meets the ground. */
    private static List<ItemEntity> drops(GameTestHelper helper) {
        AABB around = new AABB(helper.absolutePos(CENTER)).inflate(5.0, 10.0, 5.0);
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, around, Entity::isAlive);
    }

    private static int count(Iterable<ItemStack> stacks, Item item) {
        int count = 0;
        for (ItemStack stack : stacks) {
            count += stack.is(item) ? stack.getCount() : 0;
        }
        return count;
    }

    private static int carried(Player player, Item item) {
        return player.getInventory().countItem(item);
    }

    private static boolean wears(Player player, String mark) {
        for (int i = 0; i < ARMOR.length; i++) {
            if (!player.getItemBySlot(ARMOR[i]).is(item(mark, i))) {
                return false;
            }
        }
        return true;
    }

    private static boolean holds(SuitGantryBlockEntity gantry, String mark) {
        for (int i = 0; i < ARMOR.length; i++) {
            if (!gantry.suit().get(i).is(item(mark, i))) {
                return false;
            }
        }
        return true;
    }

    private static boolean isEmpty(SuitGantryBlockEntity gantry) {
        return gantry.suit().stream().allMatch(ItemStack::isEmpty);
    }

    /** The rule above all others. */
    private static void checkEachPieceOnce(GameTestHelper helper, String mark, SuitGantryBlockEntity gantry, String when, Player... players) {
        for (int i = 0; i < ARMOR.length; i++) {
            Item item = item(mark, i);
            int count = count(onGround(helper), item) + (gantry.isRemoved() ? 0 : count(gantry.suit(), item));
            for (Player player : players) {
                count += carried(player, item);
            }
            check(helper, count == 1, item + " is there " + count + " times, " + when);
        }
    }

    private static void checkComponents(GameTestHelper helper, List<ItemStack> suit, String mark, String when) {
        for (int i = 0; i < ARMOR.length; i++) {
            check(helper, ItemStack.isSameItemSameComponents(suit.get(i), piece(mark, i)),
                "piece " + i + " keeps everything " + when + ", got " + suit.get(i).getComponentsPatch());
        }
    }

    private static List<ItemStack> worn(Player player) {
        List<ItemStack> worn = new ArrayList<>();
        for (EquipmentSlot slot : ARMOR) {
            worn.add(player.getItemBySlot(slot));
        }
        return worn;
    }

    /** Runs {@code after} once a tick, after the suit-up of these players has ticked, with the ticks since now. */
    private static void follow(GameTestHelper helper, IntConsumer after, Player... players) {
        follow(helper, after, () -> { }, players);
    }

    /** {@code before} runs right before the suit-up of the players ticks. */
    private static void follow(GameTestHelper helper, IntConsumer after, Runnable before, Player... players) {
        long start = helper.getLevel().getGameTime();
        long[] last = {start};
        // The game does not like a new one from inside another, so there is one for the whole test.
        FOLLOWED.computeIfAbsent(helper, key -> {
            List<Runnable> all = new ArrayList<>();
            helper.onEachTick(() -> List.copyOf(all).forEach(Runnable::run));
            return all;
        }).add(() -> {
            long now = helper.getLevel().getGameTime();
            if (now > last[0]) {
                last[0] = now;
                before.run();
                for (Player player : players) {
                    SuitUp.tick(player);
                }
                after.accept((int) (now - start));
            }
        });
    }

    private static void clear(GameTestHelper helper) {
        drops(helper).forEach(Entity::discard);
        for (BlockPos pos : BlockPos.betweenClosed(CENTER.offset(-1, 0, -1), CENTER.offset(1, 3, 1))) {
            BlockPos absolute = helper.absolutePos(pos);
            helper.getLevel().setBlock(absolute, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        drops(helper).forEach(Entity::discard);
    }

    private static int parts(GameTestHelper helper) {
        int parts = 0;
        for (BlockPos pos : BlockPos.betweenClosed(CENTER.offset(-2, -1, -2), CENTER.offset(2, 1, 2))) {
            parts += helper.getBlockState(pos).is(SFBlocks.SUIT_GANTRY.get()) ? 1 : 0;
        }
        return parts;
    }

    // ------------------------------------------------------------------------------------------------ the block

    private static BlockPlaceContext placing(GameTestHelper helper, Player player) {
        ItemStack stack = new ItemStack(SFBlocks.SUIT_GANTRY_ITEM.get(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        // Looks north from the south side at the nearest block of where the platform goes.
        BlockPos near = helper.absolutePos(CENTER.south());
        player.setPos(Vec3.atBottomCenterOf(near.south(2)));
        player.setYRot(180.0F);
        player.setXRot(40.0F);
        return new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack,
            new BlockHitResult(Vec3.atBottomCenterOf(near), Direction.UP, near, false));
    }

    private static void itemPlacesNineParts(GameTestHelper helper) {
        clear(helper); // The game puts barriers around a small structure.
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPlaceContext context = placing(helper, player);
        check(helper, SFBlocks.SUIT_GANTRY_ITEM.get().place(context).consumesAction(), "there is room");
        check(helper, parts(helper) == 9 && player.getMainHandItem().getCount() == 1, "one item, nine parts, got " + parts(helper));
        int entities = 0;
        for (BlockPos pos : BlockPos.betweenClosed(CENTER.offset(-1, 0, -1), CENTER.offset(1, 0, 1))) {
            BlockPos absolute = helper.absolutePos(pos);
            check(helper, helper.getBlockState(pos).is(SFBlocks.SUIT_GANTRY.get()), "it grows away from the player, " + pos);
            entities += helper.getLevel().getBlockEntity(absolute) != null ? 1 : 0;
            SuitGantryBlockEntity found = SuitGantryBlock.controller(helper.getLevel(), absolute);
            check(helper, found != null && found.getBlockPos().equals(helper.absolutePos(CENTER)), "every part knows the middle, " + pos);
        }
        check(helper, entities == 1, "only the middle has a block entity, got " + entities);
        clear(helper);
        helper.succeed();
    }

    private static void needsRoomToBePlaced(GameTestHelper helper) {
        clear(helper);
        for (BlockPos blocked : List.of(CENTER, CENTER.offset(-1, 0, -1), CENTER.offset(1, 0, 1))) {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            helper.setBlock(blocked, Blocks.STONE);
            check(helper, !SFBlocks.SUIT_GANTRY_ITEM.get().place(placing(helper, player)).consumesAction(), "no room with a stone at " + blocked);
            check(helper, parts(helper) == 0 && player.getMainHandItem().getCount() == 2, "nothing placed, nothing used");
            check(helper, helper.getBlockState(blocked).is(Blocks.STONE), "the stone stays");
            helper.setBlock(blocked, Blocks.AIR);
        }
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPlaceContext context = placing(helper, player);
        var pig = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.PIG, CENTER.offset(-1, 0, 0));
        check(helper, !SFBlocks.SUIT_GANTRY_ITEM.get().place(context).consumesAction() && parts(helper) == 0, "nor on top of a pig");
        pig.discard();
        helper.succeed();
    }

    /** What a protection mod does: the game places everything and then takes it back. */
    private static void refusedPlacementLeavesNothing(GameTestHelper helper) {
        clear(helper);
        BlockState floor = helper.getBlockState(CENTER.north().below());
        helper.setBlock(CENTER.north().below(), Blocks.DIRT);
        helper.setBlock(CENTER.north(), Blocks.SHORT_GRASS);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPlaceContext context = placing(helper, player);
        int[] refused = {0};
        Consumer<BlockEvent.EntityPlaceEvent> refuse = event -> {
            if (event.getEntity() == player) {
                refused[0]++;
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, refuse);
        try {
            player.getMainHandItem().useOn(new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, player.getMainHandItem(),
                new BlockHitResult(context.getClickLocation(), Direction.UP, context.getClickedPos(), false)));
        } finally {
            NeoForge.EVENT_BUS.unregister(refuse);
        }
        check(helper, refused[0] == 1, "all nine in one event, got " + refused[0]);
        check(helper, parts(helper) == 0, "no part is left, got " + parts(helper));
        check(helper, onGround(helper).isEmpty() && player.getMainHandItem().getCount() == 2, "and no item was made, got " + onGround(helper));
        check(helper, helper.getBlockState(CENTER.north()).is(Blocks.SHORT_GRASS), "what it stood on is back");
        helper.setBlock(CENTER.north().below(), floor);
        clear(helper);
        helper.succeed();
    }

    private static void anyPartBreaksItAllOnce(GameTestHelper helper) {
        for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            ServerPlayer player = serverPlayer(helper, mode, new ArrayList<>());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            for (BlockPos part : BlockPos.betweenClosed(CENTER.offset(-1, 0, -1), CENTER.offset(1, 0, 1))) {
                String what = mode + " at " + part;
                SuitGantryBlockEntity gantry = gantryWith(helper, "mark_3");
                player.gameMode.destroyBlock(helper.absolutePos(part));
                check(helper, parts(helper) == 0 && gantry.isRemoved(), "all of it is gone, " + what);
                int items = count(onGround(helper), SFBlocks.SUIT_GANTRY_ITEM.get());
                check(helper, items == (mode == GameType.CREATIVE ? 0 : 1), items + " platform items, " + what);
                checkEachPieceOnce(helper, "mark_3", gantry, what, player);
                clear(helper);
            }
        }
        helper.succeed();
    }

    private static void wrongToolStillDropsTheSuit(GameTestHelper helper) {
        ServerPlayer player = serverPlayer(helper);
        for (BlockPos part : List.of(CENTER, CENTER.east())) {
            SuitGantryBlockEntity gantry = gantryWith(helper, "mark_2");
            player.gameMode.destroyBlock(helper.absolutePos(part));
            check(helper, parts(helper) == 0 && count(onGround(helper), SFBlocks.SUIT_GANTRY_ITEM.get()) == 0, "like other machines, by hand");
            checkEachPieceOnce(helper, "mark_2", gantry, "by hand at " + part, player);
            clear(helper);
        }
        helper.succeed();
    }

    /** Blows up only what is asked for, in the kind of explosion that destroys some of its drops. */
    private static void explode(GameTestHelper helper, BlockPos at, List<BlockPos> only) {
        List<BlockPos> targets = only.stream().map(helper::absolutePos).toList();
        helper.getLevel().explode(null, null, new ExplosionDamageCalculator() {
            @Override
            public boolean shouldBlockExplode(Explosion explosion, BlockGetter level, BlockPos pos, BlockState state, float power) {
                return targets.contains(pos);
            }

            @Override
            public Optional<Float> getBlockExplosionResistance(Explosion explosion, BlockGetter level, BlockPos pos, BlockState state, FluidState fluid) {
                return Optional.empty();
            }

            @Override
            public boolean shouldDamageEntity(Explosion explosion, Entity entity) {
                return false;
            }
        }, Vec3.atCenterOf(helper.absolutePos(at)), 6.0F, false, Level.ExplosionInteraction.BLOCK);
    }

    private static void explosionDropsEverythingOnce(GameTestHelper helper) {
        List<BlockPos> all = BlockPos.betweenClosedStream(CENTER.offset(-1, 0, -1), CENTER.offset(1, 0, 1)).map(BlockPos::immutable).toList();
        for (List<BlockPos> hit : List.of(all, List.of(CENTER), List.of(CENTER.offset(1, 0, 1)), List.of(CENTER.west(), CENTER.east()))) {
            for (int i = 0; i < 5; i++) {
                SuitGantryBlockEntity gantry = gantryWith(helper, "mark_6");
                explode(helper, CENTER.above(), hit);
                check(helper, parts(helper) == 0, "all of it is gone after " + hit);
                int items = count(onGround(helper), SFBlocks.SUIT_GANTRY_ITEM.get());
                check(helper, items == 1, "one platform item after " + hit + ", got " + items);
                checkEachPieceOnce(helper, "mark_6", gantry, "blown up at " + hit);
                clear(helper);
            }
        }
        helper.succeed();
    }

    private static void suitDropsWithoutBlockDrops(GameTestHelper helper) {
        GameRules rules = helper.getLevel().getGameRules();
        MinecraftServer server = helper.getLevel().getServer();
        boolean before = rules.get(GameRules.BLOCK_DROPS);
        try {
            rules.set(GameRules.BLOCK_DROPS, false, server);
            SuitGantryBlockEntity gantry = gantryWith(helper, "mark_3");
            helper.getLevel().destroyBlock(helper.absolutePos(CENTER.north()), true);
            check(helper, parts(helper) == 0 && gantry.isRemoved(), "all of it is gone");
            check(helper, count(onGround(helper), SFBlocks.SUIT_GANTRY_ITEM.get()) == 0, "no blocks, as the rule says");
            checkEachPieceOnce(helper, "mark_3", gantry, "without block drops");
        } finally {
            rules.set(GameRules.BLOCK_DROPS, before, server);
        }
        clear(helper);
        helper.succeed();
    }

    private static void cannotBePushed(GameTestHelper helper) {
        gantry(helper);
        for (BlockPos pos : BlockPos.betweenClosed(CENTER.offset(-1, 0, -1), CENTER.offset(1, 0, 1))) {
            BlockPos absolute = helper.absolutePos(pos);
            BlockState state = helper.getBlockState(pos);
            check(helper, state.getPistonPushReaction() == PushReaction.BLOCK
                && !PistonBaseBlock.isPushable(state, helper.getLevel(), absolute, Direction.EAST, true, Direction.EAST), "stays put, " + pos);
        }
        helper.setBlock(CENTER.west(2), Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
        helper.setBlock(CENTER.west(2).above(), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(10, () -> {
            check(helper, parts(helper) == 9 && onGround(helper).isEmpty(), "a piston does nothing to it");
            helper.setBlock(CENTER.west(2).above(), Blocks.AIR);
            helper.setBlock(CENTER.west(2), Blocks.AIR);
            clear(helper);
            helper.succeed();
        });
    }

    /** What {@code /fill} leaves: a part disappears and the others are not told. */
    private static void halfAPlatformGoesAway(GameTestHelper helper) {
        SuitGantryBlockEntity gantry = gantryWith(helper, "mark_3");
        helper.getLevel().setBlock(helper.absolutePos(CENTER.east()), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        check(helper, parts(helper) == 8, "nothing yet");
        Set<Long> ticks = new HashSet<>();
        for (int x = 0; x < 9; x += 3) {
            for (int z = 0; z < 9; z += 3) {
                for (long tick = 0; tick < 20; tick++) {
                    if (SuitGantryBlockEntity.looksForMissingParts(tick, new BlockPos(x, 64, z))) {
                        ticks.add(tick);
                    }
                }
            }
        }
        check(helper, ticks.size() == 9, "platforms side by side look at different times, got " + ticks);
        helper.runAfterDelay(25, () -> {
            check(helper, parts(helper) == 0, "it falls apart by itself, left " + parts(helper));
            check(helper, count(onGround(helper), SFBlocks.SUIT_GANTRY_ITEM.get()) == 1, "with one platform item, got " + onGround(helper));
            checkEachPieceOnce(helper, "mark_3", gantry, "fallen apart");
            clear(helper);
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------------------------------------ on and off

    private static void putsTheSuitOn(GameTestHelper helper) {
        putOn(helper, "mark_2", 20, 90, () -> putOn(helper, "mark_6", 10, 50, helper::succeed));
    }

    private static void putOn(GameTestHelper helper, String mark, int moves, int ready, Runnable done) {
        clear(helper);
        SuitGantryBlockEntity gantry = gantryWith(helper, mark);
        Player player = player(helper);
        use(helper, player, CENTER.offset(1, 0, 0));
        check(helper, gantry.isBusy() && holds(gantry, mark), "it begins, and nothing has moved");
        check(helper, player.position().distanceTo(top(helper)) < 0.01, "the player is moved to the middle");
        boolean[] over = {false};
        follow(helper, tick -> {
            if (over[0]) {
                return;
            }
            String when = mark + ", tick " + tick;
            checkEachPieceOnce(helper, mark, gantry, when, player);
            check(helper, isEmpty(gantry) == tick >= moves && wears(player, mark) == tick >= moves, "all four move at tick " + moves + ", " + when);
            check(helper, gantry.storedEnergy() == (tick >= moves ? FULL - COST : FULL), "paid when they move, once, " + when);
            check(helper, SuitUp.isSuitedUp(player) == tick >= ready, "ready after " + ready + " ticks, " + when);
            check(helper, gantry.isBusy() == tick < ready, "the platform is taken until then, " + when);
            if (tick == moves) {
                checkComponents(helper, worn(player), mark, "on the way to the player");
                SuitUpState state = player.getExistingDataOrNull(SFAttachments.SUIT_UP);
                check(helper, state != null && state.method() == SuitUpMethod.GANTRY && state.puttingOn()
                    && state.startTime() == gantry.motion().platesTime() && state.endTime() == gantry.motion().endTime(),
                    "plates and arms follow the same clock, " + state + " and " + gantry.motion());
            } else if (tick == ready + 5) {
                over[0] = true;
                done.run();
            }
        }, player);
    }

    private static void takesTheSuitOff(GameTestHelper helper) {
        takeOff(helper, "mark_3", 90, () -> takeOff(helper, "mark_6", 50, helper::succeed));
    }

    private static void takeOff(GameTestHelper helper, String mark, int moves, Runnable done) {
        clear(helper);
        SuitGantryBlockEntity gantry = gantry(helper);
        Player player = wear(player(helper), mark);
        use(helper, player);
        check(helper, gantry.isBusy() && isEmpty(gantry), "it begins, and nothing has moved");
        boolean[] over = {false};
        follow(helper, tick -> {
            if (over[0]) {
                return;
            }
            String when = mark + ", tick " + tick;
            if (tick == 5) {
                // Power that is used on the way has to follow the suit into the platform.
                SuitPowerBuffer.record(player, new SuitBattery(1_000L, 2L), SuitPowerBuffer.mountedCore(player));
            }
            checkEachPieceOnce(helper, mark, gantry, when, player);
            check(helper, wears(player, mark) == tick < moves && holds(gantry, mark) == tick >= moves, "all four move at tick " + moves + ", " + when);
            check(helper, gantry.storedEnergy() == (tick >= moves ? FULL - COST : FULL), "paid when they move, once, " + when);
            check(helper, gantry.isBusy() == tick < moves, "the platform is free afterwards, " + when);
            if (tick == moves) {
                check(helper, new SuitBattery(1_000L, 2L).equals(gantry.suit().get(1).get(SFDataComponents.SUIT_BATTERY.get())),
                    "the power used on the way is counted, got " + gantry.suit().get(1).get(SFDataComponents.SUIT_BATTERY.get()));
                gantry.suit().get(1).set(SFDataComponents.SUIT_BATTERY.get(), new SuitBattery(123_456L, 789L));
                checkComponents(helper, gantry.suit(), mark, "on the way to the platform");
            } else if (tick == moves + 5) {
                check(helper, player.getExistingDataOrNull(SFAttachments.SUIT_UP) == null, "nothing is left of it");
                over[0] = true;
                done.run();
            }
        }, player);
    }

    private static void wornArmorGoesToTheInventory(GameTestHelper helper) {
        SuitGantryBlockEntity gantry = gantryWith(helper, "mark_3");
        ServerPlayer player = serverPlayer(helper, GameType.CREATIVE, new ArrayList<>());
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            if (i != 0 && i != 30) {
                player.getInventory().setItem(i, new ItemStack(Items.DIRT));
            }
        }
        player.getInventory().setSelectedSlot(0);
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARVED_PUMPKIN));
        player.setItemSlot(EquipmentSlot.CHEST, piece("mark_6", 1));
        use(helper, player);
        follow(helper, tick -> {
            if (tick == 20) {
                check(helper, wears(player, "mark_3"), "the suit is on");
                check(helper, carried(player, Items.CARVED_PUMPKIN) == 1 && carried(player, item("mark_6", 1)) == 1,
                    "what was worn is in the last two slots, also in creative");
                check(helper, !player.getInventory().getItem(30).isEmpty() && onGround(helper).isEmpty(), "and not on the ground");
                clear(helper);
                helper.succeed();
            }
        }, player);
    }

    private static void fullInventoryRefuses(GameTestHelper helper) {
        SuitGantryBlockEntity gantry = gantryWith(helper, "mark_3");
        List<String> messages = new ArrayList<>();
        ServerPlayer player = serverPlayer(helper, GameType.SURVIVAL, messages);
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            player.getInventory().setItem(i, new ItemStack(Items.DIRT));
        }
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        use(helper, player);
        check(helper, !gantry.isBusy() && holds(gantry, "mark_3") && gantry.storedEnergy() == FULL, "refused, and nothing has changed");
        check(helper, messages.equals(List.of("no_inventory_room")), "and the player is told why, got " + messages);
        player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
        use(helper, player);
        check(helper, gantry.isBusy(), "with nothing on, no room is needed");
        clear(helper);
        helper.succeed();
    }

    /** What was enough at the start is gone when the pieces should move. */
    private static void checksAgainWhenThePiecesMove(GameTestHelper helper) {
        List<String> messages = new ArrayList<>();
        ServerPlayer player = serverPlayer(helper, GameType.SURVIVAL, messages);
        SuitGantryBlockEntity gantry = gantryWith(helper, "mark_3");
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
        use(helper, player);
        follow(helper, tick -> {
            checkEachPieceOnce(helper, "mark_3", gantry, "tick " + tick, player);
            if (tick == 10) {
                for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
                    player.getInventory().setItem(i, new ItemStack(Items.DIRT));
                }
            } else if (tick == 22) {
                check(helper, !gantry.isBusy() && holds(gantry, "mark_3") && gantry.storedEnergy() == FULL, "no room any more: called off");
                check(helper, messages.contains("no_inventory_room"), "with a reason, got " + messages);
                check(helper, player.getItemBySlot(EquipmentSlot.FEET).is(Items.IRON_BOOTS), "the boots stay on");
                player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
                use(helper, player);
                check(helper, gantry.isBusy(), "again");
            } else if (tick == 30) {
                gantry.setStoredEnergy(COST - 1);
            } else if (tick == 44) {
                check(helper, !gantry.isBusy() && holds(gantry, "mark_3") && gantry.storedEnergy() == COST - 1, "too little power: called off");
                gantry.setStoredEnergy(COST);
                wear(player, "mark_6");
                gantry.suit().replaceAll(stack -> ItemStack.EMPTY);
                gantry.suit().set(0, piece("mark_3", 0));
                use(helper, player);
                check(helper, !gantry.isBusy(), "no suit comes off into a platform with a part in it");
                clear(helper);
                helper.succeed();
            }
        }, player);
    }

    /** One way to end it early: what happens at a tick, and to whom. */
    private record Trouble(String name, Consumer<ServerPlayer> happens) {
    }

    private static List<Trouble> troubles(GameTestHelper helper) {
        return List.of(
            new Trouble("steps off", player -> player.setPos(player.position().add(2.0, 0.0, 0.0))),
            new Trouble("walks", player -> player.setLastClientInput(WALKING)),
            new Trouble("jumps", player -> player.setLastClientInput(JUMPING)),
            new Trouble("is hurt", player -> player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 1.0F)),
            new Trouble("dies", player -> player.setHealth(0.0F)),
            new Trouble("becomes a spectator", player -> player.setGameMode(GameType.SPECTATOR)),
            new Trouble("flies", player -> player.getAbilities().flying = true),
            new Trouble("leaves the level", player -> player.setRemoved(Entity.RemovalReason.UNLOADED_WITH_PLAYER)));
    }

    /** Runs each trouble on a new platform, {@code when} ticks after the start. */
    private static void eachTrouble(GameTestHelper helper, boolean puttingOn, int when) {
        List<Trouble> troubles = troubles(helper);
        int length = 40;
        SuitGantryBlockEntity[] gantry = {null};
        ServerPlayer[] player = {null};
        long start = helper.getLevel().getGameTime();
        long[] last = {start - 1};
        helper.onEachTick(() -> {
            long now = helper.getLevel().getGameTime();
            if (now == last[0]) {
                return;
            }
            last[0] = now;
            int run = (int) (now - start) / length;
            int tick = (int) (now - start) % length;
            if (run == troubles.size()) {
                clear(helper);
                helper.succeed();
                return;
            }
            Trouble trouble = troubles.get(run);
            String what = trouble.name() + ", tick " + tick;
            if (tick == 0) {
                clear(helper);
                player[0] = serverPlayer(helper);
                gantry[0] = puttingOn ? gantryWith(helper, "mark_3") : gantry(helper);
                if (!puttingOn) {
                    wear(player[0], "mark_3");
                }
                use(helper, player[0]);
                check(helper, gantry[0].isBusy(), "it begins, " + what);
                return;
            }
            SuitUp.tick(player[0]);
            if (tick == when) {
                check(helper, gantry[0].isBusy(), "still going on, " + what);
                trouble.happens().accept(player[0]);
            }
            checkEachPieceOnce(helper, "mark_3", gantry[0], what, player[0]);
            check(helper, puttingOn ? holds(gantry[0], "mark_3") : wears(player[0], "mark_3"), "the suit stays where it was, " + what);
            if (tick > when + 11) {
                check(helper, !gantry[0].isBusy() && gantry[0].storedEnergy() == FULL, "called off and nothing paid, " + what);
                SuitUpState state = player[0].getExistingDataOrNull(SFAttachments.SUIT_UP);
                check(helper, state == null, "no plates are left hanging, " + what + ", got " + state);
            }
            if (tick == length - 1) {
                Player next = puttingOn ? player(helper) : wear(player(helper), "mark_2");
                use(helper, next);
                check(helper, gantry[0].isBusy(), "the next one can use it, " + what);
            }
        });
    }

    private static void stopsPuttingOnWithoutLoss(GameTestHelper helper) {
        // Two ways are longer than the time to the move: walking needs ten ticks.
        eachTrouble(helper, true, 7);
    }

    private static void stopsTakingOffWithoutLoss(GameTestHelper helper) {
        eachTrouble(helper, false, 25);
    }

    private static void letsGoAfterThePiecesMoved(GameTestHelper helper) {
        SuitGantryBlockEntity gantry = gantryWith(helper, "mark_3");
        ServerPlayer player = serverPlayer(helper);
        use(helper, player);
        follow(helper, tick -> {
            checkEachPieceOnce(helper, "mark_3", gantry, "tick " + tick, player);
            if (tick == 25) {
                player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 1.0F);
                player.setLastClientInput(WALKING);
            } else if (tick == 30) {
                check(helper, gantry.isBusy(), "damage does not matter any more, nor a short step");
            } else if (tick == 37) {
                check(helper, !gantry.isBusy(), "but nobody is held against their will");
                check(helper, wears(player, "mark_3") && SuitUp.isActive(player), "the suit goes on by itself");
                Player other = wear(player(helper), "mark_2");
                use(helper, other);
                check(helper, gantry.isBusy(), "and the platform is free");
            } else if (tick == 89) {
                check(helper, !SuitUp.isSuitedUp(player), "no faster than otherwise");
            } else if (tick == 90) {
                check(helper, SuitUp.isSuitedUp(player), "ready on time");
                clear(helper);
                helper.succeed();
            }
        }, player);
    }

    private static void logoutAndPortal(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel nether = level.getServer().getLevel(Level.NETHER);
        for (boolean puttingOn : new boolean[] {true, false}) {
            clear(helper);
            SuitGantryBlockEntity gantry = puttingOn ? gantryWith(helper, "mark_3") : gantry(helper);
            ServerPlayer player = serverPlayer(helper);
            if (!puttingOn) {
                wear(player, "mark_3");
            }
            level.addNewPlayer(player);
            try {
                use(helper, player);
                check(helper, gantry.isBusy(), "it begins");
                player.teleport(new TeleportTransition(nether, player.position(), Vec3.ZERO, 0.0F, 0.0F, TeleportTransition.DO_NOTHING));
                SuitGantryBlockEntity.serverTick(level, gantry.getBlockPos(), gantry.getBlockState(), gantry);
                SuitUp.tick(player);
                check(helper, !gantry.isBusy(), "called off by a portal, on " + puttingOn);
                checkEachPieceOnce(helper, "mark_3", gantry, "after a portal", player);
                player.teleport(new TeleportTransition(level, top(helper), Vec3.ZERO, 0.0F, 0.0F, TeleportTransition.DO_NOTHING));
                stand(helper, player);
                use(helper, player);
                check(helper, gantry.isBusy(), "and it begins again");
            } finally {
                player.level().removePlayerImmediately(player, Entity.RemovalReason.UNLOADED_WITH_PLAYER);
            }
            SuitGantryBlockEntity.serverTick(level, gantry.getBlockPos(), gantry.getBlockState(), gantry);
            check(helper, !gantry.isBusy(), "called off by a logout, on " + puttingOn);
            checkEachPieceOnce(helper, "mark_3", gantry, "after a logout", player);
        }
        clear(helper);
        helper.succeed();
    }

    private static void servesOneAtATime(GameTestHelper helper) {
        SuitGantryBlockEntity gantry = gantryWith(helper, "mark_3");
        List<String> messages = new ArrayList<>();
        Player first = player(helper);
        ServerPlayer second = serverPlayer(helper, GameType.SURVIVAL, messages);
        Player dressed = wear(player(helper), "mark_2");
        use(helper, first);
        use(helper, second);
        check(helper, messages.equals(List.of("busy")), "the second in the same tick is told to wait, got " + messages);
        ItemStack extra = piece("mark_3", 0);
        second.setItemInHand(InteractionHand.MAIN_HAND, extra);
        follow(helper, tick -> {
            checkEachPieceOnce(helper, "mark_3", gantry, "tick " + tick, first);
            checkEachPieceOnce(helper, "mark_2", gantry, "tick " + tick, dressed);
            if (tick < 90) {
                use(helper, dressed);
                use(helper, second);
                second.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                sneakUse(helper, second);
                second.setItemInHand(InteractionHand.MAIN_HAND, extra);
                check(helper, extra.getCount() == 1 && !wears(second, "mark_3"), "nobody else puts in or takes out, tick " + tick);
                check(helper, wears(dressed, "mark_2") && !SuitUp.isActive(dressed), "or gets undressed, tick " + tick);
            } else if (tick == 91) {
                check(helper, wears(first, "mark_3") && SuitUp.isSuitedUp(first), "the first has the suit");
                use(helper, dressed);
                check(helper, gantry.isBusy(), "then it is the next one's turn");
                clear(helper);
                helper.succeed();
            }
        }, first, second, dressed);
    }

    /** The player's own tick moves the pieces, so the platform has not seen what happened just before it. */
    private static void nothingMovesAfterTheLastMoment(GameTestHelper helper) {
        List<Trouble> last = List.of(
            new Trouble("is left alone", player -> { }),
            new Trouble("steps onto an outer part", player -> player.setPos(player.position().add(1.0, 0.0, 0.0))),
            new Trouble("flies", player -> player.getAbilities().flying = true),
            new Trouble("jumps", player -> player.setLastClientInput(JUMPING)),
            new Trouble("rides", player -> check(helper, player.startRiding(
                helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.PIG, CENTER.above()), true, false), "rides")),
            new Trouble("dies", player -> player.setHealth(0.0F)));
        nextLastMoment(helper, last, 0);
    }

    private static void nextLastMoment(GameTestHelper helper, List<Trouble> troubles, int index) {
        clear(helper);
        if (index == troubles.size()) {
            helper.succeed();
            return;
        }
        Trouble trouble = troubles.get(index);
        SuitGantryBlockEntity gantry = gantry(helper);
        ServerPlayer player = wear(serverPlayer(helper), "mark_6");
        use(helper, player);
        long[] ends = {gantry.motion().endTime()};
        follow(helper, tick -> {
            long now = helper.getLevel().getGameTime();
            if (now == ends[0] - 1) {
                check(helper, SuitUp.isComingOff(player, SuitUpMethod.GANTRY), "one tick left, " + trouble.name());
            } else if (now == ends[0]) {
                // The platform may tick before the tests do, so its session is as it was one tick ago.
                boolean moves = index == 0;
                check(helper, holds(gantry, "mark_6") == moves && wears(player, "mark_6") == !moves, "the suit moves only for one who stays, " + trouble.name());
                checkEachPieceOnce(helper, "mark_6", gantry, trouble.name(), player);
                check(helper, gantry.storedEnergy() == (moves ? FULL - COST : FULL), "paid only when it moves, " + trouble.name());
            } else if (now == ends[0] + 3) {
                check(helper, !gantry.isBusy(), "free again, " + trouble.name());
                Entity vehicle = player.getVehicle();
                player.stopRiding();
                if (vehicle != null) {
                    vehicle.discard();
                }
                nextLastMoment(helper, troubles, index + 1);
            }
        }, () -> {
            if (helper.getLevel().getGameTime() == ends[0]) {
                trouble.happens().accept(player);
            }
        }, player);
    }

    /** Teleported far away, but not so far that the platform is unloaded: nothing ticks it until the player is back. */
    private static void aForgottenSessionIsOver(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SuitGantryBlockEntity gantry = gantryWith(helper, "mark_3");
        ServerPlayer player = serverPlayer(helper);
        ServerPlayer other = serverPlayer(helper);
        use(helper, player);
        follow(helper, tick -> {
            if (tick == 5) {
                level.removeBlockEntity(gantry.getBlockPos()); // Not ticked, but still there and as it was.
            } else if (tick == 40) {
                gantry.clearRemoved();
                level.setBlockEntity(gantry);
                stand(helper, player).setPos(top(helper));
            } else if (tick == 43) {
                check(helper, !gantry.isBusy() && holds(gantry, "mark_3") && !wears(player, "mark_3"), "nobody is dressed by an old click");
                check(helper, gantry.storedEnergy() == FULL, "and nothing is paid");
                use(helper, player);
                check(helper, gantry.isBusy(), "a new click works");
                level.removeBlockEntity(gantry.getBlockPos());
            } else if (tick == 60) {
                gantry.clearRemoved();
                level.setBlockEntity(gantry);
                use(helper, other);
                check(helper, gantry.isBusy(), "it is not kept from the next one either");
            } else if (tick == 81) {
                check(helper, wears(other, "mark_3") && !wears(player, "mark_3"), "who gets the suit");
                clear(helper);
                helper.succeed();
            }
        }, player, other);
    }

    private static void stopsOnlyItsOwnRemoval(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SuitGantryBlockEntity old = gantry(helper);
        ServerPlayer player = wear(serverPlayer(helper), "mark_6");
        use(helper, player);
        follow(helper, tick -> {
            if (tick == 15) {
                check(helper, SuitUp.isComingOff(player, SuitUpMethod.GANTRY), "it comes off");
                level.removeBlockEntity(old.getBlockPos());
                SuitUp.finish(player);
                // A new platform on the same spot; the old one lives on as one that is not ticked does.
                level.setBlockEntity(new SuitGantryBlockEntity(old.getBlockPos(), old.getBlockState()));
                helper.getBlockEntity(CENTER, SuitGantryBlockEntity.class).setStoredEnergy(FULL);
                stand(helper, player);
                use(helper, player);
            } else if (tick == 30) {
                check(helper, SuitUp.isComingOff(player, SuitUpMethod.GANTRY), "it comes off again");
                old.stop();
                check(helper, SuitUp.isComingOff(player, SuitUpMethod.GANTRY), "the old platform has no say in that");
            } else if (tick == 66) {
                check(helper, holds(helper.getBlockEntity(CENTER, SuitGantryBlockEntity.class), "mark_6"), "and the new one finishes");
                clear(helper);
                helper.succeed();
            }
        }, player);
    }

    /** A part disappears without the others being told, between two of the checks the platform makes now and then. */
    private static void aBrokenPlatformMovesNothing(GameTestHelper helper) {
        breakPart(helper);
        SuitGantryBlockEntity broken = gantryWith(helper, "mark_6");
        breakPart(helper);
        ServerPlayer player = serverPlayer(helper);
        use(helper, player);
        check(helper, !broken.isBusy() && parts(helper) == 0, "a use finds out, and it falls apart");
        checkEachPieceOnce(helper, "mark_6", broken, "fallen apart", player);
        clear(helper);

        SuitGantryBlockEntity on = gantryWith(helper, "mark_6");
        use(helper, player);
        SuitGantryBlockEntity[] off = {null};
        ServerPlayer dressed = wear(serverPlayer(helper), "mark_6");
        long[] ends = {0L};
        follow(helper, tick -> {
            if (tick == 9) {
                breakPart(helper);
            } else if (tick == 10) {
                check(helper, !wears(player, "mark_6"), "it does not dress anybody");
                checkEachPieceOnce(helper, "mark_6", on, "going on", player);
                clear(helper);
                off[0] = gantry(helper);
                use(helper, dressed);
                ends[0] = off[0].motion().endTime();
            } else if (helper.getLevel().getGameTime() == ends[0] - 1) {
                check(helper, SuitUp.isComingOff(dressed, SuitUpMethod.GANTRY), "one tick left");
            } else if (helper.getLevel().getGameTime() == ends[0]) {
                check(helper, wears(dressed, "mark_6") && isEmpty(off[0]), "nor undresses anybody");
                clear(helper);
                helper.succeed();
            }
        }, () -> {
            if (helper.getLevel().getGameTime() == ends[0]) {
                breakPart(helper);
            }
        }, player, dressed);
    }

    private static void breakPart(GameTestHelper helper) {
        helper.getLevel().setBlock(helper.absolutePos(CENTER.offset(1, 0, 1)), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    /** A click the way the server gets it. */
    private static InteractionResult click(GameTestHelper helper, ServerPlayer player) {
        BlockPos pos = helper.absolutePos(CENTER);
        return player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    /** In creative the game gives back what a click used up. */
    private static void realClicksInCreative(GameTestHelper helper) {
        SuitGantryBlockEntity gantry = gantry(helper);
        ServerPlayer player = serverPlayer(helper, GameType.CREATIVE, new ArrayList<>());
        for (int i = 0; i < ARMOR.length; i++) {
            player.setItemInHand(InteractionHand.MAIN_HAND, piece("mark_3", i));
            check(helper, click(helper, player).consumesAction(), "the platform takes piece " + i);
            check(helper, player.getMainHandItem().isEmpty(), "it is not in the hand as well, " + i);
            check(helper, count(gantry.suit(), item("mark_3", i)) + carried(player, item("mark_3", i)) == 1, "piece " + i + " once");
        }
        player.setShiftKeyDown(true);
        click(helper, player);
        player.setShiftKeyDown(false);
        check(helper, isEmpty(gantry), "and out again");
        checkEachPieceOnce(helper, "mark_3", gantry, "after real clicks", player);
        clear(helper);
        helper.succeed();
    }

    private static void givesBackPastAnOffhandItem(GameTestHelper helper) {
        SuitGantryBlockEntity gantry = gantryWith(helper, "mark_3");
        ServerPlayer player = serverPlayer(helper);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        player.setShiftKeyDown(true);
        click(helper, player);
        check(helper, isEmpty(gantry) && player.getOffhandItem().is(Items.SHIELD), "a shield is not in the way");
        checkEachPieceOnce(helper, "mark_3", gantry, "with a shield", player);
        clear(helper);
        helper.succeed();
    }

    private static void breaksWhileItWorks(GameTestHelper helper) {
        // Before the pieces move, going on and coming off, and after. A Mark VI moves after 10 ticks, and off after 50.
        nextBreak(helper, List.of(new Break(true, 5), new Break(true, 9), new Break(false, 5), new Break(false, 49), new Break(true, 15)), 0);
    }

    private record Break(boolean on, int at) {
    }

    /** One after the other, on the same spot. */
    private static void nextBreak(GameTestHelper helper, List<Break> cases, int index) {
        clear(helper);
        if (index == cases.size()) {
            helper.succeed();
            return;
        }
        boolean on = cases.get(index).on();
        int at = cases.get(index).at();
        SuitGantryBlockEntity gantry = on ? gantryWith(helper, "mark_6") : gantry(helper);
        Player player = on ? player(helper) : wear(player(helper), "mark_6");
        use(helper, player);
        boolean[] over = {false};
        follow(helper, tick -> {
            if (over[0]) {
                return;
            }
            String what = "on " + on + ", broken at " + at + ", tick " + tick;
            if (tick == at) {
                check(helper, gantry.isBusy(), "it works, " + what);
                helper.getLevel().destroyBlock(helper.absolutePos(CENTER.offset(-1, 0, 1)), true);
                check(helper, count(onGround(helper), SFBlocks.SUIT_GANTRY_ITEM.get()) == 1, "one platform item, " + what);
                boolean onPlayer = !on || at >= 10;
                check(helper, count(onGround(helper), item("mark_6", 0)) == (onPlayer ? 0 : 1) && wears(player, "mark_6") == onPlayer,
                    "whoever owned the suit still does, " + what);
            }
            checkEachPieceOnce(helper, "mark_6", gantry, what, player);
            if (tick == at + 3) {
                check(helper, on || player.getExistingDataOrNull(SFAttachments.SUIT_UP) == null && SuitUp.isSuitedUp(player), "it stays on, " + what);
                over[0] = true;
                nextBreak(helper, cases, index + 1);
            }
        }, player);
    }

    // ------------------------------------------------------------------------------------------------ by hand

    private static void takesPiecesByHand(GameTestHelper helper) {
        SuitGantryBlockEntity gantry = gantry(helper);
        for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            List<String> messages = new ArrayList<>();
            ServerPlayer player = serverPlayer(helper, mode, messages);
            for (int i = 0; i < ARMOR.length; i++) {
                player.setItemInHand(InteractionHand.MAIN_HAND, piece("mark_2", i));
                use(helper, player, CENTER.offset(-1, 0, 1));
                check(helper, player.getMainHandItem().isEmpty() && gantry.suit().get(i).is(item("mark_2", i)), "piece " + i + " goes in, " + mode);
                checkEachPieceOnceSoFar(helper, gantry, player, i);
                if (i < 3) {
                    messages.clear();
                    use(helper, player);
                    check(helper, !gantry.isBusy() && messages.equals(List.of("incomplete")), "not whole yet, got " + messages);
                }
            }
            checkComponents(helper, gantry.suit(), "mark_2", "in the platform");
            messages.clear();
            player.setItemInHand(InteractionHand.MAIN_HAND, piece("mark_2", 0));
            use(helper, player);
            check(helper, !player.getMainHandItem().isEmpty() && messages.equals(List.of("holds_suit")), "no second helmet, got " + messages);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            use(helper, player);
            check(helper, gantry.isBusy(), "four pieces are a suit");
            gantry.stop();
            sneakUse(helper, player);
            check(helper, isEmpty(gantry), "and out again");
            for (int i = 0; i < ARMOR.length; i++) {
                check(helper, carried(player, item("mark_2", i)) == 1, "one of each, " + mode);
            }
            // Another Mark, only when the platform is empty.
            player.setItemInHand(InteractionHand.MAIN_HAND, piece("mark_3", 2));
            use(helper, player);
            messages.clear();
            player.setItemInHand(InteractionHand.MAIN_HAND, piece("mark_6", 0));
            use(helper, player);
            check(helper, !player.getMainHandItem().isEmpty() && messages.equals(List.of("other_mark")), "one Mark at a time, got " + messages);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            sneakUse(helper, player);
        }
        clear(helper);
        helper.succeed();
    }

    private static void checkEachPieceOnceSoFar(GameTestHelper helper, SuitGantryBlockEntity gantry, Player player, int last) {
        for (int i = 0; i <= last; i++) {
            check(helper, count(gantry.suit(), item("mark_2", i)) + carried(player, item("mark_2", i)) == 1, "piece " + i + " once");
        }
    }

    private static void givesTheSuitBackWithoutPower(GameTestHelper helper) {
        SuitGantryBlockEntity gantry = gantryWith(helper, "mark_6");
        gantry.setStoredEnergy(COST - 1);
        List<String> messages = new ArrayList<>();
        ServerPlayer player = serverPlayer(helper, GameType.SURVIVAL, messages);
        use(helper, player);
        check(helper, !gantry.isBusy() && messages.equals(List.of("no_power")), "too little power, got " + messages);
        // Room for one piece only: the rest goes on the ground.
        for (int i = 1; i < Inventory.INVENTORY_SIZE; i++) {
            player.getInventory().setItem(i, new ItemStack(Items.DIRT));
        }
        sneakUse(helper, player);
        check(helper, isEmpty(gantry) && gantry.storedEnergy() == COST - 1, "it is never locked in, and costs nothing");
        check(helper, onGround(helper).size() == 3, "three on the ground, got " + onGround(helper));
        checkEachPieceOnce(helper, "mark_6", gantry, "by hand", player);
        messages.clear();
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        sneakUse(helper, player);
        check(helper, messages.equals(List.of("empty")), "nothing more to get, got " + messages);
        clear(helper);
        helper.succeed();
    }

    private static void refusesOtherSuits(GameTestHelper helper) {
        for (String mark : List.of("mark_1", "mark_5")) {
            SuitGantryBlockEntity gantry = gantry(helper);
            List<String> messages = new ArrayList<>();
            ServerPlayer player = wear(serverPlayer(helper, GameType.SURVIVAL, messages), mark);
            use(helper, player);
            check(helper, !gantry.isBusy() && messages.equals(List.of("wrong_mark")), mark + " is refused, got " + messages);
            ServerPlayer bare = serverPlayer(helper, GameType.SURVIVAL, messages);
            bare.setItemInHand(InteractionHand.MAIN_HAND, piece(mark, 0));
            check(helper, use(helper, bare, CENTER).consumesAction(), "and the click does not put the helmet on instead");
            check(helper, isEmpty(gantry) && !bare.getMainHandItem().isEmpty() && messages.equals(List.of("wrong_mark")), mark + " by hand, got " + messages);
            clear(helper);
        }
        SuitGantryBlockEntity gantry = gantryWith(helper, "mark_3");
        List<String> messages = new ArrayList<>();
        ServerPlayer player = wear(serverPlayer(helper, GameType.SURVIVAL, messages), "mark_2");
        use(helper, player);
        check(helper, !gantry.isBusy() && messages.equals(List.of("holds_suit")), "there is room for one, got " + messages);
        gantry.suit().replaceAll(stack -> ItemStack.EMPTY);
        messages.clear();
        player.setItemSlot(EquipmentSlot.HEAD, piece("mark_2", 0));
        SuitUp.tick(player);
        use(helper, player);
        check(helper, !gantry.isBusy() && messages.equals(List.of("wait")), "a suit that is going on is not ready, got " + messages);
        clear(helper);
        helper.succeed();
    }

    private static void curse(GameTestHelper helper, ItemStack stack) {
        stack.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.BINDING_CURSE), 1);
    }

    private static void bindingCurse(GameTestHelper helper) {
        SuitGantryBlockEntity gantry = gantryWith(helper, "mark_3");
        ServerPlayer player = serverPlayer(helper);
        ItemStack helmet = new ItemStack(Items.IRON_HELMET);
        curse(helper, helmet);
        player.setItemSlot(EquipmentSlot.HEAD, helmet);
        use(helper, player);
        check(helper, !gantry.isBusy() && player.getItemBySlot(EquipmentSlot.HEAD) == helmet, "a cursed helmet stays on, so no suit");
        ServerPlayer bare = serverPlayer(helper);
        use(helper, bare);
        check(helper, gantry.isBusy(), "nothing is in the way");
        ItemStack late = helmet.copy();
        bare.setItemSlot(EquipmentSlot.HEAD, late);
        follow(helper, tick -> {
            if (tick == 22) {
                check(helper, !gantry.isBusy() && holds(gantry, "mark_3") && bare.getItemBySlot(EquipmentSlot.HEAD) == late, "also when it comes late");
                gantry.suit().replaceAll(stack -> ItemStack.EMPTY);
                ServerPlayer cursed = wear(serverPlayer(helper), "mark_3");
                curse(helper, cursed.getItemBySlot(EquipmentSlot.FEET));
                use(helper, cursed);
                check(helper, !gantry.isBusy() && wears(cursed, "mark_3"), "a cursed suit does not come off");
                clear(helper);
                helper.succeed();
            }
        }, bare);
    }

    private static void needsThePlayerOnItAndRoomAbove(GameTestHelper helper) {
        SuitGantryBlockEntity gantry = gantryWith(helper, "mark_3");
        List<String> messages = new ArrayList<>();
        ServerPlayer player = serverPlayer(helper, GameType.SURVIVAL, messages);
        player.setPos(top(helper).add(2.2, -0.375, 0.0));
        use(helper, player);
        check(helper, !gantry.isBusy() && messages.equals(List.of("step_on")), "from beside it, got " + messages);
        stand(helper, player).setOnGround(false);
        use(helper, player);
        check(helper, !gantry.isBusy(), "nor in the air");
        stand(helper, player);
        for (BlockPos blocked : List.of(CENTER.above(3), CENTER.offset(1, 1, -1))) {
            messages.clear();
            helper.setBlock(blocked, Blocks.STONE);
            use(helper, player);
            check(helper, !gantry.isBusy() && messages.equals(List.of("no_room_above")), "blocked at " + blocked + ", got " + messages);
            helper.setBlock(blocked, Blocks.AIR);
        }
        helper.setBlock(CENTER.above(4), Blocks.STONE);
        helper.setBlock(CENTER.offset(1, 1, 1), Blocks.SHORT_GRASS);
        use(helper, player);
        check(helper, gantry.isBusy(), "three free blocks are enough, and grass is no hindrance");
        helper.setBlock(CENTER.above(4), Blocks.AIR);
        clear(helper);
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ the machine

    private static void hoppersGetNothing(GameTestHelper helper) {
        SuitGantryBlockEntity gantry = gantryWith(helper, "mark_3");
        for (BlockPos pos : BlockPos.betweenClosed(CENTER.offset(-1, 0, -1), CENTER.offset(1, 0, 1))) {
            for (Direction side : Direction.values()) {
                check(helper, helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(pos), side) == null, "no way in for pipes, " + pos);
            }
        }
        BlockState floor = helper.getBlockState(CENTER.below());
        helper.setBlock(CENTER.below(), Blocks.HOPPER);
        // Another hopper under a barrel, to see that there was time enough.
        BlockPos control = CENTER.offset(3, 0, 0);
        BlockState controlFloor = helper.getBlockState(control.below());
        BlockState controlAir = helper.getBlockState(control);
        helper.setBlock(control.below(), Blocks.HOPPER);
        helper.setBlock(control, Blocks.BARREL);
        helper.getBlockEntity(control, BarrelBlockEntity.class).setItem(0, new ItemStack(Items.DIRT));
        helper.runAfterDelay(20, () -> {
            check(helper, helper.getBlockEntity(control, BarrelBlockEntity.class).isEmpty(), "a hopper works this fast");
            check(helper, holds(gantry, "mark_3"), "and takes nothing from the platform");
            helper.setBlock(CENTER.below(), floor);
            helper.setBlock(control, controlAir);
            helper.setBlock(control.below(), controlFloor);
            clear(helper);
            helper.succeed();
        });
    }

    private static void everyPartTakesPower(GameTestHelper helper) {
        SuitGantryBlockEntity gantry = gantry(helper);
        gantry.setStoredEnergy(0);
        int expected = 0;
        for (BlockPos pos : BlockPos.betweenClosed(CENTER.offset(-1, 0, -1), CENTER.offset(1, 0, 1))) {
            EnergyHandler energy = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(pos), Direction.DOWN);
            check(helper, energy != null, "no connection at " + pos);
            try (Transaction transaction = Transaction.openRoot()) {
                check(helper, energy.insert(500, transaction) == 500 && energy.extract(500, transaction) == 0, "in, but not out, " + pos);
                transaction.commit();
            }
            expected += 500;
            check(helper, gantry.storedEnergy() == expected, "all into the same buffer, " + pos);
        }
        try (Transaction transaction = Transaction.openRoot()) {
            check(helper, gantry.energy().insert(1_000_000, transaction) == 100_000 - expected, "it holds 100,000 FE");
        }
        clear(helper);
        helper.succeed();
    }

    /** The chunk goes away in the middle: what comes back has the suit exactly when the player does not. */
    private static void savesAndLoadsWhileItWorks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SuitGantryBlockEntity gantry = gantryWith(helper, "mark_3");
        Player player = player(helper);
        use(helper, player);
        SuitGantryBlockEntity[] loaded = {null};
        follow(helper, tick -> {
            if (tick == 15) {
                loaded[0] = reload(helper, gantry);
                check(helper, holds(loaded[0], "mark_3") && !loaded[0].isBusy() && loaded[0].storedEnergy() == FULL, "the suit is in it, and it is free");
                checkComponents(helper, loaded[0].suit(), "mark_3", "on disk");
                check(helper, loaded[0].motion() == null, "nobody is worked on after a restart");
            } else if (tick == 30) {
                SuitGantryBlockEntity.serverTick(level, gantry.getBlockPos(), gantry.getBlockState(), gantry);
                check(helper, holds(loaded[0], "mark_3") && !wears(player, "mark_3"), "the old one does not give the suit to anybody");
                stand(helper, player);
                use(helper, player);
            } else if (tick == 60) {
                loaded[0] = reload(helper, loaded[0]);
                check(helper, isEmpty(loaded[0]) && loaded[0].storedEnergy() == FULL - COST, "moved is moved");
                check(helper, wears(player, "mark_3"), "the player has it");
                SuitUp.finish(player);
                stand(helper, player);
                use(helper, player);
                check(helper, loaded[0].isBusy(), "off again");
            } else if (tick == 100) {
                loaded[0] = reload(helper, loaded[0]);
            } else if (tick == 151) {
                check(helper, isEmpty(loaded[0]) && wears(player, "mark_3") && SuitUp.isSuitedUp(player), "the suit stays on, and is ready");
                clear(helper);
                helper.succeed();
            }
            if (loaded[0] != null && tick < 151) {
                checkEachPieceOnce(helper, "mark_3", loaded[0], "tick " + tick, player);
            }
        }, player);
    }

    private static SuitGantryBlockEntity reload(GameTestHelper helper, SuitGantryBlockEntity gantry) {
        ServerLevel level = helper.getLevel();
        CompoundTag saved = gantry.saveWithFullMetadata(level.registryAccess());
        BlockEntity loaded = BlockEntity.loadStatic(gantry.getBlockPos(), gantry.getBlockState(), saved, level.registryAccess());
        level.removeBlockEntity(gantry.getBlockPos());
        level.setBlockEntity(loaded);
        return (SuitGantryBlockEntity) loaded;
    }

    private static void tellsClientsWhatToDraw(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SuitGantryBlockEntity gantry = gantryWith(helper, "mark_6");
        Player player = player(helper);
        use(helper, player);
        check(helper, gantry.getUpdatePacket() != null, "changes are sent");
        GantryMotion motion = gantry.motion();
        SuitGantryBlockEntity seen = client(helper, gantry);
        check(helper, motion != null && motion.equals(seen.motion()), "arms as on the server, " + motion + " and " + seen.motion());
        check(helper, seen.isHolding(player) && !seen.isHolding(player(helper)), "and who stands in them");
        check(helper, holds(seen, "mark_6"), "with the suit in it");
        gantry.stop();
        check(helper, !client(helper, gantry).isHolding(player) && client(helper, gantry).motion().stopTime() == level.getGameTime(), "and that it stopped");
        clear(helper);
        helper.succeed();
    }

    private static SuitGantryBlockEntity client(GameTestHelper helper, SuitGantryBlockEntity gantry) {
        CompoundTag tag = gantry.getUpdateTag(helper.getLevel().registryAccess());
        SuitGantryBlockEntity seen = new SuitGantryBlockEntity(gantry.getBlockPos(), gantry.getBlockState());
        try (var problems = new net.minecraft.util.ProblemReporter.ScopedCollector(com.mojang.logging.LogUtils.getLogger())) {
            seen.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(problems, helper.getLevel().registryAccess(), tag));
        }
        return seen;
    }

    private static void isMadeInTheFabricator(GameTestHelper helper) {
        helper.setBlock(CENTER, SFBlocks.FABRICATOR.get());
        FabricatorBlockEntity fabricator = helper.getBlockEntity(CENTER, FabricatorBlockEntity.class);
        fabricator.setStoredEnergy(FabricatorBlockEntity.BUFFER_CAPACITY);
        List<ItemStack> parts = List.of(new ItemStack(Items.IRON_INGOT, 16), new ItemStack(Items.COPPER_INGOT, 8), new ItemStack(Items.REDSTONE, 8),
            new ItemStack(SFItems.PALLADIUM_INGOT.get(), 4), new ItemStack(Items.PISTON, 4));
        for (int i = 0; i < parts.size(); i++) {
            fabricator.setItem(i, parts.get(i).copy());
        }
        for (int i = 0; i < 400; i++) {
            fabricator.setStoredEnergy(FabricatorBlockEntity.BUFFER_CAPACITY);
            FabricatorBlockEntity.serverTick(helper.getLevel(), fabricator.getBlockPos(), fabricator.getBlockState(), fabricator);
        }
        int made = 0;
        for (int i = 0; i < fabricator.getContainerSize(); i++) {
            made += fabricator.getItem(i).is(SFBlocks.SUIT_GANTRY_ITEM.get()) ? fabricator.getItem(i).getCount() : 0;
            check(helper, fabricator.getItem(i).isEmpty() || fabricator.getItem(i).is(SFBlocks.SUIT_GANTRY_ITEM.get()), "everything is used, slot " + i);
        }
        check(helper, made == 1, "one platform, got " + made);
        helper.succeed();
    }
}
