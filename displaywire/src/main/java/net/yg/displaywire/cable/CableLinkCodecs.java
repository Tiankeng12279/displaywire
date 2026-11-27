package net.yg.displaywire.cable;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** 线缆连接的线格式（客户端画线需要）。 */
public final class CableLinkCodecs {
    private CableLinkCodecs() {
    }

    public static final StreamCodec<ByteBuf, CableLink> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, CableLink::source,
        ByteBufCodecs.STRING_UTF8, CableLink::channel,
        BlockPos.STREAM_CODEC, CableLink::sink,
        ByteBufCodecs.VAR_INT, link -> link.sinkFace().get3DDataValue(),
        (source, channel, sink, face) -> new CableLink(source, channel, sink, Direction.from3DDataValue(face))
    );
}
