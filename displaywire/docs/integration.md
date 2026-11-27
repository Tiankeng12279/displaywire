# 与 Create 的集成

## 已核实的 Create 6.0.10 API（来源：`javap` 检查 `create-1.21.1-6.0.10.jar`）

```
DisplaySource（抽象类）
  static SimpleRegistry.Multi<Block, DisplaySource> BY_BLOCK
  static SimpleRegistry.Multi<BlockEntityType<?>, DisplaySource> BY_BLOCK_ENTITY
  abstract List<MutableComponent> provideText(DisplayLinkContext, DisplayTargetStats)
  List<List<MutableComponent>> provideFlapDisplayText(DisplayLinkContext, DisplayTargetStats)
  void loadFlapDisplayLayout(DisplayLinkContext, FlapDisplayBlockEntity, FlapDisplayLayout)
  int getPassiveRefreshTicks()            // 默认 100（bipush 100 / ireturn）
  void populateData(DisplayLinkContext)
  void transferData(DisplayLinkContext, DisplayTarget, int)

DisplayTarget（抽象类）
  static SimpleRegistry<Block, DisplayTarget> BY_BLOCK
  static SimpleRegistry<BlockEntityType<?>, DisplayTarget> BY_BLOCK_ENTITY
  abstract void acceptText(int, List<MutableComponent>, DisplayLinkContext)
  abstract DisplayTargetStats provideStats(DisplayLinkContext)

DisplayLinkContext
  Level level() / BlockPos getSourcePos() / BlockEntity getSourceBlockEntity()
  BlockPos getTargetPos() / BlockEntity getTargetBlockEntity()

DisplayLinkBlockEntity
  void tickSource() / void updateGatheredData() / int refreshTicks
```

`DisplayTargetStats` 是 record：(int maxRows, int maxColumns, DisplayTarget type)。

## 本模组的接入方式

### A. 转发「源方块上已有的 Create 显示源」（主路径）

Create 一共有 **31 个 `DisplaySource` 实现**（`content/redstone/displayLink/source/`）：
容器存量、流体量、流体列表、物品数量、物品列表、转速、应力、锅炉、时间、
列车状态、车站摘要、记分板、死亡计数、附魔功率、工厂面板、包裹地址、秒表……

它们通过 `DisplaySource.getAll(level, pos)` 按方块/方块实体类型注册。本模组不重写这些逻辑：

1. 面板的「信息类型」= `DisplaySource.getAll(level, 源方块)`，用每个源的 `getName()` 显示；
2. 选中的源 id 写进 `sourceConfig` 的 `SourceId`；
3. `CableDisplaySource#provideText` 里转发：
   ```java
   DisplaySource delegate = DisplaySource.get(ResourceLocation.tryParse(sourceId));
   delegate.populateData(context);
   return delegate.provideText(context, stats);   // 有前缀就拼在第一行
   ```

于是「存量转信器 → 容器存量」「转速表 → 转速 / 相对速度」这类内容与显示链接器完全一致，
包括**只在该方块类型上才出现**的信息。

### B. 兜底字段（`displaywire:*`）

没有 Create 显示源的方块回退到本模组通用字段：
`id / name / count / energy / fluid / redstone / custom0-3`（见 `BlockFieldProviders`）。

### C. 影子显示链接器

`PhantomDisplayLink` 继承 `DisplayLinkBlockEntity`，覆写
`getSourcePosition()` / `getTargetPosition()` / `getSourceConfig()`，
使 `DisplayLinkContext` 的源、目标、配置全部指向「线缆两端 + 我们的配置」。
写显示走 `DisplaySource#transferData(context, target, line)`，与 Create 的
`updateGatheredData()` 是同一条路径。

### C-2. 必须继承 `SingleLineDisplaySource`（踩过的坑）

`CableDisplaySource` 若直接继承 `DisplaySource`，翻牌显示器会出现
「写第 1 行就把第 2 行抹掉」——因为 `DisplayBoardTarget#acceptFlapText` 从起始行
往后遍历，`i >= text.size()` 时对未覆盖的行执行 `applyTextManually(line, null)`，
**只有 `source instanceof SingleLineDisplaySource` 才 `break`**。

所以本模组的源继承 `SingleLineDisplaySource`，只实现 `provideLine` 与 `allowsLabeling`，
一次只写一行，其他行不受影响；`Label` 前缀由父类自动拼接（`label + " " + 值`）。

### D. 客户端/服务端隔离

打开面板的动作只在 `client/ClientScreenBridge` 里发生；服务端类（`CablePackets`、
`DisplayWrenchItem`）只碰请求包。否则 JVM 解析方法引用时会加载
`net.minecraft.client.gui.screens.Screen`，服务端直接崩（`invalid dist DEDICATED_SERVER`）。

## 为什么这样就能覆盖附属模组的显示器

Create 的显示链接器每次刷新都会用 `DisplayTarget.get(level, pos)` 找到目标方块注册的
`DisplayTarget`。只要目标方块实现了它，就能接收任意 `DisplaySource` 的文本。
实证：Create Railways Navigator 的 `AdvancedDisplayTarget extends DisplayTarget`
（`javap` 通过 `create.jar + crn.jar` 双 classpath 验证）。

因此本模组**不需要**为每个附属模组写适配器。

## sable 兼容

| 项 | 做法 | 状态 |
|---|---|---|
| 子层内放置 / 连线 / 显示 | 子层是同一 `ServerLevel` 的保留区块（plot），端点用 plot 坐标记录，服务端读写都有效 | 可用 |
| 子层内的**渲染** | plot 坐标 ≠ 玩家看到的位置；连线与选中框必须用 `getContainingClient((Vec3i) pos)` + `ClientSubLevel#renderPose()` 投影（`client/SableRenderCompat`） | 已实现 |
| 条件显示目标 | simulated 的 `ConditionalDisplayTarget#allowsWriting(context)` 在 Create 自己的刷新路径里被 mixin 拦截；我们直写 `transferData`，因此自己反射检查一次 | 已实现 |
| 航空学传感器的配置项 | 反射读 `AbstractNumericDisplaysource#getSelectionKey()` / `getOptions()`，面板按源动态给出选项 | 已实现 |
| 装配/移动方块后的端点重映射 | `MixinSableAssemblyHelper` 注入 `SubLevelAssemblyHelper#moveBlocks` 的 `RETURN`，**只把旧→新坐标塞进 `DeferredRemap` 内存队列**；真正的 `CableNetworkManager#remapAll` 由 `CableWorldTicker` 在下一次 level tick 执行 | 已实现，注入已实测 |
| 不污染 sable 的保存 | 注入点**不触碰** `level.getDataStorage()`、不 `setDirty()`——因为 `moveBlocks` 可能正处在装配/保存流程中间，这时候往 DataStorage 插数据有写坏存档的风险 | 刻意设计 |
| sable 缺失时 | mixin 配置 `required: false`，target 不存在时 Mixin 跳过；`SableCompat` 用反射探测并只打日志 | 安全 |

验证（`runServer`，`-Dmixin.debug.verbose=true` 时）：

```
[mixin/]: Preparing displaywire.mixins.json (1)
[mixin/]: Mixing MixinSableAssemblyHelper from displaywire.mixins.json into dev.ryanhcode.sable.api.SubLevelAssemblyHelper
```

> 注意：`SubLevelAssemblyHelper` 是**按需加载**的类，服务端启动时通常不会加载它，
> 所以普通日志里看不到 `Mixing` 那行——这是正常的，不代表 mixin 失效。

## 其它模组方块怎么当数据源（含航空学）

参考工程 `drivebywire-0.3.0.jar` 的「航空学兼容」是**另一个方向**：它注入
`WheelMountBlockEntity#sable$physicsTick / tick / getSteeringSignal`、
`SableTrackBlockEntity#sable$physicsTick / tick` 的 `INVOKE` 点，
把线缆信号**当作红石**喂给这些方块（线缆 → 控制输入）。

本模组是「方块 → 显示」，所以照抄没有意义。可借鉴的只有一条原则：
**只读对方的公开 API，不反向改它的内部状态。**

### Aeronautics / Simulated 已注册的显示源（11 个，开箱可用）

它们注册进 Create 的 `DISPLAY_SOURCE`，本模组的 `DisplaySource.getAll(level, 源方块)`
自动就能扫到，面板会列出、显示时转发 `provideText`：

| 命名空间 | id | 含义 |
|---|---|---|
| simulated | `velocity_display` | 速度传感器 |
| simulated | `altitude_sensor_display` | 高度 / 气压（选项：气压、高度） |
| simulated | `gimbal_display` | 万向节 |
| simulated | `optical_sensor_display` | 光学传感器 |
| simulated | `laser_sensor_display` | 激光测距 |
| simulated | `docking_connector_display` | 对接口 |
| simulated | `nav_table_display` | 导航台 |
| simulated | `portable_engine_display` | 便携引擎 |
| simulated | `linked_typewriter_display` | 打字机 |
| simulated | `auger_throughput` | 螺旋输送吞吐 |
| aeronautics | `gas_display` | 气体量 |

它们的实现都是 `NumericSingleLineDisplaySource` 子类，通过 `context.getSourceBlockEntity()`
取方块实体 —— 而我们的 phantom 正好把 `getSourceBlockEntity()` 指向被连的源方块，
所以**无需任何适配**；配置项由 `SourceOptions` 反射探测（见上表后两行）。

已落地的通用字段：

| 字段 | 依据 | 覆盖范围 |
|---|---|---|
| `displaywire:speed` | `KineticBlockEntity#getSpeed()`（Create 公开 API） | 所有 Create 动能方块，**包括航空学/越野的轮座、螺旋桨轴承**（它们都继承 `KineticBlockEntity`） |
| `displaywire:id/name/count/energy/fluid/redstone` | 原版与 NeoForge 能力 API | 任意方块 |

明确**不做**的事：反射读写 `WheelMountBlockEntity` 的 `extension / angle / angularVelocity`
这类私有字段。它们随版本变化，而“改别人内部状态”正是把存档写坏的那类事故
（对照 `docs/HANDOFF.md` 第 12 条）。需要更多量时，先确认对方有公开 getter 再加字段。

## 失败/降级行为

- 源方块上没有 Create 显示源时，面板只列 `displaywire:*` 兜底字段。
- 目标方块不是 `DisplayTarget`：`DisplayTarget.get(...)` 返回 null，推送会被跳过并记一条 warn。
- 单个显示源抛异常：`CableDisplaySource` 内部捕获，回退到兜底字段。
- Create 缺失：本模组声明为 `required`，游戏不会启动（刻意设计）。
