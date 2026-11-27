package net.yg.displaywire.compat.create;

import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.source.SingleLineDisplaySource;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.yg.displaywire.cable.CableNetworkData;
import net.yg.displaywire.cable.ChannelPayload;

/**
 * 无方块显示源：把「源方块上注册的 Create DisplaySource」的结果转发到线缆另一端。
 *
 * <p><b>必须继承 {@link SingleLineDisplaySource}</b>：{@code DisplayBoardTarget#acceptFlapText}
 * 会从起始行往后遍历，遇到 {@code SingleLineDisplaySource} 才 {@code break}；
 * 否则它会把没有被本次文本覆盖的后续行用 {@code applyTextManually(line, null)} 清空，
 * 也就是「一写就抹掉别的行」。
 *
 * <p>{@code sourceConfig.SourceId} 指向一个 Create 显示源（{@code create:fill_level}…），
 * 以 {@code displaywire:} 开头时回退到本模组兜底字段；{@code Label} 由父类自动拼在值前面。
 */
public final class CableDisplaySource extends SingleLineDisplaySource {
    public static final CableDisplaySource INSTANCE = new CableDisplaySource();

    /** 兜底字段的 id 前缀。 */
    public static final String FALLBACK_PREFIX = "displaywire:";

    private CableDisplaySource() {
    }

    @Override
    protected MutableComponent provideLine(final DisplayLinkContext context, final DisplayTargetStats stats) {
        final String sourceId = context.sourceConfig().getString("SourceId");

        // 1) 转发 Create 已注册的显示源（真正「每个方块能投影的内容」）
        if (!sourceId.isEmpty() && !sourceId.startsWith(FALLBACK_PREFIX)) {
            final DisplaySource delegate = DisplaySource.get(ResourceLocation.tryParse(sourceId));
            if (delegate != null) {
                try {
                    delegate.populateData(context);
                    final List<MutableComponent> text = delegate.provideText(context, stats);
                    if (text != null && !text.isEmpty()) {
                        return text.get(0);
                    }
                } catch (final Throwable ignored) {
                    // 单个源失败时回退到兜底字段
                }
            }
        }

        // 2) 兜底：本模组的通用字段
        if (!(context.level() instanceof final ServerLevel level)) {
            return EMPTY_LINE;
        }
        final String field = sourceId.startsWith(FALLBACK_PREFIX)
            ? sourceId.substring(FALLBACK_PREFIX.length())
            : sourceId;
        final ChannelPayload payload = CableNetworkData.get(level).payloadOf(context.getSourcePos(), field);
        if (payload == null) {
            return EMPTY_LINE;
        }
        // 兜底字段没有自己的 Label 处理，前缀在这里拼
        final String prefix = context.sourceConfig().getString("Prefix");
        return Component.literal(prefix + payload.asLine());
    }

    /**
     * 返回 false：前缀由我们自己控制。
     *
     * <p>被转发的源（如姿态传感器、容器存量）本身也是 {@code SingleLineDisplaySource}，
     * 它们的 {@code provideText} 已经按 {@code Label} 拼过一次前缀；若这里也返回 true，
     * 父类会再拼一次，表现为「滚转 滚转 0」。
     */
    @Override
    protected boolean allowsLabeling(final DisplayLinkContext context) {
        return false;
    }
}
