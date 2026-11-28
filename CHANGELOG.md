# CHANGELOG

本项目所有对外可见的变化记录在这里。版本号口径：首个公开版本固定为 `0.1.0`（见决策「发版口径锁定」）。

## 0.1.0 — 首次公开

一句话：**用线缆取代 Create 的「显示链接器」**——线缆一端连数据源方块，另一端直接连翻牌显示器 / 辉光管 / 告示牌等 `DisplayTarget`，不需要摆 `create:display_link`，也不需要本模组自己的方块。

### 新增

- **无方块线缆通道**：三件物品 `data_cable`（建连）/ `cable_cutter`（断开）/ `display_wrench`（打开配置面板）；本模组没有方块、没有方块实体。
- **任意方块当数据源**：影子 `DisplayLinkBlockEntity`（`PhantomDisplayLink`）覆写 `getSourcePosition/getTargetPosition`，让显示方块相信「有一个显示链接器在驱动我」，源方块因此可以是箱子、机器等任意方块。
- **显示内容沿用 Create 的显示源**：面板「信息类型」列出 `DisplaySource.getAll(...)` 的结果并转发 `populateData/provideText`；没有 Create 源的方块走兜底字段 `displaywire:count/name/id/redstone/energy/fluid/custom0-3`。
- **一条线缆承载多个数据项**：`CableLink` 持有 `List<CableEntry>`，每个数据项独立 channel / 显示行 / 前缀 / 源选项；旧存档（单条目格式）读取时自动升级。
- **6 个 Create 显示源自带配置项接入**：`fill_level`(Mode)、`kinetic_speed`(Directional)、`kinetic_stress`(Mode)、`redstone_power`(Mode)、`time_of_day`(Cycle)、`list_items`/`list_fluids`/`item_throughput`(Format)；第三方源的配置项通过反射探测 `getSelectionKey()` / `getOptions()` 接入。
- **配置面板**：列表式数据链管理（`+ 添加` / `− 删除` / 前缀文本 / 显示行 / 源选项），一次提交整条列表；面板渲染不调 `super.render`，避开 1.21.1 的后处理模糊。
- **连线可视化**：手持线缆或配置器时显示青色连线；选中显示方块时绿框为选中块、黄框为整个多方块结构（`DisplayTarget#getMultiblockBounds`）。
- **sable 兼容**：子层渲染按 `renderPose()` 投影（`SableRenderCompat`）；装配移动后端点重映射由 `MixinSableAssemblyHelper` 注入 `SubLevelAssemblyHelper#moveBlocks` 的 `RETURN`，只入队、下一个 level tick 执行（`DeferredRemap`），mixin 配置 `required: false`，未装 sable 时自动跳过。
- **尊重 `ConditionalDisplayTarget`**：直写前先问一次 `allowsWriting(context)`，不往未就绪的目标上写。
- **调试命令**：`/displaywire link <source> <sink> <channel>` 与 `/displaywire status <pos>`。
- **配置项**（`config/displaywire-common.toml`）：`sampleIntervalTicks`(默认 5 tick)、`forceRefreshTicks`(默认 100 tick，0 = 关闭兜底重写)、`maxSourcesPerDomain`(64)、`maxSinksPerSource`(64)、`sableAssemblyRemap`(true)。
- **发布素材**：`branding/icon-1600.png`（母版）、`icon-400.png`（CurseForge）、`icon-1024.png`（Modrinth）、`logo-512x128.png`（游戏内横版，随另一票接入 `logoFile`）。

### 依赖

| 依赖 | 范围 | 说明 |
|---|---|---|
| NeoForge | `[21.1.244,)` | `mods.toml` required |
| Minecraft | `[1.21.1]` | `mods.toml` required |
| Create | `[6.0.10,)` | `mods.toml` required；缺了不启动 |
| sable | `[2.0.5,)` | `mods.toml` optional；下界与编译面一致（代码用到 2.x 的 `getContainingClient` / `renderPose`） |

### 已知限制

- Create Radar Monitor / fire-control 的 `ConnectedDisplay` 不是 `DisplayTarget`，不支持。
- 翻牌显示器仍需满足 Create 自身的转速要求。
- 存档里一条显示方块只保留一条连接（一条连接可承载多项数据）。

### 验收（2026-11-28/29，已执行）

`displaywire/docs/verification.md` 全 22 步已跑完并逐条留证：**通过 15、通过（人眼旁证）4、通过（日志 + 人眼旁证）3**，无失败项。证据台账在 `displaywire/docs/verification/`（日志摘录入库，整份日志与截图留在现场不入库），可复算入口 `py displaywire/scripts/verify_evidence.py`。

覆盖到的关键场景：

- 服务端 / 客户端启动、配方解析、sable 反射桥、子层桥可达（第 1–3 节）；
- 翻牌显示器两行、辉光管白/染色/发光三态与昼夜、告示牌第 1+3 行与「手改后 5 秒写回」、面板三条「不模糊」检查点、断线（第 4 节）；
- sable 子层内建连、随体飞行、装配移动后 `remap ... links A == B`（4 / 3 / 5 条连接实测）、真 `split()` 断裂后连接与配置不丢且 attach 异常 0 条（第 5 节）；
- 与 `drivebywire` 并装：两模组同场启动无注册冲突、两套线缆各自建连、同一排辉光管上两套驱动互不覆盖（第 6 节）。

### 本次收口修掉的问题

- **面板右键菜单不渲染**：右键无反应、随后左键盲删条目 —— 已修（`CableConfigScreen`）。
- **建连提示 `Linked:` 后面为空**：`%s` 未填充目标名 —— 已修（`CableAutoLinkPacket` / `CablePackets`）。
- **游戏内横版 logo**：`[[mods]] logoFile = "logo.png"` + `logoBlur = false`；图标按 YG 提供的 `logo-source.png` 重做（像素蓝盘 + 等轴 HDMI 插头）。
