package net.yg.displaywire.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.yg.displaywire.DisplayWireMod;

/**
 * 客户端「用线缆右键了一个方块」。
 *
 * <p>选源/放连接器/建连全部由服务端决定，客户端只上报鼠标指向与是否取消。
 *
 * <p>{@code channel} 是「通道」时代留下的兼容字段：客户端恒发空串，服务端建连时用
 * {@code pickDefaultSource(...)} 自行决定，提示文案也不再引用它（见 #17）。
 */
public record CableAutoLinkPacket(BlockPos pos, Direction face, String channel, boolean cancel)
    implements CustomPacketPayload {

    public static final Type<CableAutoLinkPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(DisplayWireMod.MOD_ID, "cable_auto_link"));

    public static final StreamCodec<ByteBuf, CableAutoLinkPacket> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, CableAutoLinkPacket::pos,
        ByteBufCodecs.VAR_INT, packet -> packet.face().get3DDataValue(),
        ByteBufCodecs.STRING_UTF8, CableAutoLinkPacket::channel,
        ByteBufCodecs.BOOL, CableAutoLinkPacket::cancel,
        (pos, face, channel, cancel) -> new CableAutoLinkPacket(pos, Direction.from3DDataValue(face), channel, cancel)
    );

    @Override
    public Type<CableAutoLinkPacket> type() {
        return TYPE;
    }
}
