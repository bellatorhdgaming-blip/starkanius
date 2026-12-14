package net.starkfusion.attachment;

import java.util.function.Supplier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.starkfusion.StarkFusion;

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

    private SFAttachments() {
    }

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }
}
