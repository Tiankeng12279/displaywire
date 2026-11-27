# 验证记录

状态标记：**已执行** / **未执行**。

## 1. 构建

| 项 | 结果 |
|---|---|
| 命令 | `./gradlew build`（`JAVA_HOME=C:/Program Files/Java/jdk-21.0.10`） |
| 状态 | **已执行，BUILD SUCCESSFUL** |
| 产物 | `displaywire/build/libs/displaywire-0.1.0.jar` |
| 元数据 | jar 内 `META-INF/neoforge.mods.toml`，`displayName = "Create: Display by Wire"`，`create` 依赖为 `required` |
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

## 4. 游戏内功能验收（待执行）

> **判据已定稿**：每步都给「算通过」的硬条件与「留下什么证据」。证据统一放 `docs/verification/`（截图命名 `<节号>-<步号>-<说明>.png`），执行后在 #7 回填。
> 执行者：标 🤖 的可脚本断言，标 👁 的必须人眼，标 🖐 的必须真的在游戏里手操作。

### 4.A 翻牌显示器（`create:display_board`，接传动轴满足转速）

| # | 步骤 | 算通过 | 证据 | 谁 |
|---|---|---|---|---|
| 4.1 | 创造栏「机械动力：线缆显示」页签取三件物品 | 页签存在，三项可取 | 截图 | 👁 |
| 4.2 | 手持 `data_cable` 右键箱子 | 快捷栏提示「已选中数据源：箱子」，箱子被框住 | 截图 | 🖐 |
| 4.3 | 右键翻牌显示器 | 提示「已连接」，出现青色连线 | 截图 | 🖐 |
| 4.4 | 往箱子丢物品 | 数字在 **0.25 s 内**跟随 | 短视频或两帧截图（带时间戳） | 👁 |
| 4.5 | 配置面板加**第二条**数据项：内容选转速，行选第 2 行 | 第 1、2 行同时显示各自内容，**互不清空** | 截图 | 🖐 |
| 4.6 | 用面板红色 `✕` 删掉第二条 | 只剩第 1 行，第 2 行被清空且不影响第 1 行 | 截图 | 🖐 |

**4.A 的判据要点**：翻牌两行都必须出现内容（只测第 1 行测不到「写一行抹掉另一行」那类回归），且一个源能同时推两条数据到不同行。

### 4.B 辉光管（`create:nixie_tube`）

| # | 步骤 | 算通过 | 证据 | 谁 |
|---|---|---|---|---|
| 4.7 | 白管重复 4.2–4.4 | 数值正常显示 | 截图 | 🖐 |
| 4.8 | 染成任一颜色后重看 | 文本仍渲染，颜色生效 | 截图 | 👁 |
| 4.9 | 发光管重复一次 | 文本仍渲染，发光生效 | 截图 | 👁 |

**判据**：只测白 / 一个染色 / 一个发光三种代表状态，不穷举 17 色。

### 4.C 告示牌（`minecraft:oak_sign`）

| # | 步骤 | 算通过 | 证据 | 谁 |
|---|---|---|---|---|
| 4.10 | 两条链分别写第 1 行、第 3 行 | 两行都在，互不影响 | 截图 | 🖐 |
| 4.11 | **手动**把第 3 行改成别的文字 | **5 秒内**被写回原文 | 两帧截图（改后 / 恢复后，带时间戳） | 🖐 |

**判据**：第 4.11 步是读回校验（`contentDrifted`）的唯一验收点，没有它等于这条新机制没验过。

### 4.D 面板外观（现在不是一页式面板了）

当前 UI：**浅灰外框 + 深色网格内容区 + 左侧黄铜竖线 + 底部工具条**，分**列表页**与**编辑页**两页，条目支持**右键菜单**（编辑 / 删除）。

| # | 检查点 | 算通过 | 证据 | 谁 |
|---|---|---|---|---|
| 4.12 | 标题栏 | 文字清晰、无重影、无被模糊 | 两张页面截图 | 👁 |
| 4.13 | 内容区网格 | 网格线连续不断裂、不溢出边框 | 同上 | 👁 |
| 4.14 | 下拉 / 右键菜单 | 边缘锐利、文字不被糊、能正常关闭 | 截图（含展开态） | 👁 |

**判据**：「不模糊」拆成以上三条可指认的检查点。根因记录：调用 `super.render` 会让 `renderBackground` 的后处理模糊把已画好的面板一起糊掉，所以面板 render 里**不调用** `super.render`。

### 4.E 断开

| # | 步骤 | 算通过 | 证据 | 谁 |
|---|---|---|---|---|
| 4.15 | `cable_cutter` 右键任一端 | 连接断开、连线消失、该行被清空 | 截图 | 🖐 |

## 5. sable 子层内的功能验收（待执行）

需要：进入装了 sable 的世界，用 sable 的方式创建子层/结构。

| # | 步骤 | 算通过 | 证据 | 谁 |
|---|---|---|---|---|
| 5.1 | 子层上放源方块与显示方块，按 4.2–4.4 建连 | 内容正常显示 | 截图 | 🖐 |
| 5.2 | 起飞 / 拖动飞行器 | 连线**跟随机体**（不留在 plot 虚空里），位置不漂 | 短视频或两帧截图 | 👁 |
| 5.3 | 在子层上做一次**装配**移动 | 连接**不丢失**、前缀与显示行**不丢**；服务端日志出现 `sable assembly` 与 `remap done ... links A -> B`，且 **A == B** | 截图 + 日志片段 | 🖐 |
| 5.4 | 把结构**断裂/拆解**一次（Sable 的 `split` 路径） | 连接不丢、配置不丢；日志同样出现 `remap done ... links A == B`；且**不出现** `MixinPreProcessorException` / `Attach error`（2026-11-27 就是在这里整服崩的） | 截图 + 日志 | 🖐 |

**判据**：三档都要过。只判「子层内能建连」（原来那条）已经证明太弱——历史上线后立刻暴露了连线画虚空、装配丢连接、配置串台三个问题，三个都只有 5.2 / 5.3 拦得住。

## 6. 与参考工程并装（待执行）

在同一实例放入 `drivebywire-0.3.0.jar`、`drivebywire-typewriter-1.2.0.jar` 与本模组 jar。

| # | 检查点 | 算通过 | 证据 | 谁 |
|---|---|---|---|---|
| 6.1 | 启动 | 客户端到主菜单，**无注册冲突崩溃**，日志里 `Create: Display by Wire` 与 `drivebywire` 都在 | 日志片段 | 🤖 |
| 6.2 | 两套线缆 | drivebywire 的线缆与本模组数据线缆**各自建连**，互不改变对方连接 | 截图 | 🖐 |
| 6.3 | 同名方块不互相顶掉 | 同一个显示方块上，drivebywire 触发的显示与本模组数据链**都能显示**，互不覆盖 | 截图 | 🖐 |

**判据**：6.3 是核心——两套系统都想驱动同一个翻牌显示器，是真实现场。**不验**「卸载 drivebywire 后仍正常」（已在 sable 缺失路径上验过等价逻辑）。

复现命令：
```bash
cd displaywire
export JAVA_HOME="C:/Program Files/Java/jdk-21.0.10"
./gradlew runClient
```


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
