package net.yg.displaywire.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.yg.displaywire.DisplayWireMod;

/** 服务端 → 客户端：告知/清除「当前已选中的数据源」，用于画线高亮与提示。 */
public record CableSourceSelectedPacket(boolean hasSource, BlockPos source) implements CustomPacketPayload {

    public static final Type<CableSourceSelectedPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(DisplayWireMod.MOD_ID, "cable_source_selected"));

    public static final StreamCodec<ByteBuf, CableSourceSelectedPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, CableSourceSelectedPacket::hasSource,
        BlockPos.STREAM_CODEC, CableSourceSelectedPacket::source,
        CableSourceSelectedPacket::new
    );

    public static CableSourceSelectedPacket of(final BlockPos source) {
        return new CableSourceSelectedPacket(source != null, source == null ? BlockPos.ZERO : source);
    }

    public static CableSourceSelectedPacket cleared() {
        return new CableSourceSelectedPacket(false, BlockPos.ZERO);
    }

    @Override
    public Type<CableSourceSelectedPacket> type() {
        return TYPE;
    }
}
