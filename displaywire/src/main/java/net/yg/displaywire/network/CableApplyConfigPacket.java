package net.yg.displaywire.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.yg.displaywire.DisplayWireMod;

/** 客户端：提交整条数据链（可含多个数据项，每项有自己的显示行 / 前缀 / 源选项）。 */
public record CableApplyConfigPacket(BlockPos source, BlockPos sink, CompoundTag entries)
    implements CustomPacketPayload {

    public static final Type<CableApplyConfigPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(DisplayWireMod.MOD_ID, "cable_apply_config"));

    public static final StreamCodec<ByteBuf, CableApplyConfigPacket> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, CableApplyConfigPacket::source,
        BlockPos.STREAM_CODEC, CableApplyConfigPacket::sink,
        ByteBufCodecs.COMPOUND_TAG, CableApplyConfigPacket::entries,
        CableApplyConfigPacket::new
    );

    @Override
    public Type<CableApplyConfigPacket> type() {
        return TYPE;
    }
}
