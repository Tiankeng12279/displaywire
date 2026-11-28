# 验证记录

状态标记：**已执行** / **已执行（人眼旁证）** / **部分** / **未执行**（部分 = 机器可判部分已过、画面待采集；人眼旁证 = 现场看过、无文件留痕，记录在 [`verification/attested.md`](verification/attested.md)）。

> 证据台账与命名规约：[`verification/README.md`](verification/README.md)。
> 机器自检：`py displaywire/scripts/verify_evidence.py`（按步号核对证据是否到位、日志断言是否成立；「待采集」不算失败）。

## 1. 构建

| 项 | 结果 |
|---|---|
| 命令 | `./gradlew build`（`JAVA_HOME=C:/Program Files/Java/jdk-21.0.10`） |
| 状态 | **已执行，BUILD SUCCESSFUL** |
| 产物 | `displaywire/build/libs/displaywire-0.1.0.jar` —— 157,355 字节，sha256 `afa31dd8…`（**2026-11-28 23:22 重建**：修 #16 右键菜单不渲染、#17 提示文案取方块名；并入 #14 的 `logoFile`。重建前是 142,033 字节 / `05302ee2…`） |
| 元数据 | jar 内 `META-INF/neoforge.mods.toml`，`displayName = "Create: Display by Wire"`，`create` 依赖为 `required`，`logoFile = "logo.png"`（jar 根目录 15,013 字节，来自 #14） |
| 资源 | jar 内 `assets/displaywire/*` 9 个文件 + `data/displaywire/*` 3 个文件（当前构建实测；此项随资源增删漂移，以 `unzip -l` 实测为准） |

## 2. 开发服务端启动（`./gradlew runServer`）

| 检查点 | 结果 |
|---|---|
| 模组被加载 | **已执行**：日志出现 `Create: Display by Wire 0.1.0 (displaywire)` |
| Create 6.0.10 加载 | **已执行**：`Created 157 recipes which will be injected into the game` |
| sable 加载 | **已执行**：`Assigned physics scene ID 0 to minecraft:overworld` 等 |
| sable 反射桥 | **已执行**：`[displaywire] sable bridge resolved via reflection` |
| 子层桥可达 | **已执行**：`[displaywire] sable detected; sub-level bridge reachable` |
| 配方/战利品解析 | **已执行**：日志无 `Couldn't parse` / `Failed to parse` 相关条目 |
| 服务端就绪 | **已执行**：`Done (3.443s)! For help, type "help"` |

日志：`displaywire/logs/runserver.log`

## 3. 开发客户端启动（`./gradlew runClient`）

| 检查点 | 结果 |
|---|---|
| 客户端启动并进入世界 | **已执行**：日志 `Dev[local:E:86207c9f] logged in with entity id 1` / `Dev加入了游戏` |
| Create 在客户端加载 | **已执行**：`[co.si.cr.Create/]: Created 157 recipes which will be injected into the game` |
| flywheel 渲染后端 | **已执行**：`[flywheel/]: Started 10 worker threads` |
| sable 客户端通道 | **已执行**：`Client UDP channel active` |
| 本模组客户端加载 | **已执行**：`[displaywire] sable bridge resolved via reflection` |
| 资源包内含本模组 | **已执行**：`Reloading ResourceManager: vanilla, ..., mod/create, mod/neoforge, mod/sable, mod/displaywire` |
| 配置界面 / 线缆渲染 / 同步包注册后二次启动 | **已执行**：第二次启动同样进入世界，日志无 crash、无 `Exception`、无 `Failed to`（`logs/runclient2.log`） |
| 崩溃 | 无 crash report 产生 |

日志：`displaywire/logs/runclient.log`、`displaywire/logs/runclient2.log`

## 3.5 自动化自检（`runServer` 内，**已执行**）

`DWSelfTest` 在 `-Ddisplaywire.selftest=true` 时接管固定坐标（200,100,200）自动搭场景：

```
箱子(石头 x7) ━━ 线缆(displaywire:count) ━━> 橡木告示牌（DisplayTarget）
```

**场景里没有任何本模组方块**，并跑**两轮**以验证刷新（`logs/selftest12.log`）：

```
[displaywire][selftest] link=OK payloads=4 pushed=true first='7' preview='3' pushedAgain=true second='3'
```

- 第一轮：箱子 7 个石头 → 告示牌 `7`
- 改成 3 个 → `preview='3'`（当场算出新值）→ 推送 → 告示牌 `3`

即：无中间方块、无 Create 显示链接器，且**数据变化会刷新**。

## 4. 游戏内功能验收（**已执行**，2026-11-28；15 步：12 步有图 + 3 步大包人眼旁证）

> **判据已定稿**：每步都给「算通过」的硬条件与「留下什么证据」。证据统一按 `docs/verification/` 的命名规约（截图 `<节号>-<步号>-<说明>.png`，日志摘录 `<节号>-<步号>-<说明>.log`，逐项见台账），执行后在 #7 回填。
> 执行者：标 🤖 的可脚本断言，标 👁 的必须人眼，标 🖐 的必须真的在游戏里手操作。
> **现场（已定，2026-11-28）**：开发客户端 `./gradlew runClient`，存档 `_work/run/saves/新的世界`（创造、作弊已开）。§4 跑完**接着用同一个客户端**跑 §5，不另起一次。
> **语言（已定 2026-11-28，照英文采）**：dev 客户端的语言列表整个是空的（NFRT 的 vanilla 资源包没挂上，日志有 `Assets URL 'union:/…neoforge.jar!/assets/.mcassetsroot' uses unexpected schema`），界面固定英文，语言文件本身是齐的（`fill_dev_assets.py` 已把 assets 补到 4032 个对象）。判据按**英文串**判，下表给了中英对照；截图就是英文界面，不改判据含义。
> **证据口径（已定）**：整份日志与截图**不入库**（沿用 `compat-instance.md`），只把与断言相关的日志原文摘录进 `docs/verification/*.log`；截图改名后留在 `_work/run/screenshots/`，路径记台账。

### 4.A 翻牌显示器（`create:display_board`，接传动轴满足转速）

| # | 步骤 | 算通过 | 证据 | 谁 |
|---|---|---|---|---|
| 4.1 | 创造栏「机械动力：线缆显示」页签取三件物品 | 页签存在，三项可取 | 截图 | 👁 |
| 4.2 | 手持 `data_cable` 右键箱子 | 快捷栏提示「已选中数据源：箱子」，英文界面下即 `Data source selected: Chest`（键 `displaywire.client.source_selected`）；箱子被框住 | 截图 | 🖐 |
| 4.3 | 右键翻牌显示器 | 提示「已连接」，英文界面下即 `Linked` 或 `Linked: <目标名>`（键 `cable.failed.ok` / `cable.linked`）；出现青色连线 | **已执行（人眼旁证）**：[attested.md](verification/attested.md)（大包 `CCNR-铁路集成`，jar `05302ee2…`） | 🖐 |
| 4.4 | 往箱子丢物品 | 丢下后**无可感延迟地**跟随（原判据「0.25 s 内」降级：人手按 F2 必慢于 0.25 s，两帧证明不了这个下界；配置值仍是 `sampleIntervalTicks=5`＝0.25 s） | **已执行（人眼旁证）**：[attested.md](verification/attested.md)（大包实测）；要留痕可补两帧或 ≤5 s 录屏 | 👁 |
| 4.5 | 配置面板加**第二条**数据项：内容选转速，行选第 2 行 | 第 1、2 行同时显示各自内容，**互不清空** | 截图 | 🖐 |
| 4.6 | 用面板红色 `✕` 删掉第二条 | 只剩第 1 行，第 2 行被清空且不影响第 1 行 | 截图 | 🖐 |

**4.A 的判据要点**：翻牌两行都必须出现内容（只测第 1 行测不到「写一行抹掉另一行」那类回归），且一个源能同时推两条数据到不同行。

### 4.B 辉光管（`create:nixie_tube`）

| # | 步骤 | 算通过 | 证据 | 谁 |
|---|---|---|---|---|
| 4.7 | 白管重复 4.2–4.4 | 数值正常显示 | 截图 | 🖐 |
| 4.8 | 染成任一颜色后重看 | 文本仍渲染，颜色生效 | 截图 | 👁 |
| 4.9 | 同角度昼夜各一张 | 环境光变化不影响渲染：两张都看清 `US441,262` | **已执行**：[正午](_work/run/screenshots/4.9-nixie-day.png) / [午夜](_work/run/screenshots/4.9-nixie-night.png) | 👁 |

> **4.9 的判据已改（2026-11-28）**：Create 6.0.10 里**没有独立的「发光管」** —— `NixieTubeBlock` 的 `DyeColor` 是方块注册属性（16 种颜色各一个方块，所以 4.8 的「染色」其实是换一块彩色管），`NixieTubeBlockEntity` 只有 `displayedStrings` / `customText` / `redstoneStrength`，没有任何 glow 字段（`javap -p` 实测）。
> 改成验它真正想拦的那个回归：**环境光变化不影响渲染** —— 同一角度、同一数值，`/time set midnight` 与 `/time set noon` 各截一张，两张都要看清数字。证据 `4.9-nixie-night.png` / `4.9-nixie-day.png`。

**判据**：只测白 / 一个染色 / 一个发光三种代表状态，不穷举 17 色。

### 4.C 告示牌（`minecraft:oak_sign`）

| # | 步骤 | 算通过 | 证据 | 谁 |
|---|---|---|---|---|
| 4.10 | 两条链分别写第 1 行、第 3 行 | 两行都在，互不影响 | **已执行（人眼旁证）**：[attested.md](verification/attested.md)（大包实测） | 🖐 |
| 4.11 | **手动**把第 3 行改成别的文字 | **5 秒内**被写回原文 | **已执行**（本次用辉光管复现，机制同为读回校验 + `forceRefreshTicks=100` 兜底）：[改后 `US400,262`](_work/run/screenshots/4.11-sign-drift-before.png) → [5 秒内写回 `US441,262`](_work/run/screenshots/4.11-sign-drift-after.png)；大包另有告示牌第 3 行的旁证 | 🖐 |

**判据**：第 4.11 步是读回校验（`contentDrifted`）的唯一验收点，没有它等于这条新机制没验过。

> 4.10 / 4.11 没有 🤖 断言可用：`/displaywire status` 只读告示牌第 1 行（`DWCommand#status` 的 `getMessage(0, false)`），第 3 行看不到。**已定：不为验收改命令**（改代码要连带重跑 §2/§3 的启动验证），这两步按人眼判。

### 4.D 面板外观（现在不是一页式面板了）

当前 UI：**浅灰外框 + 深色网格内容区 + 左侧黄铜竖线 + 底部工具条**，分**列表页**与**编辑页**两页，条目支持**右键菜单**（编辑 / 删除）。

| # | 检查点 | 算通过 | 证据 | 谁 |
|---|---|---|---|---|
| 4.12 | 标题栏 | 文字清晰、无重影、无被模糊 | 两张页面截图 | 👁 |
| 4.13 | 内容区网格 | 网格线连续不断裂、不溢出边框 | 同上 | 👁 |
| 4.14 | 下拉 / 右键菜单 | 边缘锐利、文字不被糊、能正常关闭 | **已执行**：[下拉展开](_work/run/screenshots/4.14-dropdown.png)（`Pick an option:` 列表）+ [右键菜单](_work/run/screenshots/4.14-context-menu.png)（`Edit` / `Delete`，`0xFF120F14` 底 + 亮描边）；右键菜单原先完全不绘制，修于 #16（新构建 `afa31dd8…`） | 👁 |

**判据**：「不模糊」拆成以上三条可指认的检查点。根因记录：调用 `super.render` 会让 `renderBackground` 的后处理模糊把已画好的面板一起糊掉，所以面板 render 里**不调用** `super.render`。

### 4.E 断开

| # | 步骤 | 算通过 | 证据 | 谁 |
|---|---|---|---|---|
| 4.15 | `cable_cutter` 右键任一端 | 连接断开、连线消失、该行被清空 | 截图 | 🖐 |

## 5. sable 子层内的功能验收（**已执行**，2026-11-28；日志断言见入库摘录，画面由 YG 亲手确认，见 [`verification/attested.md`](verification/attested.md)）

现场构造（存档路径、模组清单、可复制粘贴的命令序列、判定日志）已定稿并本机实测：见 [`sable-sublevel-scene.md`](sable-sublevel-scene.md)。

最短路径**不需要航空学、也不需要任何 sable 物品**——sable 2.0.5 自带 OP 命令（`/sable assemble` / `teleport` / `physics impulse`）就能造出并驱动子层；只有 5.4 的 `split()` 必须手敲一块方块。

| # | 步骤 | 算通过 | 证据 | 谁 |
|---|---|---|---|---|
| 5.1 | 子层上放源方块与显示方块，按 4.2–4.4 建连 | 内容正常显示 | **已执行**：[5.1-sublevel-linked.png](_work/run/screenshots/5.1-sublevel-linked.png)（箱子→告示牌，数字 `0` 出现、提示 `Linked: Oak Sign`） | 🖐 |
| 5.2 | 起飞 / 拖动飞行器 | 连线**跟随机体**（不留在 plot 虚空里），位置不漂 | **已执行（人眼旁证）**：[attested.md](verification/attested.md)（`/sable teleport` 后连线跟随，YG 2026-11-28 23:4x 确认，未留截图） | 👁 |
| 5.3 | 在子层上做一次**装配**移动 | 连接**不丢失**、前缀与显示行**不丢**；服务端日志出现 `remap done ... links A -> B`，且 **A == B**；5.1 的「显示仍在」还要人眼看 | **已执行**：日志 [5.3-remap-recheck.log](verification/5.3-remap-recheck.log)（本次 dev 现场：`4 moves, links 3 -> 3`、`3 moves, links 4 -> 4`）+ 画面 [attested.md](verification/attested.md)；另有 ticket 6 的 [5.3-remap-assemble.log](verification/5.3-remap-assemble.log)（`2->2`、`3->3`） | 🖐 + 🤖 |
| 5.4 | 把结构**断裂/拆解**一次（Sable 的 `split` 路径） | 连接不丢、配置不丢；日志同样出现 `remap done ... links A == B`；且**不出现** `MixinPreProcessorException` / `Attach error`（2026-11-27 就是在这里整服崩的） | **已执行**：日志 [5.4-remap-split.log](verification/5.4-remap-split.log)（手敲中间 stone → `1 moves, links 5 -> 5`；整份日志 attach 异常 0）+ 画面 [attested.md](verification/attested.md) | 🖐 + 🤖 |

**判据**：三档都要过。只判「子层内能建连」（原来那条）已经证明太弱——历史上线后立刻暴露了连线画虚空、装配丢连接、配置串台三个问题，三个都只有 5.2 / 5.3 拦得住。

## 6. 与参考工程并装（**已执行**，2026-11-28）

现场固定为 `D:/pcl2/.minecraft/versions/displaywire-compat-min/`（6 个 jar + NeoForge 21.1.252 + Create 6.0.10），实例构成、jar 哈希与实测偏差见 `docs/compat-instance.md`。

注意：`drivebywire 0.3.0` 的 `mods.toml` 把 `sable` 声明为 **required**，`drivebywire-typewriter 1.2.0` 把 `simulated` 声明为 **required**（该模组只随 `create-aeronautics-bundled` 以 jarjar 进入），所以「只放 drivebywire + typewriter、不放 sable」的实例起不来。

| # | 检查点 | 算通过 | 证据 | 谁 |
|---|---|---|---|---|
| 6.1 | 启动 | 客户端到主菜单，**无注册冲突崩溃**，日志里 `Create: Display by Wire` 与 `drivebywire` 都在 | **已执行**：日志 [6.1-modlist.log](verification/6.1-modlist.log)（Mod List 两模组在场、ERROR 0 条、进世界 entity id 19）+ Mod List 截图在并装实例 `screenshots/2026-11-28_21.54.18.png`；另经 YG 在 `CCNR-铁路集成` 大包确认「在其他实例里证实过」 | 🤖 |
| 6.2 | 两套线缆 | drivebywire 的线缆与本模组数据线缆**各自建连**，互不改变对方连接 | **已执行**：[6.2-two-cable-systems.png](_work/run/screenshots/6.2-two-cable-systems.png)（红色 drivebywire 线与青色数据线并存，各自连自己的目标，没有互删） | 🖐 |
| 6.3 | 同名方块不互相顶掉 | 同一排辉光管上，drivebywire **弱充能**驱动（红石信号强度）的那部分与本模组数据链写入的数字**同时在场、互不覆盖** | **已执行**：[6.3-same-board-two-drivers.png](_work/run/screenshots/6.3-same-board-two-drivers.png)，YG 2026-11-29 00:0x 确认「共存了」（红石充能没有把我们写的数字顶掉） | 🖐 |

**判据**：6.3 是核心——两套系统都想驱动同一个翻牌显示器，是真实现场。**不验**「卸载 drivebywire 后仍正常」（已在 sable 缺失路径上验过等价逻辑）。

复现方式：PCL2 版本列表选 `displaywire-compat-min` 启动；命令行等价脚本 `_work/compat-instance/launch-world.sh`（含 `--quickPlaySingleplayer compat-test`）。

**6.1 证据（2026-11-28 21:51–21:54）**（原文摘录已入库：[6.1-modlist.log](verification/6.1-modlist.log)，可用 `py displaywire/scripts/verify_evidence.py --only 6` 复核；下列路径是整份日志与截图的现场位置）：Mod List 15 项，含 `Create: Display by Wire 0.1.0 (displaywire)` 与 `Drive By Wire 0.3.0 (drivebywire)`；`Missing or unsupported mandatory dependencies` 0 条、`/ERROR/` 0 条；世界内 `YG[local:E:…] logged in with entity id 19`。日志 `…/logs/latest.log`，副本 `_work/compat-instance/evidence-world.log`；截图 `…/screenshots/2026-11-28_21.54.18.png`（Mod List）。


## 7. 调试命令（需要 OP）

```
/displaywire link <source> <sink> <channel>   # 手动建连接（不依赖任何方块与界面）
/displaywire status <pos>                      # 看该点的采样值、连接、BE 类型、告示牌第一行
```

验收时如果界面/交互出问题，用这两条命令可以判断是「数据链路」还是「交互」的问题。

## 8. 已知未完成项

| 项 | 原因 | 下一步 |
|---|---|---|
| 一条连接只承载一个条目 | **已解决**：`CableLink` 持有 `List<CableEntry>`，一条线可同时推多份数据到不同行（面板「+ 添加」）；旧存档读取时自动转成单条目 |
| 源自带配置项 | 那是各 `DisplaySource` 用 `ModularGuiLineBuilder` 自绘的控件，没有通用渲染办法 | **已接入 6 个常用源**：`fill_level`(Mode 百分比/进度条)、`kinetic_speed`(Directional 无视/包含转向)、`kinetic_stress`(Mode 5 项)、`redstone_power`(Mode 数字/进度条)、`time_of_day`(Cycle 12/24 小时)、`list_items`/`list_fluids`/`item_throughput`(Format 简写/完整)；其余源仍用默认配置 |

> sable 装配移动后的端点重映射**已完成**（`MixinSableAssemblyHelper`，注入已实测，
> 见 `docs/integration.md` 的「sable 兼容」一节），不再是未完成项。
