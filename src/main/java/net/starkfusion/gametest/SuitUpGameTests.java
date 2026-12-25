package net.starkfusion.gametest;

import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentSync;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.starkfusion.StarkFusion;
import net.starkfusion.attachment.SFAttachments;
import net.starkfusion.attachment.SuitUpState;
import net.starkfusion.component.ArcReactorData;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitBattery;
import net.starkfusion.component.SuitModules;
import net.starkfusion.item.SFItems;
import net.starkfusion.item.SuitcaseItem;
import net.starkfusion.logic.ReactorTier;
import net.starkfusion.logic.SuitModule;
import net.starkfusion.logic.SuitUpMethod;
import net.starkfusion.power.SuitStyles;
import net.starkfusion.power.SuitUp;
import net.threetag.palladium.component.PalladiumDataComponents;
import net.threetag.palladium.logic.condition.Condition;
import net.threetag.palladium.logic.context.DataContext;
import net.threetag.palladium.logic.molang.EntityContext;
import net.threetag.palladium.logic.molang.MoLangQueryRegistry;
import net.threetag.palladium.power.EntityPowerHandler;
import net.threetag.palladium.power.PowerInstance;
import net.threetag.palladium.power.PowerUtil;
import net.threetag.palladium.power.ability.AbilityInstance;
import net.threetag.palladium.power.ability.enabling.KeyBindEnablingHandler;
import net.threetag.palladium.util.molang.ModifyFloatFunction;

/** GameTests for suits going on and coming off: how long it takes, what waits for it, and what ends it early. */
@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class SuitUpGameTests {
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final String[] PIECES = {"helmet", "chestplate", "leggings", "boots"};
    /** Always the same id: Palladium looks up its web profile for every new player id that joins. */
    private static final UUID FRIEND = new UUID(0L, 0x5DL);
    /** What a suit may do while it goes on: carry its own weight and its armor plates. */
    private static final Set<String> PASSIVE = Set.of("heavy_suit", "armor_plating");

    private SuitUpGameTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(
            StarkFusion.id("suit_up"), new TestEnvironmentDefinition.AllOf(List.of()));
        TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, EMPTY_STRUCTURE, 150, 0, true);
        GameTestSupport.add(event, data, "case_takes_50_ticks_to_unfold", SuitUpGameTests::caseTakes50TicksToUnfold);
        GameTestSupport.add(event, data, "suit_by_hand_takes_longer", SuitUpGameTests::suitByHandTakesLonger);
        GameTestSupport.add(event, data, "only_a_full_mark_starts_a_suit_up", SuitUpGameTests::onlyAFullMarkStartsASuitUp);
        GameTestSupport.add(event, data, "abilities_wait_for_the_suit_up", SuitUpGameTests::abilitiesWaitForTheSuitUp);
        GameTestSupport.add(event, data, "another_piece_starts_over", SuitUpGameTests::anotherPieceStartsOver);
        GameTestSupport.add(event, data, "damage_and_power_do_not_start_over", SuitUpGameTests::damageAndPowerDoNotStartOver);
        GameTestSupport.add(event, data, "taking_a_piece_off_ends_the_suit_up", SuitUpGameTests::takingAPieceOffEndsTheSuitUp);
        GameTestSupport.add(event, data, "packing_moves_the_suit_at_the_end", SuitUpGameTests::packingMovesTheSuitAtTheEnd);
        GameTestSupport.add(event, data, "packing_stops_when_a_piece_changes", SuitUpGameTests::packingStopsWhenAPieceChanges);
        GameTestSupport.add(event, data, "packing_stops_at_death", SuitUpGameTests::packingStopsAtDeath);
        GameTestSupport.add(event, data, "packing_needs_a_ready_suit", SuitUpGameTests::packingNeedsAReadySuit);
        GameTestSupport.add(event, data, "suit_is_ready_after_login_and_respawn", SuitUpGameTests::suitIsReadyAfterLoginAndRespawn);
        GameTestSupport.add(event, data, "suit_up_query_follows_the_time", SuitUpGameTests::suitUpQueryFollowsTheTime);
        GameTestSupport.add(event, data, "every_group_clacks_into_place", SuitUpGameTests::everyGroupClacksIntoPlace);
        GameTestSupport.add(event, data, "suit_up_state_survives_the_network", SuitUpGameTests::suitUpStateSurvivesTheNetwork);
    }

    private static void check(GameTestHelper helper, boolean condition, String message) {
        helper.assertTrue(condition, message);
    }

    private static ItemStack piece(String mark, int index) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(StarkFusion.id(mark + "_" + PIECES[index])));
    }

    private static Player player(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 1, 1))));
        return player;
    }

    private static void equip(Player player, int index, ItemStack stack) {
        ItemStack before = player.getItemBySlot(ARMOR[index]);
        player.setItemSlot(ARMOR[index], stack);
        NeoForge.EVENT_BUS.post(new LivingEquipmentChangeEvent(player, ARMOR[index], before, stack));
    }

    private static Player wearer(GameTestHelper helper, String mark) {
        Player player = player(helper);
        for (int i = 0; i < ARMOR.length; i++) {
            ItemStack stack = piece(mark, i);
            if (ARMOR[i] == EquipmentSlot.CHEST) {
                stack.set(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(ReactorTier.T2_PALLADIUM, 0));
                stack.set(SFDataComponents.SUIT_BATTERY.get(), new SuitBattery(200_000L, 0L));
            }
            equip(player, i, stack);
        }
        return player;
    }

    private static Player unfolding(GameTestHelper helper) {
        Player player = player(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SFItems.MARK_5_CASE.get()));
        check(helper, SuitcaseItem.deploy(player, InteractionHand.MAIN_HAND), "the case unfolds");
        return player;
    }

    private static SuitUpState state(Player player) {
        return player.getExistingDataOrNull(SFAttachments.SUIT_UP);
    }

    /** Ticks the suit-up of a player who is not in the level, and tells {@code after} how many ticks have gone by. */
    private static void follow(GameTestHelper helper, Player player, IntConsumer after) {
        long start = helper.getLevel().getGameTime();
        SuitUp.tick(player);
        after.accept(0);
        long[] last = {start};
        helper.onEachTick(() -> {
            long now = helper.getLevel().getGameTime();
            if (now > last[0]) {
                last[0] = now;
                SuitUp.tick(player);
                after.accept((int) (now - start));
            }
        });
    }

    /** The suit is busy for exactly {@code ticks} ticks from now, then ready for good. */
    private static void checkBusyFor(GameTestHelper helper, Player player, String what, int ticks, Runnable done) {
        follow(helper, player, tick -> {
            boolean busy = tick < ticks;
            check(helper, SuitUp.isActive(player) == busy && SuitUp.isSuitedUp(player) != busy,
                what + " should be " + (busy ? "going on" : "ready") + " after " + tick + " ticks");
            check(helper, (state(player) != null) == busy, "the state goes away when it is done, tick " + tick);
            if (tick == ticks + 5) {
                done.run();
            }
        });
    }

    private static Runnable countdown(GameTestHelper helper, int parts) {
        int[] left = {parts};
        return () -> {
            if (--left[0] == 0) {
                helper.succeed();
            }
        };
    }

    private static void caseTakes50TicksToUnfold(GameTestHelper helper) {
        Player player = unfolding(helper);
        SuitUpState state = state(player);
        check(helper, state != null && state.method() == SuitUpMethod.SUITCASE && state.puttingOn() && state.duration() == 50
            && state.startTime() == helper.getLevel().getGameTime(), "starts at once, got " + state);
        check(helper, player.getArmorValue() >= 0 && player.getItemBySlot(EquipmentSlot.CHEST).is(piece("mark_5", 1).getItem()),
            "the pieces are on from the start, so the armor counts");
        checkBusyFor(helper, player, "Mark V", 50, helper::succeed);
    }

    private static void suitByHandTakesLonger(GameTestHelper helper) {
        List<String> marks = SuitStyles.MARKS.stream().toList();
        Runnable done = countdown(helper, marks.size());
        for (String mark : marks) {
            Player player = wearer(helper, mark);
            check(helper, !SuitUp.isSuitedUp(player), mark + " is not ready before the server has seen it");
            checkBusyFor(helper, player, mark, mark.equals("mark_1") ? 120 : 60, done);
        }
        // Help with a Mark I has to stand close, and be there when it starts.
        Player helped = wearer(helper, "mark_1");
        Player far = wearer(helper, "mark_1");
        far.setPos(helped.position().add(0.0, 5.0, 0.0));
        withFriend(helper, helped.position().add(2.0, 0.0, 0.0), () -> {
            SuitUp.tick(helped);
            SuitUp.tick(far);
        });
        check(helper, state(helped).duration() == 60, "a friend halves the time, got " + state(helped));
        check(helper, state(far).duration() == 120, "but not from afar, got " + state(far));
    }

    private static void withFriend(GameTestHelper helper, Vec3 pos, Runnable body) {
        MinecraftServer server = helper.getLevel().getServer();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(FRIEND, "suit-friend"), false);
        ServerPlayer friend = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        friend.setPos(pos);
        new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), friend, cookie) {
            @Override
            public void send(Packet<?> packet) {
            }
        };
        helper.getLevel().addNewPlayer(friend);
        try {
            body.run();
        } finally {
            helper.getLevel().removePlayerImmediately(friend, Entity.RemovalReason.DISCARDED);
        }
    }

    private static void onlyAFullMarkStartsASuitUp(GameTestHelper helper) {
        Player player = player(helper);
        for (int i = 0; i < ARMOR.length; i++) {
            SuitUp.tick(player);
            check(helper, state(player) == null && !SuitUp.isSuitedUp(player), "nothing starts with " + i + " pieces");
            check(helper, SuitUp.progress(player, 0.0F, 0.3F, 0.0F, false) == 1.0F, "and what is on is shown in place");
            equip(player, i, piece("mark_3", i));
        }
        SuitUp.tick(player);
        check(helper, SuitUp.isActive(player), "the fourth piece starts it");
        Player mixed = wearer(helper, "mark_3");
        equip(mixed, 3, piece("mark_6", 3));
        SuitUp.tick(mixed);
        check(helper, state(mixed) == null && !SuitUp.start(mixed, SuitUpMethod.MANUAL), "boots of another Mark make no suit");
        helper.succeed();
    }

    private static PowerInstance power(GameTestHelper helper, Player player, String name) {
        EntityPowerHandler handler = PowerUtil.getPowerHandler(player);
        handler.tick();
        PowerInstance power = handler.getPowerInstance(StarkFusion.id("suit/" + name));
        check(helper, power != null, "suit/" + name + " is granted at once");
        return power;
    }

    private static void press(Player player, AbilityInstance<?> ability) {
        if (ability.getAbility().getStateManager().getEnablingHandler() instanceof KeyBindEnablingHandler keys) {
            keys.onKeyPressed(player, ability);
        }
    }

    /** Every ability of every Mark, with every module in: only the passive ones work before the last plate is locked. */
    private static void abilitiesWaitForTheSuitUp(GameTestHelper helper) {
        for (String mark : SuitStyles.MARKS) {
            Player player = wearer(helper, mark);
            player.getItemBySlot(EquipmentSlot.CHEST).set(SFDataComponents.SUIT_MODULES.get(), new SuitModules(List.of(SuitModule.values())));
            for (boolean ready : new boolean[] {false, true}) {
                if (ready) {
                    GameTestSupport.finishSuitUp(player);
                }
                for (String name : List.of(mark, "modules")) {
                    PowerInstance power = power(helper, player, name);
                    power.tick(false);
                    for (var entry : power.getAbilities().entrySet()) {
                        AbilityInstance<?> ability = entry.getValue();
                        boolean byItself = ability.getAbility().getStateManager().getEnablingHandler() instanceof KeyBindEnablingHandler
                            || entry.getKey().equals("flight");
                        if (byItself) {
                            check(helper, ability.isUnlocked() == ready, mark + " " + entry.getKey() + " unlocked should be " + ready);
                        }
                    }
                    if (!ready) {
                        power.getAbilities().values().forEach(ability -> press(player, ability));
                        for (int i = 0; i < 3; i++) {
                            power.tick(false);
                            power.getAbilities().forEach((key, ability) -> check(helper, !ability.isEnabled() || PASSIVE.contains(key),
                                mark + " " + key + " went off during the suit-up"));
                        }
                    }
                }
                check(helper, power(helper, player, "modules").getAbilities().get("armor_plating").isEnabled(),
                    "the armor plating protects all the time");
                Condition condition = Condition.CODEC.parse(helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE),
                    com.google.gson.JsonParser.parseString("{\"type\": \"stark_fusion:suited_up\"}")).getOrThrow();
                check(helper, condition.test(DataContext.forEntity(player)) == ready, "stark_fusion:suited_up should be " + ready);
            }
        }
        helper.succeed();
    }

    private static void anotherPieceStartsOver(GameTestHelper helper) {
        Player player = wearer(helper, "mark_3");
        int[] operation = new int[1];
        follow(helper, player, tick -> {
            if (tick == 0) {
                operation[0] = state(player).operation();
            } else if (tick == 30) {
                player.setItemSlot(EquipmentSlot.HEAD, piece("mark_3", 0));
                check(helper, !SuitUp.isSuitedUp(player), "not ready with a helmet nobody has seen");
            } else if (tick == 31) {
                check(helper, state(player).operation() != operation[0]
                    && state(player).startTime() == helper.getLevel().getGameTime(), "the new helmet starts a new suit-up");
            } else if (tick == 89) {
                check(helper, SuitUp.isActive(player), "still going on");
            } else if (tick == 92) {
                check(helper, SuitUp.isSuitedUp(player), "ready 60 ticks after the change");
                player.setItemSlot(EquipmentSlot.FEET, piece("mark_3", 3));
                check(helper, !SuitUp.isSuitedUp(player), "also a ready suit is not ready with other boots");
                SuitUp.tick(player);
                check(helper, SuitUp.isActive(player), "and goes through it again");
                helper.succeed();
            }
        });
    }

    private static void damageAndPowerDoNotStartOver(GameTestHelper helper) {
        Player player = wearer(helper, "mark_3");
        checkBusyFor(helper, player, "Mark III", 60, helper::succeed);
        helper.onEachTick(() -> {
            ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
            helmet.setDamageValue(helmet.getDamageValue() + 1);
            ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
            long stored = chest.get(SFDataComponents.SUIT_BATTERY.get()).stored();
            chest.set(SFDataComponents.SUIT_BATTERY.get(), new SuitBattery(stored - 100L, 0L));
            boolean open = helmet.getDamageValue() % 20 < 10;
            helmet.get(PalladiumDataComponents.Items.OPENABLE.get()).setOpened(player, helmet, open);
        });
    }

    private static void takingAPieceOffEndsTheSuitUp(GameTestHelper helper) {
        Player player = unfolding(helper);
        follow(helper, player, tick -> {
            if (tick == 20) {
                player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
            } else if (tick == 21) {
                check(helper, state(player) == null && !SuitUp.isSuitedUp(player), "over at once, and no suit");
                check(helper, SuitUp.progress(player, 0.9F, 1.0F, 0.0F, false) == 1.0F, "no plate is left halfway");
                helper.succeed();
            }
        });
    }

    private static boolean wearsMarkFive(Player player) {
        for (int i = 0; i < ARMOR.length; i++) {
            if (!player.getItemBySlot(ARMOR[i]).is(piece("mark_5", i).getItem())) {
                return false;
            }
        }
        return true;
    }

    private static Player readyMarkFive(GameTestHelper helper) {
        Player player = wearer(helper, "mark_5");
        GameTestSupport.finishSuitUp(player);
        return player;
    }

    private static void packingMovesTheSuitAtTheEnd(GameTestHelper helper) {
        Player player = readyMarkFive(helper);
        check(helper, SuitcaseItem.startPacking(player), "a ready Mark V can be packed");
        check(helper, !state(player).puttingOn() && state(player).duration() == 40, "comes off in 40 ticks, got " + state(player));
        check(helper, !SuitcaseItem.startPacking(player), "a second press changes nothing");
        follow(helper, player, tick -> {
            check(helper, wearsMarkFive(player) == tick < 40, "the pieces move after 40 ticks, tick " + tick);
            check(helper, player.getMainHandItem().is(SFItems.MARK_5_CASE.get()) == tick >= 40, "into the case, tick " + tick);
            check(helper, !SuitUp.isSuitedUp(player), "weapons are off all the way, tick " + tick);
            if (tick == 40 || tick == 41) {
                check(helper, SuitUp.progress(player, 0.0F, 0.3F, 0.0F, false) == 0.0F,
                    "hidden until everyone has been told that the pieces are gone");
            } else if (tick == 45) {
                check(helper, state(player) == null, "and then nothing is left of it");
                helper.succeed();
            }
        });
    }

    private static void packingStopsWhenAPieceChanges(GameTestHelper helper) {
        Runnable done = countdown(helper, 2);
        for (ItemStack other : List.of(ItemStack.EMPTY, piece("mark_5", 0))) {
            Player player = readyMarkFive(helper);
            SuitcaseItem.startPacking(player);
            follow(helper, player, tick -> {
                if (tick == 20) {
                    player.setItemSlot(EquipmentSlot.HEAD, other);
                } else if (tick == 21) {
                    check(helper, state(player) == null || state(player).puttingOn(), "packing is over with " + other);
                    check(helper, (state(player) != null) == !other.isEmpty(), "only a full suit begins to go on again");
                } else if (tick == 60) {
                    check(helper, player.getMainHandItem().isEmpty(), "no case came out of it");
                    check(helper, player.getItemBySlot(EquipmentSlot.HEAD) == other
                        && player.getItemBySlot(EquipmentSlot.CHEST).is(piece("mark_5", 1).getItem()), "and the pieces stay where they are");
                    done.run();
                }
            });
        }
    }

    private static void packingStopsAtDeath(GameTestHelper helper) {
        Player player = readyMarkFive(helper);
        SuitcaseItem.startPacking(player);
        follow(helper, player, tick -> {
            if (tick == 38) {
                player.setHealth(0.0F);
            } else if (tick == 39) {
                check(helper, state(player) == null, "over at death");
            } else if (tick == 45) {
                check(helper, wearsMarkFive(player) && player.getMainHandItem().isEmpty(), "what is worn follows the rules of death");
                helper.succeed();
            }
        });
    }

    private static void packingNeedsAReadySuit(GameTestHelper helper) {
        Player player = unfolding(helper);
        SuitUpState before = state(player);
        check(helper, !SuitcaseItem.startPacking(player) && state(player) == before, "not while it unfolds");
        Player other = wearer(helper, "mark_3");
        GameTestSupport.finishSuitUp(other);
        check(helper, !SuitcaseItem.startPacking(other) && state(other) == null, "a Mark III has no case");
        Player cursed = readyMarkFive(helper);
        cursed.getItemBySlot(EquipmentSlot.LEGS).enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
            .getOrThrow(Enchantments.BINDING_CURSE), 1);
        check(helper, !SuitcaseItem.startPacking(cursed) && state(cursed) == null, "a cursed piece refuses before it starts to move");
        helper.succeed();
    }

    private static void suitIsReadyAfterLoginAndRespawn(GameTestHelper helper) {
        for (int i = 0; i < 2; i++) {
            Player player = wearer(helper, "mark_1");
            NeoForge.EVENT_BUS.post(i == 0 ? new PlayerEvent.PlayerLoggedInEvent(player) : new PlayerEvent.PlayerRespawnEvent(player, false));
            SuitUp.tick(player);
            check(helper, SuitUp.isSuitedUp(player) && state(player) == null, "ready at once, " + (i == 0 ? "login" : "respawn"));
        }
        helper.succeed();
    }

    private static void suitUpQueryFollowsTheTime(GameTestHelper helper) {
        Player player = unfolding(helper);
        EntityContext context = () -> player;
        // The way Palladium compiles the overrides of a render layer.
        ModifyFloatFunction whole = MoLangQueryRegistry.compile(MoLangQueryRegistry.create(context),
            "this + 10 * stark_fusion.suit_up(0, 1)", ModifyFloatFunction.class);
        ModifyFloatFunction late = MoLangQueryRegistry.compile(MoLangQueryRegistry.create(context),
            "stark_fusion.suit_up(0.5, 1)", ModifyFloatFunction.class);
        ModifyFloatFunction snowball = MoLangQueryRegistry.compile(MoLangQueryRegistry.create(
            (EntityContext) () -> helper.spawn(EntityType.SNOWBALL, 0, 1, 0)), "stark_fusion.suit_up(0, 1)", ModifyFloatFunction.class);
        check(helper, snowball.modify(0.0F) == 1.0F, "nothing to put on");
        follow(helper, player, tick -> {
            if (tick == 0) {
                near(helper, whole, 2.0F, "at the start");
                near(helper, late, 0.0F, "before its turn");
            } else if (tick == 25) {
                near(helper, whole, 9.5F, "halfway");
                near(helper, late, 0.0F, "when its turn comes");
            } else if (tick == 51) {
                near(helper, whole, 12.0F, "when it is done");
                near(helper, late, 1.0F, "when it is done");
                GameTestSupport.finishSuitUp(player);
                SuitcaseItem.startPacking(player);
                near(helper, late, 1.0F, "when it begins to come off");
            } else if (tick == 61) {
                near(helper, late, 0.75F, "a quarter off");
            } else if (tick == 80) {
                near(helper, late, 0.0F, "the last on is the first off");
                helper.succeed();
            }
        });
    }

    private static void near(GameTestHelper helper, ModifyFloatFunction query, float expected, String when) {
        float actual = query.modify(2.0F);
        check(helper, Math.abs(actual - expected) < 1.0E-4F, when + " should be " + expected + ", got " + actual);
    }

    private static void everyGroupClacksIntoPlace(GameTestHelper helper) {
        List<String> heard = new ArrayList<>();
        Player player = player(helper);
        Consumer<PlayLevelSoundEvent.AtPosition> listener = event -> {
            if (event.getPosition().distanceTo(player.position()) < 0.5 && event.getSound() != null) {
                heard.add(event.getSound().value().location().getPath());
            }
        };
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, listener);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SFItems.MARK_5_CASE.get()));
        SuitcaseItem.deploy(player, InteractionHand.MAIN_HAND);
        List<String> all = List.of("suit.case_unfold", "suit.attach", "suit.attach", "suit.attach", "suit.attach", "suit.attach", "suit.attach");
        int[] atChest = new int[1];
        follow(helper, player, tick -> {
            if (tick == 14) {
                atChest[0] = heard.size();
            } else if (tick == 15) {
                check(helper, atChest[0] == 1 && heard.size() == 2, "the first clack is the chest, after 15 ticks, heard " + heard);
            } else if (tick == 51) {
                check(helper, heard.equals(all), "the case and six groups, heard " + heard);
                heard.clear();
                SuitcaseItem.startPacking(player);
            } else if (tick == 95) {
                NeoForge.EVENT_BUS.unregister(listener);
                check(helper, heard.equals(all), "and the same on the way back, heard " + heard);
                helper.succeed();
            }
        });
    }

    private static void suitUpStateSurvivesTheNetwork(GameTestHelper helper) {
        for (SuitUpMethod method : SuitUpMethod.values()) {
            SuitUpState sent = new SuitUpState(7, method, 123_456_789_012L, 40, method == SuitUpMethod.MANUAL);
            var buffer = Unpooled.buffer();
            SuitUpState.STREAM_CODEC.encode(buffer, sent);
            check(helper, sent.equals(SuitUpState.STREAM_CODEC.decode(buffer)) && !buffer.isReadable(), "read back as sent, " + sent);
        }
        check(helper, AttachmentSync.SYNCED_ATTACHMENT_TYPES.containsValue(SFAttachments.SUIT_UP.get()), "other players see it too");
        helper.succeed();
    }
}
