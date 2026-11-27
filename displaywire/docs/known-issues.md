# 已知问题

## 1. Create Railways Navigator 并行加载崩溃（与本模组无关）

**症状**：启动时崩溃，`crash-*.txt` 里只有一条失败模组：

```
-- Mod loading issue for: createrailwaysnavigator --
```

**栈**：

```
java.util.ConcurrentModificationException
  at java.util.HashMap.computeIfAbsent
  at ponder@1.0.82/net.createmod.catnip.render.StitchedSprite.<init>
  at create@6.0.10/.../foundation/block/connected/CTSpriteShifter.getCT
  at createrailwaysnavigator/de.mrjulsen.crn.registry.ConnectedTextures.<clinit>
  at createrailwaysnavigator/de.mrjulsen.crn.registry.ModBlocks.<clinit>
  at createrailwaysnavigator/.../CreateRailwaysNavigator.init
```

**根因**：CRN 在 `ModBlocks.<clinit>` 阶段就去初始化连接纹理（`ConnectedTextures`），
而 NeoForge 的 mod 构造是**多线程并行**的（`ModLoader.dispatchParallelTask` + ForkJoin）。
Create 的 `StitchedSprite` 内部用非线程安全的静态 `HashMap` 做 sprite 缓存，
两个线程同时命中同一个 bucket 时 `computeIfAbsent` 直接抛 CME。

**性质**：**竞态，不是确定性 bug**。同一套 mod 不改任何东西重启，有时能进游戏——
线程调度、磁盘/杀软延迟、JVM 线程数、其它 mod 的初始化耗时都会改变交错顺序。

**归属证据**：

| 检查 | 结果 |
|---|---|
| 崩溃报告里的失败模组 | 只有一个：`createrailwaysnavigator` |
| 崩溃报告里的 `displaywire` | 仅出现在 Mod List 一行，无栈、无异常 |
| `latest.log` 里的 `displaywire` | 只有被发现 / `Create: Display by Wire 0.1.0` / mod 列表，无 WARN/ERROR |

本模组在构造期只做 `DeferredRegister` 注册；对 Create 类的首次触达（`DisplaySource.BY_BLOCK.add`）
放在串行的 `FMLCommonSetupEvent#enqueueWork` 里，不参与那段并行竞争。

**处置**：

1. 升级 / 更换 CRN 版本（`*-C6` 这条线在构造期做纹理初始化，属它自己的顺序问题）。
2. 或在整合包里先不放 CRN。
3. 反馈用一句话：
   *"CRN initializes `ConnectedTextures` in `ModBlocks.<clinit>` during parallel mod construction,
   racing on Create's `StitchedSprite` static HashMap → ConcurrentModificationException."*
   → https://github.com/MisterJulsen/Create-Train-Navigator/issues

**不可用的回避手段**：FML 4.0.44 的 `ModLoader` 没有暴露关闭并行构造的开关
（`javap -c` 检查过，唯一的 `System.getProperty` 是 `java.version`），
所以不能靠启动参数把它变成串行加载。

**本模组不提供这个防护**：防护需要在 `bootstrap classloader` 层替换
`StitchedSprite` 的静态集合，mod 层拿不到那个 classloader 的可见性，做不干净。
因此 `DWConfig` 里**没有**相关配置项——留一个改了不起作用的开关只会误导人。
等 FML 暴露串行构造开关，或 Create 自己改用并发安全的集合，这个问题才可能从 mod 层解决。
