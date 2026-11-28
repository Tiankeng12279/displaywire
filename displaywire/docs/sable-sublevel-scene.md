# sable 子层验收场景（verification.md §5 的固定现场）

> 状态：**前置步骤已定稿，命令与日志已在本机实测**（2026-11-28，开发服务端）。
> 5.1–5.4 里标 👁 / 🖐 的截图、手操作部分由执行者按第 4 节跑，证据回填 #7。

## 0. 结论

最短可达路径**不需要航空学（Create: Aeronautics），也不经过任何 sable 物品**：
sable 2.0.5 自带 OP 命令（`/sable assemble` / `shatter` / `spawn` / `teleport` / `physics` / `name` / `info`），
装配（5.3）、拖动（5.2）、拆解（5.4 的命令侧）都能在命令行复现；
只有**热图断裂 `SubLevelHeatMapManager#split()`** 必须执行者用手敲掉一块方块 —— 见 §4 Step 5。

## 1. 环境：存档与模组

| 项 | 值 | 依据 |
|---|---|---|
| 运行目录 | `_work/run`（存档在 `_work/run/saves/`） | `displaywire/build.gradle` 的 `gameDirectory = project.file('../_work/run')` |
| 推荐存档 | `_work/run/saves/新的世界`（已存在；`allowCommands=1`，房主权限 4） | `level.dat` 内 `allowCommands` = 1 |
| 模组 | `create-1.21.1-6.0.10.jar`、`sable-neoforge-1.21.1-2.0.5.jar`、`sable-companion-common-1.21.1-1.6.0.jar`、本模组 | `displaywire/libs/` 经 `localRuntime files(compatLibs)` 进 dev 运行面 |
| sable 版本 | **2.0.5**（jar 内 `META-INF/neoforge.mods.toml`：`version = "2.0.5"`） | `displaywire/gradle.properties`：`sable_mod_version=2.0.5` |
| 航空学 | **不需要**（造子层用 sable 命令，不用航空学的物品） | 见 §2 |
| 已在 2.0.5 跑通的客户端 | 大包 `D:\pcl2\.minecraft\versions\CCNR-铁路集成`（sable 2.0.5 + 本模组 0.1.0，2026-11-27 23:19 会话） | 大包 `logs/2026-11-27-8.log.gz`，实测见 §5.1 |

**票里写的「sable 1.2.2 必需」已过期**：`_work/logs/runclient.log:36` 那行 `Sable 1.2.2 (sable)` 是 11-26 的旧运行；libs 现在放的是 2.0.5。

2.0.5 上的运行状态分两处看：**大包客户端**（CCNR-铁路集成）已于 2026-11-27 23:19 会话跑通并出了 `remap done`（§5.1）；**开发客户端的 `runClient`** 自 1.2.2 迁到 2.0.5 后还没起过，而 5.x 现场用的正是它 —— 这一步由 #7 顺带覆盖。

## 2. 为什么不用物品、不用航空学

- **sable 没有自己的方块/物品**：`assets/sable/lang/en_us.json` 里 `item.sable.*` / `block.sable.*` 数量为 0；
  jar 里 `dev/ryanhcode/sable/` 只有 `api/block/*` 这类接口，没有注册类。所以「拿 sable 的物品造子层」这条路不存在。
- **创建子层的入口就是命令**（2.0.5 jar 实测，`javap -c`）：`SableCommand.register` 引用 `SableAssembleCommands` /
  `SablePhysicsCommands` / `SableSpawnCommands` / `SableStorageCommands` / `SableSubLevelCommands`，
  且 `/sable` 根节点 `requires(hasPermission(2))`；`SableAssembleCommands.class` 常量池里有
  `assemble` / `shatter` / `area` / `connected` / `sphere` / `cube`。
- **航空学只是把它做成玩家能造的飞行器**。造子层不必装它；但**大包不是禁区**：11-27 的整服崩溃现场
  （`MixinPreProcessorException: Attach error for displaywire.mixins.json:MixinSableAssemblyHelper`）和修复后的验证
  都在 `D:\pcl2\.minecraft\versions\CCNR-铁路集成`（见 §5.1）。要把大包当现场也可以，只记住两条：
  里面还有 `sablefixer-1.1.4.jar` 等补丁模组在场；判定只认日志 + 画面，不认"我点了它应该好了"。

## 3. 命令清单（2.0.5 实测）

| 命令 | 作用 |
|---|---|
| `/sable assemble area <from> <to>` | 把区域装成一个子层（**5.3 用这条**） |
| `/sable assemble cube <range> [origin]`、`sphere <radius> [origin]`、`connected [from] [capacity]` | 其它形状的装配 |
| `/sable assemble shatter sub_level <选择器>` | 把一个子层拆成每块一个的新子层（**不是**热图 split，见 §6） |
| `/sable teleport <选择器> <x y z> [angle]` | 挪子层（5.2 的拖动） |
| `/sable physics impulse <选择器> linear <x y z> [global/local]` | 给子层加速度（5.2 的起飞） |
| `/sable paused <true/false>` | 暂停/恢复物理（观察场景前先暂停，否则结构会掉下去） |
| `/sable name set <选择器> <名字>`、`/sable info <选择器>` | 命名与查质量/位置 |
| `/displaywire link <源> <汇> <通道>`、`/displaywire status <pos>` | 建连与查状态（都需 OP 2） |

选择器：`@e` 全部 · `@n` 最近 · `@l` 最新 · `@i` 我所在 · `@v` 视线内 · `@t` 追踪中。

## 4. 前置步骤（可复制粘贴，坐标固定在 x≈1000 / y≈100 / z≈1000）

**Step 0 准备**：进存档，确认开着作弊（单人房主权限 4）。

```
/sable paused false
/forceload add 992 992 1032 1032
```

**Step 1 搭 3 格结构**（中间一格是桥，5.4 就敲它）：

```
/setblock 1000 100 1000 minecraft:chest
/setblock 1001 100 1000 minecraft:stone
/setblock 1002 100 1000 minecraft:oak_sign
```

**Step 2 建连**（不需要手持线缆，命令直连）：

```
/displaywire link 1000 100 1000 1002 100 1000 count
/displaywire status 1000 100 1000
```

算通过：回显 `link ...: OK`；`status` 里 `payloads@... = 4`（含 `count`），`link -> ... target=true`。

**Step 3 装配（5.3）**：

```
/sable paused true
/sable assemble area 1000 100 1000 1002 100 1000
/sable name set @l dw-5.3
/sable info @l
```

算通过：回显 `Assembled a region 3 blocks to a new sub-level`；
日志出现 `[displaywire] remap done on minecraft:overworld: N moves, links A -> B` 且 **A == B**；
**不出现** `MixinPreProcessorException` / `Attach error`。

**Step 4 拖动 / 起飞（5.2）**：

```
/sable paused false
/sable physics impulse @l linear 0 6 0
/sable teleport @l 1000 106 1000
```

算通过（👁）：线缆连线跟随机体走，不留在原虚空；两帧截图或短视频。

**Step 5 断裂（5.4）—— 两条，口径不同**

5.4-a 命令可复现（走 `assembleBlocks`，但**不**是热图 split）：

```
/sable assemble shatter sub_level @l
/sable info @e
```

5.4-b 真 `split()` 路径（**必须手敲**，见 §6）：站在子层上，把 Step 1 中间那块 `stone` 敲掉。
热图 flood-fill 发现两块区域不再相连 → `SubLevelHeatMapManager#split()` →
对每个新区域调 `SubLevelAssemblyHelper#assembleBlocks`（2026-11-27 整服崩在 attach 的就是这条）。

两条都算通过：连接与配置不丢、日志再出 `remap done ... links A == B`、无 mixin 异常。

## 5. 实测记录（2026-11-28 21:19–21:22，本机开发服务端）

现场：`_work/run/sable-scene/`（为本次实测新开的服务端世界，没碰 `world` 与 `saves/新的世界`），
命令走 RCON 下发，日志：`_work/logs/issue6-sable-scene.log`。

| 动作 | 实测结果 |
|---|---|
| 启动（sable 2.0.5 + displaywire） | `Sable 2.0.5 (sable)`；`[displaywire] sable detected; sub-level bridge reachable`；`sable assembly helper loaded: dev.ryanhcode.sable.api.SubLevelAssemblyHelper` |
| `/sable assemble area 1000 100 1000 1002 100 1000` | `Assembled a region 3 blocks to a new sub-level`；子层质量 2.5；日志 `remap done on minecraft:overworld: 3 moves, links 2 -> 2` |
| 物理未暂停时的表现 | 结构自由落体：`Position: y=100.48` → `y=70.48`（所以要观察先 `/sable paused true`） |
| `/sable assemble area 1020 120 1000 1022 120 1000` | `remap done ...: 3 moves, links 3 -> 3` |
| `/sable assemble shatter sub_level @l` | `Shattered sub-level into 2 new sub-levels`（质量 2.5 → 2.0 + 0.5）；`remap done ...: 2 moves, links 3 -> 3` |
| `/displaywire status` 查装配前的世界坐标 | `payloads@... = 0`、`blockEntity@... = none` —— 方块已搬进 plot，世界坐标不再是判定点 |

### 5.1 大包（CCNR-铁路集成）实测：崩溃现场与修复验证同一处

YG 2026-11-27 在大包里自己跑过，日志可核：

| 会话 | 结果 |
|---|---|
| `logs/2026-11-27-7.log.gz`（21:45–23:19） | `MixinPreProcessorException: Attach error for displaywire.mixins.json:MixinSableAssemblyHelper ... during activity: [Transform]` → 23:07 服务端崩溃（`crash-reports/crash-2026-11-27_23.07.56-server.txt`） |
| `logs/2026-11-27-8.log.gz`（23:19–23:32，装的是 23:09 修好的 jar，世界 `新的世界`） | 23:21:41 `remap done on minecraft:overworld: 76 moves, links 12 -> 12`；23:21:47 `remap done ...: 1 moves, links 12 -> 12`；无 attach 异常 |
| `logs/debug.log`（23:33–11-28 00:06） | 只建连/游玩、没走装配，故无 `remap done`；仍有 4 条 `display_connector` 模型缺失错 —— 那是老存档里的残留方块，不是当前 jar 的资源（jar 里已经没有 display_connector） |

含义：**A == B 在真实的 100+ 模组包、76 块规模上成立**，修（mixin 不再引用第三方类型）在真机包上验过；
5.3/5.4 的日志判据因此不是"只在 dev 服务端能过"的纸面判据。这次 76 moves 具体是装配还是断裂触发，
日志没写，需要在 5.3/5.4 分步各跑一次才能分别归因。

## 6. 边界与坑（都是实测撞到的）

1. **装配后世界坐标失效**：源/汇方块搬进 plot，`/displaywire status <旧世界坐标>` 查不到东西；
   「连接还在不在」只能靠游戏内画面（连线 + 显示内容），日志只保证**条数**没少（A == B）。
2. **`/setblock ... air` 打不进 plot**：回显 `Could not set the block`，plot 内方块不受世界 setblock 影响。
   所以 5.4-b 的 `split()` 只能手敲 —— 这是 sable 的坐标系，不是本模组的问题。
3. **`/sable assemble shatter` ≠ `split()`**：shatter 走 `shatterBlocks` → 逐块 `assembleBlocks`，不进热图。
   要复现 11-27 那条 attach，必须走 5.4-b。
4. **子层会掉**：物理默认开，装配完的结构自由落体；先 `/sable paused true` 再观察。
5. **命令都要 OP 2**：单人世界必须开作弊（`allowCommands=1`），否则 `/sable`、`/displaywire` 全部拒绝。

## 7. 清理

- 本次实测用的服务端世界：`_work/run/sable-scene/`（内含 3 个子层），要不要留作现场由 YG 定；
- 实测期间改过 `_work/run/server.properties`（开 RCON + 换 `level-name`），**已复原**（备份 `server.properties.bak-before-issue6`）；
- 证据日志：`_work/logs/issue6-sable-scene.log`。
