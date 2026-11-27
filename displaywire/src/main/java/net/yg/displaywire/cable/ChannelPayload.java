package net.yg.displaywire.cable;

import net.minecraft.nbt.CompoundTag;

/**
 * 线缆通道上传输的值：一个数值 + 一段文本 + 种类标记。
 *
 * <p>数值用于「数字/强度」类字段，文本用于「名字/ID」类字段，
 * 显示端（Create 的 DisplayTarget）只吃文本，因此两者都保留。
 */
public record ChannelPayload(int level, double number, String text, ValueKind kind) {
    public static final ChannelPayload UNSUPPORTED = new ChannelPayload(0, 0.0D, "", ValueKind.UNSUPPORTED);
    public static final ChannelPayload EMPTY_TEXT = new ChannelPayload(0, 0.0D, "", ValueKind.TEXT);

    public static ChannelPayload text(final String value) {
        return new ChannelPayload(0, 0.0D, value == null ? "" : value, ValueKind.TEXT);
    }

    public static ChannelPayload number(final double value) {
        return new ChannelPayload(0, value, formatNumber(value), ValueKind.NUMBER);
    }

    public static ChannelPayload level(final int value) {
        final int clamped = Math.max(0, Math.min(15, value));
        return new ChannelPayload(clamped, clamped, Integer.toString(clamped), ValueKind.LEVEL);
    }

    public static ChannelPayload flag(final boolean value) {
        return new ChannelPayload(value ? 1 : 0, value ? 1 : 0, value ? "ON" : "OFF", ValueKind.FLAG);
    }

    /** 供显示端使用的单行文本。 */
    public String asLine() {
        return switch (kind) {
            case UNSUPPORTED -> "--";
            case TEXT -> text.isEmpty() ? "-" : text;
            case NUMBER -> formatNumber(number);
            case LEVEL -> Integer.toString(level);
            case FLAG -> level > 0 ? "ON" : "OFF";
        };
    }

    private static String formatNumber(final double value) {
        if (Math.abs(value - Math.rint(value)) < 1.0E-6D) {
            return Long.toString((long) Math.rint(value));
        }
        return String.format(java.util.Locale.ROOT, "%.2f", value);
    }

    public CompoundTag save() {
        final CompoundTag tag = new CompoundTag();
        tag.putInt("Level", level);
        tag.putDouble("Number", number);
        tag.putString("Text", text);
        tag.putByte("Kind", (byte) kind.ordinal());
        return tag;
    }

    public static ChannelPayload load(final CompoundTag tag) {
        final ValueKind[] values = ValueKind.values();
        final int ordinal = tag.getByte("Kind");
        final ValueKind kind = ordinal >= 0 && ordinal < values.length ? values[ordinal] : ValueKind.UNSUPPORTED;
        return new ChannelPayload(tag.getInt("Level"), tag.getDouble("Number"), tag.getString("Text"), kind);
    }

    public boolean sameAs(final ChannelPayload other) {
        return other != null
            && other.kind == kind
            && other.level == level
            && Math.abs(other.number - number) < 1.0E-6D
            && other.text.equals(text);
    }
}
