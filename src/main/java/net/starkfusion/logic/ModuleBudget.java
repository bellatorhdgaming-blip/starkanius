package net.starkfusion.logic;

import java.util.List;
import java.util.Map;

/**
 * The module budget of a chestplate: installed modules may not repeat and their costs may not add up past the
 * capacity. {@link #PRESETS} holds every Mark suit's capacity and default modules; the suit_set JSON must match it.
 */
public final class ModuleBudget {
    /** A Mark suit's module capacity and the modules it leaves the fabricator with. */
    public record Preset(int capacity, List<SuitModule> modules) {
        public Preset {
            modules = List.copyOf(modules);
        }
    }

    /** Mark id (as in {@code stark_fusion:<id>_chestplate}) to its preset. The default modules fill the budget exactly. */
    public static final Map<String, Preset> PRESETS = Map.of(
        "mark_1", new Preset(4, List.of(SuitModule.FLAMETHROWER, SuitModule.ROCKET_BOOSTER, SuitModule.ARMOR_PLATING)),
        "mark_2", new Preset(5, List.of(SuitModule.REPULSOR, SuitModule.UNIBEAM)),
        "mark_3", new Preset(7, List.of(SuitModule.REPULSOR, SuitModule.UNIBEAM, SuitModule.ARMOR_PLATING)),
        "mark_5", new Preset(4, List.of(SuitModule.REPULSOR, SuitModule.LASER)),
        "mark_6", new Preset(7, List.of(SuitModule.REPULSOR, SuitModule.UNIBEAM, SuitModule.LASER)));

    private ModuleBudget() {
    }

    /** Budget points taken by {@code modules}. */
    public static int used(List<SuitModule> modules) {
        int sum = 0;
        for (SuitModule module : modules) {
            sum += module.cost();
        }
        return sum;
    }

    /** False when {@code add} is already installed or would take the total past {@code capacity}. */
    public static boolean canInstall(List<SuitModule> installed, SuitModule add, int capacity) {
        return !installed.contains(add) && used(installed) + add.cost() <= capacity;
    }
}
