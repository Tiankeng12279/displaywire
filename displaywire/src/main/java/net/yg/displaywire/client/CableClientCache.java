package net.yg.displaywire.client;

import java.util.List;
import net.yg.displaywire.cable.CableLink;

/** 客户端只读的线缆拓扑缓存（服务端同步而来，仅用于画线）。 */
public final class CableClientCache {
    private static List<CableLink> links = List.of();

    private CableClientCache() {
    }

    public static void set(final List<CableLink> incoming) {
        links = List.copyOf(incoming);
    }

    public static List<CableLink> links() {
        return links;
    }

    public static void clear() {
        links = List.of();
    }
}
