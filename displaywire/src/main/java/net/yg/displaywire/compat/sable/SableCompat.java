package net.yg.displaywire.compat.sable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import net.yg.displaywire.DisplayWireMod;

/**
 * sable 兼容桥（反射实现，sable 未安装时自动降级为「全部属于主世界」）。
 *
 * <p>为什么用反射而不是直接依赖：sable 是本模组的可选前置，直接 {@code import}
 * 会让 sable 缺失时整个模组加载失败。这里只探测 sable 的公开 API
 * （{@code Sable.HELPER.getContaining(Level, Vec3i)}、{@code SubLevel.getUniqueId()}）。
 *
 * <p>兼容性要点：sable 子层里的方块在世界坐标上有固定位置，因此线缆端点、
 * 连接、显示链路都以世界坐标记录，天然可在子层内使用；本类额外提供
 * 「端点属于哪个子层」的判定，供未来做域隔离与装配重映射使用。
 */
public final class SableCompat {
    private static final boolean SABLE_LOADED = ModList.get().isLoaded("sable");

    private static boolean resolved;
    private static Object helper;
    private static Method getContaining;
    private static Method getUniqueId;

    private SableCompat() {
    }

    public static boolean isSableLoaded() {
        return SABLE_LOADED;
    }

    private static synchronized boolean resolve() {
        if (resolved) {
            return helper != null;
        }
        resolved = true;
        if (!SABLE_LOADED) {
            return false;
        }
        try {
            final Class<?> sableClass = Class.forName("dev.ryanhcode.sable.Sable");
            final Field helperField = sableClass.getField("HELPER");
            helper = helperField.get(null);
            final Class<?> subLevelClass = Class.forName("dev.ryanhcode.sable.sublevel.SubLevel");
            getContaining = helper.getClass().getMethod(
                "getContaining",
                Level.class,
                net.minecraft.core.Vec3i.class
            );
            getUniqueId = subLevelClass.getMethod("getUniqueId");
            DisplayWireMod.LOGGER.info("[displaywire] sable bridge resolved via reflection");
            return true;
        } catch (final Throwable throwable) {
            DisplayWireMod.LOGGER.warn("[displaywire] sable present but bridge unavailable: {}", throwable.toString());
            helper = null;
            return false;
        }
    }

    /** 端点所属子层的 UUID；主世界返回 null。 */
    public static UUID subLevelId(final Level level, final BlockPos pos) {
        if (!resolve()) {
            return null;
        }
        try {
            final Object subLevel = getContaining.invoke(helper, level, pos);
            if (subLevel == null) {
                return null;
            }
            return (UUID) getUniqueId.invoke(subLevel);
        } catch (final Throwable throwable) {
            return null;
        }
    }

    public static boolean isInSubLevel(final Level level, final BlockPos pos) {
        return subLevelId(level, pos) != null;
    }
}
