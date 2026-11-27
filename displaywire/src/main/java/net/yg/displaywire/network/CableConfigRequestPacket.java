package net.yg.displaywire.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.yg.displaywire.DisplayWireMod;

/** 客户端请求某个显示方块的配置状态（源方块、当前通道、各通道当前值）。 */
public record CableConfigRequestPacket(BlockPos sink) implements CustomPacketPayload {

    public static final Type<CableConfigRequestPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(DisplayWireMod.MOD_ID, "cable_config_request"));

    public static final StreamCodec<ByteBuf, CableConfigRequestPacket> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, CableConfigRequestPacket::sink,
        CableConfigRequestPacket::new
    );

    @Override
    public Type<CableConfigRequestPacket> type() {
        return TYPE;
    }
}
