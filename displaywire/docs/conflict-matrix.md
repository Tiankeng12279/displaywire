# 与参考工程 / 其它模组的冲突面

参考工程：`Drive-By-Wire-with-Sable`（modid `drivebywire`，本仓库 `ref/` 目录，只读）。

| 占用面 | 参考工程 | 本模组 | 冲突 |
|---|---|---|---|
| modid / 包 | `drivebywire` / `edn.stratodonut.drivebywire` | `displaywire` / `net.yg.displaywire` | 无 |
| SavedData 键 | `drivebywire_network` | `displaywire_cable` | 无 |
| 网络包 id | `drivebywire:wire_add_connection` 等 | `displaywire:cable_link` / `cable_unlink` | 无 |
| 物品 | `wire` / `wire_cutter` | `data_cable` / `cable_cutter` | 无 |
| 方块 | `backup_block` / `controller_hub` / `tweaked_controller_hub` | **无**（本模组一个方块都不注册） | 无 |
| 方块实体类型 | `backup_block` | **无** | 无 |
| Mixin | `MixinServerLevel`、`MixinSubLevelAssemblyHelper`、10+ compat | `MixinSableAssemblyHelper`（单个 `@Inject`，非 cancellable） | 无 |
| 配置 | `config/drivebywire-common.toml` | `config/displaywire-common.toml` | 无 |
| 创造标签 / lang | `itemGroup.drivebywire` | `itemGroup.displaywire` | 无 |
| Create 注册表 | 不涉及 | 不向 `DisplaySource` 注册表（`BY_BLOCK` / `BY_BLOCK_ENTITY`）写入任何条目；`CableDisplaySource.INSTANCE` 由影子 `PhantomDisplayLink#activeSource` 直接持有 | 无 |

> 历史：早期设计曾有 `display_connector` 方块（含配套贴图与 lang 键），代码与资源里**从未实现**，
> 已于 2026-11-27 按「无方块」口径清掉。详见 `docs/scope.md` 的同名说明。

## 代码级隔离

- 主源码中**没有** `import edn.stratodonut.*`。
- 本模组不读写 `drivebywire_network`，也不调用其 `WireNetworkManager`。
- 注册**一个** mixin 配置（`neoforge.mods.toml` 里 `[[mixins]] config = "displaywire.mixins.json"`）：
  唯一注入点是 `dev.ryanhcode.sable.api.SubLevelAssemblyHelper#moveBlocks` 的 `RETURN`，
  `@Inject`、非 cancellable、不改参数与返回值、整段包在 try/catch 里，只把「旧→新坐标」入队
  （`DeferredRemap`），真正的重映射在下一次 level tick 执行。
- `displaywire.mixins.json` 是 `required: false`：没装 sable 时 target 类不存在，Mixin 跳过，不报错。
- 除上述一个注入点外，不碰 Create / flywheel / ponder / Registrate 的任何类。

## 共存验证状态

- 静态检查：**已执行**（上述命名空间逐一比对源码与 `javap` 结果）。
- 同实例并装启动（`drivebywire-0.3.0.jar` + `drivebywire-typewriter-1.2.0.jar` + 本模组）：
  **未执行**，需在整合包中实测，命令见 `docs/verification.md`。
