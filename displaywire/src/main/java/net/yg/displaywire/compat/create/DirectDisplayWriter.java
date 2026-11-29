package net.yg.displaywire.compat.create;

import com.simibubi.create.api.behaviour.display.DisplayTarget;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.yg.displaywire.DisplayWireMod;

/**
 * 直接把「源方块上的某个 Create 显示源」推进 {@code DisplayTarget}，不经过显示链接器方块。
 *
 * <p>走的是 Create 自己的写入链路 {@code DisplaySource#transferData(context, target, line)}：
 * {@code line} = 显示在第几行，{@code prefix} = 值前面拼的文本，{@code option} = 该源自带的配置项索引。
 */
public final class DirectDisplayWriter {
    private DirectDisplayWriter() {
    }

    /** 把配置写进影子的 {@code sourceConfig}（push 与 preview 共用）。 */
    private static void prepare(
        final PhantomDisplayLink phantom,
        final BlockPos sourcePos,
        final BlockPos targetPos,
        final String sourceId,
        final String prefix,
        final int option
    ) {
        phantom.bind(sourcePos, targetPos);
        phantom.activeSource = CableDisplaySource.INSTANCE;
        phantom.activeTarget = targetPos.equals(BlockPos.ZERO) ? null : DisplayTarget.get(phantom.getLevel(), targetPos);

        final CompoundTag config = new CompoundTag();
        if (sourceId != null && !sourceId.isEmpty()) {
            config.putString("SourceId", sourceId);
        }
        if (prefix != null && !prefix.isEmpty()) {
            config.putString("Label", prefix);
            config.putString("Prefix", prefix);
        }
        final SourceOptions.Spec spec = SourceOptions.specFor(sourceId);
        if (spec != null) {
            // -1（从未设置）与 0（第一项）行为本就相同，统一写成 0，避免面板显示与实际写入不一致
            config.putInt(spec.nbtKey(), Math.max(0, option));
        }
        phantom.setSourceConfig(config);
    }

    /**
     * 先算一次“将要显示的第一行”，用于判断内容是否变化。
     *
     * <p>Create 的显示源是我们无法本地缓存的（它自己去读方块实体），
     * 所以刷新判断必须基于它当场算出的文本。
     */
    public static String previewText(
        final ServerLevel level,
        final BlockPos sourcePos,
        final String sourceId,
        final String prefix,
        final int option,
        final PhantomDisplayLink phantom
    ) {
        try {
            prepare(phantom, sourcePos, BlockPos.ZERO, sourceId, prefix, option);
            final DisplayLinkContext context = new DisplayLinkContext(level, phantom);
            final List<MutableComponent> text = CableDisplaySource.INSTANCE.provideText(
                context, new DisplayTargetStats(1, 40, null));
            if (text == null || text.isEmpty()) {
                return "";
            }
            final StringBuilder builder = new StringBuilder();
            for (final MutableComponent line : text) {
                if (builder.length() > 0) {
                    builder.append('\n');
                }
                builder.append(line.getString());
            }
            return builder.toString();
        } catch (final Throwable throwable) {
            return "";
        }
    }

    public static boolean pushSource(
        final ServerLevel level,
        final BlockPos targetPos,
        final BlockPos sourcePos,
        final String sourceId,
        final String prefix,
        final int option,
        final int line,
        final PhantomDisplayLink phantom
    ) {
        try {
            final DisplayTarget target = DisplayTarget.get(level, targetPos);
            if (target == null) {
                return false;
            }
            prepare(phantom, sourcePos, targetPos, sourceId, prefix, option);
            phantom.activeTarget = target;

            final DisplayLinkContext context = new DisplayLinkContext(level, phantom);
            if (!allowsWriting(target, context)) {
                return false;
            }
            CableDisplaySource.INSTANCE.transferData(context, target, Math.max(0, line));
            return true;
        } catch (final Throwable throwable) {
            DisplayWireMod.LOGGER.warn(
                "[displaywire] direct display push failed at {} (source {}, line {}): {}",
                targetPos,
                sourceId,
                line,
                throwable.toString()
            );
            return false;
        }
    }


    private static volatile Class<?> conditionalTargetClass;
    private static volatile java.lang.reflect.Method allowsWritingMethod;

    /**
     * 尊重第三方「条件显示目标」（如 simulated 的 {@code ConditionalDisplayTarget}）。
     *
     * <p>Create 自己的刷新路径里，simulated 用 mixin 在 {@code transferData} 前拦了一道；
     * 我们不走那条路径（直接调 {@code transferData}），所以必须自己问一次
     * {@code allowsWriting(context)}，否则会往本不该写的目标上写。
     *
     * <p>用反射是因为那是对方的可选类，编译期不能依赖。
     */
    private static boolean allowsWriting(final DisplayTarget target, final DisplayLinkContext context) {
        try {
            Class<?> cdt = conditionalTargetClass;
            if (cdt == null) {
                cdt = Class.forName("dev.simulated_team.simulated.api.ConditionalDisplayTarget");
                conditionalTargetClass = cdt;
            }
            if (!cdt.isInstance(target)) {
                return true;
            }
            java.lang.reflect.Method method = allowsWritingMethod;
            if (method == null) {
                method = cdt.getMethod("allowsWriting", DisplayLinkContext.class);
                allowsWritingMethod = method;
            }
            return Boolean.TRUE.equals(method.invoke(target, context));
        } catch (final Throwable throwable) {
            return true;
        }
    }

    /**
     * 清空显示端的指定行（断开连接时用）。
     *
     * <p>翻牌显示器要走控制器的 {@code applyTextManually(line, null)}；
     * 其他目标用 {@code acceptText(line, 空列表)}。
     */
    public static void clearLine(
        final ServerLevel level, final BlockPos targetPos, final int line, final PhantomDisplayLink phantom) {
        try {
            if (level.getBlockEntity(targetPos)
                instanceof final com.simibubi.create.content.trains.display.FlapDisplayBlockEntity flap) {
                final com.simibubi.create.content.trains.display.FlapDisplayBlockEntity controller = flap.getController();
                if (controller != null) {
                    controller.applyTextManually(line, null);
                    return;
                }
            }
            final DisplayTarget target = DisplayTarget.get(level, targetPos);
            if (target == null) {
                return;
            }
            phantom.bind(BlockPos.ZERO, targetPos);
            phantom.activeTarget = target;
            target.acceptText(line, java.util.List.of(), new DisplayLinkContext(level, phantom));
        } catch (final Throwable ignored) {
            // 清不掉就算了，不影响断开本身
        }
    }

    /** 目标显示方块支持的最大行数（1 = 单行）。 */
    public static int maxRows(final ServerLevel level, final BlockPos targetPos, final PhantomDisplayLink phantom) {
        try {
            final DisplayTarget target = DisplayTarget.get(level, targetPos);
            if (target == null) {
                return 1;
            }
            phantom.bind(BlockPos.ZERO, targetPos);
            final DisplayTargetStats stats = target.provideStats(new DisplayLinkContext(level, phantom));
            return Math.max(1, stats.maxRows());
        } catch (final Throwable throwable) {
            return 1;
        }
    }


    /**
     * 把一个点中的显示方块解析成「整个多方块结构」的锚点：
     * 翻牌显示器等多方块结构会回到控制器（控制器持有整块的行列信息）。
     */
    public static BlockPos resolveAnchor(final net.minecraft.world.level.Level level, final BlockPos pos) {
        try {
            if (level.getBlockEntity(pos)
                instanceof final com.simibubi.create.content.trains.display.FlapDisplayBlockEntity flap) {
                final com.simibubi.create.content.trains.display.FlapDisplayBlockEntity controller = flap.getController();
                if (controller != null) {
                    return controller.getBlockPos();
                }
            }
        } catch (final Throwable ignored) {
            // 落到原坐标
        }
        return pos;
    }

    /** 该坐标（或相邻唯一的方块）对应的显示方块坐标；没有则返回 null。 */
    public static BlockPos displayTargetOf(final ServerLevel level, final BlockPos pos) {
        try {
            if (DisplayTarget.get(level, pos) != null) {
                return pos;
            }
            BlockPos found = null;
            for (final net.minecraft.core.Direction direction : net.minecraft.core.Direction.values()) {
                final BlockPos candidate = pos.relative(direction);
                if (DisplayTarget.get(level, candidate) != null) {
                    if (found != null) {
                        return null;
                    }
                    found = candidate;
                }
            }
            return found;
        } catch (final Throwable throwable) {
            return null;
        }
    }

    /** 该坐标是否是 Create 的 DisplayTarget。 */
    public static boolean isDisplayTarget(final net.minecraft.world.level.Level level, final BlockPos pos) {
        try {
            return DisplayTarget.get(level, pos) != null;
        } catch (final Throwable throwable) {
            return false;
        }
    }
}
