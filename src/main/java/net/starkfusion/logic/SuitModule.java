package net.starkfusion.logic;

import java.util.Locale;
import java.util.Optional;

/**
 * A suit module: one ability a chestplate can carry. Each costs part of the suit's module budget and only works when the
 * wearer's reactor is at least {@link #minTier()}. Pure Java so it can be unit tested without Minecraft.
 */
public enum SuitModule {
    FLAMETHROWER(1, ReactorTier.T1_CAVE),
    ROCKET_BOOSTER(1, ReactorTier.T1_CAVE),
    ARMOR_PLATING(2, ReactorTier.NONE),
    REPULSOR(2, ReactorTier.T1_CAVE),
    LASER(2, ReactorTier.T2_PALLADIUM),
    UNIBEAM(3, ReactorTier.T2_PALLADIUM);

    private final int cost;
    private final ReactorTier minTier;

    SuitModule(int cost, ReactorTier minTier) {
        this.cost = cost;
        this.minTier = minTier;
    }

    /** Budget points the module takes. */
    public int cost() {
        return cost;
    }

    /** The weakest reactor that can run the module. */
    public ReactorTier minTier() {
        return minTier;
    }

    /** The id the module is saved under: the enum name in lower case, e.g. {@code rocket_booster}. */
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** True when a reactor of {@code tier} is strong enough for this module. */
    public boolean runsOn(ReactorTier tier) {
        return tier.ordinal() >= minTier.ordinal();
    }

    public static Optional<SuitModule> byName(String name) {
        for (SuitModule module : values()) {
            if (module.getSerializedName().equals(name)) {
                return Optional.of(module);
            }
        }
        return Optional.empty();
    }
}
