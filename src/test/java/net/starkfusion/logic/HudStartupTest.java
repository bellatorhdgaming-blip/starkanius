package net.starkfusion.logic;

import static org.junit.jupiter.api.Assertions.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.starkfusion.logic.HudStartup.Reading;
import net.starkfusion.logic.HudStartup.Step;
import org.junit.jupiter.api.Test;

class HudStartupTest {
    private static final Reading NOTHING = new Reading(false, false, false, false, false, false);
    private static final Reading JOINED = new Reading(true, true, false, true, true, false);
    private static final Reading GOING_ON = new Reading(true, true, true, false, false, false);
    private static final Reading COMING_OFF = new Reading(true, true, true, false, false, true);
    private static final Reading GOING_ON_OPEN = new Reading(true, false, true, false, false, false);
    private static final Reading READY = new Reading(true, true, false, true, false, false);
    private static final Reading OPEN = new Reading(true, false, false, true, false, false);
    private static final Reading NO_HELMET = new Reading(false, false, false, false, false, false);
    private static final Reading PARTIAL = new Reading(true, true, false, false, false, false);
    private static final Reading PARTIAL_OPEN = new Reading(true, false, false, false, false, false);

    private final HudStartup hud = new HudStartup();

    /** The steps that appeared, by the number of the reading (from 0) they appeared at. */
    private Map<Integer, Step> run(Reading reading, int ticks, int duration) {
        Map<Integer, Step> steps = new LinkedHashMap<>();
        for (int i = 0; i < ticks; i++) {
            Step step = hud.tick(reading, duration);
            if (step != null) {
                steps.put(i, step);
            }
        }
        return steps;
    }

    private Map<Integer, Step> run(Reading reading, int ticks) {
        return run(reading, ticks, HudStartup.DURATION);
    }

    private void assertDark(String message) {
        for (Step step : Step.values()) {
            assertFalse(hud.shows(step), message + ": " + step);
        }
        assertFalse(hud.running(), message);
    }

    private void assertFinished(String message) {
        for (Step step : Step.values()) {
            assertTrue(hud.shows(step), message + ": " + step);
        }
        assertFalse(hud.running(), message);
        assertEquals(1.0F, hud.frameProgress(0.0F), message);
    }

    @Test
    void stepsComeInOrderOverThirtyTicksWhenTheSuitIsReady() {
        assertEquals(Map.of(), run(GOING_ON, 50));
        assertDark("while the suit goes on");
        assertEquals(Map.of(0, Step.FRAME, 7, Step.POWER, 15, Step.FLIGHT, 22, Step.WEAPONS, 30, Step.MESSAGE), run(READY, 100));
        assertFinished("at the end");
    }

    @Test
    void whatIsVisibleAtEachTick() {
        run(GOING_ON, 5);
        for (int tick = 0; tick <= 30; tick++) {
            hud.tick(READY, HudStartup.DURATION);
            assertTrue(hud.shows(Step.FRAME));
            assertEquals(tick >= 7, hud.shows(Step.POWER), "power at " + tick);
            assertEquals(tick >= 15, hud.shows(Step.FLIGHT), "flight at " + tick);
            assertEquals(tick >= 22, hud.shows(Step.WEAPONS), "weapons at " + tick);
            assertEquals(tick >= 30, hud.shows(Step.MESSAGE), "message at " + tick);
            assertEquals(tick < 30, hud.running(), "running at " + tick);
        }
    }

    @Test
    void theFrameGrowsUntilThePowerShows() {
        run(GOING_ON, 1);
        run(READY, 1);
        assertEquals(0.0F, hud.frameProgress(0.0F));
        run(READY, 3);
        assertEquals(3.5F / 7.0F, hud.frameProgress(0.5F), 1.0E-6F);
        run(READY, 4);
        assertEquals(1.0F, hud.frameProgress(0.5F));
    }

    @Test
    void theShortOneTakesHalfTheTimeInTheSameOrder() {
        run(GOING_ON, 5);
        assertEquals(Map.of(0, Step.FRAME, 3, Step.POWER, 7, Step.FLIGHT, 11, Step.WEAPONS, 15, Step.MESSAGE),
            run(READY, 60, HudStartup.SHORT_DURATION));
    }

    @Test
    void theSettingChangedHalfwayDoesNotDisturbTheOneThatRuns() {
        run(GOING_ON, 5);
        run(READY, 5);
        assertEquals(List.of(Step.POWER, Step.FLIGHT, Step.WEAPONS, Step.MESSAGE),
            List.copyOf(run(READY, 60, HudStartup.SHORT_DURATION).values()));
        assertFinished("once");
    }

    @Test
    void waitsForAnOpenMask() {
        run(GOING_ON_OPEN, 50);
        assertEquals(Map.of(), run(OPEN, 200));
        assertDark("mask open");
        assertEquals(5, run(READY, 60).size());
    }

    @Test
    void startsWhenTheMaskCloses() {
        run(JOINED, 3);
        run(OPEN, 10);
        assertDark("mask open");
        assertEquals(Step.FRAME, run(READY, 1).get(0));
        assertTrue(hud.running());
    }

    @Test
    void openingTheMaskInterruptsAndClosingItStartsFromTheBeginning() {
        run(GOING_ON, 5);
        assertEquals(2, run(READY, 10).size());
        assertEquals(Map.of(), run(OPEN, 1));
        assertDark("interrupted");
        assertEquals(Map.of(), run(OPEN, 40));
        assertEquals(Map.of(0, Step.FRAME, 7, Step.POWER, 15, Step.FLIGHT, 22, Step.WEAPONS, 30, Step.MESSAGE), run(READY, 60));
    }

    @Test
    void takingTheHelmetOffInterrupts() {
        run(GOING_ON, 5);
        run(READY, 10);
        assertEquals(Map.of(), run(NO_HELMET, 40));
        assertDark("no helmet");
    }

    @Test
    void anotherSuitUpInterruptsAndOnlyOneSequenceFollows() {
        run(GOING_ON, 5);
        run(READY, 10);
        assertEquals(Map.of(), run(GOING_ON, 60));
        assertDark("the suit starts over");
        assertEquals(5, run(READY, 200).size());
    }

    @Test
    void joiningWithTheSuitOnShowsItFinished() {
        assertEquals(Map.of(), run(NOTHING, 1));
        assertEquals(Map.of(), run(JOINED, 1));
        assertFinished("at once");
        assertEquals(Map.of(), run(READY, 60));
    }

    @Test
    void joiningWithTheMaskOpenWaitsForIt() {
        run(new Reading(true, false, false, true, true, false), 5);
        assertDark("mask open");
        assertEquals(5, run(READY, 60).size());
    }

    @Test
    void joiningWhileASuitGoesOnStillGetsTheSequence() {
        run(new Reading(true, true, true, false, true, false), 5);
        assertDark("on its way");
        assertEquals(5, run(READY, 60).size());
    }

    @Test
    void theLastPieceByHandWaitsForNewsOfTheSuitUp() {
        run(NO_HELMET, 5);
        assertEquals(Map.of(), run(READY, 5));
        assertDark("the server has not answered yet");
        run(GOING_ON, 60);
        assertEquals(5, run(READY, 60).size());
    }

    @Test
    void aSuitWithoutASuitUpIsShownFinishedAfterTheWait() {
        run(NO_HELMET, 5);
        assertEquals(Map.of(), run(READY, HudStartup.SUIT_UP_WAIT));
        assertDark("waiting");
        assertEquals(Map.of(), run(READY, 1));
        assertFinished("nothing came");
    }

    @Test
    void someOfThePiecesHaveAFinishedHudAndOnlyTheMaskStartsIt() {
        run(NO_HELMET, 5);
        assertEquals(Map.of(), run(PARTIAL, 1));
        assertFinished("helmet and chest");
        run(PARTIAL_OPEN, 3);
        assertDark("mask open");
        assertEquals(5, run(PARTIAL, 60).size());
    }

    @Test
    void aSuitUpThatWasCutShortDoesNotCountAsFinished() {
        run(GOING_ON, 20);
        assertEquals(Map.of(), run(PARTIAL, 60));
        assertFinished("no sequence");
    }

    @Test
    void aSuitThatWasRefusedToComeOffIsShownFinishedAtOnce() {
        run(JOINED, 3);
        assertEquals(Map.of(), run(COMING_OFF, 40));
        assertDark("on its way off");
        assertEquals(Map.of(), run(READY, 1));
        assertFinished("it never came off");
        assertEquals(Map.of(), run(READY, 60));
    }

    @Test
    void resetForgetsEverything() {
        run(OPEN, 3);
        hud.reset();
        assertDark("reset");
        assertEquals(Map.of(), run(JOINED, 40));
        assertFinished("the open mask from before is forgotten");
    }
}
