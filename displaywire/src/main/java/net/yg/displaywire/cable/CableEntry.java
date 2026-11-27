package net.yg.displaywire.cable;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * 一条连接里的单个数据项：显示内容 id + 显示行 + 前缀 + 该源自带的配置项索引。
 *
 * <p>一条线缆可以挂多个 {@code CableEntry}，从而同时把多份数据推到同一台显示器的不同行。
 */
public record CableEntry(String channel, int line, String prefix, int option) {

    public static final CableEntry EMPTY = new CableEntry("", 0, "", -1);

    public CableEntry withChannel(final String newChannel) {
        return new CableEntry(newChannel, line, prefix, option);
    }

    public CableEntry withLine(final int newLine) {
        return new CableEntry(channel, newLine, prefix, option);
    }

    public CableEntry withPrefix(final String newPrefix) {
        return new CableEntry(channel, line, newPrefix, option);
    }

    public CableEntry withOption(final int newOption) {
        return new CableEntry(channel, line, prefix, newOption);
    }

    public CompoundTag save() {
        final CompoundTag tag = new CompoundTag();
        tag.putString("Channel", channel);
        tag.putInt("Line", line);
        tag.putString("Prefix", prefix);
        tag.putInt("Option", option);
        return tag;
    }

    public static CableEntry load(final CompoundTag tag) {
        return new CableEntry(
            tag.getString("Channel"),
            tag.getInt("Line"),
            tag.getString("Prefix"),
            tag.contains("Option") ? tag.getInt("Option") : -1
        );
    }

    // ------------------------------------------------------------------ 列表编解码（存档与网络共用，全走 NBT 避免转义）

    public static ListTag saveList(final List<CableEntry> entries) {
        final ListTag list = new ListTag();
        for (final CableEntry entry : entries) {
            list.add(entry.save());
        }
        return list;
    }

    public static List<CableEntry> loadList(final ListTag list) {
        final List<CableEntry> entries = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            entries.add(load(list.getCompound(i)));
        }
        return entries;
    }

    /** 包装成单字段 CompoundTag，便于走网络（{@code ByteBufCodecs.COMPOUND_TAG}）。 */
    public static CompoundTag wrap(final List<CableEntry> entries) {
        final CompoundTag tag = new CompoundTag();
        tag.put("Entries", saveList(entries));
        return tag;
    }

    public static List<CableEntry> unwrap(final CompoundTag tag) {
        if (tag == null || !tag.contains("Entries", Tag.TAG_LIST)) {
            return List.of();
        }
        return loadList(tag.getList("Entries", Tag.TAG_COMPOUND));
    }
}
