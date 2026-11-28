# 验收证据台账（`verification.md` §4 / §5 / §6 的「证据」落地）

> 本目录放入库的**验收证据**：机器可判的日志摘录（`.log`）。
> **口径已拍板（2026-11-28）**：截图与整份日志**都不入库**，截图改名后留在现场 `screenshots/`，本台账记路径，脚本照样扫得到。
> 步号、判据与「谁来做」的唯一权威是 [`../verification.md`](../verification.md)，本文件不重复判据，只记「这一步的证据长什么样、叫什么、到没到」。

## 命名与入库口径

| 类型 | 命名 | 入库 | 说明 |
|---|---|---|---|
| 截图 | `<节号>-<步号>-<说明>.png`，例 `4.2-chest-selected.png` | **不入库**（已拍板） | 游戏自带文件名（`2026-11-28_21.53.35.png`）读不出是哪一步，采集后按上表重命名；文件留在存档的 `screenshots/` 下，本台账记路径。脚本自动扫 `_work/run/screenshots/` 与并装实例的 `screenshots/`，放在别处用 `--shots-dir DIR` |
| 日志摘录 | `<节号>-<步号>-<说明>.log`，例 `5.3-remap-assemble.log` | **入库** | 只摘与断言相关的那几行，首行 `# 来源:` 写明完整日志路径与时间窗。整份日志太大且在 `.gitignore` 的 `logs/` 内，不入库 |
| 两帧/时间戳 | `<节号>-<步号>-<说明>-before.png` / `-after.png` | 不入库（已拍板） | 4.4 / 4.11 这类「过一会儿才稳定」的判据靠两帧对照，游戏截图文件名自带时间戳，改名时别抹掉 |

口径来源：`displaywire/docs/compat-instance.md` 第 5 行（「证据文件不进库，`_work/` 已 gitignore，路径与哈希记在本文」）。这里把「机器可判的那几行原文」单独摘出来入库，是为了让**没跑过这次采集的人**也能复核断言，不改变「整份日志与截图不入库」这条。

## 自检

```
py displaywire/scripts/verify_evidence.py                  # 全表
py displaywire/scripts/verify_evidence.py --only 5         # 只看 §5
py displaywire/scripts/verify_evidence.py --shots-dir DIR  # 截图在别处时追加目录
```

脚本按下方表格核对：证据文件在不在、日志摘录里的断言过没过。

状态四种：**通过**（文件齐了）/ **通过（人眼旁证）**（现场看过、无文件留痕，记录在 [`attested.md`](attested.md)）/ **部分**（该步只有一半证据，例如 5.3 日志侧有了、画面还没采）/ **待采集**（还没人按 §4/§5/§6 去操作，这不等于失败）。

## §4 游戏内功能验收（现场：**已定** —— 开发客户端 `./gradlew runClient`，存档 `_work/run/saves/新的世界`）

§4 跑完**接着用同一个客户端**跑 §5，不另起一次；§6 才换 `displaywire-compat-min` 实例。标 🤖 的项脚本能判，其余要点完游戏才有人眼结论。

| 步号 | 证据文件 | 机器可判的断言 | 谁 | 状态 |
|---|---|---|---|---|
| 4.1 | `4.1-creative-tab.png` | —（页签存在与否只能看） | 👁 | 待采集 |
| 4.2 | `4.2-chest-selected.png` | — | 🖐 | 待采集 |
| 4.3 | `4.3-linked-cyan-line.png` | —（YG 在大包实测确认，见 [`attested.md`](attested.md)） | 🖐 | 通过（人眼旁证） |
| 4.4 | `4.4-follow-before.png` / `4.4-follow-after.png` | —（**判据已降级**：丢下后无可感延迟地跟随；「0.25 s 内」不作硬判据。YG 在大包实测确认，见 [`attested.md`](attested.md)） | 👁 | 通过（人眼旁证） |
| 4.5 | `4.5-two-rows.png` | — | 🖐 | 待采集 |
| 4.6 | `4.6-delete-second-row.png` | — | 🖐 | 待采集 |
| 4.7 | `4.7-nixie-white.png` | — | 🖐 | 待采集 |
| 4.8 | `4.8-nixie-dyed.png` | — | 👁 | 待采集 |
| 4.9 | `4.9-nixie-night.png` + `4.9-nixie-day.png` | —（判据改为「同角度昼夜两张，文本都清晰」；Create 6.0.10 没有独立的「发光管」，见 verification.md 4.9 行注释） | 👁 | 待采集 |
| 4.10 | `4.10-sign-two-lines.png` | —（`/displaywire status` 只打印第 1 行，判不了第 3 行；**已定不改命令**，人眼判。YG 在大包实测确认，见 [`attested.md`](attested.md)） | 🖐 | 通过（人眼旁证） |
| 4.11 | `4.11-sign-drift-before.png` / `4.11-sign-drift-after.png` | —（同上，人眼判；期望 ≤ 5 s 内写回：`forceRefreshTicks=100` 兜底，漂移检测是立刻写。YG 在大包实测确认，见 [`attested.md`](attested.md)） | 🖐 | 通过（人眼旁证） |
| 4.12 | `4.12-panel-list.png` / `4.12-panel-edit.png` | — | 👁 | 待采集 |
| 4.13 | 复用 4.12 两张 | — | 👁 | 待采集 |
| 4.14 | `4.14-dropdown.png` + `4.14-context-menu.png`（两张都要） | —（下拉展开与右键菜单是两个控件，各一张；右键菜单曾完全不绘制，修于 #16） | 👁 | 通过 |
| 4.15 | `4.15-cutter-disconnect.png` | — | 🖐 | 待采集 |

## §5 sable 子层（现场：开发服务端，见 [`../sable-sublevel-scene.md`](../sable-sublevel-scene.md)）

| 步号 | 证据文件 | 机器可判的断言 | 谁 | 状态 |
|---|---|---|---|---|
| 5.1 | `5.1-sublevel-linked.png` | — | 🖐 | 待采集 |
| 5.2 | `5.2-drag-before.png` / `5.2-drag-after.png` | —（连线是否跟随机体只能看） | 👁 | 待采集 |
| 5.3 | `5.3-remap-assemble.log` + `5.3-sublevel-assembled.png` | 日志 `remap done on <level>: N moves, links A -> B` 且 **A == B**；同一份完整日志内无 attach 异常 | 🖐 + 🤖 | **日志侧已有**（下方「已有证据」），画面待采集 |
| 5.4 | `5.4-remap-split.log` + `5.4-split-scene.png` | 同 5.3；且必须走真 `split()`（手敲中间方块），不是 `/sable assemble shatter` | 🖐 + 🤖 | 待采集 |

`/sable assemble shatter` 走的不是热图 `split()`，2026-11-27 整服崩在 attach 的是后者（见 `sable-sublevel-scene.md` §6.3），所以 5.4 只认手敲那条。

## §6 与参考工程并装（现场：`D:/pcl2/.minecraft/versions/displaywire-compat-min/`）

| 步号 | 证据文件 | 机器可判的断言 | 谁 | 状态 |
|---|---|---|---|---|
| 6.1 | `6.1-modlist.log` + `6.1-modlist.png` | 日志含 `Create: Display by Wire 0.1.0 (displaywire)` 与 `Drive By Wire 0.3.0 (drivebywire)`；无 `Missing or unsupported mandatory dependencies`；`ERROR` 行 0 条 | 🤖 | **日志侧已有**（下方「已有证据」） |
| 6.2 | `6.2-two-cable-systems.png` | — | 🖐 | 通过 |
| 6.3 | `6.3-same-board-two-drivers.png` | —（drivebywire 是弱充能驱动红石信号强度，不是写文本；判据按「同一排辉光管上两者共存」判，YG 口头确认「共存了」） | 🖐 | 通过 |

## 已有证据（本轮复用，未重跑）

| 步号 | 已入库 | 原日志 | 一句话结论 |
|---|---|---|---|
| 5.3 | [`5.3-remap-assemble.log`](5.3-remap-assemble.log) | `_work/logs/issue6-sable-scene.log`（2026-11-28 21:19–21:22） | 装配触发 `remap done`，两次都是 `links A -> B` 且 A == B（2→2、3→3）；整份日志无 attach 异常。**含画面判据的那半仍待采集** |
| 6.1 | [`6.1-modlist.log`](6.1-modlist.log) | `_work/compat-instance/evidence-world.log`（＝实例 `logs/latest.log` 副本，2026-11-28 21:51–21:54） | Mod List 里两个模组同时在场，进世界成功；整份 173 行 `ERROR` 计数 0、无强制依赖缺失条目 |

## 已知缺口（采集前就该知道的）

1. **`/displaywire status` 只读告示牌第 1 行**（`DWCommand#status` 里 `getMessage(0, false)`）。4.10 / 4.11 判的是第 1 行与第 3 行，所以这两步没有 🤖 断言可用。**已定（2026-11-28）：不为验收改命令**，人眼判；真要 🤖 判，另开一张「给 status 加四行输出」的票，不混进这次采集。
2. **截图不带命名**：Minecraft 截图名是时间戳，采集后必须重命名成上表的名字，否则脚本与本台账都对不上。
3. **4.4 的 0.25 s 是配置值**：`sampleIntervalTicks` 默认 5 tick；采集时若改过 `config/displaywire-common.toml`，判据跟着改，别拿旧值当标准。
4. **dev 客户端界面固定英文（语言列表为空）**：NFRT 的 vanilla 资源包没挂上（日志 `Assets URL 'union:/…neoforge.jar!/assets/.mcassetsroot' uses unexpected schema`），语言列表整个空，重启也回英文。assets 缓存本身已补齐（`py displaywire/scripts/fill_dev_assets.py`，4032 个对象、翻译零失败、音效只缺 2 条），缺的只是那张语言列表。
   **已定（2026-11-28）：照英文界面采**，判据按英文串判（4.2 → `Data source selected: Chest`；4.3 → `Linked`）。要中文界面就换个现场（并装实例是真客户端，中文正常）。
