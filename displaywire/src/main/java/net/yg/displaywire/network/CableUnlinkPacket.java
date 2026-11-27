package net.yg.displaywire.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.yg.displaywire.DisplayWireMod;

/** 客户端请求断开一条线缆连接。 */
public record CableUnlinkPacket(BlockPos source, String channel, BlockPos sink, Direction face)
    implements CustomPacketPayload {

    public static final Type<CableUnlinkPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(DisplayWireMod.MOD_ID, "cable_unlink"));

    public static final StreamCodec<ByteBuf, CableUnlinkPacket> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, CableUnlinkPacket::source,
        ByteBufCodecs.STRING_UTF8, CableUnlinkPacket::channel,
        BlockPos.STREAM_CODEC, CableUnlinkPacket::sink,
        ByteBufCodecs.VAR_INT, packet -> packet.face().get3DDataValue(),
        (source, channel, sink, face) -> new CableUnlinkPacket(source, channel, sink, Direction.from3DDataValue(face))
    );

    @Override
    public Type<CableUnlinkPacket> type() {
        return TYPE;
    }
}
