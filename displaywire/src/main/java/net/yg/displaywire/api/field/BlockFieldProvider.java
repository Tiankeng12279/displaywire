package net.yg.displaywire.api.field;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.yg.displaywire.cable.ChannelPayload;

/**
 * 数据源 provider：从一个方块读取一个或多个字段。
 *
 * <p>扩展方式：实现本接口并调用 {@link BlockFieldProviders#register}。
 * 未实现的字段不会出现在线缆通道上，显示端会渲染为 {@code --}。
 */
public interface BlockFieldProvider {

    /** 该 provider 是否能读取这个方块。 */
    boolean supports(Level level, BlockPos pos, Direction face);

    /** 读取字段并写入 {@code out}。 */
    void read(Level level, BlockPos pos, Direction face, Fields out);

    /** 字段写入器，按通道名落值。 */
    interface Fields {
        void put(FieldKey key, ChannelPayload payload);

        void put(String channel, ChannelPayload payload);
    }
}
