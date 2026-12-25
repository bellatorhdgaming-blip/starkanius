package net.starkfusion.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ShulkerBoxSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.starkfusion.StarkFusion;
import net.starkfusion.block.FabricatorBlockEntity;
import net.starkfusion.block.SFBlocks;
import net.starkfusion.component.ArcReactorData;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitBattery;
import net.starkfusion.component.SuitModules;
import net.starkfusion.component.SuitPaint;
import net.starkfusion.item.SFItems;
import net.starkfusion.item.SuitcaseItem;
import net.starkfusion.logic.ReactorTier;
import net.starkfusion.logic.SuitModule;
import net.starkfusion.power.SuitPowerBuffer;
import net.starkfusion.power.SuitUp;
import net.starkfusion.recipe.FabricatingRecipe;
import net.threetag.palladium.power.EntityPowerHandler;
import net.threetag.palladium.power.PowerInstance;
import net.threetag.palladium.power.PowerUtil;
import net.threetag.palladium.power.ability.AbilityInstance;
import net.threetag.palladium.power.ability.enabling.KeyBindEnablingHandler;

/** GameTests for the Mark V suitcase: putting it on, packing it, and that no item is ever lost or doubled on the way. */
@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class SuitcaseGameTests {
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final String[] PIECES = {"helmet", "chestplate", "leggings", "boots"};
    /** Always the same id: Palladium looks up its web profile for every new player id that joins. */
    private static final UUID CLICKER = new UUID(0L, 0x5CL);

    private SuitcaseGameTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(
            StarkFusion.id("suitcase"), new TestEnvironmentDefinition.AllOf(List.of()));
        TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, EMPTY_STRUCTURE, 20, 0, true);
        TestData<Holder<TestEnvironmentDefinition<?>>> slow = new TestData<>(environment, EMPTY_STRUCTURE, 80, 0, true);
        GameTestSupport.add(event, data, "fresh_case_deploys_four_pieces", SuitcaseGameTests::freshCaseDeploysFourPieces);
        GameTestSupport.add(event, data, "case_moves_worn_armor_to_inventory", SuitcaseGameTests::caseMovesWornArmorToInventory);
        GameTestSupport.add(event, data, "case_drops_armor_when_inventory_full", SuitcaseGameTests::caseDropsArmorWhenInventoryFull);
        GameTestSupport.add(event, data, "pack_keeps_battery_and_modules", SuitcaseGameTests::packKeepsBatteryAndModules);
        GameTestSupport.add(event, data, "pack_with_full_inventory_drops_case", SuitcaseGameTests::packWithFullInventoryDropsCase);
        GameTestSupport.add(event, data, "pack_needs_all_four_pieces", SuitcaseGameTests::packNeedsAllFourPieces);
        GameTestSupport.add(event, data, "case_works_from_offhand", SuitcaseGameTests::caseWorksFromOffhand);
        GameTestSupport.add(event, data, "two_uses_in_one_tick_use_one_case", SuitcaseGameTests::twoUsesInOneTickUseOneCase);
        GameTestSupport.add(event, data, "right_click_goes_through_the_game", SuitcaseGameTests::rightClickGoesThroughTheGame);
        GameTestSupport.add(event, data, "binding_curse_refuses_case", SuitcaseGameTests::bindingCurseRefusesCase);
        GameTestSupport.add(event, data, "dead_and_spectators_cannot_use_case", SuitcaseGameTests::deadAndSpectatorsCannotUseCase);
        GameTestSupport.add(event, data, "odd_case_contents_are_kept", SuitcaseGameTests::oddCaseContentsAreKept);
        GameTestSupport.add(event, data, "case_plays_its_own_sound", SuitcaseGameTests::casePlaysItsOwnSound);
        GameTestSupport.add(event, slow, "pack_ability_packs_on_its_key", SuitcaseGameTests::packAbilityPacksOnItsKey);
        GameTestSupport.add(event, data, "case_fits_in_no_container_item", SuitcaseGameTests::caseFitsInNoContainerItem);
        GameTestSupport.add(event, data, "destroyed_case_drops_the_suit", SuitcaseGameTests::destroyedCaseDropsTheSuit);
        GameTestSupport.add(event, data, "offhand_case_keeps_armor_out_of_the_hand", SuitcaseGameTests::offhandCaseKeepsArmorOutOfTheHand);
        GameTestSupport.add(event, data, "deploy_keeps_power_of_the_old_chestplate", SuitcaseGameTests::deployKeepsPowerOfTheOldChestplate);
        GameTestSupport.add(event, data, "case_without_a_suit_says_so", SuitcaseGameTests::caseWithoutASuitSaysSo);
        GameTestSupport.add(event, data, "only_a_new_case_brings_a_reactor", SuitcaseGameTests::onlyANewCaseBringsAReactor);
        GameTestSupport.add(event, data, "refused_drop_keeps_armor_in_the_hand", SuitcaseGameTests::refusedDropKeepsArmorInTheHand);
        GameTestSupport.add(event, data, "crafted_case_mounts_the_reactor_used", SuitcaseGameTests::craftedCaseMountsTheReactorUsed);
        GameTestSupport.add(event, data, "only_the_case_has_a_recipe", SuitcaseGameTests::onlyTheCaseHasARecipe);
    }

    private static void check(GameTestHelper helper, boolean condition, String message) {
        helper.assertTrue(condition, message);
    }

    private static ItemStack piece(GameTestHelper helper, int index) {
        Identifier id = StarkFusion.id("mark_5_" + PIECES[index]);
        check(helper, BuiltInRegistries.ITEM.containsKey(id), id + " is not registered");
        return new ItemStack(BuiltInRegistries.ITEM.getValue(id));
    }

    private static ItemStack suitcase() {
        return new ItemStack(SFItems.MARK_5_CASE.get());
    }

    private static Player player(GameTestHelper helper, GameType mode) {
        Player player = helper.makeMockPlayer(mode);
        mode.updatePlayerAbilities(player.getAbilities());
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 1, 1))));
        return player;
    }

    private static Player holder(GameTestHelper helper, GameType mode, InteractionHand hand) {
        Player player = player(helper, mode);
        player.setItemInHand(hand, suitcase());
        return player;
    }

    private static void wear(Player player, ItemStack... armor) {
        for (int i = 0; i < ARMOR.length; i++) {
            player.setItemSlot(ARMOR[i], armor[i]);
        }
    }

    /** Four pieces that are easy to tell apart, one of them damaged. */
    private static ItemStack[] oldArmor() {
        ItemStack[] armor = {new ItemStack(Items.IRON_HELMET), new ItemStack(Items.ELYTRA), new ItemStack(Items.GOLDEN_LEGGINGS),
            new ItemStack(Items.DIAMOND_BOOTS)};
        armor[3].setDamageValue(17);
        return armor;
    }

    private static void fillInventory(Player player) {
        for (int i = 0; i < 36; i++) {
            if (player.getInventory().getItem(i).isEmpty()) {
                player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
            }
        }
    }

    private static List<ItemEntity> onGround(GameTestHelper helper, Player player) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(2.0));
    }

    /** Everything but dirt that the player carries, wears or has at their feet, with the contents of cases. */
    private static List<ItemStack> belongings(GameTestHelper helper, Player player) {
        List<ItemStack> found = new ArrayList<>();
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            found.add(player.getInventory().getItem(i));
        }
        onGround(helper, player).forEach(entity -> found.add(entity.getItem()));
        for (ItemStack stack : List.copyOf(found)) {
            ItemContainerContents packed = stack.get(DataComponents.CONTAINER);
            if (packed != null) {
                packed.nonEmptyItemCopyStream().forEach(found::add);
            }
        }
        found.removeIf(stack -> stack.isEmpty() || stack.is(Items.DIRT));
        return found;
    }

    /** The player has exactly these stacks, with the same components, in whatever place. */
    private static void checkBelongings(GameTestHelper helper, Player player, String when, List<ItemStack> expected) {
        List<ItemStack> found = belongings(helper, player);
        List<ItemStack> missing = new ArrayList<>(expected);
        for (ItemStack stack : found) {
            for (int i = 0; i < missing.size(); i++) {
                if (ItemStack.matches(stack, missing.get(i))) {
                    missing.remove(i);
                    break;
                }
            }
        }
        check(helper, missing.isEmpty() && found.size() == expected.size(), when + ": expected " + expected + ", found " + found);
    }

    private static List<ItemStack> join(ItemStack[] some, ItemStack... more) {
        List<ItemStack> all = new ArrayList<>();
        for (ItemStack stack : some) {
            all.add(stack.copy());
        }
        for (ItemStack stack : more) {
            all.add(stack.copy());
        }
        return all;
    }

    /** A new suit: the reactor that went into the case is mounted in the chestplate. */
    private static ItemStack[] suit(GameTestHelper helper) {
        ItemStack[] suit = {piece(helper, 0), piece(helper, 1), piece(helper, 2), piece(helper, 3)};
        suit[1].set(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(ReactorTier.T2_PALLADIUM, 0));
        return suit;
    }

    private static void checkWorn(GameTestHelper helper, Player player, ItemStack... expected) {
        for (int i = 0; i < ARMOR.length; i++) {
            ItemStack worn = player.getItemBySlot(ARMOR[i]);
            check(helper, ItemStack.matches(worn, expected[i]), ARMOR[i] + " should hold " + expected[i] + ", got " + worn);
        }
    }

    private static InteractionResult use(GameTestHelper helper, Player player, InteractionHand hand) {
        return player.getItemInHand(hand).use(helper.getLevel(), player, hand);
    }

    private static void freshCaseDeploysFourPieces(GameTestHelper helper) {
        Player player = holder(helper, GameType.SURVIVAL, InteractionHand.MAIN_HAND);
        check(helper, player.getMainHandItem().getMaxStackSize() == 1 && !player.getMainHandItem().has(DataComponents.CONTAINER),
            "a new case is alone in its stack and has nothing packed");
        check(helper, use(helper, player, InteractionHand.MAIN_HAND).consumesAction(), "the case can be used");
        checkWorn(helper, player, suit(helper));
        check(helper, player.getMainHandItem().isEmpty(), "the case is gone");
        checkBelongings(helper, player, "after unfolding", join(suit(helper)));

        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        check(helper, new SuitModules(List.of(SuitModule.REPULSOR, SuitModule.LASER)).equals(chest.get(SFDataComponents.SUIT_MODULES.get()))
            && chest.get(SFDataComponents.MODULE_CAPACITY.get()) == 4, "repulsor and laser in a budget of 4");
        Map<EquipmentSlot, Double> armor = Map.of(EquipmentSlot.HEAD, 2.0, EquipmentSlot.CHEST, 5.0, EquipmentSlot.LEGS, 4.0,
            EquipmentSlot.FEET, 2.0);
        armor.forEach((slot, value) -> {
            double defense = player.getItemBySlot(slot).getAttributeModifiers().compute(Attributes.ARMOR, 0.0, slot);
            check(helper, defense == value, slot + " should have armor " + value + ", got " + defense);
        });
        helper.succeed();
    }

    private static void caseMovesWornArmorToInventory(GameTestHelper helper) {
        for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            Player player = holder(helper, mode, InteractionHand.MAIN_HAND);
            wear(player, oldArmor());
            use(helper, player, InteractionHand.MAIN_HAND);
            checkWorn(helper, player, suit(helper));
            check(helper, onGround(helper, player).isEmpty(), "nothing is dropped while there is room");
            check(helper, player.getMainHandItem().isEmpty(), "the old armor does not land in the hand that just clicked");
            checkBelongings(helper, player, mode + " with old armor", join(oldArmor(), suit(helper)));
        }
        helper.succeed();
    }

    private static void caseDropsArmorWhenInventoryFull(GameTestHelper helper) {
        for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            Player player = holder(helper, mode, InteractionHand.MAIN_HAND);
            wear(player, oldArmor());
            fillInventory(player);
            use(helper, player, InteractionHand.MAIN_HAND);
            checkWorn(helper, player, suit(helper));
            check(helper, onGround(helper, player).size() == 4, mode + ": the old armor is on the ground");
            checkBelongings(helper, player, mode + " with a full inventory", join(oldArmor(), suit(helper)));
            onGround(helper, player).forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    private static ItemStack[] usedSuit(GameTestHelper helper) {
        ItemStack[] suit = suit(helper);
        suit[0].setDamageValue(5);
        suit[1].set(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(ReactorTier.T2_PALLADIUM, 1_234));
        suit[1].set(SFDataComponents.SUIT_BATTERY.get(), new SuitBattery(250_000L, 8_000L));
        suit[1].set(SFDataComponents.SUIT_MODULES.get(), new SuitModules(List.of(SuitModule.ARMOR_PLATING)));
        suit[2].set(SFDataComponents.SUIT_PAINT.get(), new SuitPaint(OptionalInt.of(0x3C44AA), OptionalInt.empty(), OptionalInt.empty()));
        suit[3].enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FEATHER_FALLING), 3);
        return suit;
    }

    private static void packKeepsBatteryAndModules(GameTestHelper helper) {
        Player player = player(helper, GameType.SURVIVAL);
        wear(player, usedSuit(helper));
        // One tick of flight or charging that is not written to the chestplate yet.
        SuitBattery now = new SuitBattery(249_000L, 8_000L);
        SuitPowerBuffer.record(player, now, null);
        ItemStack[] expected = usedSuit(helper);
        expected[1].set(SFDataComponents.SUIT_BATTERY.get(), now);

        check(helper, SuitcaseItem.pack(player), "a full Mark V can be packed");
        checkWorn(helper, player, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY);
        ItemStack packed = player.getMainHandItem();
        check(helper, packed.is(SFItems.MARK_5_CASE.get()), "the case is in the empty hand, got " + packed);
        checkBelongings(helper, player, "packed", join(expected, packed));
        check(helper, !SuitcaseItem.pack(player), "there is nothing left to pack");

        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        ItemStack loaded = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, packed).getOrThrow()).getOrThrow();
        check(helper, ItemStack.matches(packed, loaded), "a packed case survives saving");
        player.setItemInHand(InteractionHand.MAIN_HAND, loaded);
        use(helper, player, InteractionHand.MAIN_HAND);
        checkWorn(helper, player, expected);
        checkBelongings(helper, player, "unfolded again", join(expected));
        helper.succeed();
    }

    private static void packWithFullInventoryDropsCase(GameTestHelper helper) {
        for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            Player player = player(helper, mode);
            wear(player, usedSuit(helper));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            check(helper, SuitcaseItem.pack(player), "packs with something in the hand");
            check(helper, player.getMainHandItem().is(Items.STICK) && onGround(helper, player).isEmpty(), "case in the inventory");

            wear(player, usedSuit(helper));
            fillInventory(player);
            check(helper, SuitcaseItem.pack(player), "packs with a full inventory");
            List<ItemEntity> dropped = onGround(helper, player);
            check(helper, dropped.size() == 1 && dropped.getFirst().getItem().is(SFItems.MARK_5_CASE.get()),
                mode + ": the case is on the ground, got " + dropped);
            ItemStack onGround = dropped.getFirst().getItem().copy();
            dropped.getFirst().discard();
            player.setItemInHand(InteractionHand.MAIN_HAND, onGround);
            use(helper, player, InteractionHand.MAIN_HAND);
            checkWorn(helper, player, usedSuit(helper));
        }
        helper.succeed();
    }

    private static void packNeedsAllFourPieces(GameTestHelper helper) {
        for (int i = 0; i < ARMOR.length; i++) {
            for (ItemStack other : List.of(ItemStack.EMPTY, oldArmor()[i])) {
                Player player = player(helper, GameType.SURVIVAL);
                ItemStack[] worn = suit(helper);
                worn[i] = other;
                wear(player, worn);
                check(helper, !SuitcaseItem.pack(player), "no case without the " + PIECES[i]);
                checkWorn(helper, player, worn);
                check(helper, player.getMainHandItem().isEmpty(), "and none in the hand");
            }
        }
        helper.succeed();
    }

    private static void caseWorksFromOffhand(GameTestHelper helper) {
        Player player = holder(helper, GameType.SURVIVAL, InteractionHand.OFF_HAND);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword.copy());
        wear(player, oldArmor());
        fillInventory(player);
        use(helper, player, InteractionHand.OFF_HAND);
        checkWorn(helper, player, suit(helper));
        check(helper, player.getOffhandItem().isEmpty(), "the case in the offhand is used up");
        checkBelongings(helper, player, "from the offhand", join(oldArmor(), join(suit(helper), sword).toArray(ItemStack[]::new)));
        onGround(helper, player).forEach(ItemEntity::discard);
        helper.succeed();
    }

    private static void twoUsesInOneTickUseOneCase(GameTestHelper helper) {
        for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            Player player = holder(helper, mode, InteractionHand.MAIN_HAND);
            ItemStack held = player.getMainHandItem();
            check(helper, SuitcaseItem.deploy(player, InteractionHand.MAIN_HAND), "the first use works");
            check(helper, held.isEmpty(), mode + ": the stack itself is used up, also for whoever still holds on to it");
            check(helper, !SuitcaseItem.deploy(player, InteractionHand.MAIN_HAND), "the second has no case");
            SFItems.MARK_5_CASE.get().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            checkBelongings(helper, player, mode + " after three uses", join(suit(helper)));

            check(helper, SuitcaseItem.pack(player) && !SuitcaseItem.pack(player), "packs once");
            checkBelongings(helper, player, mode + " after two packs", join(suit(helper), player.getMainHandItem()));

            // A case in each hand: the second suit pushes the first into the inventory.
            player.setItemInHand(InteractionHand.OFF_HAND, suitcase());
            check(helper, SuitcaseItem.deploy(player, InteractionHand.MAIN_HAND)
                && SuitcaseItem.deploy(player, InteractionHand.OFF_HAND), "two cases, two suits");
            checkBelongings(helper, player, mode + " after two cases", join(suit(helper), suit(helper)));
        }
        helper.succeed();
    }

    /** With a channel, because the suit-up asks it whether the client knows its packet. */
    private static Connection connection() {
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        return connection;
    }

    /** The whole way a right click takes on the server, which writes the used stack back to the hand afterwards. */
    private static void rightClickGoesThroughTheGame(GameTestHelper helper) {
        for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            MinecraftServer server = helper.getLevel().getServer();
            CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(CLICKER, "case-clicker"), false);
            ServerPlayer player = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
            new ServerGamePacketListenerImpl(server, connection(), player, cookie) {
                @Override
                public void send(Packet<?> packet) {
                }
            };
            player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 1, 1))));
            player.setGameMode(mode);
            player.setItemInHand(InteractionHand.MAIN_HAND, suitcase());
            wear(player, oldArmor());
            fillInventory(player);
            for (int click = 0; click < 2; click++) {
                player.gameMode.useItem(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
            }
            checkWorn(helper, player, suit(helper));
            checkBelongings(helper, player, mode + " after two clicks", join(oldArmor(), suit(helper)));
            onGround(helper, player).forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    /** Old armor in the selected slot would be put on again by a right click that is held a moment too long. */
    private static void offhandCaseKeepsArmorOutOfTheHand(GameTestHelper helper) {
        for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            for (boolean full : new boolean[] {false, true}) {
                Player player = holder(helper, mode, InteractionHand.OFF_HAND);
                wear(player, oldArmor());
                if (full) {
                    fillInventory(player);
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                }
                use(helper, player, InteractionHand.OFF_HAND);
                checkWorn(helper, player, suit(helper));
                check(helper, player.getMainHandItem().isEmpty(), mode + ": the empty hand stays empty, got " + player.getMainHandItem());
                check(helper, onGround(helper, player).size() == (full ? 4 : 0), "on the ground only when there is no other room");
                checkBelongings(helper, player, mode + " from the offhand", join(oldArmor(), suit(helper)));
                onGround(helper, player).forEach(ItemEntity::discard);
            }
        }
        helper.succeed();
    }

    /** Up to a second of power is not written to the chestplate yet when the case pushes it into the inventory. */
    private static void deployKeepsPowerOfTheOldChestplate(GameTestHelper helper) {
        Player player = holder(helper, GameType.SURVIVAL, InteractionHand.MAIN_HAND);
        ItemStack old = usedSuit(helper)[1];
        player.setItemSlot(EquipmentSlot.CHEST, old.copy());
        SuitBattery now = new SuitBattery(249_000L, 8_000L);
        SuitPowerBuffer.record(player, now, null);
        use(helper, player, InteractionHand.MAIN_HAND);
        old.set(SFDataComponents.SUIT_BATTERY.get(), now);
        checkBelongings(helper, player, "with the last second of power", join(suit(helper), old));
        helper.succeed();
    }

    private static void caseWithoutASuitSaysSo(GameTestHelper helper) {
        List<String> told = new ArrayList<>();
        MinecraftServer server = helper.getLevel().getServer();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(CLICKER, "case-clicker"), false);
        ServerPlayer player = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        new ServerGamePacketListenerImpl(server, connection(), player, cookie) {
            @Override
            public void send(Packet<?> packet, ChannelFutureListener listener) {
                if (packet instanceof ClientboundSystemChatPacket chat && chat.overlay()
                    && chat.content().getContents() instanceof TranslatableContents text) {
                    told.add(text.getKey());
                }
            }
        };
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 1, 1))));
        ItemStack odd = suitcase();
        odd.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND, 3))));
        player.setItemInHand(InteractionHand.MAIN_HAND, odd.copy());
        check(helper, !SuitcaseItem.deploy(player, InteractionHand.MAIN_HAND), "nothing to put on");
        check(helper, told.equals(List.of("item.stark_fusion.mark_5_case.no_suit")), "the player is told, got " + told);
        check(helper, ItemStack.matches(odd, player.getMainHandItem()), "the case is untouched");
        helper.succeed();
    }

    /** Reactors must not come from nowhere: a suit packed without one unfolds without one. */
    private static void onlyANewCaseBringsAReactor(GameTestHelper helper) {
        Player player = holder(helper, GameType.SURVIVAL, InteractionHand.MAIN_HAND);
        use(helper, player, InteractionHand.MAIN_HAND);
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        check(helper, new ArcReactorData(ReactorTier.T2_PALLADIUM, 0).equals(chest.get(SFDataComponents.ARC_REACTOR.get())),
            "a new case has the reactor from its recipe, got " + chest.get(SFDataComponents.ARC_REACTOR.get()));
        chest.remove(SFDataComponents.ARC_REACTOR.get());
        check(helper, SuitcaseItem.pack(player), "packs without a reactor");
        use(helper, player, InteractionHand.MAIN_HAND);
        check(helper, !player.getItemBySlot(EquipmentSlot.CHEST).has(SFDataComponents.ARC_REACTOR.get()), "and gets no new one");
        helper.succeed();
    }

    /** Another mod may refuse a drop; the old helmet is then still somewhere. */
    private static void refusedDropKeepsArmorInTheHand(GameTestHelper helper) {
        Player player = holder(helper, GameType.SURVIVAL, InteractionHand.OFF_HAND);
        ItemStack old = oldArmor()[0];
        player.setItemSlot(EquipmentSlot.HEAD, old.copy());
        fillInventory(player);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        Consumer<ItemTossEvent> refuse = event -> event.setCanceled(event.getPlayer() == player);
        NeoForge.EVENT_BUS.addListener(ItemTossEvent.class, refuse);
        try {
            use(helper, player, InteractionHand.OFF_HAND);
        } finally {
            NeoForge.EVENT_BUS.unregister(refuse);
        }
        checkBelongings(helper, player, "with drops refused", join(suit(helper), old));
        helper.succeed();
    }

    /** The whole way: a half-used reactor into the fabricator, the case out, the suit on, the reactor off again. */
    private static void craftedCaseMountsTheReactorUsed(GameTestHelper helper) {
        ArcReactorData used = new ArcReactorData(ReactorTier.T2_PALLADIUM, 4_321);
        ItemStack reactor = new ItemStack(SFItems.ARC_REACTOR_MK2.get());
        reactor.set(SFDataComponents.ARC_REACTOR.get(), used);
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, SFBlocks.FABRICATOR.get());
        FabricatorBlockEntity fabricator = helper.getBlockEntity(pos, FabricatorBlockEntity.class);
        fabricator.setItem(0, new ItemStack(Items.IRON_INGOT, 8));
        fabricator.setItem(1, new ItemStack(SFItems.PALLADIUM_INGOT.get(), 4));
        fabricator.setItem(2, new ItemStack(Items.LEATHER));
        fabricator.setItem(7, reactor);
        fabricator.setStoredEnergy(FabricatorBlockEntity.BUFFER_CAPACITY);
        for (int i = 0; i < 400; i++) {
            FabricatorBlockEntity.serverTick(helper.getLevel(), helper.absolutePos(pos), fabricator.getBlockState(), fabricator);
        }
        ItemStack made = fabricator.getItem(FabricatorBlockEntity.OUTPUT_SLOT).copy();
        check(helper, made.is(SFItems.MARK_5_CASE.get()) && made.getCount() == 1, "one case, got " + made);
        check(helper, fabricator.getItem(7).isEmpty(), "the reactor is used up");
        // In the crafting grid a reactor lying loose on the case could be taken out, and the case would still bring one.
        check(helper, !made.has(SFDataComponents.ARC_REACTOR.get()), "the reactor is in the suit, not on the case");

        Player player = player(helper, GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, made);
        use(helper, player, InteractionHand.MAIN_HAND);
        ItemStack[] expected = suit(helper);
        expected[1].set(SFDataComponents.ARC_REACTOR.get(), used);
        checkWorn(helper, player, expected);
        checkBelongings(helper, player, "from the fabricator", join(expected));
        helper.succeed();
    }

    private static ItemStack bound(GameTestHelper helper, ItemStack stack) {
        stack.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.BINDING_CURSE), 1);
        return stack;
    }

    private static void bindingCurseRefusesCase(GameTestHelper helper) {
        for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            for (int i = 0; i < ARMOR.length; i++) {
                Player player = holder(helper, mode, InteractionHand.MAIN_HAND);
                ItemStack[] worn = oldArmor();
                worn[i] = bound(helper, worn[i]);
                wear(player, worn);
                check(helper, !use(helper, player, InteractionHand.MAIN_HAND).consumesAction(), "refused with a cursed " + PIECES[i]);
                checkWorn(helper, player, worn);
                checkBelongings(helper, player, "refused", join(worn, suitcase()));

                Player suited = player(helper, mode);
                ItemStack[] suit = suit(helper);
                suit[i] = bound(helper, suit[i]);
                wear(suited, suit);
                check(helper, !SuitcaseItem.pack(suited), "a cursed " + PIECES[i] + " cannot be packed off");
                checkBelongings(helper, suited, "not packed", join(suit));
            }
        }
        helper.succeed();
    }

    private static void deadAndSpectatorsCannotUseCase(GameTestHelper helper) {
        for (GameType mode : List.of(GameType.SURVIVAL, GameType.SPECTATOR)) {
            Player player = holder(helper, mode, InteractionHand.MAIN_HAND);
            wear(player, oldArmor());
            Player suited = player(helper, mode);
            wear(suited, suit(helper));
            if (mode == GameType.SURVIVAL) {
                player.setHealth(0.0F);
                suited.setHealth(0.0F);
            }
            check(helper, !SuitcaseItem.deploy(player, InteractionHand.MAIN_HAND), mode + " cannot put the suit on");
            checkBelongings(helper, player, "unchanged", join(oldArmor(), suitcase()));
            check(helper, !SuitcaseItem.pack(suited), mode + " cannot pack it");
            checkBelongings(helper, suited, "unchanged", join(suit(helper)));
        }
        helper.succeed();
    }

    /** A case filled by a command: what is no armor, or one piece too many, is handed over instead of vanishing. */
    private static void oddCaseContentsAreKept(GameTestHelper helper) {
        Player player = player(helper, GameType.SURVIVAL);
        ItemStack odd = suitcase();
        List<ItemStack> inside = List.of(piece(helper, 0), new ItemStack(Items.DIAMOND, 3), new ItemStack(Items.IRON_HELMET));
        odd.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(inside));
        player.setItemInHand(InteractionHand.MAIN_HAND, odd);
        ItemStack boots = new ItemStack(Items.DIAMOND_BOOTS);
        player.setItemSlot(EquipmentSlot.FEET, boots.copy());
        check(helper, SuitcaseItem.deploy(player, InteractionHand.MAIN_HAND), "there is a helmet to put on");
        check(helper, player.getItemBySlot(EquipmentSlot.FEET).is(Items.DIAMOND_BOOTS), "slots without a new piece keep the old one");
        checkBelongings(helper, player, "odd contents", join(inside.toArray(ItemStack[]::new), boots));

        ItemStack nothing = suitcase();
        nothing.set(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        player.setItemInHand(InteractionHand.MAIN_HAND, nothing);
        check(helper, !SuitcaseItem.deploy(player, InteractionHand.MAIN_HAND) && !player.getMainHandItem().isEmpty(),
            "an emptied case gives no new suit");
        helper.succeed();
    }

    private static List<String> heard(Player player, Runnable body) {
        List<String> heard = new ArrayList<>();
        Consumer<PlayLevelSoundEvent.AtPosition> listener = event -> {
            if (event.getPosition().distanceTo(player.position()) < 2.0 && event.getSound() != null) {
                heard.add(event.getSound().value().location().toString());
            }
        };
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, listener);
        try {
            body.run();
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
        }
        return heard;
    }

    private static void casePlaysItsOwnSound(GameTestHelper helper) {
        Player player = holder(helper, GameType.SURVIVAL, InteractionHand.MAIN_HAND);
        player.baseTick(); // an entity makes no equip sounds before its first tick
        List<String> once = List.of("stark_fusion:suit.case_unfold");
        List<String> unfolding = heard(player, () -> use(helper, player, InteractionHand.MAIN_HAND));
        check(helper, unfolding.equals(once), "one sound for all four pieces, heard " + unfolding);
        GameTestSupport.finishSuitUp(player);
        List<String> packing = heard(player, () -> {
            SuitcaseItem.startPacking(player);
            SuitcaseItem.pack(player);
        });
        check(helper, packing.equals(once), "and one when packing, heard " + packing);
        List<String> refused = heard(player, () -> {
            SuitcaseItem.startPacking(player);
            SuitcaseItem.pack(player);
        });
        check(helper, refused.isEmpty(), "none when nothing happens, heard " + refused);
        helper.succeed();
    }

    private static void packAbilityPacksOnItsKey(GameTestHelper helper) {
        Player player = player(helper, GameType.SURVIVAL);
        for (int i = 0; i < ARMOR.length; i++) {
            ItemStack stack = usedSuit(helper)[i];
            player.setItemSlot(ARMOR[i], stack);
            NeoForge.EVENT_BUS.post(new LivingEquipmentChangeEvent(player, ARMOR[i], ItemStack.EMPTY, stack));
        }
        GameTestSupport.finishSuitUp(player);
        EntityPowerHandler handler = PowerUtil.getPowerHandler(player);
        handler.tick();
        PowerInstance power = handler.getPowerInstance(StarkFusion.id("suit/mark_5"));
        check(helper, power != null, "a full Mark V has its power");
        check(helper, power.getAbilities().keySet().equals(Set.of("pack_suitcase")),
            "no flight and no glide, got " + power.getAbilities().keySet());
        power.tick(false);
        checkWorn(helper, player, usedSuit(helper));
        AbilityInstance<?> pack = power.getAbilities().get("pack_suitcase");
        ((KeyBindEnablingHandler) pack.getAbility().getStateManager().getEnablingHandler()).onKeyPressed(player, pack);
        for (int i = 0; i < 3; i++) {
            power.tick(false);
        }
        checkWorn(helper, player, usedSuit(helper));
        long pressed = helper.getLevel().getGameTime();
        helper.onEachTick(() -> {
            if (helper.getLevel().getGameTime() <= pressed + 45) {
                SuitUp.tick(player);
            }
        });
        helper.runAfterDelay(50, () -> {
            check(helper, player.getMainHandItem().is(SFItems.MARK_5_CASE.get()), "the key packs the suit");
            checkBelongings(helper, player, "packed by key", join(usedSuit(helper), player.getMainHandItem()));
            helper.succeed();
        });
    }

    private static void caseFitsInNoContainerItem(GameTestHelper helper) {
        ItemStack packed = suitcase();
        packed.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(suit(helper))));
        for (ItemStack stack : List.of(suitcase(), packed)) {
            check(helper, !stack.canFitInsideContainerItems(), "not inside container items");
            check(helper, !new ShulkerBoxSlot(new SimpleContainer(1), 0, 0, 0).mayPlace(stack), "not in a shulker box");
            check(helper, !BundleContents.canItemBeInBundle(stack), "not in a bundle");
        }
        helper.succeed();
    }

    private static void destroyedCaseDropsTheSuit(GameTestHelper helper) {
        Player player = player(helper, GameType.SURVIVAL);
        ItemStack packed = suitcase();
        packed.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(usedSuit(helper))));
        ItemEntity entity = new ItemEntity(helper.getLevel(), player.getX(), player.getY(), player.getZ(), packed);
        helper.getLevel().addFreshEntity(entity);
        entity.hurtServer(helper.getLevel(), helper.getLevel().damageSources().lava(), 100.0F);
        check(helper, entity.isRemoved(), "the case burned");
        checkBelongings(helper, player, "after the fire", join(usedSuit(helper)));
        onGround(helper, player).forEach(ItemEntity::discard);
        helper.succeed();
    }

    /** The case as the design has it, no other way to the pieces, and nothing that eats a case or a piece. */
    private static void onlyTheCaseHasARecipe(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        var holder = recipes.byKey(ResourceKey.create(Registries.RECIPE, StarkFusion.id("fabricating/mark_5_case"))).orElse(null);
        check(helper, holder != null && holder.value() instanceof FabricatingRecipe, "recipe fabricating/mark_5_case missing");
        FabricatingRecipe recipe = (FabricatingRecipe) holder.value();
        check(helper, recipe.energy() == 80_000 && recipe.time() == 400 && recipe.keepComponentsFrom().isEmpty(), "80 000 FE, 400 ticks");
        check(helper, ItemStack.matches(recipe.result().create(), suitcase()), "gives a new case");
        List<ItemStack> needed = List.of(new ItemStack(Items.IRON_INGOT, 8), new ItemStack(SFItems.PALLADIUM_INGOT.get(), 4),
            new ItemStack(Items.LEATHER), new ItemStack(SFItems.ARC_REACTOR_MK2.get()));
        check(helper, recipe.ingredients().size() == needed.size(), "four ingredients");
        for (int i = 0; i < needed.size(); i++) {
            check(helper, recipe.ingredients().get(i).ingredient().test(needed.get(i))
                && recipe.ingredients().get(i).count() == needed.get(i).getCount(), "needs " + needed.get(i));
        }

        List<ItemStack> own = join(suit(helper), suitcase());
        for (RecipeHolder<?> other : recipes.getRecipes()) {
            List<Ingredient> ingredients = other.value() instanceof FabricatingRecipe fabricating
                ? fabricating.ingredients().stream().map(sized -> sized.ingredient()).toList()
                : other.value().placementInfo().ingredients();
            for (ItemStack stack : own) {
                check(helper, ingredients.stream().noneMatch(ingredient -> ingredient.test(stack)), other.id() + " uses up " + stack);
            }
            if (other.value() instanceof FabricatingRecipe fabricating) {
                Item made = fabricating.result().create().getItem();
                check(helper, join(suit(helper)).stream().noneMatch(stack -> stack.is(made)), other.id() + " makes a loose piece");
            }
        }
        helper.succeed();
    }
}
