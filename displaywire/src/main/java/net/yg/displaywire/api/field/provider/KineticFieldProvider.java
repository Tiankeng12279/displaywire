package net.yg.displaywire.api.field.provider;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.yg.displaywire.api.field.BlockFieldProvider;
import net.yg.displaywire.cable.ChannelPayload;

/**
 * Create 动能方块的转速字段（转速表、传动部件等）。
 *
 * <p>注意：航空学的轮座、螺旋桨轴承虽然也继承 {@link KineticBlockEntity}，
 * 但它们是**执行器**（吃控制信号），不是数据源，不要拿它们当投影来源。
 *
 * <p>刻意只读 Create 的**公开 API**（{@code getSpeed()}），不碰任何模组的私有字段：
 * 私有字段随版本变化，那类“改内部”的注入正是把别人存档写坏的原因。
 */
public final class KineticFieldProvider implements BlockFieldProvider {

    @Override
    public boolean supports(final Level level, final BlockPos pos, final Direction face) {
        return level.getBlockEntity(pos) instanceof KineticBlockEntity;
    }

    @Override
    public void read(final Level level, final BlockPos pos, final Direction face, final Fields out) {
        if (!(level.getBlockEntity(pos) instanceof final KineticBlockEntity kinetic)) {
            return;
        }
        try {
            out.put("speed", ChannelPayload.number(kinetic.getSpeed()));
        } catch (final Throwable ignored) {
            // 转速读不到就不提供该字段
        }
    }
}
