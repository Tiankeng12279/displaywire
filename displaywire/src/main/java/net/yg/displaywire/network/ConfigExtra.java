package net.yg.displaywire.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * 面板下半张卡片的内容（目标信息 + 这条数据链上的所有条目）。
 *
 * @param target     已连接的显示方块坐标（{@link BlockPos#ZERO} 表示未连接）
 * @param targetName 显示方块名；空串表示未连接
 * @param maxRows    目标支持的最大行数（1 = 单行）
 * @param entries    这条链上的全部数据项（NBT 包装，避免自定义转义）
 */
public record ConfigExtra(
    BlockPos target,
    String targetName,
    int maxRows,
    CompoundTag entries
) {
    public static final ConfigExtra NONE = new ConfigExtra(BlockPos.ZERO, "", 1, new CompoundTag());

    public static final StreamCodec<ByteBuf, ConfigExtra> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, ConfigExtra::target,
        ByteBufCodecs.STRING_UTF8, ConfigExtra::targetName,
        ByteBufCodecs.VAR_INT, ConfigExtra::maxRows,
        ByteBufCodecs.COMPOUND_TAG, ConfigExtra::entries,
        ConfigExtra::new
    );

    public boolean linked() {
        return !target.equals(BlockPos.ZERO);
    }
}
