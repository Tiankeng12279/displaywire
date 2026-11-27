package net.yg.displaywire.cable;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * 一条线缆连接：源方块 → 接收方块，**可承载多个数据项**（{@link CableEntry}）。
 *
 * <p>每个数据项有自己的「显示内容 id」（Create 显示源如 {@code create:fill_level}，
 * 或本模组兜底字段 {@code displaywire:count}）、显示行、前缀、源自带配置项索引。
 * 于是一条线就能把多份数据推到同一台显示器的不同行。
 *
 * <p>存档兼容：旧版本把单个数据项直接写在 {@code Channel/Line/Prefix/Option} 上，
 * 读取时自动转成一条 entry。
 */
public record CableLink(BlockPos source, BlockPos sink, Direction sinkFace, List<CableEntry> entries) {

    public CableLink {
        entries = List.copyOf(entries);
    }

    // ------------------------------------------------------------------ 便捷构造（单条目，兼容旧调用）

    public CableLink(final BlockPos source, final String channel, final BlockPos sink, final Direction sinkFace) {
        this(source, sink, sinkFace, List.of(new CableEntry(channel, 0, "", -1)));
    }

    public CableLink(
        final BlockPos source,
        final String channel,
        final BlockPos sink,
        final Direction sinkFace,
        final int line,
        final String prefix
    ) {
        this(source, sink, sinkFace, List.of(new CableEntry(channel, line, prefix, -1)));
    }

    public CableLink(
        final BlockPos source,
        final String channel,
        final BlockPos sink,
        final Direction sinkFace,
        final int line,
        final String prefix,
        final int option
    ) {
        this(source, sink, sinkFace, List.of(new CableEntry(channel, line, prefix, option)));
    }

    // ------------------------------------------------------------------ 条目操作

    public CableLink withEntries(final List<CableEntry> newEntries) {
        return new CableLink(source, sink, sinkFace, newEntries);
    }

    public CableLink withEntry(final int index, final CableEntry entry) {
        if (index < 0 || index >= entries.size()) {
            return this;
        }
        final List<CableEntry> copy = new ArrayList<>(entries);
        copy.set(index, entry);
        return withEntries(copy);
    }

    public CableLink withAddedEntry(final CableEntry entry) {
        final List<CableEntry> copy = new ArrayList<>(entries);
        copy.add(entry);
        return withEntries(copy);
    }

    public CableLink withoutEntry(final int index) {
        if (index < 0 || index >= entries.size()) {
            return this;
        }
        final List<CableEntry> copy = new ArrayList<>(entries);
        copy.remove(index);
        return withEntries(copy);
    }

    /** 第一个条目（旧代码的单条目视图）。 */
    public CableEntry primary() {
        return entries.isEmpty() ? CableEntry.EMPTY : entries.get(0);
    }

    public String channel() {
        return primary().channel();
    }

    public int line() {
        return primary().line();
    }

    public String prefix() {
        return primary().prefix();
    }

    public int option() {
        return primary().option();
    }

    public CableLink withChannel(final String newChannel) {
        return withEntry(0, primary().withChannel(newChannel));
    }

    public CableLink withLine(final int newLine) {
        return withEntry(0, primary().withLine(newLine));
    }

    public CableLink withPrefix(final String newPrefix) {
        return withEntry(0, primary().withPrefix(newPrefix));
    }

    public CableLink withOption(final int newOption) {
        return withEntry(0, primary().withOption(newOption));
    }

    // ------------------------------------------------------------------ 存档

    public CompoundTag save() {
        final CompoundTag tag = new CompoundTag();
        tag.putLong("Source", source.asLong());
        tag.putLong("Sink", sink.asLong());
        tag.putByte("Face", (byte) sinkFace.get3DDataValue());

        final ListTag list = new ListTag();
        for (final CableEntry entry : entries) {
            list.add(entry.save());
        }
        tag.put("Entries", list);
        return tag;
    }

    public static CableLink load(final CompoundTag tag) {
        final BlockPos source = BlockPos.of(tag.getLong("Source"));
        final BlockPos sink = BlockPos.of(tag.getLong("Sink"));
        final Direction face = Direction.from3DDataValue(tag.getByte("Face"));

        if (tag.contains("Entries", Tag.TAG_LIST)) {
            final ListTag list = tag.getList("Entries", Tag.TAG_COMPOUND);
            final List<CableEntry> entries = new ArrayList<>(list.size());
            for (int i = 0; i < list.size(); i++) {
                entries.add(CableEntry.load(list.getCompound(i)));
            }
            if (!entries.isEmpty()) {
                return new CableLink(source, sink, face, entries);
            }
        }
        // 旧格式：单条目
        return new CableLink(
            source,
            sink,
            face,
            List.of(new CableEntry(
                tag.getString("Channel"),
                tag.getInt("Line"),
                tag.getString("Prefix"),
                tag.contains("Option") ? tag.getInt("Option") : -1
            ))
        );
    }
}
