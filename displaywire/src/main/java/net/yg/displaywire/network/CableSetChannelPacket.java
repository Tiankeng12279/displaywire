package net.yg.displaywire.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.yg.displaywire.DisplayWireMod;

/** 客户端：把某个显示方块上的连接改成指定通道。 */
public record CableSetChannelPacket(BlockPos sink, String channel) implements CustomPacketPayload {

    public static final Type<CableSetChannelPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(DisplayWireMod.MOD_ID, "cable_set_channel"));

    public static final StreamCodec<ByteBuf, CableSetChannelPacket> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, CableSetChannelPacket::sink,
        ByteBufCodecs.STRING_UTF8, CableSetChannelPacket::channel,
        CableSetChannelPacket::new
    );

    @Override
    public Type<CableSetChannelPacket> type() {
        return TYPE;
    }
}
