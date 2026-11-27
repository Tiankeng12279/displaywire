package net.yg.displaywire.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.yg.displaywire.DisplayWireMod;

/** 客户端请求一次拓扑同步（用于收线缆、重连、或缓存过期后的自愈）。 */
public record CableRequestSyncPacket() implements CustomPacketPayload {
    public static final CableRequestSyncPacket INSTANCE = new CableRequestSyncPacket();

    public static final Type<CableRequestSyncPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(DisplayWireMod.MOD_ID, "cable_request_sync"));

    public static final StreamCodec<ByteBuf, CableRequestSyncPacket> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<CableRequestSyncPacket> type() {
        return TYPE;
    }
}
