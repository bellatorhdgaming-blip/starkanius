package net.starkfusion;

import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.starkfusion.logic.JarvisAlert;
import net.starkfusion.logic.SoundNames;

/** Sound events, one for each of {@link SoundNames#ALL}. Those that are only used from JSON have no constant here. */
public final class SFSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, StarkFusion.MOD_ID);
    private static final Map<String, Supplier<SoundEvent>> BY_NAME = SoundNames.ALL.stream()
        .collect(Collectors.toUnmodifiableMap(name -> name, SFSounds::register));

    /** An ordinary JARVIS notice. */
    public static final Supplier<SoundEvent> JARVIS_NOTICE = sound("jarvis.notice");
    /** A JARVIS warning: backup power, icing and blood toxicity. */
    public static final Supplier<SoundEvent> JARVIS_WARNING = sound("jarvis.warning");
    /** Suit power is critical. */
    public static final Supplier<SoundEvent> JARVIS_CRITICAL = sound("jarvis.critical");

    /** A module goes into a chestplate in the suit workbench, or the plates of a suit that goes on click into place. */
    public static final Supplier<SoundEvent> SUIT_ATTACH = sound("suit.attach");

    /** The Mark V case unfolds or folds up. */
    public static final Supplier<SoundEvent> CASE_UNFOLD = sound("suit.case_unfold");

    /** A superhero landing. */
    public static final Supplier<SoundEvent> FLIGHT_LAND = sound("flight.land");

    public static final Supplier<SoundEvent> FABRICATOR_LOOP = sound("machine.fabricator_loop");
    public static final Supplier<SoundEvent> MACHINE_DONE = sound("machine.done");
    public static final Supplier<SoundEvent> REACTOR_START = sound("reactor.start");
    public static final Supplier<SoundEvent> REACTOR_LOOP = sound("reactor.loop");
    public static final Supplier<SoundEvent> REACTOR_STOP = sound("reactor.stop");

    private SFSounds() {
    }

    private static Supplier<SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(StarkFusion.id(name)));
    }

    private static Supplier<SoundEvent> sound(String name) {
        return Objects.requireNonNull(BY_NAME.get(name), name);
    }

    /** The sound JARVIS plays with {@code alert}. */
    public static SoundEvent forAlert(JarvisAlert alert) {
        return switch (alert) {
            case POWER_CRITICAL_5 -> JARVIS_CRITICAL.get();
            case BACKUP_POWER, ICING, TOXICITY_STAGE -> JARVIS_WARNING.get();
            default -> JARVIS_NOTICE.get();
        };
    }

    public static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }
}
