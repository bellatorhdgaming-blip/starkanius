package net.starkfusion.gametest;

import java.util.List;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.starkfusion.StarkFusion;
import net.starkfusion.component.ArcReactorData;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitModules;
import net.starkfusion.item.SFItems;
import net.starkfusion.item.SuitModuleItem;
import net.starkfusion.logic.ModuleBudget;
import net.starkfusion.logic.ReactorTier;
import net.starkfusion.logic.SuitModule;
import net.starkfusion.power.HasModuleCondition;
import net.starkfusion.recipe.FabricatingRecipe;
import net.starkfusion.power.ReactorResolver;
import net.starkfusion.power.SuitStyles;
import net.threetag.palladium.logic.condition.Condition;
import net.threetag.palladium.logic.context.DataContext;
import net.threetag.palladium.power.EntityPowerHandler;
import net.threetag.palladium.power.PowerInstance;
import net.threetag.palladium.power.PowerUtil;

/**
 * GameTests for suit modules: the chestplate's module list and the reactor tier decide which module abilities work,
 * through the {@code stark_fusion:has_module} condition and the shared {@code stark_fusion:suit/modules} power.
 */
@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class ModuleGameTests {
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final String[] PIECES = {"helmet", "chestplate", "leggings", "boots"};

    private ModuleGameTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(
            StarkFusion.id("modules"), new TestEnvironmentDefinition.AllOf(List.of()));
        TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, EMPTY_STRUCTURE, 20, 0, true);
        GameTestSupport.add(event, data, "mark_three_has_repulsor_module", ModuleGameTests::markThreeHasRepulsorModule);
        GameTestSupport.add(event, data, "unibeam_offline_on_tier_one_reactor", ModuleGameTests::unibeamOfflineOnTierOneReactor);
        GameTestSupport.add(event, data, "custom_module_list_drives_condition", ModuleGameTests::customModuleListDrivesCondition);
        GameTestSupport.add(event, data, "mark_chestplates_match_presets", ModuleGameTests::markChestplatesMatchPresets);
        GameTestSupport.add(event, data, "module_power_follows_modules", ModuleGameTests::modulePowerFollowsModules);
        GameTestSupport.add(event, data, "every_worn_mark_has_its_module_abilities", ModuleGameTests::everyWornMarkHasItsModuleAbilities);
        GameTestSupport.add(event, data, "module_items_exist", ModuleGameTests::moduleItemsExist);
    }

    private static void check(GameTestHelper helper, boolean condition, String message) {
        helper.assertTrue(condition, message);
    }

    private static Item piece(GameTestHelper helper, String mark, String piece) {
        Identifier id = StarkFusion.id(mark + "_" + piece);
        Item item = BuiltInRegistries.ITEM.getValue(id);
        check(helper, item != Items.AIR, "suit piece " + id + " is not registered");
        return item;
    }

    private static void implant(Player player, Item item, ReactorTier tier) {
        ItemStack reactor = new ItemStack(item);
        reactor.set(SFDataComponents.ARC_REACTOR.get(), new ArcReactorData(tier, 0));
        ReactorResolver.setImplant(player, reactor);
    }

    private static Condition hasModule(GameTestHelper helper, String module) {
        String json = "{\"type\":\"stark_fusion:has_module\",\"module\":\"" + module + "\"}";
        Condition condition = Condition.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json))
            .getOrThrow(error -> helper.assertionException(Component.literal("could not decode " + json + ": " + error)));
        check(helper, condition instanceof HasModuleCondition, json + " should decode to HasModuleCondition");
        return condition;
    }

    private static boolean test(GameTestHelper helper, Player player, String module) {
        return hasModule(helper, module).test(DataContext.forEntity(player));
    }

    private static Player markThreeWearer(GameTestHelper helper, Item reactor, ReactorTier tier) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        implant(player, reactor, tier);
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(piece(helper, "mark_3", "chestplate")));
        return player;
    }

    private static void markThreeHasRepulsorModule(GameTestHelper helper) {
        Player player = markThreeWearer(helper, SFItems.ARC_REACTOR_MK2.get(), ReactorTier.T2_PALLADIUM);
        check(helper, test(helper, player, "repulsor"), "a Mark III on a T2 reactor has its repulsor");
        check(helper, test(helper, player, "unibeam") && test(helper, player, "armor_plating"), "and its uni-beam and plating");
        check(helper, !test(helper, player, "laser") && !test(helper, player, "flamethrower"), "but no module it was not built with");

        Player bare = helper.makeMockPlayer(GameType.SURVIVAL);
        implant(bare, SFItems.ARC_REACTOR_MK2.get(), ReactorTier.T2_PALLADIUM);
        check(helper, !test(helper, bare, "repulsor"), "no chestplate, no modules");
        bare.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        check(helper, !test(helper, bare, "armor_plating"), "a plain chestplate has no modules");
        helper.succeed();
    }

    private static void unibeamOfflineOnTierOneReactor(GameTestHelper helper) {
        Player player = markThreeWearer(helper, SFItems.ARC_REACTOR_MK1.get(), ReactorTier.T1_CAVE);
        check(helper, !test(helper, player, "unibeam"), "the uni-beam needs a T2 reactor");
        check(helper, test(helper, player, "repulsor"), "the repulsor runs on T1");

        Player unpowered = helper.makeMockPlayer(GameType.SURVIVAL);
        unpowered.setItemSlot(EquipmentSlot.CHEST, new ItemStack(piece(helper, "mark_3", "chestplate")));
        check(helper, !test(helper, unpowered, "repulsor"), "no reactor, no repulsor");
        check(helper, test(helper, unpowered, "armor_plating"), "plating needs no reactor");
        helper.succeed();
    }

    private static void customModuleListDrivesCondition(GameTestHelper helper) {
        Player player = markThreeWearer(helper, SFItems.ARC_REACTOR_MK2.get(), ReactorTier.T2_PALLADIUM);
        player.getItemBySlot(EquipmentSlot.CHEST).set(SFDataComponents.SUIT_MODULES.get(),
            new SuitModules(List.of(SuitModule.UNIBEAM, SuitModule.LASER)));
        check(helper, !test(helper, player, "repulsor"), "repulsor removed from the component, condition must be false");
        check(helper, test(helper, player, "laser") && test(helper, player, "unibeam"), "the new list counts");
        helper.succeed();
    }

    private static void markChestplatesMatchPresets(GameTestHelper helper) {
        for (String mark : SuitStyles.MARKS) {
            ModuleBudget.Preset preset = ModuleBudget.PRESETS.get(mark);
            ItemStack chest = new ItemStack(piece(helper, mark, "chestplate"));
            SuitModules modules = chest.get(SFDataComponents.SUIT_MODULES.get());
            Integer capacity = chest.get(SFDataComponents.MODULE_CAPACITY.get());
            check(helper, modules != null && modules.modules().equals(preset.modules()),
                mark + " chestplate should carry " + preset.modules() + ", got " + modules);
            check(helper, capacity != null && capacity == preset.capacity(),
                mark + " chestplate should have capacity " + preset.capacity() + ", got " + capacity);
            check(helper, !new ItemStack(piece(helper, mark, "helmet")).has(SFDataComponents.SUIT_MODULES.get()),
                "modules live on the chestplate only");
        }
        helper.succeed();
    }

    private static void equip(Player player, EquipmentSlot slot, ItemStack stack) {
        ItemStack before = player.getItemBySlot(slot);
        player.setItemSlot(slot, stack);
        NeoForge.EVENT_BUS.post(new LivingEquipmentChangeEvent(player, slot, before, stack));
    }

    private static PowerInstance modulesPower(GameTestHelper helper, Player player, String mark) {
        GameTestSupport.finishSuitUp(player);
        EntityPowerHandler handler = PowerUtil.getPowerHandler(player);
        handler.tick();
        check(helper, handler.hasPower(StarkFusion.id("suit/" + mark)), "full " + mark + " should grant its chassis power");
        PowerInstance power = handler.getPowerInstance(StarkFusion.id("suit/modules"));
        check(helper, power != null, "full " + mark + " should grant stark_fusion:suit/modules");
        power.tick(false);
        return power;
    }

    private static boolean unlocked(PowerInstance power, String ability) {
        return power.getAbilities().get(ability).isUnlocked();
    }

    /** The shared module power: each ability unlocks only for an installed module on a strong enough reactor. */
    private static void modulePowerFollowsModules(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        implant(player, SFItems.ARC_REACTOR_MK1.get(), ReactorTier.T1_CAVE);
        for (int i = 0; i < ARMOR.length; i++) {
            equip(player, ARMOR[i], new ItemStack(piece(helper, "mark_3", PIECES[i])));
        }
        PowerInstance power = modulesPower(helper, player, "mark_3");
        check(helper, unlocked(power, "repulsor") && unlocked(power, "armor_plating"), "T1 Mark III: repulsor and plating");
        check(helper, !unlocked(power, "unibeam"), "T1 Mark III: uni-beam offline");
        check(helper, !unlocked(power, "laser") && !unlocked(power, "flamethrower") && !unlocked(power, "rocket_booster"),
            "modules the suit lacks stay locked");

        implant(player, SFItems.ARC_REACTOR_MK2.get(), ReactorTier.T2_PALLADIUM);
        power.tick(false);
        check(helper, unlocked(power, "unibeam"), "T2 brings the uni-beam online");

        Player mark1 = helper.makeMockPlayer(GameType.SURVIVAL);
        for (int i = 0; i < ARMOR.length; i++) {
            equip(mark1, ARMOR[i], new ItemStack(piece(helper, "mark_1", PIECES[i])));
        }
        PowerInstance mark1Power = modulesPower(helper, mark1, "mark_1");
        check(helper, unlocked(mark1Power, "armor_plating") && !unlocked(mark1Power, "flamethrower"),
            "Mark I without a reactor keeps its plating but no flamethrower");
        PowerUtil.getPowerHandler(mark1).tick();
        // Palladium suffixes the JSON id with the power and ability key.
        AttributeModifier plating = mark1.getAttribute(Attributes.ARMOR)
            .getModifier(StarkFusion.id("armor_plating/stark_fusion/suit/modules/armor_plating"));
        check(helper, plating != null && plating.amount() == 3.0, "armor plating should add 3 armor, got " + plating);
        helper.succeed();
    }

    /** The data map gives every Mark the shared module power, and on a T2 reactor exactly its own modules are unlocked. */
    private static void everyWornMarkHasItsModuleAbilities(GameTestHelper helper) {
        for (String mark : SuitStyles.MARKS) {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            implant(player, SFItems.ARC_REACTOR_MK2.get(), ReactorTier.T2_PALLADIUM);
            for (int i = 0; i < ARMOR.length; i++) {
                equip(player, ARMOR[i], new ItemStack(piece(helper, mark, PIECES[i])));
            }
            PowerInstance power = modulesPower(helper, player, mark);
            List<SuitModule> own = ModuleBudget.PRESETS.get(mark).modules();
            for (SuitModule module : SuitModule.values()) {
                check(helper, unlocked(power, module.getSerializedName()) == own.contains(module),
                    mark + " should have " + own + " unlocked and nothing else, wrong for " + module);
            }
        }
        helper.succeed();
    }

    private static void moduleItemsExist(GameTestHelper helper) {
        for (SuitModule module : SuitModule.values()) {
            Item item = BuiltInRegistries.ITEM.getValue(StarkFusion.id("module_" + module.getSerializedName()));
            check(helper, item instanceof SuitModuleItem moduleItem && moduleItem.module() == module,
                "stark_fusion:module_" + module.getSerializedName() + " should be a module item");
            String recipe = "fabricating/module_" + module.getSerializedName();
            RecipeHolder<?> holder = helper.getLevel().getServer().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, StarkFusion.id(recipe))).orElse(null);
            check(helper, holder != null && holder.value() instanceof FabricatingRecipe fabricating
                    && fabricating.result().create().is(item) && fabricating.energy() == 10_000 && fabricating.time() == 100,
                "stark_fusion:" + recipe + " should make the module for 10 000 FE in 100 ticks");
        }
        helper.succeed();
    }
}
