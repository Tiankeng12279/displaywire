# Create: Display by Wire（`displaywire`）

用线缆取代 Create 的「显示链接器」：**线缆一端连数据源方块，另一端直接连翻牌显示器 / 辉光管 / 告示牌**，
不需要任何中间方块，也不需要 player 手动摆 display_link。

- modid `displaywire`，包 `net.yg.displaywire`，显示名 **Create: Display by Wire**
- 前置：**NeoForge 21.1.244 + Create 6.0.10（必需）**；sable 可选
- 本模组**没有方块、没有方块实体**——只有物品与一条独立线缆通道

---

## 1. 用法

```
[任意数据源方块] ═══════ 线缆 ═══════> [Create 显示方块]
   箱子 / 机器 / 容器                    翻牌显示器 / 辉光管 / 告示牌 / 讲台 / 附属 DisplayTarget
```

1. 手持 **数据线缆**（`data_cable`）右键**数据源方块**（提示「已选中数据源：箱子」）
2. 右键**显示方块**（翻牌显示器 / 辉光管 / 告示牌）→ 提示「已连接」，两点之间出现青色连线
3. 显示内容由源方块自动决定（箱子 → 物品数量，转速表 → 转速…），**不需要选通道**
4. 要换显示内容或显示行：手持 **显示配置器** 右键任一端，在面板里选信息类型 / 行，点 ✔

其它操作：

| 操作 | 说明 |
|---|---|
| 潜行 + 右键（持线缆） | 取消已选中的数据源（已连好的线缆保留） |
| `cable_cutter` 右键 | 断开该方块上的全部连接 |
| `display_wrench` 右键 | 打开配置面板 |

## 2. 实现方式（为什么不需要中间方块）

Create 的写入链路是：

```
DisplayLinkBlockEntity (display_link) → new DisplayLinkContext(level, this)
    → activeSource.transferData(context, activeTarget, line)
         ├─ DisplayBoardTarget#acceptFlapText(...)   // 翻牌显示器
         └─ DisplayTarget#acceptText(...)            // 辉光管 / 告示牌 / 讲台 / 附属
```

而 `DisplayLinkContext` 的源/目标坐标全部委托给 `DisplayLinkBlockEntity#getSourcePosition()` /
`getTargetPosition()`，这两个方法是 public 且非 final。本模组用一个**不进入世界的影子显示链接器**
（`PhantomDisplayLink`）覆写它们，于是：

- 目标方块相信「有一个显示链接器在驱动我」，正常渲染；
- 源方块可以是**任意方块**（箱子、机器…），因为 `getSourceBlockEntity()` 会去 `level` 里查它。

`CableWorldTicker` 每 5 tick 采样所有被连接引用的数据源方块（`BlockFieldProviders`），
把结果存进线缆图，再对每条连接调用 `DirectDisplayWriter.pushChannel(...)` 推给显示方块。

## 3. 构建

```bash
cd displaywire
export JAVA_HOME="C:/Program Files/Java/jdk-21.0.10"
./gradlew build                # 产物 build/libs/displaywire-0.1.0.jar
./gradlew runClient
./gradlew runServer            # 带 -Ddisplaywire.selftest=true，会自动跑一次自检
```

> 本机 `maven.neoforged.net` 不可达，`build.gradle` 已改用镜像 `https://neoforged.forgecdn.net/releases`。

## 4. 自检（已执行）

`runServer` 自检在 (200,100,200) 建场景：箱子(石头 ×7) ━━ 线缆(count) ━━> 橡木告示牌，**无任何本模组方块**：

```
[displaywire][selftest] link=OK payloads=4 pushed=true signLine0='7'
```

## 5. 源码结构

```
displaywire/src/main/java/net/yg/displaywire/
├── DisplayWireMod  DWBootstrap  DWConfig
├── api/field/{FieldKey,BlockFieldProvider,BlockFieldProviders,CustomFieldProvider}
├── cable/{ValueKind,ChannelPayload,CableLink,CableLinkCodecs,CableNetworkManager,CableNetworkData}
├── client/{ClientCableHandler,CableClientCache,ClientCableRenderer}
├── command/DWCommand                       /displaywire link|status
├── compat/create/{PhantomDisplayLink,CableDisplaySource,DirectDisplayWriter}
├── compat/sable/SableCompat
├── events/{CableWorldTicker,DWCommonEvents,DWSelfTest}
├── items/{DataCableItem,CableCutterItem,DisplayWrenchItem}
├── network/{CablePackets,CableAutoLinkPacket,CableUnlinkPacket,CableCycleChannelPacket,
│            CableSyncPacket,CableRequestSyncPacket,CableSourceSelectedPacket}
└── registry/{DWItems,DWCreativeTabs}
```

资源：`assets/displaywire/{models/item,textures/item,lang(en_us,zh_cn,zh_tw)}`、`data/displaywire/recipe/{data_cable,cable_cutter}`。

## 6. 支持范围

| 显示方块 | 状态 |
|---|---|
| `create:display_board` 翻牌显示器 | 支持（`acceptFlapText`，仍需 Create 的转速要求） |
| `create:nixie_tube` 辉光管（17 色） | 支持（`NixieTubeDisplayTarget`） |
| 原版告示牌 / 讲台 | 支持 |
| CRN 高级显示器等附属 `DisplayTarget` | 支持 |
| Create Radar Monitor / fire-control ConnectedDisplay | 不支持（不是 DisplayTarget） |

详见 `docs/scope.md`、`docs/integration.md`、`docs/verification.md`、`docs/known-issues.md`。
