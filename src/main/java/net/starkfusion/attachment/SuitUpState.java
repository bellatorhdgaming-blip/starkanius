package net.starkfusion.attachment;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.starkfusion.logic.SuitUpMethod;
import net.starkfusion.logic.SuitUpTimeline;

/**
 * A suit going on or coming off. The times are the level's game time, which the client follows too, so everyone sees the
 * same position and a client that lagged jumps ahead.
 *
 * @param operation tells one suit-up from the next on the same entity
 */
public record SuitUpState(int operation, SuitUpMethod method, long startTime, int duration, boolean puttingOn) {
    public static final SuitUpState NONE = new SuitUpState(0, SuitUpMethod.MANUAL, 0L, 0, true);

    public static final StreamCodec<ByteBuf, SuitUpState> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, SuitUpState::operation,
        ByteBufCodecs.idMapper(id -> SuitUpMethod.values()[id], SuitUpMethod::ordinal), SuitUpState::method,
        ByteBufCodecs.VAR_LONG, SuitUpState::startTime,
        ByteBufCodecs.VAR_INT, SuitUpState::duration,
        ByteBufCodecs.BOOL, SuitUpState::puttingOn,
        SuitUpState::new);

    public long endTime() {
        return startTime + duration;
    }

    /** 0 with nothing on, 1 with everything locked. */
    public float position(long gameTime, float partialTick) {
        return SuitUpTimeline.position(gameTime - startTime + partialTick, duration, puttingOn);
    }
}
