package net.yg.displaywire.network;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.yg.displaywire.DisplayWireMod;

/**
 * 服务端 → 客户端：配置面板状态（与 Create 显示链接器面板同构）。
 *
 * <p>上半张卡片 = 源 + 信息类型（字段）+ 各字段当前值；
 * 下半张卡片 = 目标 + 显示行，见 {@link ConfigExtra}。
 */
public record CableConfigStatePacket(
    BlockPos anchor,
    String sourceName,
    String channel,
    List<String> channelNames,
    List<String> channelValues,
    ConfigExtra extra
) implements CustomPacketPayload {

    public static final String NO_VALUE = "--";

    public static final Type<CableConfigStatePacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(DisplayWireMod.MOD_ID, "cable_config_state"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CableConfigStatePacket> STREAM_CODEC =
        StreamCodec.composite(
            BlockPos.STREAM_CODEC, CableConfigStatePacket::anchor,
            ByteBufCodecs.STRING_UTF8, CableConfigStatePacket::sourceName,
            ByteBufCodecs.STRING_UTF8, CableConfigStatePacket::channel,
            ByteBufCodecs.collection(ArrayList::new, ByteBufCodecs.STRING_UTF8), CableConfigStatePacket::channelNames,
            ByteBufCodecs.collection(ArrayList::new, ByteBufCodecs.STRING_UTF8), CableConfigStatePacket::channelValues,
            ConfigExtra.STREAM_CODEC, CableConfigStatePacket::extra,
            CableConfigStatePacket::new
        );

    @Override
    public Type<CableConfigStatePacket> type() {
        return TYPE;
    }
}
