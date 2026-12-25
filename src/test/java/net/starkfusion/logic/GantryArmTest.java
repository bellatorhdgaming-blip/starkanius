package net.starkfusion.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GantryArmTest {
    /** The height on the body, in pixels above the platform, that is worked on when each group locks. */
    private static final float[] LANDING_HEIGHTS = {3, 9, 18, 16, 26, 26};

    @Test
    void theToolIsAtEachGroupWhenItLocks() {
        float[] landings = SuitUpTimeline.BOTTOM_UP.landings();
        for (int i = 0; i < landings.length; i++) {
            GantryArm arm = GantryArm.pose(1.0F, landings[i]);
            assertEquals(GantryArm.PLATFORM_HEIGHT + LANDING_HEIGHTS[i], arm.tipHeight(), 0.05F, "group " + i);
        }
    }

    @Test
    void theToolNeverReachesIntoThePlayer() {
        for (int i = 0; i <= 200; i++) {
            GantryArm arm = GantryArm.pose(1.0F, i / 200.0F);
            assertTrue(arm.tipRadius() >= 5.0F && arm.tipRadius() < 15.0F, "at " + i + ": " + arm.tipRadius());
            assertTrue(arm.elbowHeight() > GantryArm.PLATFORM_HEIGHT + 3, "the elbow stays above the floor, at " + i);
        }
    }

    /** All of it, with the thickness of the elbow, lies inside the platform. */
    @Test
    void foldedArmsAreHidden() {
        for (float position : new float[] {0.0F, 0.3F, 0.7F, 1.0F}) {
            GantryArm arm = GantryArm.pose(0.0F, position);
            for (float height : new float[] {arm.lift(), arm.elbowHeight(), arm.tipHeight()}) {
                assertEquals(GantryArm.PLATFORM_HEIGHT / 2.0F, height, 0.4F);
            }
            assertTrue(arm.elbowRadius() >= 3.0F, "the four arms do not meet in the middle");
            assertTrue(arm.tipRadius() <= 23.0F, "and the tool is inside the edge, " + arm.tipRadius());
        }
    }

    @Test
    void nothingJumps() {
        GantryArm before = null;
        for (int i = 0; i <= 1000; i++) {
            GantryArm now = GantryArm.pose(1.0F, i / 1000.0F);
            assertNear(before, now, 0.35F);
            before = now;
        }
        before = null;
        for (int i = 0; i <= 200; i++) {
            GantryArm now = GantryArm.pose(i / 200.0F, 0.0F);
            assertNear(before, now, 0.8F);
            before = now;
        }
    }

    private static void assertNear(GantryArm before, GantryArm now, float limit) {
        if (before != null) {
            assertTrue(Math.hypot(now.tipHeight() - before.tipHeight(), now.tipRadius() - before.tipRadius()) < limit, now.toString());
            assertTrue(Math.hypot(now.elbowHeight() - before.elbowHeight(), now.elbowRadius() - before.elbowRadius()) < limit, now.toString());
        }
    }
}
