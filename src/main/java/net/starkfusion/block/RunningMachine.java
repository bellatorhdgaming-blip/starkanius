package net.starkfusion.block;

import net.minecraft.sounds.SoundEvent;

/** A block entity whose client side knows whether it runs, and which loop to play meanwhile. */
public interface RunningMachine {
    boolean isRunning();

    SoundEvent loopSound();
}
