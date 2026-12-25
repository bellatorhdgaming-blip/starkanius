package net.starkfusion.attachment;

import java.util.function.Supplier;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.starkfusion.StarkFusion;
import net.starkfusion.logic.FlightLimiter;
import net.starkfusion.logic.SuitIcing;

public final class SFAttachments {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, StarkFusion.MOD_ID);

    /** The implanted reactor. Persisted, and copied on death because the implant stays in the body. */
    public static final Supplier<AttachmentType<ImplantData>> IMPLANT = ATTACHMENTS.register("implant",
        () -> AttachmentType.builder(() -> ImplantData.EMPTY)
            .serialize(ImplantData.CODEC, data -> !data.isEmpty())
            .copyOnDeath()
            .sync(ImplantData.STREAM_CODEC)
            .build());

    /** Palladium poisoning. Persisted, kept on death, and synced to the owner so the client knows the stage. */
    public static final Supplier<AttachmentType<ToxicityData>> TOXICITY = ATTACHMENTS.register("toxicity",
        () -> AttachmentType.builder(() -> ToxicityData.EMPTY)
            .serialize(ToxicityData.CODEC, data -> !data.isEmpty())
            .copyOnDeath()
            .sync((holder, to) -> holder == to, ToxicityData.STREAM_CODEC)
            .build());

    /** FE the suit drained last tick. Written each tick by the suit power ticker; never saved or synced. */
    public static final Supplier<AttachmentType<Long>> LAST_SUIT_DRAIN = ATTACHMENTS.register("last_suit_drain",
        () -> AttachmentType.builder(() -> 0L).build());

    /**
     * Suit power the server has worked out but not yet written into the worn chest item, see
     * {@code SuitPowerBuffer}. Never saved or synced; flushed on logout and death.
     */
    public static final Supplier<AttachmentType<PendingSuitPower>> PENDING_SUIT_POWER = ATTACHMENTS.register("pending_suit_power",
        () -> AttachmentType.builder(() -> PendingSuitPower.NONE).build());

    /**
     * Continuous-flight limiter state, including the per-tick flight counter. Never saved (a relog simply ends the
     * cooldown) and never synced: only the {@link #FLIGHT_COOLDOWN} flag the client needs is sent. Write it through
     * {@code SuitPowerTicker.setLimiter}, which keeps {@link #FLIGHT_COOLDOWN} in step.
     */
    public static final Supplier<AttachmentType<FlightLimiter>> FLIGHT_LIMITER = ATTACHMENTS.register("flight_limiter",
        () -> AttachmentType.builder(() -> FlightLimiter.IDLE).build());

    /**
     * Whether a T1 flight cooldown is running, mirrored from {@link #FLIGHT_LIMITER} only when it flips. Never saved,
     * synced to the owner so the {@code stark_fusion:can_fly} condition agrees on both sides.
     */
    public static final Supplier<AttachmentType<Boolean>> FLIGHT_COOLDOWN = ATTACHMENTS.register("flight_cooldown",
        () -> AttachmentType.builder(() -> false)
            .sync((holder, to) -> holder == to, ByteBufCodecs.BOOL)
            .build());

    /**
     * Altitude icing of a Mark II suit, including the per-tick climb counter. Never saved (a relog thaws the suit) and
     * never synced: only the {@link #ICED} flag the client needs is sent, so climbing does not send a packet each tick.
     * Write it through {@code IcingTracker.set}, which keeps {@link #ICED} in step.
     */
    public static final Supplier<AttachmentType<SuitIcing>> ICING = ATTACHMENTS.register("icing",
        () -> AttachmentType.builder(() -> SuitIcing.CLEAR).build());

    /**
     * Whether the suit is iced, mirrored from {@link #ICING} only when it flips. Never saved, synced to the owner so the
     * {@code stark_fusion:can_fly} condition agrees on both sides.
     */
    public static final Supplier<AttachmentType<Boolean>> ICED = ATTACHMENTS.register("iced",
        () -> AttachmentType.builder(() -> false)
            .sync((holder, to) -> holder == to, ByteBufCodecs.BOOL)
            .build());

    /** Server-side JARVIS alert memory. Never saved or synced; alerts reach the owner as payloads. */
    public static final Supplier<AttachmentType<JarvisState>> JARVIS = ATTACHMENTS.register("jarvis",
        () -> AttachmentType.builder(() -> JarvisState.INITIAL).build());

    /**
     * The suit-up that is going on, or no data at all. Synced to everyone who sees the entity, also those who start to
     * look halfway, and never saved: after a login the suit is ready. Written by {@code SuitUp} only.
     */
    public static final Supplier<AttachmentType<SuitUpState>> SUIT_UP = ATTACHMENTS.register("suit_up",
        () -> AttachmentType.builder(() -> SuitUpState.NONE).sync(SuitUpState.STREAM_CODEC).build());

    /** The pieces the last suit-up was for. Server only, never saved or synced; see {@code SuitUp}. */
    public static final Supplier<AttachmentType<WornSuit>> WORN_SUIT = ATTACHMENTS.register("worn_suit",
        () -> AttachmentType.builder(() -> WornSuit.NONE).build());

    /**
     * Game time of the last superhero landing. Synced to everyone who sees the entity, so they all see the pose, and
     * never saved.
     */
    public static final Supplier<AttachmentType<Long>> LANDING_POSE = ATTACHMENTS.register("landing_pose",
        () -> AttachmentType.builder(() -> 0L).sync(ByteBufCodecs.VAR_LONG).build());

    private SFAttachments() {
    }

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }
}
