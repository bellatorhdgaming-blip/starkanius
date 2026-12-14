package net.starkfusion.attachment;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/** The arc reactor surgically implanted in a player's chest. An empty stack means no implant. */
public record ImplantData(ItemStack reactor) {
    public static final ImplantData EMPTY = new ImplantData(ItemStack.EMPTY);

    public static final MapCodec<ImplantData> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        ItemStack.OPTIONAL_CODEC.optionalFieldOf("reactor", ItemStack.EMPTY).forGetter(ImplantData::reactor)
    ).apply(i, ImplantData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, ImplantData> STREAM_CODEC =
        ItemStack.OPTIONAL_STREAM_CODEC.map(ImplantData::new, ImplantData::reactor);

    public boolean isEmpty() {
        return reactor.isEmpty();
    }
}
