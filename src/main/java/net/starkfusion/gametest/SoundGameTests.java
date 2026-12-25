package net.starkfusion.gametest;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.starkfusion.SFSounds;
import net.starkfusion.StarkFusion;
import net.starkfusion.block.FabricatorBlockEntity;
import net.starkfusion.block.SFBlocks;
import net.starkfusion.block.StarkGeneratorBlockEntity;
import net.starkfusion.block.SuitWorkbenchBlockEntity;
import net.starkfusion.block.SuitWorkbenchMenu;
import net.starkfusion.component.ArcReactorData;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitBattery;
import net.starkfusion.component.SuitModules;
import net.starkfusion.item.SFItems;
import net.starkfusion.logic.JarvisAlert;
import net.starkfusion.logic.ReactorTier;
import net.starkfusion.logic.RunningLatch;
import net.starkfusion.logic.SoundNames;
import net.starkfusion.logic.SuitModule;
import net.starkfusion.power.ReactorResolver;
import net.starkfusion.power.SuitSounds;
import net.threetag.palladium.entity.flight.FlightType;
import net.threetag.palladium.item.Openable;
import net.threetag.palladium.component.PalladiumDataComponents;
import net.threetag.palladium.power.EntityPowerHandler;
import net.threetag.palladium.power.PowerInstance;
import net.threetag.palladium.power.PowerUtil;
import net.threetag.palladium.power.ability.AbilityInstance;
import net.threetag.palladium.power.ability.FlightAbility;
import net.threetag.palladium.power.ability.PlaySoundAbility;
import net.threetag.palladium.power.ability.enabling.KeyBindEnablingHandler;
import net.threetag.palladium.registry.PalladiumRegistryKeys;

/** GameTests for the sounds the server decides on: which sound, when, in which category, and when a loop must end. */
@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class SoundGameTests {
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");
    private static final BlockPos MACHINE = new BlockPos(1, 1, 1);
    /** Always the same id: Palladium looks up its web profile for every new player id that joins. */
    private static final UUID LISTENER = new UUID(0L, 0x5FL);
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final String[] PIECES = {"helmet", "chestplate", "leggings", "boots"};

    private SoundGameTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(
            StarkFusion.id("sounds"), new TestEnvironmentDefinition.AllOf(List.of()));
        TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, EMPTY_STRUCTURE, 20, 0, true);
        GameTestSupport.add(event, data, "sounds_are_registered", SoundGameTests::soundsAreRegistered);
        GameTestSupport.add(event, data, "generator_sounds_follow_burning", SoundGameTests::generatorSoundsFollowBurning);
        GameTestSupport.add(event, data, "generator_sound_survives_reload", SoundGameTests::generatorSoundSurvivesReload);
        GameTestSupport.add(event, data, "fabricator_sounds_follow_work", SoundGameTests::fabricatorSoundsFollowWork);
        GameTestSupport.add(event, data, "fabricator_without_power_is_silent", SoundGameTests::fabricatorWithoutPowerIsSilent);
        GameTestSupport.add(event, data, "installing_a_module_clicks", SoundGameTests::installingAModuleClicks);
        GameTestSupport.add(event, data, "weapon_sounds_need_power_and_cooldown", SoundGameTests::weaponSoundsNeedPowerAndCooldown);
        GameTestSupport.add(event, data, "reroute_everything_sounds_like_the_unibeam", SoundGameTests::rerouteSoundsLikeTheUnibeam);
        GameTestSupport.add(event, data, "weapon_loops_follow_their_weapon", SoundGameTests::weaponLoopsFollowTheirWeapon);
        GameTestSupport.add(event, data, "suit_loops_can_be_silenced", SoundGameTests::suitLoopsCanBeSilenced);
        GameTestSupport.add(event, data, "suit_flight_has_sounds_and_keeps_its_speed", SoundGameTests::suitFlightHasSounds);
        GameTestSupport.add(event, data, "helmet_plays_its_own_sounds", SoundGameTests::helmetPlaysItsOwnSounds);
        GameTestSupport.add(event, data, "critical_power_has_its_own_sound", SoundGameTests::criticalPowerHasItsOwnSound);
    }

    private static void check(GameTestHelper helper, boolean condition, String message) {
        helper.assertTrue(condition, message);
    }

    private static void soundsAreRegistered(GameTestHelper helper) {
        List<String> registered = BuiltInRegistries.SOUND_EVENT.keySet().stream()
            .filter(id -> id.getNamespace().equals(StarkFusion.MOD_ID)).map(Identifier::getPath).sorted().toList();
        check(helper, registered.equals(SoundNames.ALL.stream().sorted().toList()), "registry has " + registered);
        helper.succeed();
    }

    // --- blocks -----------------------------------------------------------------------------------------------------

    private record Heard(String sound, SoundSource source) {
    }

    /** The level sounds played next to {@link #MACHINE} while {@code body} runs. */
    private static List<Heard> heard(GameTestHelper helper, Runnable body) {
        Vec3 centre = Vec3.atCenterOf(helper.absolutePos(MACHINE));
        List<Heard> heard = new ArrayList<>();
        Consumer<PlayLevelSoundEvent.AtPosition> listener = event -> {
            if (event.getPosition().distanceTo(centre) < 2.0 && event.getSound() != null) {
                heard.add(new Heard(event.getSound().value().location().toString(), event.getSource()));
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

    private static List<Heard> block(String sound) {
        return List.of(new Heard("stark_fusion:" + sound, SoundSource.BLOCKS));
    }

    private static void tick(GameTestHelper helper, StarkGeneratorBlockEntity generator, int times) {
        for (int i = 0; i < times; i++) {
            StarkGeneratorBlockEntity.serverTick(helper.getLevel(), generator.getBlockPos(), generator.getBlockState(), generator);
        }
    }

    private static void tick(GameTestHelper helper, FabricatorBlockEntity fabricator, int times) {
        for (int i = 0; i < times; i++) {
            FabricatorBlockEntity.serverTick(helper.getLevel(), fabricator.getBlockPos(), fabricator.getBlockState(), fabricator);
        }
    }

    private static boolean runningTag(GameTestHelper helper, BlockEntity entity) {
        return entity.getUpdateTag(helper.getLevel().registryAccess()).getBooleanOr("Running", false);
    }

    private static void generatorSoundsFollowBurning(GameTestHelper helper) {
        helper.setBlock(MACHINE, SFBlocks.STARK_GENERATOR.get());
        StarkGeneratorBlockEntity generator = helper.getBlockEntity(MACHINE, StarkGeneratorBlockEntity.class);
        check(helper, heard(helper, () -> tick(helper, generator, 50)).isEmpty(), "an empty generator is silent");
        check(helper, !generator.isRunning() && !runningTag(helper, generator), "and not running");

        generator.setItem(0, new ItemStack(Items.COAL));
        List<Heard> started = heard(helper, () -> tick(helper, generator, 50));
        check(helper, started.equals(block("reactor.start")), "one start sound, heard " + started);
        check(helper, generator.isRunning() && runningTag(helper, generator), "clients are told that it runs");
        check(helper, generator.getUpdatePacket() != null, "a running change can be sent to clients");

        generator.setStoredEnergy(StarkGeneratorBlockEntity.BUFFER_CAPACITY);
        List<Heard> stopped = heard(helper, () -> tick(helper, generator, RunningLatch.GRACE_TICKS + 20));
        check(helper, stopped.equals(block("reactor.stop")), "a full buffer stops it once, heard " + stopped);
        check(helper, !generator.isRunning() && !runningTag(helper, generator), "stopped");
        helper.succeed();
    }

    private static void generatorSoundSurvivesReload(GameTestHelper helper) {
        helper.setBlock(MACHINE, SFBlocks.STARK_GENERATOR.get());
        StarkGeneratorBlockEntity generator = helper.getBlockEntity(MACHINE, StarkGeneratorBlockEntity.class);
        generator.setItem(0, new ItemStack(Items.COAL));
        tick(helper, generator, 5);
        var saved = generator.saveWithFullMetadata(helper.getLevel().registryAccess());
        helper.setBlock(MACHINE, Blocks.AIR);
        helper.setBlock(MACHINE, SFBlocks.STARK_GENERATOR.get());
        StarkGeneratorBlockEntity loaded = (StarkGeneratorBlockEntity) BlockEntity.loadStatic(
            helper.absolutePos(MACHINE), SFBlocks.STARK_GENERATOR.get().defaultBlockState(), saved, helper.getLevel().registryAccess());
        helper.getLevel().setBlockEntity(loaded);
        check(helper, loaded.isRunning(), "running is saved");
        List<Heard> after = heard(helper, () -> tick(helper, loaded, 10));
        check(helper, after.isEmpty(), "no new start sound when the chunk loads, heard " + after);
        helper.succeed();
    }

    private static FabricatorBlockEntity fabricator(GameTestHelper helper, int energy) {
        helper.setBlock(MACHINE, SFBlocks.FABRICATOR.get());
        FabricatorBlockEntity fabricator = helper.getBlockEntity(MACHINE, FabricatorBlockEntity.class);
        fabricator.setItem(0, new ItemStack(Items.IRON_INGOT, 4));
        fabricator.setItem(1, new ItemStack(Items.IRON_BLOCK));
        fabricator.setStoredEnergy(energy);
        return fabricator;
    }

    /** The Mark I helmet takes 100 ticks. */
    private static void fabricatorSoundsFollowWork(GameTestHelper helper) {
        FabricatorBlockEntity fabricator = fabricator(helper, 10_000);
        List<Heard> working = heard(helper, () -> tick(helper, fabricator, 99));
        check(helper, working.isEmpty(), "the loop is the client's, heard " + working);
        check(helper, fabricator.isRunning() && runningTag(helper, fabricator), "clients are told that it runs");
        List<Heard> done = heard(helper, () -> tick(helper, fabricator, 1));
        check(helper, done.equals(block("machine.done")), "one done sound, heard " + done);
        List<Heard> after = heard(helper, () -> tick(helper, fabricator, RunningLatch.GRACE_TICKS + 1));
        check(helper, after.isEmpty() && !fabricator.isRunning() && !runningTag(helper, fabricator), "then it goes quiet, heard " + after);
        helper.succeed();
    }

    private static void fabricatorWithoutPowerIsSilent(GameTestHelper helper) {
        FabricatorBlockEntity fabricator = fabricator(helper, 0);
        List<Heard> none = heard(helper, () -> tick(helper, fabricator, 50));
        check(helper, none.isEmpty() && !fabricator.isRunning(), "a recipe without power makes no sound, heard " + none);
        fabricator.setStoredEnergy(120);
        tick(helper, fabricator, 2);
        check(helper, fabricator.isRunning(), "120 FE runs it for two ticks");
        tick(helper, fabricator, RunningLatch.GRACE_TICKS);
        check(helper, !fabricator.isRunning(), "and it stops when the power is gone");
        helper.succeed();
    }

    private static void installingAModuleClicks(GameTestHelper helper) {
        helper.setBlock(MACHINE, SFBlocks.SUIT_WORKBENCH.get());
        SuitWorkbenchBlockEntity bench = helper.getBlockEntity(MACHINE, SuitWorkbenchBlockEntity.class);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        SuitWorkbenchMenu menu = new SuitWorkbenchMenu(0, player.getInventory(), bench);
        ItemStack chest = suit("mark_3", "chestplate");
        chest.set(SFDataComponents.SUIT_MODULES.get(), new SuitModules(List.of(SuitModule.REPULSOR)));
        bench.setItem(SuitWorkbenchBlockEntity.CHEST, chest);
        bench.setItem(SuitWorkbenchBlockEntity.MODULE, new ItemStack(SFItems.MODULES.get(SuitModule.LASER).get(), 2));
        List<Heard> installed = heard(helper, () -> menu.clickMenuButton(player, SuitWorkbenchMenu.INSTALL));
        check(helper, installed.equals(List.of(new Heard("stark_fusion:suit.attach", SoundSource.PLAYERS))), "heard " + installed);
        List<Heard> refused = heard(helper, () -> menu.clickMenuButton(player, SuitWorkbenchMenu.INSTALL));
        check(helper, refused.isEmpty(), "a refused duplicate is silent, heard " + refused);
        helper.succeed();
    }

    // --- suit -------------------------------------------------------------------------------------------------------

    private static ItemStack suit(String mark, String piece) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(StarkFusion.id(mark + "_" + piece)));
    }

    /** A wearer of a full Mark with the given modules and stored FE, standing at the machine position. */
    private static Player wearer(GameTestHelper helper, String mark, long stored, SuitModule... modules) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 pos = Vec3.atBottomCenterOf(helper.absolutePos(MACHINE));
        player.setPos(pos.x, pos.y, pos.z);
        ItemStack reactor = new ItemStack(SFItems.ARC_REACTOR_MK2.get());
        reactor.set(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(ReactorTier.T2_PALLADIUM, 0));
        ReactorResolver.setImplant(player, reactor);
        for (int i = 0; i < ARMOR.length; i++) {
            ItemStack stack = suit(mark, PIECES[i]);
            if (ARMOR[i] == EquipmentSlot.CHEST) {
                stack.set(SFDataComponents.SUIT_MODULES.get(), new SuitModules(List.of(modules)));
                stack.set(SFDataComponents.SUIT_BATTERY.get(), new SuitBattery(stored, 0L));
            }
            player.setItemSlot(ARMOR[i], stack);
            NeoForge.EVENT_BUS.post(new LivingEquipmentChangeEvent(player, ARMOR[i], ItemStack.EMPTY, stack));
        }
        GameTestSupport.finishSuitUp(player);
        return player;
    }

    private static void setStored(Player player, long stored) {
        player.getItemBySlot(EquipmentSlot.CHEST).set(SFDataComponents.SUIT_BATTERY.get(), new SuitBattery(stored, 0L));
    }

    private static PowerInstance power(GameTestHelper helper, Player player, String name) {
        EntityPowerHandler handler = PowerUtil.getPowerHandler(player);
        handler.tick();
        PowerInstance power = handler.getPowerInstance(StarkFusion.id("suit/" + name));
        check(helper, power != null, "suit/" + name + " should be granted");
        power.tick(false);
        return power;
    }

    private static void key(Player player, PowerInstance power, String ability, boolean down) {
        AbilityInstance<?> instance = power.getAbilities().get(ability);
        KeyBindEnablingHandler handler = (KeyBindEnablingHandler) instance.getAbility().getStateManager().getEnablingHandler();
        if (down) {
            handler.onKeyPressed(player, instance);
        } else {
            handler.onKeyReleased(player, instance);
        }
    }

    /**
     * Palladium sends its one-shot sounds as packets straight to the server players nearby, so a server player
     * stands next to the wearer and writes down the sound packets it gets.
     */
    private static List<Heard> packets(GameTestHelper helper, Runnable body) {
        List<Heard> heard = new ArrayList<>();
        MinecraftServer server = helper.getLevel().getServer();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(LISTENER, "sound-listener"), false);
        ServerPlayer listener = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        Vec3 pos = Vec3.atBottomCenterOf(helper.absolutePos(MACHINE));
        listener.setPos(pos.x, pos.y, pos.z);
        // The constructor makes this the player's connection.
        new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), listener, cookie) {
            @Override
            public void send(Packet<?> packet) {
                if (packet instanceof ClientboundSoundPacket sound
                    && sound.getSound().value().location().getNamespace().equals(StarkFusion.MOD_ID)
                    && new Vec3(sound.getX(), sound.getY(), sound.getZ()).distanceTo(pos) < 3.0) {
                    heard.add(new Heard(sound.getSound().value().location().toString(), sound.getSource()));
                }
            }
        };
        helper.getLevel().addNewPlayer(listener);
        try {
            body.run();
        } finally {
            helper.getLevel().removePlayerImmediately(listener, Entity.RemovalReason.DISCARDED);
        }
        return heard;
    }

    private static List<Heard> suitSound(String sound) {
        return List.of(new Heard("stark_fusion:" + sound, SoundSource.PLAYERS));
    }

    private static void ticks(PowerInstance power, int times) {
        for (int i = 0; i < times; i++) {
            power.tick(false);
        }
    }

    private static void weaponSoundsNeedPowerAndCooldown(GameTestHelper helper) {
        record Weapon(String ability, String sound, int cooldown) {
        }
        for (Weapon weapon : List.of(new Weapon("repulsor", "weapon.repulsor", 10), new Weapon("unibeam", "weapon.unibeam", 60),
            new Weapon("rocket_booster", "weapon.missile", 40))) {
            Player player = wearer(helper, "mark_3", 200_000L, SuitModule.REPULSOR, SuitModule.UNIBEAM, SuitModule.ROCKET_BOOSTER);
            PowerInstance power = power(helper, player, "modules");
            List<Heard> fired = packets(helper, () -> {
                key(player, power, weapon.ability(), true);
                ticks(power, 3);
            });
            check(helper, fired.equals(suitSound(weapon.sound())), weapon.ability() + " plays once for bystanders too, heard " + fired);
            List<Heard> cooling = packets(helper, () -> {
                key(player, power, weapon.ability(), true);
                ticks(power, 3);
            });
            check(helper, cooling.isEmpty(), weapon.ability() + " is silent on cooldown, heard " + cooling);
            ticks(power, weapon.cooldown() + 5);
            setStored(player, 100L);
            List<Heard> empty = packets(helper, () -> {
                ticks(power, 1);
                key(player, power, weapon.ability(), true);
                ticks(power, 3);
            });
            check(helper, empty.isEmpty(), weapon.ability() + " is silent without power, heard " + empty);
        }
        helper.succeed();
    }

    /** The shot empties the battery, so a second press has nothing to fire and must be silent, also after the cooldown. */
    private static void rerouteSoundsLikeTheUnibeam(GameTestHelper helper) {
        for (String mark : List.of("mark_2", "mark_3", "mark_6")) {
            Player player = wearer(helper, mark, 200_000L);
            PowerInstance power = power(helper, player, mark);
            List<Heard> fired = packets(helper, () -> {
                key(player, power, "reroute_everything", true);
                ticks(power, 3);
            });
            check(helper, fired.equals(suitSound("weapon.unibeam")), mark + " plays once for bystanders too, heard " + fired);
            check(helper, player.getItemBySlot(EquipmentSlot.CHEST).get(SFDataComponents.SUIT_BATTERY.get()).stored() == 0L,
                mark + " fired the whole battery");
            key(player, power, "reroute_everything", false);
            ticks(power, 605);
            List<Heard> empty = packets(helper, () -> {
                key(player, power, "reroute_everything", true);
                ticks(power, 3);
            });
            check(helper, empty.isEmpty(), mark + " is silent without power, heard " + empty);
            // The same press with a charged battery is heard, so the silence was the empty battery and not the key.
            key(player, power, "reroute_everything", false);
            setStored(player, 200_000L);
            List<Heard> charged = packets(helper, () -> {
                ticks(power, 1);
                key(player, power, "reroute_everything", true);
                ticks(power, 3);
            });
            check(helper, charged.equals(suitSound("weapon.unibeam")), mark + " fires again once charged, heard " + charged);
        }
        helper.succeed();
    }

    private static void weaponLoopsFollowTheirWeapon(GameTestHelper helper) {
        for (String weapon : List.of("laser", "flamethrower")) {
            Player player = wearer(helper, "mark_3", 200_000L, SuitModule.LASER, SuitModule.FLAMETHROWER);
            PowerInstance power = power(helper, player, "modules");
            AbilityInstance<?> loop = power.getAbilities().get(weapon + "_sound");
            check(helper, loop != null && loop.getAbility() instanceof PlaySoundAbility sound && sound.looping && !sound.playSelf
                && sound.sound.equals(StarkFusion.id("weapon." + weapon + "_loop")), weapon + "_sound loops for everyone near");
            check(helper, !loop.isEnabled(), "off until the weapon is used");
            key(player, power, weapon, true);
            ticks(power, 2);
            check(helper, loop.isEnabled(), weapon + " on, loop on");
            key(player, power, weapon, false);
            ticks(power, 2);
            check(helper, !loop.isEnabled(), weapon + " released, loop off");
            key(player, power, weapon, true);
            ticks(power, 2);
            setStored(player, 10L);
            ticks(power, 2);
            check(helper, !loop.isEnabled(), weapon + " out of power, loop off");
        }
        helper.succeed();
    }

    private static void suitLoopsCanBeSilenced(GameTestHelper helper) {
        Player player = wearer(helper, "mark_3", 200_000L, SuitModule.LASER);
        PowerInstance power = power(helper, player, "modules");
        key(player, power, "laser", true);
        ticks(power, 2);
        check(helper, power.getAbilities().get("laser_sound").isEnabled(), "the loop is on");
        SuitSounds.silence(player);
        check(helper, !power.getAbilities().get("laser_sound").isEnabled(), "and off for a player who left the level");
        check(helper, power.getAbilities().get("laser").isEnabled(), "only the sound is touched");
        helper.succeed();
    }

    private static FlightType flightType(GameTestHelper helper, Identifier id) {
        return helper.getLevel().registryAccess().lookupOrThrow(PalladiumRegistryKeys.FLIGHT_TYPE)
            .getOrThrow(ResourceKey.create(PalladiumRegistryKeys.FLIGHT_TYPE, id)).value();
    }

    private static JsonObject encode(GameTestHelper helper, FlightType type) {
        return FlightType.CODEC.encodeStart(helper.getLevel().registryAccess()
            .createSerializationContext(JsonOps.INSTANCE), type).getOrThrow().getAsJsonObject();
    }

    private static void suitFlightHasSounds(GameTestHelper helper) {
        FlightType suit = flightType(helper, StarkFusion.id("suit_flight"));
        check(helper, StarkFusion.id("flight.loop").equals(suit.getFlightSound())
            && StarkFusion.id("flight.loop").equals(suit.getAmbientFlightSound()), "the engine is heard hovering and flying fast");
        var ours = encode(helper, suit);
        check(helper, ours.get("propelled_start_sound").getAsString().equals("stark_fusion:flight.start"), "start sound in " + ours);
        check(helper, ours.remove("type").getAsString().equals("stark_fusion:suit_flight"), "with the brake, hover and landing of the suits");
        for (String sound : List.of("sound", "propelled_sound", "propelled_start_sound")) {
            ours.remove(sound);
        }
        var original = encode(helper, flightType(helper, Identifier.parse("palladium:propelled")));
        original.remove("propelled_sound");
        original.remove("type");
        check(helper, ours.equals(original), "only the sounds differ from palladium:propelled, " + ours + " / " + original);
        for (String mark : List.of("mark_2", "mark_3", "mark_6")) {
            Player player = wearer(helper, mark, 200_000L);
            PowerInstance power = power(helper, player, mark);
            check(helper, power.getAbilities().get("flight").getAbility() instanceof FlightAbility flight
                && flight.getFlightType() == suit, mark + " flies with the suit flight type");
        }
        helper.succeed();
    }

    private static void helmetPlaysItsOwnSounds(GameTestHelper helper) {
        for (String mark : List.of("mark_2", "mark_3", "mark_5", "mark_6")) {
            Player player = wearer(helper, mark, 200_000L);
            ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
            Openable openable = helmet.get(PalladiumDataComponents.Items.OPENABLE.get());
            check(helper, openable != null, mark + " helmet opens");
            List<Heard> opened = packets(helper, () -> openable.setOpened(player, helmet, true));
            check(helper, opened.equals(suitSound("suit.helmet_open")), mark + " opening, heard " + opened);
            List<Heard> closed = packets(helper, () -> helmet.get(PalladiumDataComponents.Items.OPENABLE.get()).setOpened(player, helmet, false));
            check(helper, closed.equals(suitSound("suit.helmet_close")), mark + " closing, heard " + closed);
        }
        helper.succeed();
    }

    private static void criticalPowerHasItsOwnSound(GameTestHelper helper) {
        for (JarvisAlert alert : JarvisAlert.values()) {
            var expected = switch (alert) {
                case POWER_CRITICAL_5 -> SFSounds.JARVIS_CRITICAL.get();
                case BACKUP_POWER, ICING, TOXICITY_STAGE -> SFSounds.JARVIS_WARNING.get();
                default -> SFSounds.JARVIS_NOTICE.get();
            };
            check(helper, SFSounds.forAlert(alert) == expected, alert + " plays " + SFSounds.forAlert(alert));
        }
        helper.succeed();
    }
}
