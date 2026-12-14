package net.starkfusion.logic;

/** Palladium poisoning maths. Pure Java so it can be unit tested without Minecraft. */
public final class ToxicityModel {
    public static final double MAX = 200.0;
    /** Remedies relieve but never cure while a palladium reactor sits in the chest. */
    public static final double IMPLANT_FLOOR = 10.0;
    /** Suit drain per tick above which the implant is considered under heavy use. */
    public static final long HEAVY_DRAIN_PER_TICK = 100;

    private static final double BASE_GAIN_PER_TICK = 1.0 / 1200;
    private static final double[] STAGE_THRESHOLDS = {25.0, 50.0, 75.0, 100.0};

    private ToxicityModel() {
    }

    /** Toxicity gained per tick. Zero unless the player carries a burning implanted palladium reactor. */
    public static double gainPerTick(boolean implantedPalladium, long suitDrainPerTick, boolean chlorophyllActive) {
        if (!implantedPalladium) {
            return 0.0;
        }
        double gain = BASE_GAIN_PER_TICK;
        if (suitDrainPerTick > HEAVY_DRAIN_PER_TICK) {
            gain *= 3;
        }
        if (chlorophyllActive) {
            gain *= 0.5;
        }
        return gain;
    }

    /** Lowers toxicity by {@code amount}, but not below the implant floor while implanted, and never below zero. */
    public static double applyRemedy(double toxicity, double amount, boolean implantedPalladium) {
        double floor = implantedPalladium ? IMPLANT_FLOOR : 0.0;
        double lowered = Math.max(toxicity - amount, floor);
        return clamp(Math.min(toxicity, lowered));
    }

    /** Stage 0 (below 25) up to 4 (100 and above). */
    public static int stage(double toxicity) {
        double value = clamp(toxicity);
        int stage = 0;
        for (double threshold : STAGE_THRESHOLDS) {
            if (value >= threshold) {
                stage++;
            }
        }
        return stage;
    }

    public static double clamp(double toxicity) {
        return Math.max(0.0, Math.min(MAX, toxicity));
    }
}
