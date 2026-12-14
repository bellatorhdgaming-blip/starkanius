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

    private SFAttachments() {
    }

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }
}
