package net.yg.displaywire.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.yg.displaywire.DisplayWireMod;

/** 配置面板里点某个显示方块：把 anchor（源）连到该目标。 */
public record CableCreateLinkPacket(BlockPos source, BlockPos sink, String channel)
    implements CustomPacketPayload {

    public static final Type<CableCreateLinkPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(DisplayWireMod.MOD_ID, "cable_create_link"));

    public static final StreamCodec<ByteBuf, CableCreateLinkPacket> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, CableCreateLinkPacket::source,
        BlockPos.STREAM_CODEC, CableCreateLinkPacket::sink,
        ByteBufCodecs.STRING_UTF8, CableCreateLinkPacket::channel,
        CableCreateLinkPacket::new
    );

    @Override
    public Type<CableCreateLinkPacket> type() {
        return TYPE;
    }
}
