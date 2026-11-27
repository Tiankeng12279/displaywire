package net.yg.displaywire.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.yg.displaywire.DisplayWireMod;

/** 配置器右键显示方块：把驱动它的连接切到下一个通道。 */
public record CableCycleChannelPacket(BlockPos sink) implements CustomPacketPayload {

    public static final Type<CableCycleChannelPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(DisplayWireMod.MOD_ID, "cable_cycle_channel"));

    public static final StreamCodec<ByteBuf, CableCycleChannelPacket> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, CableCycleChannelPacket::sink,
        CableCycleChannelPacket::new
    );

    @Override
    public Type<CableCycleChannelPacket> type() {
        return TYPE;
    }
}
