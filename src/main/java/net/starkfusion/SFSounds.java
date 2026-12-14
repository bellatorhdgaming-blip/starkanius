package net.starkfusion;

import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Sound events. The JARVIS sounds are placeholders that point at vanilla sounds in {@code sounds.json}. */
public final class SFSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, StarkFusion.MOD_ID);

    /** An ordinary JARVIS notice. */
    public static final Supplier<SoundEvent> JARVIS_NOTICE = register("jarvis.notice");
    /** A JARVIS warning: critical power, backup power, icing and blood toxicity. */
    public static final Supplier<SoundEvent> JARVIS_WARNING = register("jarvis.warning");

    private SFSounds() {
    }

    private static Supplier<SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(StarkFusion.id(name)));
    }

    public static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }
}
