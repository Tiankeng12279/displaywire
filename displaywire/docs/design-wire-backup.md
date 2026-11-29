# 线缆连接的「蓝图 / 结构迁移」可行性笔记

> 日期：2026-11-29　参考实现：`ref/Drive-By-Wire-with-Sable-master`（drivebywire 0.3.0 源码）
> 状态：**只做了调研，没有动代码**。要不要做，取决于「本模组还要不要坚持无方块」这条定位。

## 1. 现在会丢什么

线缆连接存在 `CableNetworkData`（`SavedData`，键 `displaywire_cable`），是**世界级数据**：

- 结构方块 / Create 蓝图（schematic）只搬方块与方块实体 NBT，**不搬 SavedData**；
- 因此把一处接线结构复制到另一处后，新位置的方块都在，但**连接一条都没有**；
- 更糟的是同一世界里复制第二份时，原坐标那份还在，视觉上会以为生效了。

Sable 子层的**装配移动**不受影响：那条路径是 `MixinSableAssemblyHelper` 注入 `SubLevelAssemblyHelper#moveBlocks` 的 RETURN，自己做了 `DeferredRemap`。丢数据的只有「蓝图 / 结构方块 / 存档导出」这条路径。

## 2. 参考工程怎么做的

drivebywire 用**一个真实方块**当载体：`WireNetworkBackupBlock` + `WireNetworkBackupBlockEntity`（85 + 202 行）。

- 线缆网络快照写进**方块实体 NBT**（`WireNetwork` 键），因此任何复制 BE NBT 的工具都会连数据一起搬走；
- 写/读时读 Sable 的 `SubLevelSchematicSerializationContext`，区分 `SAVE` / `PLACE` 两种上下文：
  - `PLACE` 时把快照里的坐标做一次摆放变换（`Applied placement transform ... during PLACE serialization`）；
  - `SAVE` 时连同 `snapshotVersion`、`ownerSnapshot`、`placementResolved` 一起写，方便读回时判断该不该重建；
- 恢复不是一次成功就完：`serverTick` + `RESTORE_RETRY_INTERVAL = 20` tick 重试，直到目标方块实体都就绪；
- 客户端另有镜像同步（`temp.md` 里那些 `[schematic-debug] Client wire mirror refreshed ... 8 sources / 17 connections` 就是它）。

**关键点：它之所以可行，是因为它有一个自己的方块可以挂 BE。** 快照的栖身之处必须是「跟着方块走的数据」，SavedData 做不到。

## 3. displaywire 的三个选项

| 选项 | 做法 | 代价 |
|---|---|---|
| **A. 复用占位方块当锚点** | 刚为旧存档兼容注册的 `display_connector` 加 BE，蓝图里凡是它跟着搬，就把连接一起带上 | 玩家必须先有/能放这个块；现在它是隐藏占位（不进创造栏、无配方），等于要先把它「转正」成可获得方块 |
| **B. 新做「接线盒」功能方块** | 一条连接必须有接线盒作为端点/中继，蓝图迁移天然成立 | **直接推翻「本模组没有方块」定位**，交互、配方、模型、验收全要重做，0.1.x 不够 |
| **C. 不做，写进文档** | 在 `known-issues` 写明「蓝图/结构方块不携带线缆连接，请用 `/displaywire link` 重连」 | 零成本；玩家复制产线时要手补连接 |

## 4. 倾向

**0.1.1 不做，先按 C 收口**，理由是：

1. 这条不是缺陷，是「无方块」定位的直接后果——连接属于世界数据，本来就没有可携带的载体；
2. A 的代价被低估了：把一个隐藏占位块转成玩家可放置的方块，等于新增一个（虽然简单）功能块的完整面：配方、创造栏、模型、贴图、文档、验收；
3. B 是一次定位变更，应该在「要不要保留无方块」这个决策上定，而不是在 0.1.1 里顺带改。

如果以后要做，最小路径是 A：占位块 → 加 BE → 存快照 → `PLACE` 时按摆放变换重建，参考工程那份实现可以几乎照搬（它已经处理了 Sable 子层上下文与重试）。

## 5. 落地前要补的验收

真做的时候，至少要有这几条（现在 `verification.md` 没有覆盖蓝图路径）：

- 结构方块存/读一次，连接数与连接内容一致；
- Create 蓝图打印后连接重建，且坐标正确（含旋转/镜像）；
- 同一世界粘贴第二份，不与原有连接串台；
- Sable 子层内保存再粘贴，端点落在子层坐标系而不是主世界坐标。
