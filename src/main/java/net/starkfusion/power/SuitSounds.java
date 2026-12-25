package net.starkfusion.power;

import net.minecraft.world.entity.LivingEntity;
import net.starkfusion.StarkFusion;
import net.threetag.palladium.power.EntityPowerHandler;
import net.threetag.palladium.power.PowerInstance;
import net.threetag.palladium.power.PowerUtil;
import net.threetag.palladium.power.ability.AbilityInstance;
import net.threetag.palladium.power.ability.PlaySoundAbility;

/** Helpers for the looping {@code palladium:play_sound} abilities in the suit powers. */
public final class SuitSounds {
    private SuitSounds() {
    }

    /**
     * Turns off the looping sound abilities of {@code entity}. Palladium's loop ends when its ability is off or the
     * entity is dead, but not when the entity is gone, so without this a player who leaves mid-shot keeps sounding.
     */
    public static void silence(LivingEntity entity) {
        EntityPowerHandler handler = PowerUtil.getPowerHandler(entity);
        if (handler == null) {
            return;
        }
        for (PowerInstance power : handler.getPowers()) {
            if (!power.getPowerId().getNamespace().equals(StarkFusion.MOD_ID)) {
                continue;
            }
            for (AbilityInstance<?> ability : power.getAbilities().values()) {
                if (ability.getAbility() instanceof PlaySoundAbility sound && sound.looping) {
                    ability.disable(entity);
                }
            }
        }
    }
}
