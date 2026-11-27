# DisplayWire 项目交接文档

> 生成时间：2026-11-26
> 当前版本：**0.1.0**
> 显示名：**Create: Display by Wire**
> 项目路径：`E:\模组制作\线缆连接显示器\displaywire`
> 部署路径：`D:\pcl2\.minecraft\versions\CCNR-铁路集成\mods`

---

## 一、项目概况

**Minecraft 1.21.1 / NeoForge 21.1.244 / Java 21（本机默认 `java` 是 25，必须显式指定 21）**

一句话：**用线缆取代 Create 的「显示链接器」**——线缆一端连数据源方块，另一端直接连翻牌显示器 / 辉光管 /
告示牌等 `DisplayTarget`，不需要任何本模组方块，也不需要玩家摆 `create:display_link`。

**构建**：

```bash
cd displaywire
export JAVA_HOME="C:/Program Files/Java/jdk-21.0.10"
./gradlew build                       # 产物 build/libs/displaywire-0.1.0.jar
./gradlew runClient                   # 开发客户端
./gradlew runServer                   # 带 -Ddisplaywire.selftest=true，会自动跑一次自检
```

**外部依赖（全部 `compileOnly`，不打进 jar）**：

| 依赖 | jar 位置 | 说明 |
|---|---|---|
| `create` 6.0.10 | `libs/create-1.21.1-6.0.10.jar` | **`mods.toml` 里 required**，缺了不启动 |
| `flywheel` / `ponder` / `Registrate` | `libs/jarjar/*.jar` | 从 Create jar 的 `META-INF/jarjar/` 提取，编译与 dev 运行需要 |
| `sable` 2.0.5 | `libs/sable-neoforge-1.21.1-2.0.5.jar` | optional；只用于 `SableCompat` 反射探测与装配 remap 的 mixin |

`libs/m2/` 是从本机 Gradle 缓存导入的离线 maven 镜像（约 575 MB），**只是兜底，可以删**；
`maven.neoforged.net` 在本机不可达，`build.gradle` 已把仓库换成 `https://neoforged.forgecdn.net/releases`。

---

## 二、当前已实现

### 2.1 线缆（无方块）

- 物品：`data_cable`（建连）、`cable_cutter`（断开）、`display_wrench`（打开配置面板）
- 建连：右键数据源方块 → 右键显示方块；同一显示方块只保留一条连接
- 连线可视化：手持线缆或配置器时才显示（`ClientCableRenderer`，Create 的 `Outliner`）
- 选中显示方块时：**绿框 = 选中的那一块，黄框 = 整个多方块结构**（`DisplayTarget#getMultiblockBounds`）

### 2.2 显示内容 = Create 的显示源

- 主路径：`DisplaySource.getAll(level, 源方块)` → 面板「信息类型」列出这些源 → 选中后**转发**
  `delegate.populateData() + delegate.provideText()`
- 兜底：没有 Create 显示源的方块用 `displaywire:count/name/id/redstone/energy/fluid/custom0-3`
- 已接入 6 个源自带配置项（写回 `sourceConfig` 对应 NBT 键）：

| 源 | 键 | 选项 |
|---|---|---|
| `create:fill_level` | `Mode` | 百分比 / 进度条 |
| `create:kinetic_speed` | `Directional` | 无视转向 / 包含转向 |
| `create:kinetic_stress` | `Mode` | 进度条 / 百分比 / 应力 / 总应力 / 剩余应力 |
| `create:redstone_power` | `Mode` | 数字 / 进度条 |
| `create:time_of_day` | `Cycle` | 12 / 24 小时制 |
| `create:list_items` / `list_fluids` / `item_throughput` | `Format` | 简写 / 完整数字 |

### 2.3 配置面板（数据链管理）

一条线缆可承载**多个数据项**（`CableEntry`，各有 channel / line / prefix / option），面板是列表式管理界面：

```
[图标] 数据源方块
  ┌ 数据项 ────────────────────────────┐
  │ ▶ 1. 物品数量            第 1 行   │
  │   2. 转速                第 2 行   │
  └────────────────────────────────────┘
  [+ 添加]  [− 删除]
信息类型  [ 物品数量        ▶ ]
前缀文本  [                 ]
显示行    ◀  第 1 行  ▶
源选项    ◀  百分比  ▶
[图标] 目标显示器
                                 ✕  ✔
```

- 列表选中项 → 下面四行作用于该项
- `+ 添加` 自动挑未被占用的行号；`− 删除` 至少保留一条
- 提交时整条列表一次性发给服务端（`CableApplyConfigPacket`，NBT 包装，零转义）
- 存档：`Entries: [ListTag]`，旧格式（`Channel/Line/Prefix/Option`）读取时自动转单条目

```
[icon] 存量转信器            7
       [ 容器存量        ▶ ]     信息类型
       [ 前缀文本        ]       值前缀 → 写 Create 的 Label
       ◀  百分比  ▶              该源配置项
[icon] 金合欢木告示牌
       ◀  第 1 行  ▶             显示行
                         ✕   ✔
```

### 2.4 刷新

`CableWorldTicker` 每 `sampleIntervalTicks`（默认 5 tick / 0.25 s）一轮：
先 `previewText()` 算出当前应显示的文本，与上轮比较，**变了才** `pushSource()`。

### 2.5 sable

- 子层不是独立 Level，而是同一 `ServerLevel` 里的保留区块（plot）→ 世界坐标端点天然可用，无需跨 level
- 装配移动：`MixinSableAssemblyHelper` 注入 `SubLevelAssemblyHelper#moveBlocks` 的 `RETURN`，
  **只入队**，真正的重映射在下一个 level tick 执行

### 2.6 调试

```
/displaywire link <source> <sink> <channel>   手动建连接（不依赖界面）
/displaywire status <pos>                     看采样值 / 连接 / BE 类型 / 告示牌首行
```

---

## 三、架构

| 文件 | 职责 |
|---|---|
| `cable/CableNetworkData` | SavedData（键 `displaywire_cable`） |
| `cable/CableNetworkManager` | 连接图、payload 表、`addLink/removeLink/remapAll`、容量上限 |
| `cable/CableLink` | 一条连接：`source/channel/sink/sinkFace/line/prefix/option` |
| `cable/DeferredRemap` | sable 装配后的延迟重映射队列（纯内存） |
| `compat/create/PhantomDisplayLink` | **影子 `DisplayLinkBlockEntity`**：覆写 `getSourcePosition/getTargetPosition/getSourceConfig` |
| `compat/create/CableDisplaySource` | 无方块 `SingleLineDisplaySource`，转发 Create 源或兜底字段 |
| `compat/create/DirectDisplayWriter` | `previewText` / `pushSource` / `resolveAnchor` / `isDisplayTarget` |
| `compat/create/SourceOptions` | 6 个源的配置项表（NBT 键 + 选项 + 文案） |
| `events/CableWorldTicker` | 每轮采样 → 比较 → 推送 |
| `network/CablePackets` | 全部包的服务端处理（选源/建连/断连/配置/同步） |
| `client/ClientCableRenderer` | 连线 + 绿/黄框 |
| `client/ClientScreenBridge` | **唯一**触碰 `Screen` 的地方 |
| `mixin/MixinSableAssemblyHelper` | sable 装配 remap（只入队） |

---

## 四、踩过的坑（都有源码/日志依据）

1. **maven.neoforged.net 不可达** → 换 `neoforged.forgecdn.net`；且本机缓存里只有 **21.1.244** 完成了完整
   NFRT 管线，所以版本钉在 244，不要顺手换成参考工程的 219。
2. **Create 的 `DisplayLinkContext` 全部委托给 `DisplayLinkBlockEntity`** → 只要覆写
   `getSourcePosition/getTargetPosition` 就能“骗过”任何 `DisplayTarget`，这是无方块方案的根基。
3. **写入入口是 `DisplaySource#transferData(ctx, target, line)`**，不要自己调 `acceptText`
   （翻牌显示器的 `acceptText` 是空实现，真正走 `acceptFlapText`）。
4. **写一行会抹掉后面的行**：`acceptFlapText` 从 `line` 起遍历，`i >= text.size()` 时对未覆盖行执行
   `applyTextManually(line, null)`，**只有 `SingleLineDisplaySource` 才 break** →
   `CableDisplaySource` 必须继承它。
5. **刷新判定不能查自己的 payload 表**：`link.channel()` 现在是 Create 源 id，查不到 → 文本恒空 →
   第一次之后永不刷新。改成 `previewText()` 当场算；且**空文本也要推送**，否则预览失败会永久停住。
6. **GUI 不能调 `super.render`**：1.21.1 的 `renderBackground` 用后处理模糊处理已绘制画面，
   调了会把刚画好的面板一起糊掉。
7. **服务端不能碰客户端类**：`DisplayWrenchItem` 里直接 `new CableScreen(...)` 会让 JVM 在解析方法引用时
   加载 `Screen` → `invalid dist DEDICATED_SERVER`。全部收进 `ClientScreenBridge`。
8. **sable 装配时不要碰 DataStorage**：`moveBlocks` 可能正在保存流程中，`computeIfAbsent + setDirty`
   有写坏存档的风险 → 只入队（`DeferredRemap`）。
9. **remap 要保住配置**：早期版本重建 `CableLink` 只传 4 个参数，`line/prefix/option` 全丢；
   且只改 `linksBySink` 索引不改 `CableLink.sink` 会造成两边不一致。现在统一批量重建。
10. **右键事件主副手各触发一次**：客户端只处理 `MAIN_HAND`，否则刚选中的源会立刻被“取消”。
11. **滚轮要判 `selectedSource`**：否则没选中时也拦截滚轮、还一直提示通道。
12. **子层里的渲染必须投影**：sable 的子层是同一 `ServerLevel` 里的保留区块（plot），
    方块坐标是 plot 坐标，但玩家看到的飞行器在别处。不做投影的话线缆会画在虚空里的 plot 处。
    用 `Sable.HELPER.getContaining(level, pos)` → `sub.logicalPose().transformPosition(Vec3)`
    （见 `client/SableRenderCompat`）。服务端写入不受影响，只有客户端渲染需要投影。
13. **客户端投影必须用客户端专用 API**（依据 sable 源码 `ActiveSableCompanion` 与
    aeronautics 的 `HeatedCulledRenderRegion`）：
    `Sable.HELPER.getContainingClient((Vec3i) pos)` + `ClientSubLevel#renderPose()`。
    - `getContainingClient` **没有 `Vec3` 重载**（只有 `Vec3i / Vector3dc / Position / ChunkPos /
      SectionPos / Entity / BlockEntity / (double,double)`），传 `BlockPos`；
    - `logicalPose()` 是 tick 姿态，渲染要用 `renderPose()`，否则线缆相对机体抖动。
14. **直写要尊重 `ConditionalDisplayTarget`**：simulated 用 mixin 在 Create 的
    `updateGatheredData → transferData` 之间拦一道 `allowsWriting(context)`；
    我们直接调 `transferData`，必须自己反射问一次，否则会往“对接口未连接/传感器未就绪”的目标上写。
15. **第三方源的配置项可以反射探测**：simulated / aeronautics 的传感器源继承
    `AbstractNumericDisplaysource`，暴露 `getSelectionKey()`（写进 sourceConfig 的键）与
    `getOptions()`（选项文字）。拿到这两个就能像内置源一样给「◀ 选项 ▶」，写入的仍是索引。
16. **mixin 里绝对不能引用 NeoForge / 跨层类型**（2026-11-27 实机崩溃，**触发场景＝物理结构断裂**）：
    `MixinSableAssemblyHelper` 曾在注入方法里直接读 `DWConfig.sableAssemblyRemap`，崩溃栈是
    `MixinPreProcessorException: Attach error ... GETSTATIC -> DWConfig::sableAssemblyRemap:ModConfigSpec$BooleanValue`。
    原因：`ModConfigSpec.BooleanValue` 属 NeoForge 的 bootstrap 层，mixin 在**类转换期**解析不到。
    触发时机（容易误判为「随机崩服」）：`SubLevelAssemblyHelper` 是**按需加载**的类，
    直到 Sable 的 `SubLevelHeatMapManager.split()` 被调用才首次出现——也就是**把物理结构弄断的那一刻**，
    热力图重算触发类加载 → mixin attach → 失败 → 整个服务器 tick 崩。装配（assemble）路径同样会加载它，
    但断裂是最先撞上的场景。
    修法：mixin 方法体只调用本模组自己的、**签名里不出现第三方类型**的静态方法
    （配置判断搬进 `DeferredRemap.queue` 内部），并用字节码核验 `DWConfig` / `ModConfigSpec` 已从 class 消失。
17. **改 sable 的教训（别人的事故）**：`mianbaos_modernwarfare` 的三个 mixin
    （`SableProjectileReleaseMixin` / `SableQuadRackColliderMixin` / `SableRigidBodyHandleMixin`）
    **直接改 Sable 内部类并操作其存储**，与 sable 2.0.6 不兼容，把 `SubLevel` 存储写坏了。
    本项目只碰两个类、且都在公开 API 包：
    - mixin 目标 `dev.ryanhcode.sable.api.SubLevelAssemblyHelper#moveBlocks`（最外层搬运 API）
    - 反射读 `dev.ryanhcode.sable.Sable` / `...sublevel.SubLevel`

    **绝不**引 `physics` / `collider` / `plot` / `storage` 这些内部包。装配 remap 还有配置开关
    `sableAssemblyRemap`（默认开），出问题可原地关掉。

---

## 五、验证记录

```
build      → BUILD SUCCESSFUL，产物 displaywire/build/libs/displaywire-0.1.0.jar
             （体积不写死，以 build/libs 实测为准：2026-11-26 首次构建 123,894 字节，
              2026-11-27 重建后 142,446 字节）
runServer  → Done，异常数 0（耗时以当次日志为准，见 docs/verification.md §2）
selftest   → link=OK payloads=4 pushed=true first='7' preview='3' pushedAgain=true second='3'
mixin      → Mixing MixinSableAssemblyHelper from displaywire.mixins.json into
             dev.ryanhcode.sable.api.SubLevelAssemblyHelper
```

> 本节只是摘要：**逐项记录、日志文件名与启动耗时以 `docs/verification.md` 为准**，
> 两处记载冲突时改这一节，不要把 verification 的数字反向同步过来。

自检场景（`-Ddisplaywire.selftest=true`）：箱子 7 个石头 ━━ 线缆(`displaywire:count`) ━━> 橡木告示牌，
**场景里没有任何本模组方块**，两轮验证「能显示 + 会刷新」。

---

## 六、已知限制

| 项 | 说明 |
|---|---|
| 一条连接一个内容 | 多行靠目标的 `line`；同一显示方块可被多条连接指向不同行 |
| 源的其余配置项 | 目前接入 6 个常用源；记分板 `Objective`、车站摘要 `Filter` 这类文本输入型未接入 |
| `CableLink.channel` 命名 | 语义已是“显示内容 id”，只是字段名没改，不影响功能 |
| 端口兼容性 | 与 `drivebywire` 零共享（不同 modid / 数据键 / 包 id / 无同名 mixin），但**并装启动未实测** |

---

## 七、排障

| 现象 | 先看 |
|---|---|
| 线缆不显示 | 是否手持 `data_cable` 或 `display_wrench` |
| 显示不刷新 | 日志里 `[displaywire]`；用 `/displaywire status <源方块>` 看 payload |
| 服务端起不来 | 是否 `invalid dist`（客户端类泄漏）；`java.exe` 是否占着世界目录 |
| 装配后断线 | 需要 `-Dmixin.debug.verbose=true` 确认 mixin 是否被应用（类按需加载，普通日志看不到） |
| 配置面板打不开 | 是否右键到了显示方块或其相邻方块；`[displaywire] cycle requested` 日志 |
