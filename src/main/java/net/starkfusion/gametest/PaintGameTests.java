package net.starkfusion.gametest;

import java.util.List;
import java.util.OptionalInt;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.starkfusion.StarkFusion;
import net.starkfusion.component.SFDataComponents;
import net.starkfusion.component.SuitPaint;
import net.starkfusion.logic.PaintPalette;
import net.starkfusion.power.SuitPaintValue;
import net.starkfusion.power.SuitStyles;
import net.threetag.palladium.component.PalladiumDataComponents;
import net.threetag.palladium.component.SlotDependentIdComponent;
import net.threetag.palladium.entity.PlayerSlot;
import net.threetag.palladium.logic.context.DataContext;
import net.threetag.palladium.logic.value.Value;
import net.threetag.palladium.logic.value.holder.ColorValueHolder;

/**
 * GameTests for suit paint: the {@code stark_fusion:suit_paint} Palladium value that the suit render layers use as
 * tint, the dye palette, and the style ids the workbench cycles through.
 */
@EventBusSubscriber(modid = StarkFusion.MOD_ID)
public final class PaintGameTests {
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");
    private static final int MARK_RED = 0xC32720;
    private static final int MARK_GOLD = 0xF1B838;
    private static final int GLOW = 0xFBFFFF;

    private PaintGameTests() {
    }

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(
            StarkFusion.id("paint"), new TestEnvironmentDefinition.AllOf(List.of()));
        TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, EMPTY_STRUCTURE, 20, 0, true);
        GameTestSupport.add(event, data, "paint_value_defaults_without_component", PaintGameTests::paintValueDefaultsWithoutComponent);
        GameTestSupport.add(event, data, "paint_value_reads_channel", PaintGameTests::paintValueReadsChannel);
        GameTestSupport.add(event, data, "paint_palette_matches_dyes", PaintGameTests::paintPaletteMatchesDyes);
        GameTestSupport.add(event, data, "suit_styles_match_items", PaintGameTests::suitStylesMatchItems);
    }

    private static void check(GameTestHelper helper, boolean condition, String message) {
        helper.assertTrue(condition, message);
    }

    private static Value paint(GameTestHelper helper, String channel, int defaultColor) {
        String json = "{\"type\":\"stark_fusion:suit_paint\",\"channel\":\"" + channel + "\",\"default\":\""
            + String.format("#%06X", defaultColor) + "\"}";
        Value value = Value.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json))
            .getOrThrow(error -> helper.assertionException(Component.literal("could not decode " + json + ": " + error)));
        check(helper, value instanceof SuitPaintValue, json + " should decode to SuitPaintValue");
        return value;
    }

    /** The colour a render layer would get: the value read through Palladium's own tint holder. */
    private static int tint(GameTestHelper helper, String channel, int defaultColor, DataContext context) {
        String json = "{\"type\":\"stark_fusion:suit_paint\",\"channel\":\"" + channel + "\",\"default\":\""
            + String.format("#%06X", defaultColor) + "\"}";
        ColorValueHolder holder = ColorValueHolder.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json))
            .getOrThrow(error -> helper.assertionException(Component.literal("tint " + json + " did not decode: " + error)));
        return holder.getRGB(context) & 0xFFFFFF;
    }

    private static String hex(int color) {
        return String.format("#%06X", color & 0xFFFFFF);
    }

    private static Item piece(GameTestHelper helper, String mark, String piece) {
        Identifier id = StarkFusion.id(mark + "_" + piece);
        Item item = BuiltInRegistries.ITEM.getValue(id);
        check(helper, item != Items.AIR, "suit piece " + id + " is not registered");
        return item;
    }

    private static void paintValueDefaultsWithoutComponent(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack chest = new ItemStack(piece(helper, "mark_3", "chestplate"));
        check(helper, !chest.has(SFDataComponents.SUIT_PAINT.get()), "a fresh Mark III chestplate has no paint");
        DataContext withItem = DataContext.forItem(player, chest);
        check(helper, paint(helper, "primary", MARK_RED).getAsInt(withItem) == MARK_RED, "unpainted primary gives the default");
        check(helper, paint(helper, "glow", GLOW).getAsInt(withItem) == GLOW, "unpainted glow gives the default");
        DataContext noItem = DataContext.forEntity(player);
        check(helper, paint(helper, "secondary", MARK_GOLD).getAsInt(noItem) == MARK_GOLD, "no item gives the default");
        int viaHolder = tint(helper, "primary", MARK_RED, withItem);
        check(helper, viaHolder == MARK_RED, "as a render-layer tint the default is " + hex(MARK_RED) + ", got " + hex(viaHolder));
        helper.succeed();
    }

    private static void paintValueReadsChannel(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        int blue = PaintPalette.COLORS.get(DyeColor.BLUE.getId());
        int lime = PaintPalette.COLORS.get(DyeColor.LIME.getId());
        ItemStack chest = new ItemStack(piece(helper, "mark_3", "chestplate"));
        chest.set(SFDataComponents.SUIT_PAINT.get(), new SuitPaint(OptionalInt.of(blue), OptionalInt.empty(), OptionalInt.of(lime)));
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        DataContext context = DataContext.forItemInEquipmentSlot(player, EquipmentSlot.CHEST);
        check(helper, paint(helper, "primary", MARK_RED).getAsInt(context) == blue, "primary reads the blue paint");
        check(helper, paint(helper, "secondary", MARK_GOLD).getAsInt(context) == MARK_GOLD, "empty secondary falls back to the default");
        check(helper, paint(helper, "glow", GLOW).getAsInt(context) == lime, "glow reads the lime paint");
        int viaHolder = tint(helper, "primary", MARK_RED, context);
        check(helper, viaHolder == blue, "as a render-layer tint primary is " + hex(blue) + ", got " + hex(viaHolder));
        ItemStack legs = new ItemStack(piece(helper, "mark_3", "leggings"));
        check(helper, paint(helper, "primary", MARK_RED).getAsInt(DataContext.forItem(player, legs)) == MARK_RED,
            "paint is per piece: the leggings keep the default");
        helper.succeed();
    }

    private static void paintPaletteMatchesDyes(GameTestHelper helper) {
        DyeColor[] dyes = DyeColor.values();
        check(helper, PaintPalette.COLORS.size() == dyes.length, "one palette colour per dye");
        for (DyeColor dye : dyes) {
            int expected = dye.getTextureDiffuseColor() & 0xFFFFFF;
            int actual = PaintPalette.COLORS.get(dye.getId());
            check(helper, actual == expected, dye + " should be " + hex(expected) + ", palette has " + hex(actual));
        }
        helper.succeed();
    }

    private static void suitStylesMatchItems(GameTestHelper helper) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (String mark : SuitStyles.MARKS) {
            for (int i = 0; i < SuitStyles.PIECES.size(); i++) {
                String pieceName = SuitStyles.PIECES.get(i);
                ItemStack stack = new ItemStack(piece(helper, mark, pieceName));
                SlotDependentIdComponent layers = stack.get(PalladiumDataComponents.Items.RENDER_LAYERS.get());
                check(helper, layers != null, mark + " " + pieceName + " has no render layers");
                List<Identifier> actual = layers.forSlot(PlayerSlot.get(slots[i]));
                List<Identifier> expected = SuitStyles.layers(mark, pieceName);
                check(helper, expected.equals(actual), mark + " " + pieceName + " should use " + expected + ", has " + actual);
            }
        }
        helper.succeed();
    }
}
