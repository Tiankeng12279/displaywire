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
## 5. 旧存档里的 `displaywire:display_connector`（占位注册，已处理）

**症状**：用早期开发版建过的存档进游戏时报 unknown block / 区块加载异常，日志提到 `displaywire:display_connector`。

**原因**：那个 ID 是早期废弃设计留下的，代码清理后不再注册；但老存档的区块里还存着这个方块 ID，解析不到就报错。

**处理**（2026-11-29）：`registry/DWBlocks` 把它作为**占位方块**注册回来——无功能、无配方、无掉落表、不进创造栏，同时注册同名 `BlockItem` 兜住可能残留的物品 ID。

**注意**：只补 `assets/...` 下的 blockstate / model / texture **不起作用**——存档解析走注册表，不走资源。资源只是让它渲染成图而不是紫黑方块。

**验证方式**：用含该方块的旧存档进游戏，日志里不应再出现 unknown block；方块本身可挖掉后正常消失（`noLootTable`，不掉东西）。
## 6. 蓝图 / 结构方块不携带线缆连接（设计后果，非缺陷）

连接存在 `CableNetworkData`（SavedData），属于世界数据；结构方块与 Create 蓝图只搬方块与方块实体 NBT，所以复制出的结构里连接是空的，需要用 `/displaywire link` 手动重连。

可行方案与代价见 [`design-wire-backup.md`](design-wire-backup.md)（参考 drivebywire 的 `WireNetworkBackupBlock`：用方块实体 NBT 承载快照）。当前结论：0.1.x 不做。
