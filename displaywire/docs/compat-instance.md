# 并装最小实例（`verification.md` §6 的现场）

> 目的：给「与参考工程并装」一个变量可控的现场——不用往大包里塞 jar 再猜是谁的问题。
> 状态（2026-11-28）：**6.1 已机器验证通过**（用的是重建前的 `05302ee2…`，jar 哈希见下表注）；6.2 / 6.3 仍需 🖐 手操作，实例里的 jar 已换成重建后的 `afa31dd8…`。
> 证据文件不进库（`_work/` 已 gitignore），路径与哈希记在本文，可据此复现。

## 实例

| 项 | 值 |
|---|---|
| 实例目录 | `D:/pcl2/.minecraft/versions/displaywire-compat-min/` |
| 版本 json | `displaywire-compat-min.json`（从 `CCNR-铁路集成` 克隆，只改 `id`；`--fml.neoForgeVersion 21.1.252`、`--fml.fmlVersion 4.0.44`） |
| 游戏目录 | 同上（PCL2 的版本隔离） |
| 存档 | `saves/compat-test`（从 `_work/run/saves/新的世界` 拷贝，创造模式） |
| 启动日志 | `…/logs/latest.log`；本次世界验证副本 `_work/compat-instance/evidence-world.log` |
| 截图 | `…/screenshots/2026-11-28_21.53.35.png`（世界内菜单）、`…/screenshots/2026-11-28_21.54.18.png`（Mod List） |

### 票面版本号与实测的偏差

票写 NeoForge `21.1.244`。本机 `libraries/net/neoforged/neoforge/` 里有 21.1.192/209/219/220/226/227/234/235/236/242/248/252/262，**没有 21.1.244 的 `-client.jar`**（`_deps/m2` 里只有 dev 用的 universal），且 `maven.neoforged.net` 本机不可达（`curl` 返回 000，与 `gradle.properties` 那句注释一致）。

故实例落在 **21.1.252**：本地 client+universal 齐备、与 `CCNR-铁路集成` 同一配对（fml 4.0.44）、满足 jar 内声明的 `neoforge [21.1.244,)` 下界。要精确落在 21.1.244，需先恢复 maven 可达，让启动器补 `neoforge-21.1.244-client.jar`。

### 票面 jar 清单与依赖闭包（关键纠正）

票写「sable 先不放」。读三个 jar 的 `META-INF/neoforge.mods.toml` 后：

- `drivebywire 0.3.0` → `sable [2.0.0,)` **required**（不是 optional）。
- `drivebywire-typewriter 1.2.0` → `drivebywire [0.2.7,)` 与 `simulated [1.1.3,)` 都 **required**；`simulated` 只以 jarjar 形式存在于 `create-aeronautics-bundled`（`dev.simulated_team.simulated:simulated-neoforge-1.21.1-1.3.2`）。
- `create 6.0.10` 自带 jarjar `flywheel 1.0.6` / `ponder`；`sable 2.0.5` 自带 jarjar `veil` / `sablecompanion` / `sable_rapier`。

结论：**「NeoForge + Create + 本模组 + drivebywire（+ typewriter）」不可能启动**——不放 sable 就缺 required 依赖，不放航空学 bundled 就缺 `simulated`。最小可启动集合就是下表 6 个 jar；大包装配清单里的其余模组全部去掉。

## jar 清单（2026-11-28）

| 文件 | 字节 | sha256 | 来源 |
|---|---|---|---|
| `create-1.21.1-6.0.10.jar` | 19,123,767 | `ef87fe5709f1ba1f5b8bb20a2925b5afb4669e178fd6d8bf10c167759eefe37a` | `CCNR-铁路集成/mods` |
| `create-aeronautics-bundled-1.21.1-1.3.2.jar` | 33,123,131 | `a3f330d4757640f8715d991a43eedb826e4d0e51558d859c843ae6693bd35f1e` | `CCNR-铁路集成/mods`（供 `simulated`） |
| `sable-neoforge-1.21.1-2.0.5.jar` | 12,986,136 | `c8710f85bc780bbf523e6726ceaaf76dd0b8c61479db497b382c6bb34317e7ab` | `CCNR-铁路集成/mods`（与 `displaywire/libs` 同一份） |
| `drivebywire-0.3.0.jar` | 273,170 | `39a3dfd7b3b26dedb347ac51356a3e3819fd05dfcdd2a7f2c1f18c09a5298ef6` | `CCNR-铁路集成/mods/[线缆控制：Sable兼容] …`（与 `{几把动力：夯空学}/mods` 同一份） |
| `drivebywire-typewriter-1.2.0.jar` | 176,414 | `8be920ebdce22666a96e85ae5ac3f359064cfdfcc3a950d1d6589329bebbc43c` | `CCNR-铁路集成/mods` |
| `displaywire-0.1.0.jar` | 157,355 | `afa31dd83a1a4300337c5885f7d99f1c03688b654c7923e1a2175decb2cf30bb` | `displaywire/build/libs`（2026-11-28 23:22 重建：修 #16 右键菜单不渲染、#17 提示文案取方块名；并入 #14 的 `logoFile = logo.png`） |

Mod List 实际展开成 15 项（jarjar 也被列出来）：create / aeronautics / aeronautics_bundled / offroad / simulated / displaywire / drivebywire / drivebywiretypewriter / flywheel / minecraft / neoforge / ponder / sable / sablecompanion / veil。

## 启动

1. 常规：PCL2 版本列表选 `displaywire-compat-min` → 启动（PCL2 按自己的 NeoForge 逻辑拼 classpath，不需要手工干预）。
2. 命令行/无头：`bash _work/compat-instance/launch-world.sh`（生成脚本，含 `--quickPlaySingleplayer compat-test`）。脚本由 `libraries` + 版本 jar 拼 classpath，用的是 PCL2 日志里同一份 json 参数模板。

手拼 classpath 的两个坑（各踩了一次）：

- 把 `neoforge-<v>-client.jar` 放进 classpath 时，**必须把它的名字也写进 `-DignoreList`**（前缀 `neoforge-` 即可）。否则 securejarhandler 同时看到 client jar 与 `libraries` 里的 universal jar，两者都声明模块 `neoforge`，报 `Module … reads more than one module named neoforge`。
- 反过来两个都不放，`BootstrapLauncher` 找不到 `BootstrapLaunchConsumer`，直接 `NoSuchElementException: No value present`。

## 6.1 证据（2026-11-28 21:51–21:54）

- Mod List（日志原文）含 `Create: Display by Wire 0.1.0 (displaywire)`、`Drive By Wire 0.3.0 (drivebywire)`、`Drive By Wire - Typewriter 1.2.0 (drivebywiretypewriter)`。
- `Missing or unsupported mandatory dependencies`：**0 条**；`/ERROR/` 行：**0 条**；缺模型/缺贴图：0 条。
- 进世界：`Starting integrated minecraft server version 1.21.1` → `YG[local:E:…] logged in with entity id 19 at (-17.66, -60.0, -1.88)`；窗口标题 `Minecraft NeoForge* 1.21.1 - Singleplayer`。
- `Drive By Wire Typewriter bridge loaded — 76 channels registered.`
- 资源重载列表含 `mod/create, mod/sable, mod/drivebywire, mod/drivebywiretypewriter, mod/displaywire, mod/simulated, …`。
- 剩余 WARN 噪音：10 条 `Error loading class: com/getitemfromblock/create_tweaked_controllers/…`（某个 mixin 插件在探测没装的附属模组，大包同样有）+ 1 条 `drivebywire.refmap.json could not be read`（非 obf 环境的常规提示）。

## 复用（6.2 / 6.3）

1. 进 `compat-test`（或自建平世界），创造模式取物：本模组的数据线缆 + 一块 Create 显示方块（翻牌 / 辉光管 / 告示牌按 `verification.md` §4 的口径）；drivebywire 的线缆与控制器。
2. 先只建本模组的链，确认显示；再在**同一个**显示方块上建 drivebywire 的链，确认两套都在显示、互不覆盖（6.3 的核心）。
3. 截图存 `…/screenshots/`（带时间戳），回填 `verification.md` §6 证据列。
