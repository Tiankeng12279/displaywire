# 范围（Scope）

## 支持

本模组只做 `DisplaySource` 一侧并用「影子显示链接器」直接写 `DisplayTarget`，
凡是 Create 注册了 `DisplayTarget` 的方块都能被线缆驱动。

| 显示方块 | DisplayTarget | 状态 |
|---|---|---|
| `create:display_board`（翻牌显示器） | `DisplayBoardTarget`（走 `acceptFlapText`） | 支持 |
| `create:nixie_tube` 及 16 色变体（辉光管） | **`NixieTubeDisplayTarget`** | 支持 |
| 原版告示牌 / 讲台 | `SignDisplayTarget` / `LecternDisplayTarget` | 支持 |
| CRN `AdvancedDisplayBlock`（附属） | `AdvancedDisplayTarget extends DisplayTarget` | 支持 |
| 其它注册了 `DisplayTarget` 的模组 | 是 | 支持 |
| Create Radar `MonitorBlock` | **否**（自有 `INetworkNode`） | 不支持 |
| create-fire-control `ConnectedDisplayBlock` | **否** | 不支持 |

依据：`Create-mc1.21.1-dev.zip` 中的 `AllDisplayTargets.java`
（`SIGN` / `LECTERN` / `DISPLAY_BOARD` / `NIXIE_TUBE`），以及
`createrailwaysnavigator` 的 `javap` 结果。

> 注：翻牌显示器另有 Create 自身的转速要求（`isSpeedRequirementFulfilled()`），
> 与用显示链接器时完全一致，不是本模组的限制。

## 不做

- 不自建显示方块、不做 BER、不做字符集/位数限制（那是 `DisplayTarget` 实现方的事）。
- **没有任何本模组方块**：线缆直接连数据源方块与 Create 显示方块。

> 历史：早期设计曾有 `display_connector` 方块（含配套贴图 `textures/block/display_connector.png`
> 与 lang 键 `block.displaywire.display_connector`），代码与资源里**从未实现**，已于 2026-11-27
> 按「无方块」口径清掉：`scripts/make_textures.py` 不再生成它的贴图，`docs/conflict-matrix.md`
> 的「方块 / 方块实体类型」两行改为「无」。
- 不做红石互操作（不注入 `ServerLevel#getSignal`）。
- 连接不做域隔离上限（当前只有全局 `MAX_SOURCES=64` / `MAX_LINKS_PER_SOURCE=64`）。
- 一条连接只承载一个「显示内容」（Create 的某个 DisplaySource，或本模组的兜底字段）。
