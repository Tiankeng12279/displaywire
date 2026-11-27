package net.yg.displaywire.cable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;

/**
 * 独立线缆图：源方块（含通道）→ 接收方块（含接收面）。
 *
 * <p>本类不依赖任何第三方线缆模组：注册名、数据键、序列化格式全部自有。
 * 数据只在服务端维护；客户端只拿到用于画线的拓扑（{@code CableSyncPacket}）。
 */
public final class CableNetworkManager {
    public static final String WORLD_CHANNEL = "world";

    private static int maxSources() {
        try {
            return Math.max(1, net.yg.displaywire.DWConfig.maxSourcesPerDomain.get());
        } catch (final Throwable throwable) {
            return 64;
        }
    }

    private static int maxLinksPerSource() {
        try {
            return Math.max(1, net.yg.displaywire.DWConfig.maxSinksPerSource.get());
        } catch (final Throwable throwable) {
            return 64;
        }
    }

    private final Runnable dirtyMarker;
    private final Map<BlockPos, Map<String, Set<CableLink>>> linksBySource = new HashMap<>();
    private final Map<BlockPos, Map<String, ChannelPayload>> payloadsBySource = new HashMap<>();
    private final Map<BlockPos, Set<CableLink>> linksBySink = new HashMap<>();

    public CableNetworkManager(final Runnable dirtyMarker) {
        this.dirtyMarker = dirtyMarker;
    }

    // ------------------------------------------------------------------ 查询

    public Map<String, ChannelPayload> payloadsAtSink(final BlockPos sinkPos) {
        final Set<CableLink> incoming = linksBySink.get(sinkPos);
        if (incoming == null || incoming.isEmpty()) {
            return Map.of();
        }
        final Map<String, ChannelPayload> merged = new LinkedHashMap<>();
        for (final CableLink link : incoming) {
            final ChannelPayload payload = payloadOf(link.source(), link.channel());
            if (payload != null) {
                merged.put(link.channel(), payload);
            }
        }
        return merged;
    }

    public List<CableLink> linksAtSink(final BlockPos sinkPos) {
        final Set<CableLink> incoming = linksBySink.get(sinkPos);
        return incoming == null ? List.of() : List.copyOf(incoming);
    }

    public Map<String, ChannelPayload> payloadsOfSource(final BlockPos sourcePos) {
        final Map<String, ChannelPayload> values = payloadsBySource.get(sourcePos);
        return values == null ? Map.of() : Map.copyOf(values);
    }

    public ChannelPayload payloadOf(final BlockPos sourcePos, final String channel) {
        final Map<String, ChannelPayload> values = payloadsBySource.get(sourcePos);
        return values == null ? null : values.get(channel);
    }

    public boolean containsLink(final CableLink link) {
        final Map<String, Set<CableLink>> perChannel = linksBySource.get(link.source());
        if (perChannel == null) {
            return false;
        }
        final Set<CableLink> set = perChannel.get(link.channel());
        return set != null && set.contains(link);
    }

    // ------------------------------------------------------------------ 变更

    public Result addLink(final Level level, final CableLink link) {
        if (link.source().equals(link.sink())) {
            return Result.FAIL_SAME_BLOCK;
        }
        if (!linksBySource.containsKey(link.source()) && linksBySource.size() >= maxSources()) {
            return Result.FAIL_TOO_MANY_SOURCES;
        }
        final Set<CableLink> set = linksBySource
            .computeIfAbsent(link.source(), ignored -> new HashMap<>())
            .computeIfAbsent(link.channel(), ignored -> new HashSet<>());
        if (set.size() >= maxLinksPerSource()) {
            return Result.FAIL_TOO_MANY_LINKS;
        }
        if (!set.add(link)) {
            return Result.FAIL_EXISTS;
        }
        linksBySink.computeIfAbsent(link.sink(), ignored -> new HashSet<>()).add(link);
        dirtyMarker.run();
        return Result.OK;
    }

    public boolean removeLink(final CableLink link) {
        final Map<String, Set<CableLink>> perChannel = linksBySource.get(link.source());
        if (perChannel == null) {
            return false;
        }
        final Set<CableLink> set = perChannel.get(link.channel());
        if (set == null || !set.remove(link)) {
            return false;
        }
        if (set.isEmpty()) {
            perChannel.remove(link.channel());
        }
        if (perChannel.isEmpty()) {
            linksBySource.remove(link.source());
        }
        final Set<CableLink> incoming = linksBySink.get(link.sink());
        if (incoming != null) {
            incoming.remove(link);
            if (incoming.isEmpty()) {
                linksBySink.remove(link.sink());
            }
        }
        dirtyMarker.run();
        return true;
    }

    public int removeAllFromSource(final BlockPos sourcePos) {
        final Map<String, Set<CableLink>> perChannel = linksBySource.remove(sourcePos);
        payloadsBySource.remove(sourcePos);
        if (perChannel == null) {
            return 0;
        }
        int removed = 0;
        for (final Set<CableLink> set : perChannel.values()) {
            for (final CableLink link : set) {
                final Set<CableLink> incoming = linksBySink.get(link.sink());
                if (incoming != null) {
                    incoming.remove(link);
                    if (incoming.isEmpty()) {
                        linksBySink.remove(link.sink());
                    }
                }
                removed++;
            }
        }
        dirtyMarker.run();
        return removed;
    }

    public void removeAllAtSink(final BlockPos sinkPos) {
        final Set<CableLink> incoming = linksBySink.get(sinkPos);
        if (incoming == null) {
            return;
        }
        for (final CableLink link : List.copyOf(incoming)) {
            removeLink(link);
        }
    }

    /** 服务端写入一个通道值；返回是否发生变化（用于避免无谓的方块实体同步）。 */
    public boolean setPayload(final BlockPos sourcePos, final String channel, final ChannelPayload payload) {
        if (payload == null || payload.kind() == ValueKind.UNSUPPORTED) {
            return removePayload(sourcePos, channel);
        }
        final Map<String, ChannelPayload> values =
            payloadsBySource.computeIfAbsent(sourcePos, ignored -> new HashMap<>());
        final ChannelPayload previous = values.put(channel, payload);
        if (payload.sameAs(previous)) {
            return false;
        }
        dirtyMarker.run();
        return true;
    }

    public boolean removePayload(final BlockPos sourcePos, final String channel) {
        final Map<String, ChannelPayload> values = payloadsBySource.get(sourcePos);
        if (values == null || values.remove(channel) == null) {
            return false;
        }
        if (values.isEmpty()) {
            payloadsBySource.remove(sourcePos);
        }
        dirtyMarker.run();
        return true;
    }

    public void clearPayloads(final BlockPos sourcePos) {
        if (payloadsBySource.remove(sourcePos) != null) {
            dirtyMarker.run();
        }
    }

    /** sable 装配/移动后重映射端点坐标。 */
    public void remap(final BlockPos from, final BlockPos to) {
        if (from.equals(to)) {
            return;
        }
        remapAll(Map.of(from, to));
    }

    /**
     * 一次性重映射一批端点（sable 装配一次可能移动上百方块）。
     *
     * <p>要点：
     * <ul>
     *   <li>同时改写 {@code source} 与 {@code sink}，避免索引与 {@code CableLink} 内容不一致；</li>
     *   <li>重建时保留每条连接的 {@code line / prefix / option}，不能丢配置；</li>
     *   <li>索引只重建一次，而不是每方块一次。</li>
     * </ul>
     */
    public void remapAll(final Map<BlockPos, BlockPos> mapping) {
        if (mapping == null || mapping.isEmpty()) {
            return;
        }
        boolean changed = false;

        // 1) 源端点与汇端点一起改写
        final Map<BlockPos, Map<String, Set<CableLink>>> rebuilt = new HashMap<>();
        for (final Map.Entry<BlockPos, Map<String, Set<CableLink>>> sourceEntry : linksBySource.entrySet()) {
            final BlockPos newSource = mapping.getOrDefault(sourceEntry.getKey(), sourceEntry.getKey());
            for (final Map.Entry<String, Set<CableLink>> channelEntry : sourceEntry.getValue().entrySet()) {
                for (final CableLink link : channelEntry.getValue()) {
                    final BlockPos newSink = mapping.getOrDefault(link.sink(), link.sink());
                    final CableLink remapped = newSource.equals(link.source()) && newSink.equals(link.sink())
                        ? link
                        : new CableLink(newSource, newSink, link.sinkFace(), link.entries());
                    rebuilt.computeIfAbsent(newSource, ignored -> new HashMap<>())
                        .computeIfAbsent(link.channel(), ignored -> new HashSet<>())
                        .add(remapped);
                    if (newSource != link.source() || newSink != link.sink()) {
                        changed = true;
                    }
                }
            }
        }

        // 2) payload 跟着源方块走
        for (final Map.Entry<BlockPos, BlockPos> entry : mapping.entrySet()) {
            final Map<String, ChannelPayload> moved = payloadsBySource.remove(entry.getKey());
            if (moved != null) {
                payloadsBySource.computeIfAbsent(entry.getValue(), ignored -> new HashMap<>()).putAll(moved);
                changed = true;
            }
        }

        // 无条件重建：装配是一次性的大批量搬迁，宁可多重建一次索引，
        // 也不能因为 changed 判断漏判导致 linksBySource 与 linksBySink 不一致
        linksBySource.clear();
        linksBySource.putAll(rebuilt);
        rebuildSinkIndex();
        dirtyMarker.run();
        changed = true;
    }

    private void rebuildSinkIndex() {
        final Map<BlockPos, Set<CableLink>> rebuilt = new HashMap<>();
        for (final Map<String, Set<CableLink>> perChannel : linksBySource.values()) {
            for (final Set<CableLink> set : perChannel.values()) {
                for (final CableLink link : set) {
                    rebuilt.computeIfAbsent(link.sink(), ignored -> new HashSet<>()).add(link);
                }
            }
        }
        linksBySink.clear();
        linksBySink.putAll(rebuilt);
    }

    // ------------------------------------------------------------------ 持久化

    public CompoundTag save() {
        final CompoundTag root = new CompoundTag();

        final ListTag links = new ListTag();
        final ListTag payloads = new ListTag();
        for (final Map.Entry<BlockPos, Map<String, Set<CableLink>>> sourceEntry : linksBySource.entrySet()) {
            for (final Map.Entry<String, Set<CableLink>> channelEntry : sourceEntry.getValue().entrySet()) {
                for (final CableLink link : channelEntry.getValue()) {
                    links.add(link.save());
                }
            }
        }
        for (final Map.Entry<BlockPos, Map<String, ChannelPayload>> sourceEntry : payloadsBySource.entrySet()) {
            for (final Map.Entry<String, ChannelPayload> channelEntry : sourceEntry.getValue().entrySet()) {
                final CompoundTag tag = new CompoundTag();
                tag.putLong("Source", sourceEntry.getKey().asLong());
                tag.putString("Channel", channelEntry.getKey());
                tag.put("Payload", channelEntry.getValue().save());
                payloads.add(tag);
            }
        }
        root.put("Links", links);
        root.put("Payloads", payloads);
        return root;
    }

    public void load(final CompoundTag root) {
        linksBySource.clear();
        linksBySink.clear();
        payloadsBySource.clear();

        if (root.contains("Links", Tag.TAG_LIST)) {
            for (final Tag entry : root.getList("Links", Tag.TAG_COMPOUND)) {
                final CableLink link = CableLink.load((CompoundTag) entry);
                linksBySource
                    .computeIfAbsent(link.source(), ignored -> new HashMap<>())
                    .computeIfAbsent(link.channel(), ignored -> new HashSet<>())
                    .add(link);
                linksBySink.computeIfAbsent(link.sink(), ignored -> new HashSet<>()).add(link);
            }
        }
        if (root.contains("Payloads", Tag.TAG_LIST)) {
            for (final Tag entry : root.getList("Payloads", Tag.TAG_COMPOUND)) {
                final CompoundTag tag = (CompoundTag) entry;
                payloadsBySource
                    .computeIfAbsent(BlockPos.of(tag.getLong("Source")), ignored -> new HashMap<>())
                    .put(tag.getString("Channel"), ChannelPayload.load(tag.getCompound("Payload")));
            }
        }
    }

    public int linkCount() {
        int count = 0;
        for (final Map<String, Set<CableLink>> perChannel : linksBySource.values()) {
            for (final Set<CableLink> set : perChannel.values()) {
                count += set.size();
            }
        }
        return count;
    }

    /** 遍历所有连接（画线同步用）。 */
    public void forEachLink(final java.util.function.Consumer<CableLink> consumer) {
        for (final Map<String, Set<CableLink>> perChannel : linksBySource.values()) {
            for (final Set<CableLink> set : perChannel.values()) {
                set.forEach(consumer);
            }
        }
    }

    /** 某个源发出的全部连接（源连接器直接把数据推到显示方块时用）。 */
    public List<CableLink> linksOfSource(final BlockPos sourcePos) {
        final Map<String, Set<CableLink>> perChannel = linksBySource.get(sourcePos);
        if (perChannel == null) {
            return List.of();
        }
        final List<CableLink> out = new ArrayList<>();
        perChannel.values().forEach(out::addAll);
        return out;
    }

    /** 所有被连接引用的数据源方块。 */
    public Set<BlockPos> sources() {
        return Set.copyOf(linksBySource.keySet());
    }

    /** 所有连接。 */
    public List<CableLink> allLinks() {
        final List<CableLink> out = new ArrayList<>();
        forEachLink(out::add);
        return out;
    }

    /** 把一条连接的通道换掉（返回是否成功）。 */
    public boolean replaceChannel(final CableLink link, final String newChannel) {
        if (link.channel().equals(newChannel)) {
            return false;
        }
        if (removeLink(link)) {
            return addLink(null, new CableLink(link.source(), newChannel, link.sink(), link.sinkFace()))
                == Result.OK;
        }
        return false;
    }

    public enum Result {
        OK,
        FAIL_EXISTS,
        FAIL_SAME_BLOCK,
        FAIL_TOO_MANY_SOURCES,
        FAIL_TOO_MANY_LINKS
    }
}
