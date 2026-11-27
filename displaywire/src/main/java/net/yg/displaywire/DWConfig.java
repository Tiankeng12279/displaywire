package net.yg.displaywire;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class DWConfig {
    public static final ModConfigSpec SPEC;

    /** 采样/推送间隔（tick）。5 tick ≈ 0.25 秒。 */
    public static final ModConfigSpec.IntValue sampleIntervalTicks;

    /**
     * 内容没变时的强制重写间隔（tick）。
     *
     * <p>显示端可能被玩家手滑改掉（告示牌被编辑、翻牌的读回检测不到的情况），
     * 到点就无条件重写一次，把它拉回来。
     */
    public static final ModConfigSpec.IntValue forceRefreshTicks;

    /** 单个维度内允许的数据源方块数量上限。 */
    public static final ModConfigSpec.IntValue maxSourcesPerDomain;

    /** 单个数据源允许发出的连接数上限。 */
    public static final ModConfigSpec.IntValue maxSinksPerSource;

    /** sable 装配移动后是否重映射线缆端点（默认开；出问题可关）。 */
    public static final ModConfigSpec.BooleanValue sableAssemblyRemap;

    static {
        final ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        sampleIntervalTicks = builder
            .comment(
                "【刷新速度】线缆数据的采样与推送间隔（tick）。5 tick = 0.25 秒，越小越跟手。",
                "调太小会让翻牌显示器频繁重播转场，建议 2~10；调大则明显延迟。"
            )
            .defineInRange("sampleIntervalTicks", 5, 1, 200);

        forceRefreshTicks = builder
            .comment(
                "【刷新速度·兜底】内容没变时，每隔多少 tick 无条件重写一次显示端。",
                "作用是修复「显示被玩家手滑改掉却检测不到」的情况。",
                "100 tick = 5 秒。设为 0 则关闭兜底重写（完全依赖内容变化与读回检测）。"
            )
            .defineInRange("forceRefreshTicks", 100, 0, 24000);

        maxSourcesPerDomain = builder
            .comment("同一维度内允许的数据源方块上限。")
            .defineInRange("maxSourcesPerDomain", 64, 1, 1024);

        maxSinksPerSource = builder
            .comment("单个数据源允许发出的连接数上限。")
            .defineInRange("maxSinksPerSource", 64, 1, 1024);

        sableAssemblyRemap = builder
            .comment(
                "sable 装配/移动方块后，是否把线缆端点重映射到新坐标。",
                "只读取 SubLevelAssemblyHelper#moveBlocks 的公开返回值，不触碰 SubLevel 存储；",
                "若某个 sable 版本行为异常，可把这里关掉。"
            )
            .define("sableAssemblyRemap", true);

        SPEC = builder.build();
    }

    private DWConfig() {
    }
}
