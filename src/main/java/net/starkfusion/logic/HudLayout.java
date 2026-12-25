package net.starkfusion.logic;

/** Where the rows of the suit HUD go when something of the game's own needs the same place. All in GUI pixels. */
public final class HudLayout {
    /** Chat top when the chat is not open. */
    public static final int NO_CHAT = Integer.MAX_VALUE;
    private static final int GAP = 2;
    /** The game keeps this much free under the chat. */
    private static final int UNDER_CHAT = 40;

    private HudLayout() {
    }

    /**
     * The top of rows that would like to be at {@code top} and end at {@code right}: under the boss bars when those are in
     * the way, which happens on narrow screens. {@code bossBottom} is 0 without a boss.
     */
    public static int top(int top, int right, int bossLeft, int bossBottom) {
        return top < bossBottom && right + GAP > bossLeft ? bossBottom + GAP : top;
    }

    /** The highest an open chat reaches when it is full. {@code chatHeight} is before the chat's own scale. */
    public static int chatTop(int screenHeight, int chatHeight, double chatScale) {
        return screenHeight - UNDER_CHAT - (int) Math.ceil(chatHeight * chatScale);
    }

    /** Whether the chat covers some of a row. */
    public static boolean isCovered(int top, int height, int chatTop) {
        return top + height > chatTop;
    }
}
