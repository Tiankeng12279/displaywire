package net.yg.displaywire.cable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * 延迟重映射队列。
 *
 * <p><b>为什么需要它</b>：sable 的 {@code SubLevelAssemblyHelper#moveBlocks} 可能运行在
 * 装配/保存流程中间，此时若直接 {@code level.getDataStorage().computeIfAbsent(...)}
 * 往 DataStorage 里插入我们的 SavedData、并立刻 {@code setDirty()}，
 * 有可能与正在进行的存档遍历冲突（ConcurrentModificationException，甚至写坏存档）。
 *
 * <p>所以注入点只做一件事：把「旧坐标 → 新坐标」记进这个纯内存队列；
 * 真正的 {@code CableNetworkManager#remapAll} 由 {@code CableWorldTicker}
 * 在下一个 level tick 里执行，与 sable 的保存流程彻底分开。
 */
public final class DeferredRemap {
    private static final Map<ResourceKey<Level>, Map<BlockPos, BlockPos>> QUEUE = new ConcurrentHashMap<>();

    private DeferredRemap() {
    }

    /** 记录一批待重映射的端点（只写内存，不触碰任何存档数据）。 */
    public static void queue(final ServerLevel level, final Map<BlockPos, BlockPos> mapping) {
        if (mapping == null || mapping.isEmpty()) {
            return;
        }
        // 配置开关在这里判（mixin 里不能碰 DWConfig：它的 NeoForge 类型在类转换期解析不到）
        try {
            if (!net.yg.displaywire.DWConfig.sableAssemblyRemap.get()) {
                return;
            }
        } catch (final Throwable ignored) {
            // 配置尚未加载时按默认放行
        }
        QUEUE.computeIfAbsent(level.dimension(), ignored -> new LinkedHashMap<>()).putAll(mapping);
    }

    /** 在 level tick 里取出并执行。 */
    public static void drain(final ServerLevel level) {
        final Map<BlockPos, BlockPos> mapping = QUEUE.remove(level.dimension());
        if (mapping == null || mapping.isEmpty()) {
            return;
        }
        try {
            final CableNetworkManager manager = CableNetworkData.get(level);
            final int before = manager.linkCount();
            manager.remapAll(mapping);
            net.yg.displaywire.DisplayWireMod.LOGGER.info(
                "[displaywire] remap done on {}: {} moves, links {} -> {}",
                level.dimension().location(), mapping.size(), before, manager.linkCount());
        } catch (final Throwable ignored) {
            // 单次重映射失败不影响主流程
        }
    }

    /** 世界卸载时清空，避免残留到下一个世界。 */
    public static void clear(final ServerLevel level) {
        QUEUE.remove(level.dimension());
    }
}
