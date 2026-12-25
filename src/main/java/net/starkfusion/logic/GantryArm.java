package net.starkfusion.logic;

/**
 * How one arm of the assembly platform is bent. An arm stands on the middle of a side and moves in the plane through the
 * middle of the platform. Lengths are in pixels, heights from the ground under the platform, radii from its middle. Angles
 * are in radians: 0 points at the middle, a quarter turn straight up. {@code tools/textures/gen_gantry.py} has the same
 * arm for the preview.
 *
 * @param lift the height of the shoulder
 * @param upper the direction of the upper arm
 * @param fore the direction of the forearm
 * @param tool the direction of the tool
 */
public record GantryArm(float lift, float upper, float fore, float tool) {
    public static final float PLATFORM_HEIGHT = 6.0F;
    public static final float SHOULDER_RADIUS = 18.0F;
    public static final float UPPER_LENGTH = 14.0F;
    public static final float FORE_LENGTH = 12.0F;
    public static final float TOOL_LENGTH = 4.0F;
    private static final float SHOULDER_HEIGHT = 8.5F;
    private static final float FOLDED_HEIGHT = 3.25F;
    /** How far the tool draws back on its way from one group to the next. */
    private static final float DRAW_BACK = 3.0F;
    private static final float[] LANDINGS = SuitUpTimeline.BOTTOM_UP.landings();
    /** Where the tool is when a group of {@link SuitUpTimeline#BOTTOM_UP} locks: radius, and height above the platform. */
    private static final float[][] TARGETS = {{5.5F, 3}, {5.5F, 9}, {9, 18}, {9, 16}, {6, 26}, {6, 26}};

    /** {@code raised} from 0 (folded in the floor) to 1; {@code position} as in {@link SuitUpTimeline}. */
    public static GantryArm pose(float raised, float position) {
        int next = 0;
        while (next < LANDINGS.length - 1 && position > LANDINGS[next]) {
            next++;
        }
        float start = next == 0 ? 0.0F : LANDINGS[next - 1];
        float way = Math.clamp((position - start) / (LANDINGS[next] - start), 0.0F, 1.0F);
        float smooth = way * way * (3.0F - 2.0F * way);
        float[] from = TARGETS[Math.max(0, next - 1)];
        float[] to = TARGETS[next];
        double radius = from[0] + (to[0] - from[0]) * smooth + DRAW_BACK * Math.sin(Math.PI * way);
        double height = PLATFORM_HEIGHT + from[1] + (to[1] - from[1]) * smooth;

        // Two sides of the triangle shoulder, elbow, wrist are known, and the third is where the wrist has to be.
        double in = SHOULDER_RADIUS - radius - TOOL_LENGTH;
        double up = height - SHOULDER_HEIGHT;
        double reach = Math.clamp(Math.hypot(in, up), UPPER_LENGTH - FORE_LENGTH + 0.01, UPPER_LENGTH + FORE_LENGTH - 0.01);
        double line = Math.atan2(up, in);
        double upper = line + angle(UPPER_LENGTH, reach, FORE_LENGTH);
        double fore = line - angle(FORE_LENGTH, reach, UPPER_LENGTH);

        // Folded, the forearm lies back over the upper arm.
        float share = raised * raised * (3.0F - 2.0F * raised);
        return new GantryArm(FOLDED_HEIGHT + (SHOULDER_HEIGHT - FOLDED_HEIGHT) * share, (float) upper * share,
            (float) (Math.PI + (fore - Math.PI) * share), (float) Math.PI * (1.0F - share));
    }

    /** The corner between the sides {@code a} and {@code b} of a triangle. */
    private static double angle(double a, double b, double opposite) {
        return Math.acos(Math.clamp((a * a + b * b - opposite * opposite) / (2.0 * a * b), -1.0, 1.0));
    }

    public float elbowRadius() {
        return SHOULDER_RADIUS - UPPER_LENGTH * (float) Math.cos(upper);
    }

    public float elbowHeight() {
        return lift + UPPER_LENGTH * (float) Math.sin(upper);
    }

    public float wristRadius() {
        return elbowRadius() - FORE_LENGTH * (float) Math.cos(fore);
    }

    public float wristHeight() {
        return elbowHeight() + FORE_LENGTH * (float) Math.sin(fore);
    }

    public float tipRadius() {
        return wristRadius() - TOOL_LENGTH * (float) Math.cos(tool);
    }

    public float tipHeight() {
        return wristHeight() + TOOL_LENGTH * (float) Math.sin(tool);
    }
}
