package net.starkfusion.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.starkfusion.StarkFusion;
import net.starkfusion.block.RunningMachine;

/** Plays the loop of running machines near the player, at most one per machine. */
public final class MachineSounds {
    private static final float VOLUME = 0.3F;
    /** A little past the 16 blocks a sound carries, so a far machine does not take up a sound channel. */
    private static final double RANGE = 20.0;
    /** How often a loop the sound engine refused or dropped (muted, no free channel, reloaded) is tried again. */
    private static final int RETRY_TICKS = 20;

    private static final Map<BlockEntity, Loop> LOOPS = new HashMap<>();

    private MachineSounds() {
    }

    /** Client tick of a machine. */
    public static <T extends BlockEntity & RunningMachine> void tick(T machine) {
        if (!audible(machine)) {
            return;
        }
        Loop loop = LOOPS.get(machine);
        var sounds = Minecraft.getInstance().getSoundManager();
        if (loop != null && (sounds.isActive(loop) || machine.getLevel().getGameTime() % RETRY_TICKS != 0)) {
            return;
        }
        loop = new Loop(machine, machine);
        LOOPS.put(machine, loop);
        sounds.play(loop);
    }

    private static <T extends BlockEntity & RunningMachine> boolean audible(T machine) {
        return audible(machine, machine);
    }

    private static boolean audible(BlockEntity entity, RunningMachine machine) {
        LocalPlayer player = Minecraft.getInstance().player;
        return machine.isRunning() && !entity.isRemoved() && player != null && player.level() == entity.getLevel()
            && player.position().closerThan(Vec3.atCenterOf(entity.getBlockPos()), RANGE);
    }

    private static final class Loop extends AbstractTickableSoundInstance {
        private final BlockEntity entity;
        private final RunningMachine machine;

        Loop(BlockEntity entity, RunningMachine machine) {
            super(machine.loopSound(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            this.entity = entity;
            this.machine = machine;
            looping = true;
            delay = 0;
            volume = VOLUME;
            x = entity.getBlockPos().getX() + 0.5;
            y = entity.getBlockPos().getY() + 0.5;
            z = entity.getBlockPos().getZ() + 0.5;
        }

        @Override
        public void tick() {
            if (!audible(entity, machine)) {
                stop();
                LOOPS.remove(entity, this);
            }
        }
    }

    @EventBusSubscriber(modid = StarkFusion.MOD_ID, value = Dist.CLIENT)
    public static final class Events {
        private Events() {
        }

        /** The game stops every sound with the level; forget its machines too. */
        @SubscribeEvent
        public static void onUnload(LevelEvent.Unload event) {
            if (event.getLevel().isClientSide()) {
                LOOPS.keySet().removeIf(entity -> entity.getLevel() == event.getLevel());
            }
        }
    }
}
