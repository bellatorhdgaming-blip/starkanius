package net.starkfusion.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.starkfusion.StarkFusion;
import net.starkfusion.power.SuitSounds;
import net.threetag.palladium.client.sound.AbilitySound;

/** Two corrections to Palladium's looping ability sounds, for the suit loops only. */
@EventBusSubscriber(modid = StarkFusion.MOD_ID, value = Dist.CLIENT)
public final class SuitLoopSounds {
    private SuitLoopSounds() {
    }

    /**
     * Palladium starts the loop on both logical sides. In singleplayer the server side runs in the same game, so the
     * loop would play twice, once from the server thread. Only the client thread's one is kept.
     */
    @SubscribeEvent
    public static void onPlaySound(PlaySoundEvent event) {
        if (event.getOriginalSound() instanceof AbilitySound sound
            && sound.getIdentifier().getNamespace().equals(StarkFusion.MOD_ID) && !Minecraft.getInstance().isSameThread()) {
            event.setSound(null);
        }
    }

    /** Ends the loops of a player who logs out, changes dimension or goes out of tracking range while firing. */
    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof LivingEntity entity) {
            SuitSounds.silence(entity);
        }
    }
}
