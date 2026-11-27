package net.yg.displaywire.network;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.yg.displaywire.DisplayWireMod;
import net.yg.displaywire.cable.CableLink;
import net.yg.displaywire.cable.CableLinkCodecs;
import net.yg.displaywire.cable.CableNetworkData;

/** 服务端 → 客户端：把线缆拓扑发下去，客户端据此画线。 */
public record CableSyncPacket(List<CableLink> links) implements CustomPacketPayload {

    public static final Type<CableSyncPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(DisplayWireMod.MOD_ID, "cable_sync"));

    public static final StreamCodec<ByteBuf, CableSyncPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.collection(ArrayList::new, CableLinkCodecs.STREAM_CODEC), CableSyncPacket::links,
        CableSyncPacket::new
    );

    /** 保留给调用方做提示用；实际同步已不再按距离过滤。 */
    public static final double RADIUS = 96.0D;

    @Override
    public Type<CableSyncPacket> type() {
        return TYPE;
    }

    /**
     * 把该维度的全部连接同步给该维度的所有玩家。
     *
     * <p><b>不做空间过滤</b>：sable 子层（飞行器）里的方块坐标与玩家坐标不在同一参考系，
     * 用 {@code distSqr} 过滤会把飞行器上的连接全部筛掉——表现为「显示内容正常，但看不到连线」。
     * 连接数量本身很少（受容量配置限制），全量同步开销可以忽略。
     */
    public static void broadcastAround(final ServerLevel level, final BlockPos center) {
        final List<CableLink> links = new ArrayList<>();
        CableNetworkData.get(level).forEachLink(links::add);
        final CableSyncPacket packet = new CableSyncPacket(List.copyOf(links));
        for (final ServerPlayer player : level.players()) {
            PacketDistributor.sendToPlayer(player, packet);
        }
    }
}
