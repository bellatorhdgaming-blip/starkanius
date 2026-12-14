package net.starkfusion.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ModuleBudgetTest {
    @Test
    void duplicateRejected() {
        assertFalse(ModuleBudget.canInstall(List.of(SuitModule.REPULSOR), SuitModule.REPULSOR, 10));
    }

    @Test
    void overBudgetRejected() {
        assertFalse(ModuleBudget.canInstall(List.of(SuitModule.REPULSOR, SuitModule.UNIBEAM), SuitModule.LASER, 6));
    }

    @Test
    void exactBudgetAccepted() {
        assertTrue(ModuleBudget.canInstall(List.of(SuitModule.REPULSOR, SuitModule.UNIBEAM), SuitModule.ARMOR_PLATING, 7));
        assertEquals(7, ModuleBudget.used(List.of(SuitModule.REPULSOR, SuitModule.UNIBEAM, SuitModule.ARMOR_PLATING)));
    }

    @Test
    void markPresetsFillBudget() {
        assertEquals(Map.of(
            "mark_1", new ModuleBudget.Preset(4, List.of(SuitModule.FLAMETHROWER, SuitModule.ROCKET_BOOSTER, SuitModule.ARMOR_PLATING)),
            "mark_2", new ModuleBudget.Preset(5, List.of(SuitModule.REPULSOR, SuitModule.UNIBEAM)),
            "mark_3", new ModuleBudget.Preset(7, List.of(SuitModule.REPULSOR, SuitModule.UNIBEAM, SuitModule.ARMOR_PLATING)),
            "mark_5", new ModuleBudget.Preset(4, List.of(SuitModule.REPULSOR, SuitModule.LASER)),
            "mark_6", new ModuleBudget.Preset(7, List.of(SuitModule.REPULSOR, SuitModule.UNIBEAM, SuitModule.LASER))
        ), ModuleBudget.PRESETS);
        ModuleBudget.PRESETS.forEach((mark, preset) ->
            assertEquals(preset.capacity(), ModuleBudget.used(preset.modules()), mark + " modules must fill its budget exactly"));
    }

    @Test
    void moduleCostsAndTiers() {
        assertEquals(1, SuitModule.FLAMETHROWER.cost());
        assertEquals(ReactorTier.T1_CAVE, SuitModule.FLAMETHROWER.minTier());
        assertEquals(1, SuitModule.ROCKET_BOOSTER.cost());
        assertEquals(ReactorTier.T1_CAVE, SuitModule.ROCKET_BOOSTER.minTier());
        assertEquals(2, SuitModule.ARMOR_PLATING.cost());
        assertEquals(ReactorTier.NONE, SuitModule.ARMOR_PLATING.minTier());
        assertEquals(2, SuitModule.REPULSOR.cost());
        assertEquals(ReactorTier.T1_CAVE, SuitModule.REPULSOR.minTier());
        assertEquals(2, SuitModule.LASER.cost());
        assertEquals(ReactorTier.T2_PALLADIUM, SuitModule.LASER.minTier());
        assertEquals(3, SuitModule.UNIBEAM.cost());
        assertEquals(ReactorTier.T2_PALLADIUM, SuitModule.UNIBEAM.minTier());
        assertEquals("rocket_booster", SuitModule.ROCKET_BOOSTER.getSerializedName());
        assertEquals(SuitModule.LASER, SuitModule.byName("laser").orElseThrow());
    }
}
