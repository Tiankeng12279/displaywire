package net.yg.displaywire.events;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.yg.displaywire.DisplayWireMod;
import net.yg.displaywire.api.field.BlockFieldProviders;
import net.yg.displaywire.cable.CableLink;
import net.yg.displaywire.cable.CableNetworkData;
import net.yg.displaywire.cable.CableNetworkManager;
import net.yg.displaywire.cable.ChannelPayload;
import net.yg.displaywire.compat.create.DirectDisplayWriter;
import net.yg.displaywire.compat.create.PhantomDisplayLink;

/**
 * 世界 tick：把每条连接的内容推给它指向的显示方块。
 *
 * <p>刷新判定基于**当场算出的文本**——Create 的显示源自己去读方块实体，我们无法本地缓存，
 * 所以每轮先 {@code previewText} 算一次，只有文本真的变了才写入目标，
 * 避免每 tick 反复刷新翻牌动画。
 */
@EventBusSubscriber(modid = DisplayWireMod.MOD_ID)
public final class CableWorldTicker {
    private static final Map<CableLink, java.util.List<String>> LAST_PUSHED = new HashMap<>();
    private static final Map<BlockPos, PhantomDisplayLink> PHANTOMS = new HashMap<>();
    /** 内容没变时连续跳过多少轮就强制重写一次；0 = 关闭兜底重写。由配置换算。 */
    private static int forceEveryRounds() {
        final int interval = Math.max(1, net.yg.displaywire.DWConfig.sampleIntervalTicks.get());
        final int forceTicks = net.yg.displaywire.DWConfig.forceRefreshTicks.get();
        if (forceTicks <= 0) {
            return Integer.MAX_VALUE;
        }
        return Math.max(1, forceTicks / interval);
    }
    private static final Map<CableLink, Integer> IDLE_ROUNDS = new HashMap<>();
    private static boolean errorReported;

    private CableWorldTicker() {
    }

    @SubscribeEvent
    public static void onLevelTick(final LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof final ServerLevel level)) {
            return;
        }
        final int interval = Math.max(1, net.yg.displaywire.DWConfig.sampleIntervalTicks.get());
        if (level.getGameTime() % interval != 0L) {
            return;
        }
        net.yg.displaywire.cable.DeferredRemap.drain(level);
        try {
            tickConnections(level);
        } catch (final Throwable throwable) {
            if (!errorReported) {
                errorReported = true;
                DisplayWireMod.LOGGER.error(
                    "[displaywire] connection tick failed (further errors suppressed)", throwable);
            }
        }
    }

    private static void tickConnections(final ServerLevel level) {
        final CableNetworkManager network = CableNetworkData.get(level);

        // 1) 采样兜底字段（Create 的显示源自己计算，不需要这一步）
        for (final BlockPos source : network.sources()) {
            final Map<String, ChannelPayload> sampled = BlockFieldProviders.sample(level, source);
            for (final Map.Entry<String, ChannelPayload> entry : sampled.entrySet()) {
                network.setPayload(source, entry.getKey(), entry.getValue());
            }
        }

        // 2) 推送：每条连接 → 目标显示方块
        for (final CableLink link : network.allLinks()) {
            final BlockPos target = resolveTarget(level, link.sink());
            if (target == null) {
                continue;
            }
            PhantomDisplayLink phantom = PHANTOMS.get(link.source());
            if (phantom == null) {
                try {
                    phantom = new PhantomDisplayLink(level, link.source().immutable());
                    PHANTOMS.put(link.source().immutable(), phantom);
                } catch (final Throwable throwable) {
                    if (!errorReported) {
                        errorReported = true;
                        DisplayWireMod.LOGGER.error(
                            "[displaywire] cannot create phantom display link (further errors suppressed)",
                            throwable
                        );
                    }
                    return;
                }
            }

            // 逐条算预览，用于判断内容是否变化
            final java.util.List<net.yg.displaywire.cable.CableEntry> entries = link.entries();
            final java.util.List<String> texts = new java.util.ArrayList<>(entries.size());
            boolean allNonEmpty = true;
            for (final net.yg.displaywire.cable.CableEntry entry : entries) {
                final String text = DirectDisplayWriter.previewText(
                    level, link.source(), entry.channel(), entry.prefix(), entry.option(), phantom);
                texts.add(text);
                allNonEmpty &= !text.isEmpty();
            }

            // 内容没变就不重写（避免翻牌每 0.25 秒重播），但每 FORCE_EVERY 轮强制重写一次：
            // 显示端可能被玩家改告示牌 / 别的显示源覆盖，必须能自动恢复
            // 一条内容都算不出来时保持现状：写空文本会把显示端那一行清空，视觉上就是「字闪一下消失」
            if (!allNonEmpty && texts.stream().allMatch(String::isEmpty)) {
                continue;
            }

            final java.util.List<String> previous = LAST_PUSHED.get(link);
            final boolean unchanged = allNonEmpty && !texts.isEmpty() && texts.equals(previous);

            // 读回校验：显示端可能被玩家手滑清空（告示牌被编辑），这种情况要立刻写回，
            // 不能等周期性的强制重写。
            final boolean drifted = contentDrifted(level, target, entries, texts);

            final int idle = IDLE_ROUNDS.merge(link, 1, Integer::sum);
            if (unchanged && !drifted && idle < forceEveryRounds()) {
                continue;
            }
            IDLE_ROUNDS.put(link, 0);

            for (final net.yg.displaywire.cable.CableEntry entry : entries) {
                DirectDisplayWriter.pushSource(level, target, link.source(), entry.channel(),
                    entry.prefix(), entry.option(), entry.line(), phantom);
            }
            LAST_PUSHED.put(link, texts);
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(final LevelEvent.Unload event) {
        LAST_PUSHED.clear();
        IDLE_ROUNDS.clear();
        PHANTOMS.clear();
        if (event.getLevel() instanceof final ServerLevel serverLevel) {
            net.yg.displaywire.cable.DeferredRemap.clear(serverLevel);
        }
    }


    /**
     * 读回校验：显示端当前内容与期望不一致就返回 true（内容被玩家手滑清掉/改掉）。
     *
     * <p>翻牌显示器的 {@code FlapDisplaySection#setText} 会置 {@code sendTransition = true}
     * 触发翻牌转场，所以只能靠读回判断，不能靠无条件重写。
     */
    private static boolean contentDrifted(
        final ServerLevel level,
        final BlockPos target,
        final java.util.List<net.yg.displaywire.cable.CableEntry> entries,
        final java.util.List<String> texts
    ) {
        try {
            final net.minecraft.world.level.block.entity.BlockEntity be = level.getBlockEntity(target);
            if (be instanceof final net.minecraft.world.level.block.entity.SignBlockEntity sign) {
                for (int i = 0; i < entries.size() && i < texts.size(); i++) {
                    final int line = Math.max(0, Math.min(3, entries.get(i).line()));
                    if (!sign.getFrontText().getMessage(line, false).getString().equals(texts.get(i))) {
                        return true;
                    }
                }
                return false;
            }
            if (be instanceof final com.simibubi.create.content.trains.display.FlapDisplayBlockEntity flap) {
                final com.simibubi.create.content.trains.display.FlapDisplayBlockEntity controller = flap.getController();
                if (controller == null) {
                    return false;
                }
                final java.util.List<com.simibubi.create.content.trains.display.FlapDisplayLayout> lines =
                    controller.getLines();
                for (int i = 0; i < entries.size() && i < texts.size() && !lines.isEmpty(); i++) {
                    final int line = Math.max(0, Math.min(lines.size() - 1, entries.get(i).line()));
                    final net.minecraft.network.chat.Component actual =
                        lines.get(line).getSections().get(0).getText();
                    final String actualText = actual == null ? "" : actual.getString();
                    if (!actualText.equals(texts.get(i))) {
                        return true;
                    }
                }
            }
        } catch (final Throwable ignored) {
            // 读不到就当没漂移
        }
        return false;
    }

    /** 连接指向的显示方块：本身是 DisplayTarget，或相邻唯一的 DisplayTarget。 */
    private static BlockPos resolveTarget(final ServerLevel level, final BlockPos sink) {
        if (DirectDisplayWriter.isDisplayTarget(level, sink)) {
            return DirectDisplayWriter.resolveAnchor(level, sink);
        }
        BlockPos found = null;
        for (final Direction direction : Direction.values()) {
            final BlockPos candidate = sink.relative(direction);
            if (DirectDisplayWriter.isDisplayTarget(level, candidate)) {
                if (found != null) {
                    return null;
                }
                found = candidate;
            }
        }
        return found == null ? null : DirectDisplayWriter.resolveAnchor(level, found);
    }

    /** 连接被删除或配置变化时清掉缓存，避免重连后不刷新。 */
    public static void forget(final CableLink link) {
        LAST_PUSHED.remove(link);
        IDLE_ROUNDS.remove(link);
    }
}
