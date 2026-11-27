# libs/ —— 编译期第三方依赖（不入库）

这里的 jar **不进版本库**（根 `.gitignore` 忽略 `displaywire/libs/*.jar` 与 `displaywire/libs/jarjar/*.jar`）。
许可依据与逐条来源见 [`docs/research/2026-11-27-third-party-jar-redistribution.md`](../../docs/research/2026-11-27-third-party-jar-redistribution.md)。

## 怎么取

```bash
py -3 displaywire/scripts/fetch_libs.py            # 缺什么下什么（已存在且 sha1 匹配就跳过）
py -3 displaywire/scripts/fetch_libs.py --verify   # 只校验，不下载
```

脚本按**钉死的 `version_number` + `sha1`** 从 Modrinth API 拉 create / sable，再把它们 jar 内
`META-INF/jarjar/` 的内嵌依赖解到本地（flywheel / ponder / Registrate / sable-companion 没有可用的公开 maven，
只能这样取）。`build.gradle` 里这些是 **compileOnly**，不会被打进发布 jar。

## 文件清单与归属

| 文件 | 版本 | 许可 | 上游 | sha256（前 16 位） | build.gradle 引用 |
|---|---|---|---|---|---|
| `create-1.21.1-6.0.10.jar` | 6.0.10+mc1.21.1 | 双许可：**代码 MIT / `assets/` 素材 ARR** | Modrinth `create`；`maven.modrinth:create:6.0.10+mc1.21.1` | `ef87fe5709f1ba1f` | ✅ 必需前置，缺了直接构建失败 |
| `sable-neoforge-1.21.1-2.0.5.jar` | 2.0.5+mc1.21.1 | **PolyForm Shield 1.0.0**（授予分发副本权，附 Notices 与 Noncompete） | Modrinth `sable`；`maven.modrinth:sable:2.0.5+mc1.21.1` | `c8710f85bc780bbf` | ✅ 可选（决定 `src/sable/java` 是否参与编译） |
| `sable-companion-common-1.21.1-1.6.0.jar` | 1.6.0 | **MIT**（Copyright (c) 2026 RyanHCode） | 无公开 maven，从 Sable jar 内 `META-INF/jarjar/` 抽 | `873633e35046e376` | ✅ 编译 sable 兼容代码需要 |
| `jarjar/flywheel-neoforge-1.21.1-1.0.6.jar` | 1.0.6 | **MIT** | `maven.createmod.net`：`dev.engine-room.flywheel:flywheel-neoforge-1.21.1:1.0.6`；本仓从 Create jar 内抽 | `31dda15c205eb596` | ✅ |
| `jarjar/ponder-neoforge-1.0.82+mc1.21.1.jar` | 1.0.82+mc1.21.1 | **MIT**（Copyright (c) 2022 The Create Team） | `maven.createmod.net`：`net.createmod.ponder:ponder-neoforge:1.0.82+mc1.21.1`；本仓从 Create jar 内抽 | `0cf4611ad853042b` | ✅ |
| `jarjar/Registrate-MC1.21-1.3.0+67.jar` | 1.3.0+67 | **MPL-2.0**（jar 内无 LICENSE 文件，许可以上游 GitHub 为准） | 无公开 maven（tterrag maven 404、Central 0 命中）；从 Create jar 内抽 | `510f4041c41739f1` | ✅ |

### 关于 veil

`veil-neoforge-1.21.1-4.0.0.jar` **不是构建依赖**（`build.gradle` 里没有引用），Sable 自己的 jar 内自带 veil 4.3.2，
因此本目录不再保留它（2026-11-27 移除）。真要单独用，从 Modrinth `veil` 4.0.0 或 `maven.modrinth:veil:4.0.0` 取，
许可是 LGPL-3.0-only：分发未修改的库须随附 GPL+LGPL 文本、显著声明与源码可得方式。

## 分发红线

出版本时**不要把上面任何一个 jar 用 ModGradle 的 jarJar 打进展包**：

- Create 的 `assets/` 是 **All Rights Reserved**，整包再分发等于分发 ARR 素材；
- Sable（PolyForm Shield）要求随附 Notices、Veil（LGPL）要求随附许可文本与源码可得方式、Registrate（MPL-2.0 §3.2(a)）要求源码可得与告知——这些义务一旦落到本仓库就得逐条履行，而它们本来就能从上游取到。

这些 jar 的 `compileOnly` 用法（不打包、只编译）不触发上述再分发义务。
