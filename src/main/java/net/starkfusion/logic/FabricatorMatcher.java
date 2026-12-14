package net.starkfusion.logic;

/** Matches counted ingredients against a fixed set of input slots. No Minecraft types, so it is JUnit-testable. */
public final class FabricatorMatcher {
    private FabricatorMatcher() {
    }

    /**
     * Assigns slots to ingredients greedily in ingredient order. Each ingredient must receive exactly {@code needed[i]}
     * items, a slot can cover only one ingredient, and every non-empty slot must be used (strict, like shapeless recipes).
     *
     * @param slotCounts   stack size per slot, 0 for an empty slot
     * @param slotMatches  {@code [slot][ingredient]}: whether the slot's stack fits the ingredient
     * @param needed       required count per ingredient
     * @return {@code take[slot][ingredient]}, or {@code null} when the input does not match
     */
    public static int[][] match(int[] slotCounts, boolean[][] slotMatches, int[] needed) {
        int slots = slotCounts.length;
        int[][] take = new int[slots][needed.length];
        boolean[] used = new boolean[slots];
        for (int ingredient = 0; ingredient < needed.length; ingredient++) {
            int remaining = needed[ingredient];
            for (int slot = 0; slot < slots && remaining > 0; slot++) {
                if (used[slot] || slotCounts[slot] <= 0 || !slotMatches[slot][ingredient]) {
                    continue;
                }
                int amount = Math.min(remaining, slotCounts[slot]);
                take[slot][ingredient] = amount;
                remaining -= amount;
                used[slot] = true;
            }
            if (remaining > 0) {
                return null;
            }
        }
        for (int slot = 0; slot < slots; slot++) {
            if (slotCounts[slot] > 0 && !used[slot]) {
                return null;
            }
        }
        return take;
    }
}
