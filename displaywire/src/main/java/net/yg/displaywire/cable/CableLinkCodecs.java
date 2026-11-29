package net.yg.displaywire.cable;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * 线缆连接的线格式（客户端画线需要）。
 *
 * <p>必须传**完整的 {@link CableEntry} 列表**：一条连接可以挂多个数据项，
 * 客户端靠它画出「一个数据项一根线」以及每根线落在哪一行。
 * 早期版本只传单个 {@code channel}，导致客户端永远只看到第一条（多条目在视觉上完全消失）。
 */
public final class CableLinkCodecs {
    private CableLinkCodecs() {
    }

    public static final StreamCodec<ByteBuf, CableLink> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, CableLink::source,
        BlockPos.STREAM_CODEC, CableLink::sink,
        ByteBufCodecs.VAR_INT, link -> link.sinkFace().get3DDataValue(),
        ByteBufCodecs.COMPOUND_TAG, link -> CableEntry.wrap(link.entries()),
        (source, sink, face, entries) -> new CableLink(
            source,
            sink,
            Direction.from3DDataValue(face),
            CableEntry.unwrap(entries)
        )
    );
}
