package net.starkfusion;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Per-world server settings, and the client's own. More settings (PvP, EMP, destruction) arrive with the workshop reactor. */
public final class SFConfig {
    public static final ModConfigSpec SERVER;
    /** How things look on this client. Nothing here may change what the server does. */
    public static final ModConfigSpec CLIENT;
    private static final ModConfigSpec.BooleanValue HARDCORE_IMPLANT;
    private static final ModConfigSpec.DoubleValue TOXICITY_GAIN_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue REACTOR_CAPACITY_MULTIPLIER;
    private static final ModConfigSpec.BooleanValue SHORT_SUIT_UP;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        HARDCORE_IMPLANT = builder
            .comment("When an implanted reactor is empty, also take 1 damage every 40 ticks (on top of slowness II and weakness II).")
            .define("hardcoreImplant", false);
        TOXICITY_GAIN_MULTIPLIER = builder
            .comment("Multiplier for how fast palladium toxicity builds up.")
            .defineInRange("toxicityGainMultiplier", 1.0, 0.0, 100.0);
        REACTOR_CAPACITY_MULTIPLIER = builder
            .comment("Multiplier for the suit battery capacity of every reactor tier.")
            .defineInRange("reactorCapacityMultiplier", 1.0, 0.01, 100.0);
        SERVER = builder.build();

        ModConfigSpec.Builder client = new ModConfigSpec.Builder();
        SHORT_SUIT_UP = client
            .comment("Show the suit-up animation at double speed. Only what you see: weapons and flight are ready at the same time as before.")
            .define("shortSuitUpAnimation", false);
        CLIENT = client.build();
    }

    private SFConfig() {
    }

    public static boolean hardcoreImplant() {
        return SERVER.isLoaded() && HARDCORE_IMPLANT.get();
    }

    public static double toxicityGainMultiplier() {
        return SERVER.isLoaded() ? TOXICITY_GAIN_MULTIPLIER.get() : 1.0;
    }

    public static double reactorCapacityMultiplier() {
        return SERVER.isLoaded() ? REACTOR_CAPACITY_MULTIPLIER.get() : 1.0;
    }

    /** Only for drawing on the client; the file is never loaded on a dedicated server. */
    public static boolean shortSuitUp() {
        return CLIENT.isLoaded() && SHORT_SUIT_UP.get();
    }

    /** Test hooks: GameTests change a value for one test; the spec stores it in memory and never writes the file. */
    public static void setForTest(boolean hardcore, double toxicityGain, double capacity) {
        HARDCORE_IMPLANT.set(hardcore);
        TOXICITY_GAIN_MULTIPLIER.set(toxicityGain);
        REACTOR_CAPACITY_MULTIPLIER.set(capacity);
    }
}
