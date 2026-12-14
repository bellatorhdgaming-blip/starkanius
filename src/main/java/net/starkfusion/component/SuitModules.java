package net.starkfusion.component;

import java.util.List;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.starkfusion.logic.SuitModule;

/**
 * The modules installed in a chestplate, component {@code stark_fusion:suit_modules}. Saved as a plain list of module
 * ids, e.g. {@code ["repulsor", "unibeam"]}, so suit_set JSON can set the defaults.
 */
public record SuitModules(List<SuitModule> modules) {
    public static final SuitModules EMPTY = new SuitModules(List.of());

    /** A module by its lower-case id; an unknown id is a DataResult error. */
    public static final Codec<SuitModule> MODULE_CODEC = Codec.STRING.comapFlatMap(
        name -> SuitModule.byName(name).map(DataResult::success)
            .orElseGet(() -> DataResult.error(() -> "Unknown suit module: " + name)),
        SuitModule::getSerializedName);

    public static final StreamCodec<ByteBuf, SuitModule> MODULE_STREAM_CODEC = ByteBufCodecs.idMapper(
        id -> {
            SuitModule[] modules = SuitModule.values();
            if (id < 0 || id >= modules.length) {
                throw new DecoderException("Unknown suit module id: " + id);
            }
            return modules[id];
        },
        SuitModule::ordinal);

    public static final Codec<SuitModules> CODEC = MODULE_CODEC.listOf().xmap(SuitModules::new, SuitModules::modules);

    public static final StreamCodec<ByteBuf, SuitModules> STREAM_CODEC = MODULE_STREAM_CODEC
        .apply(ByteBufCodecs.list(SuitModule.values().length))
        .map(SuitModules::new, SuitModules::modules);

    public SuitModules {
        modules = List.copyOf(modules);
    }

    public boolean has(SuitModule module) {
        return modules.contains(module);
    }
}
