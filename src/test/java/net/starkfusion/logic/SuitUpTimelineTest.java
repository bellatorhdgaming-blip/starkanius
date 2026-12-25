package net.starkfusion.logic;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class SuitUpTimelineTest {
    private static final Path LAYERS = Path.of(System.getProperty("stark_fusion.project", "."), "src/main/resources/assets/stark_fusion/palladium/render_layers/suit");
    private static final Pattern CALL = Pattern.compile("suit_up\\(([0-9.]+), ([0-9.]+)\\)");

    @Test
    void progressHasExactEndsAndIsClamped() {
        assertEquals(0.0F, SuitUpTimeline.progress(5, 0.0F, 5, 10));
        assertEquals(1.0F, SuitUpTimeline.progress(15, 0.0F, 5, 10));
        assertEquals(0.0F, SuitUpTimeline.progress(0, 0.5F, 5, 10), "before its turn");
        assertEquals(1.0F, SuitUpTimeline.progress(400, 0.5F, 5, 10), "after a server that lagged");
    }

    /** gen_suits.py works with the same numbers, so the preview shows what the game does. */
    @Test
    void progressSlowsDownBeforeItStops() {
        assertEquals(0.75F, SuitUpTimeline.progress(10, 0.0F, 5, 10), 1.0E-6F);
        assertEquals(0.4375F, SuitUpTimeline.progress(7, 0.5F, 5, 10), 1.0E-6F, "between two ticks");
        float first = SuitUpTimeline.progress(6, 0.0F, 5, 10);
        float last = 1.0F - SuitUpTimeline.progress(14, 0.0F, 5, 10);
        assertTrue(last < first / 5, "the last tick moves much less than the first");
        float before = 0.0F;
        for (int tick = 5; tick <= 15; tick++) {
            float now = SuitUpTimeline.progress(tick, 0.0F, 5, 10);
            assertTrue(now >= before, "never backwards");
            before = now;
        }
    }

    @Test
    void aMovementWithoutLengthIsBeforeOrAfter() {
        assertEquals(0.0F, SuitUpTimeline.progress(4, 0.0F, 5, 0));
        assertEquals(1.0F, SuitUpTimeline.progress(5, 0.0F, 5, 0));
    }

    @Test
    void takingOffIsPuttingOnBackwards() {
        assertEquals(0.0F, SuitUpTimeline.position(0, 50, true));
        assertEquals(0.5F, SuitUpTimeline.position(25, 50, true));
        assertEquals(1.0F, SuitUpTimeline.position(50, 50, true));
        assertEquals(1.0F, SuitUpTimeline.position(500, 50, true));
        assertEquals(1.0F, SuitUpTimeline.position(0, 40, false));
        assertEquals(0.75F, SuitUpTimeline.position(10, 40, false));
        assertEquals(0.0F, SuitUpTimeline.position(41, 40, false), "stays off until the pieces are gone");
        assertEquals(0.0F, SuitUpTimeline.position(-3, 40, true), "a client clock that is a little behind");
        assertEquals(1.0F, SuitUpTimeline.position(0, 0, true));
    }

    @Test
    void shortAnimationIsDoneHalfway() {
        assertEquals(0.0F, SuitUpTimeline.shortened(0.0F, true));
        assertEquals(0.5F, SuitUpTimeline.shortened(0.25F, true));
        assertEquals(1.0F, SuitUpTimeline.shortened(0.5F, true));
        assertEquals(1.0F, SuitUpTimeline.shortened(1.0F, true));
    }

    @Test
    void shortAnimationOffStartsAtOnceAndIsDoneHalfway() {
        assertEquals(1.0F, SuitUpTimeline.shortened(1.0F, false));
        assertEquals(0.5F, SuitUpTimeline.shortened(0.75F, false));
        assertEquals(0.0F, SuitUpTimeline.shortened(0.5F, false));
        assertEquals(0.0F, SuitUpTimeline.shortened(0.0F, false));
    }

    @Test
    void everyGroupLandsOnceInBothDirections() {
        for (SuitUpTimeline timeline : SuitUpTimeline.values()) {
            for (SuitUpMethod method : SuitUpMethod.values()) {
                for (boolean on : new boolean[] {true, false}) {
                    int ticks = method.ticks(on);
                    int clacks = 0;
                    for (int tick = 1; tick <= ticks; tick++) {
                        float from = SuitUpTimeline.position(tick - 1, ticks, on);
                        if (timeline.landsBetween(from, SuitUpTimeline.position(tick, ticks, on))) {
                            clacks++;
                        }
                    }
                    assertEquals(6, clacks, timeline + " " + method + (on ? " on" : " off"));
                }
            }
            assertFalse(timeline.landsBetween(1.0F, 1.0F));
        }
    }

    @Test
    void everyMethodTakesItsTime() {
        assertEquals(120, SuitUpMethod.MANUAL.ticksOn("mark_1", true));
        assertEquals(60, SuitUpMethod.MANUAL.ticksOn("mark_1", false));
        assertEquals(100, SuitUpMethod.MANUAL.ticksOn("mark_2", true));
        assertEquals(100, SuitUpMethod.MANUAL.ticksOn("mark_3", true));
        assertEquals(60, SuitUpMethod.MANUAL.ticksOn("mark_5", true));
        assertEquals(60, SuitUpMethod.MANUAL.ticksOn("mark_6", true));
        assertEquals(50, SuitUpMethod.SUITCASE.ticksOn("mark_5", true));
        assertEquals(40, SuitUpMethod.SUITCASE.ticks(false));
        assertEquals(90, SuitUpMethod.GANTRY.ticksOn("mark_2", true));
        assertEquals(90, SuitUpMethod.GANTRY.ticksOn("mark_3", true));
        assertEquals(50, SuitUpMethod.GANTRY.ticksOn("mark_6", true));
    }

    @Test
    void theRightEquipmentIsFasterThanByHandForEveryMark() {
        for (String mark : new String[] {"mark_1", "mark_2", "mark_3", "mark_5", "mark_6"}) {
            assertTrue(SuitUpMethod.MANUAL.fits(mark), mark);
            int byHand = SuitUpMethod.MANUAL.ticksOn(mark, false);
            int equipment = 0;
            for (SuitUpMethod method : SuitUpMethod.values()) {
                if (method != SuitUpMethod.MANUAL && method.fits(mark)) {
                    equipment++;
                    assertTrue(method.ticksOn(mark, true) < byHand,
                        mark + ": " + method + " takes " + method.ticksOn(mark, true) + " ticks and by hand it takes " + byHand);
                }
            }
            assertEquals(mark.equals("mark_1") ? 0 : 1, equipment, "ways besides by hand for " + mark);
        }
    }

    /** The clacks are played by the server and the plates are moved by the render layers; here they meet. */
    @Test
    void platesLandWhenTheirSoundIsPlayed() throws IOException {
        for (String mark : new String[] {"mark_1", "mark_2", "mark_3", "mark_5", "mark_6"}) {
            boolean unfolds = mark.equals("mark_5");
            Map<Integer, Float> ends = new TreeMap<>();
            for (String piece : new String[] {"helmet", "chestplate", "leggings", "boots"}) {
                JsonObject overrides = JsonParser.parseString(Files.readString(LAYERS.resolve(mark + "_" + piece + "_primary.json")))
                    .getAsJsonObject().getAsJsonObject("overrides");
                for (String part : overrides.keySet()) {
                    int group = group(piece, part, unfolds);
                    for (var expression : overrides.getAsJsonObject(part).entrySet()) {
                        Matcher call = CALL.matcher(expression.getValue().getAsString());
                        assertTrue(call.find(), mark + " " + part + " " + expression.getKey() + " waits for the suit-up");
                        do {
                            assertTrue(Float.parseFloat(call.group(1)) < Float.parseFloat(call.group(2)), call.group());
                            ends.merge(group, Float.parseFloat(call.group(2)), Math::max);
                        } while (call.find());
                    }
                }
            }
            float[] found = new float[ends.size()];
            int n = 0;
            for (float end : ends.values()) {
                found[n++] = end;
            }
            assertArrayEquals((unfolds ? SuitUpTimeline.UNFOLD : SuitUpTimeline.BOTTOM_UP).landings(), found, 1.0E-6F, mark);
        }
    }

    /** The place in {@link SuitUpTimeline#landings} of the group a moving part belongs to. */
    private static int group(String piece, String part, boolean unfolds) {
        boolean trunk = part.startsWith("body");
        return switch (piece) {
            case "helmet" -> part.contains("visor") || part.contains("face") ? 5 : 4;
            case "chestplate" -> unfolds ? (trunk ? 0 : 1) : (trunk ? 2 : 3);
            case "leggings" -> unfolds ? (trunk ? 1 : 2) : 1;
            default -> unfolds ? 3 : 0;
        };
    }
}
