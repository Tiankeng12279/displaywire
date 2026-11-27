# 第三方 jar 是否入库 / 能否随源码再分发 调研

> 调研日期：2026-11-27
> 目标：仓库 E:/模组制作/线缆连接显示器（GitHub Tiankeng12279/displaywire），子项目 displaywire/（Minecraft 1.21.1 / NeoForge 21.1.244 / ModDevGradle 2.0.141 / Java 21）
> 用途：决定 displaywire/libs/ 下 7 个第三方 mod jar 是否入库、能不能随源码公开再分发；顺带给出 .gitignore 与 Gradle 依赖声明的写法。
> 状态：调研起于首次提交之前（当时 4 个 jar 已进索引），**收尾时复查发现基线提交已把 jar 排除**，§0 与 §6.2 按复查结果更新。

**标注约定（全文遵守）**

- **✅ 官方明写**：许可原文、jar 内自带文件、官方文档、平台自有 API 数据里写明的硬性事实。后面紧跟来源 URL（或 jar 内路径 + 上游 URL）。
- **⚠️ 推断**：官方没有明说、由字节/HTTP 行为/社区惯例反推出来的内容。**不能当硬性规则引用**。
- 「官方未给出明确值」= 相关一手来源都查过，确实没有该信息，本文不编造。

---

## 0. 被测对象现状（本仓实测，不是假设）

| # | 文件 | 字节 | sha256（前 16 位） | git 状态（2026-11-27 复查） |
|---|---|---|---|---|
| 1 | displaywire/libs/create-1.21.1-6.0.10.jar | 19 123 767 | ef87fe5709f1ba1f | 未跟踪，被 .gitignore 忽略 |
| 2 | displaywire/libs/sable-neoforge-1.21.1-2.0.5.jar | 12 986 136 | c8710f85bc780bbf | 未跟踪，被 .gitignore 忽略 |
| 3 | displaywire/libs/sable-companion-common-1.21.1-1.6.0.jar | 35 444 | 873633e35046e376 | 未跟踪，被 .gitignore 忽略 |
| 4 | displaywire/libs/veil-neoforge-1.21.1-4.0.0.jar | 3 308 207 | bdc89935c057ec71 | 未跟踪，被 .gitignore 忽略（⚠️ build.gradle 并未引用它，见 §6.2） |
| 5 | displaywire/libs/jarjar/Registrate-MC1.21-1.3.0+67.jar | 181 448 | 510f4041c41739f1 | 未跟踪，被 .gitignore 忽略 |
| 6 | displaywire/libs/jarjar/flywheel-neoforge-1.21.1-1.0.6.jar | 873 570 | 31dda15c205eb596 | 未跟踪，被 .gitignore 忽略 |
| 7 | displaywire/libs/jarjar/ponder-neoforge-1.0.82+mc1.21.1.jar | 820 109 | 0cf4611ad853042b | 未跟踪，被 .gitignore 忽略 |

- displaywire/libs/ 合计 **36 MB**（du -sh 实测）。
- ✅ **仓库当前状态（2026-11-27 复查，以本条为准）**：已有 2 个 commit（4d85c31 chore: 0.1.0 基线提交、2d0cbbe docs(release): 回填基线提交执行状态）；git ls-tree -r --name-only HEAD displaywire/libs **返回空** → **7 个 jar 一个都没进版本库**；根 .gitignore 第 22–24 行已写明 displaywire/libs/*.jar 与 displaywire/libs/jarjar/*.jar，git check-ignore -v 确认命中（.gitignore:23）；displaywire/scripts/fetch_libs.py 已存在（按 version_number 钉版本、sha1 校验、并把上游 jar 内 META-INF/jarjar/ 的内嵌依赖解出来）。→ **"不入库"这件事在代码层面已经落地**；本笔记负责补齐许可依据，并列出仍需补的合规缺项（见 §6.2）。
- ℹ️ 历史快照（本笔记开始调研时的状态，已被上面这次提交取代）：当时零 commit、Create/Registrate/flywheel/ponder 四个 jar 已在索引里（git status 显示 A），sable-neoforge-1.21.1-1.2.2.jar 为 AD。保留这一条是为了说明"那时确实差一步就把 19.1 MB 的 Create 提交进去了"。
- ✅ 引用方式（displaywire/build.gradle 第 84–113 行）：compileOnly files(compatLibs) + localRuntime files(compatLibs)，即**本地文件依赖**，不联网解析；Create 缺失直接 throw new GradleException。
- ✅ **来源已核实**：create / sable-neoforge / veil-neoforge 三个本地 jar 的 SHA-512 与 Modrinth 发布记录逐字节一致 → 它们是**未经修改的官方发布产物**（这对许可判断很关键：不构成"修改版"）。
  - create：本地 11cc8fc0…4b = Modrinth 6.0.10+mc1.21.1 的 sha512（https://api.modrinth.com/v2/version/UjX6dr61 ）
  - sable：本地 bf3d8c87…9a = Modrinth 2.0.5+mc1.21.1 neoforge 文件的 sha512（https://api.modrinth.com/v2/project/sable/version ）
  - veil：本地 1a596c17…69 = Modrinth 4.0.0 neoforge 文件的 sha512（https://api.modrinth.com/v2/project/veil/version ）
- ✅ libs/jarjar/ 里那三个 jar **与 Create jar 内嵌副本的 sha256 完全相同**（unzip -p create-… 'META-INF/jarjar/<name>' | sha256sum 与本地文件同值：510f4041… / 31dda15c… / 0cf4611a…）；sable-companion-common 与 Sable jar 内嵌副本亦相同（873633e3…）。→ 它们是**从上游 jar 里抽出来的**，不是独立构建。

---

## 1. 每个 jar 的许可证（一手来源逐条）

### 1.1 create-1.21.1-6.0.10.jar —— 代码 MIT + 素材 ARR（双许可）

- ✅ jar 内 /LICENSE.md_create-1.21.1 原文（4 440 字节，逐字摘录）：
  - 标题 # License Overview
  - ## Assets License (All Rights Reserved) —— All Rights Reserved / Copyright (c) The Create Team / The Creators of Create / This license applies to any files under the following directories: - ./src/main/resources/assets/
  - ## Code License (MIT) —— All other files are licensed under the MIT License: + 标准 MIT 全文（含 The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.）
- ✅ 同一份文本在上游仓库：https://github.com/Creators-of-Create/Create/blob/mc1.21.1/dev/LICENSE.md （GitHub API license.spdx_id 返回 NOASSERTION/Other，正因为它是一个文件双许可而 GitHub 只认单 SPDX id：https://api.github.com/repos/Creators-of-Create/Create/license ）
- ✅ jar 内 META-INF/neoforge.mods.toml 的许可字段是 license = "Read attached LICENSE.md"（不是 SPDX id）。
- ✅ Modrinth 项目页的 license 字段是平台自有 ref：LicenseRef-Create-Mod-License，license.url = https://github.com/Creators-of-Create/Create/blob/HEAD/LICENSE.md（https://api.modrinth.com/v2/project/create ）
- ✅ **关键量化事实**：该 jar 里有 **5 276 个路径以 assets/create/ 开头的条目**（unzip -l create-1.21.1-6.0.10.jar | grep -c 'assets/create/'），全 jar 12 536 个文件。⚠️ 推断（几乎确定）：jar 里的 assets/ 就是许可文中 ./src/main/resources/assets/ 的构建产物形态，因此**整包再分发 = 同时分发 ARR 素材**。

### 1.2 sable-neoforge-1.21.1-2.0.5.jar —— PolyForm Shield License 1.0.0

- ✅ jar 内 /LICENSE.md（5 747 字节）首行：# PolyForm Shield License 1.0.0，第二行 <https://polyformproject.org/licenses/shield/1.0.0>。
- ✅ 上游同文：https://github.com/ryanhcode/sable/blob/main/LICENSE.md （GitHub API 同样返回 NOASSERTION/Other：https://api.github.com/repos/ryanhcode/sable/license ）
- ✅ 许可正文（PolyForm 项目官方页，与 jar 内文本相同）：https://polyformproject.org/licenses/shield/1.0.0
  - ## Distribution License：The licensor grants you an additional copyright license to distribute copies of the software.（**明确授予分发副本的权利**）
  - ## Notices：You must ensure that anyone who gets a copy of any part of the software from you also gets a copy of these terms or the URL for them above, as well as copies of any plain-text lines beginning with Required Notice: …
  - ## Noncompete：Any purpose is a permitted purpose, except for providing any product that competes with the software or any product the licensor or any of its affiliates provides using the software.
  - ## No Other Rights：These terms do not allow you to sublicense or transfer any of your licenses to anyone else
- ✅ 该 jar 的 META-INF/neoforge.mods.toml：license = "PolyForm Shield License 1.0.0"。
- ✅ Modrinth 项目 license 字段：LicenseRef-PolyForm-Shield-License-1.0.0，license.url = https://github.com/ryanhcode/sable/blob/main/LICENSE.md（https://api.modrinth.com/v2/project/sable ）
- ✅ jar 内**没有** Required Notice: 行（全文 grep 无命中）→ 分发时只需随附本协议或协议 URL。

### 1.3 sable-companion-common-1.21.1-1.6.0.jar —— MIT

- ✅ jar 内 /LICENSE 全文：MIT License / Copyright (c) 2026 RyanHCode + 标准 MIT 段落。
- ✅ META-INF/neoforge.mods.toml：license = "MIT" # Review your options at https://choosealicense.com/.。
- ✅ 上游：https://github.com/ryanhcode/sable-companion/blob/main/LICENSE → GitHub API MIT（https://api.github.com/repos/ryanhcode/sable-companion/license ）

### 1.4 veil-neoforge-1.21.1-4.0.0.jar —— LGPL-3.0（only）

- ✅ jar 内 /LICENSE_Veil = **GNU LESSER GENERAL PUBLIC LICENSE Version 3, 29 June 2007** 全文（7 651 字节）。
- ✅ META-INF/neoforge.mods.toml：license="LGPLv3"（注意：写的是 LGPLv3 而非 SPDX 的 LGPL-3.0-only）。
- ✅ 上游：https://github.com/FoundryMC/Veil/blob/1.21/LICENSE → GitHub API LGPL-3.0：https://api.github.com/repos/FoundryMC/Veil/license
- ✅ Modrinth 项目 license 字段：LGPL-3.0-only（https://api.modrinth.com/v2/project/veil ）

### 1.5 Registrate-MC1.21-1.3.0+67.jar —— 包内无许可声明；上游 MPL-2.0

- ✅ **该 jar 里既没有 LICENSE* 文件，也没有 META-INF/neoforge.mods.toml**；META-INF/ 下只有 MANIFEST.MF，内容仅 Manifest-Version: 1.0 + FMLModType: GAMELIBRARY（unzip -l 与 unzip -p 实测）。→ **jar 本身不带任何许可声明或版权行**，收到 jar 的人无法从包内得知许可。
- ✅ 上游 tterrag1098/Registrate 的 LICENSE = **Mozilla Public License Version 2.0**（16 725 字节，首行 Mozilla Public License Version 2.0）：https://github.com/tterrag1098/Registrate/blob/1.21/dev/LICENSE → GitHub API MPL-2.0：https://api.github.com/repos/tterrag1098/Registrate/license
- ⚠️ 推断：jar 版本号 MC1.21-1.3.0+67 与上游分支 1.21/dev 的对应关系，仓库内无法证明；只能认定"上游同项目为 MPL-2.0"。这一条**不构成 jar 内许可证据**，请以上游仓库为准并保留链接。

### 1.6 flywheel-neoforge-1.21.1-1.0.6.jar —— MIT

- ✅ jar 内 META-INF/LICENSE.md（1 057 字节）：Copyright (c) 2021-2024 Jozufozu + 标准 MIT 段落（**没有** MIT License 这一行标题，正文就是 MIT）。
- ✅ META-INF/neoforge.mods.toml：license = "MIT"。
- ✅ 上游：https://github.com/Engine-Room/Flywheel/blob/1.21.1/dev/LICENSE.md → GitHub API MIT：https://api.github.com/repos/Engine-Room/Flywheel/license
- ⚠️ 注意：Modrinth 上 slug flywheel 是 **"Flywheel (Legacy)"**（MIT，https://api.modrinth.com/v2/project/flywheel ），1.0.x 这一代不在该 Modrinth 项目下；许可证以上游 GitHub 为准。

### 1.7 ponder-neoforge-1.0.82+mc1.21.1.jar —— MIT

- ✅ jar 内 /LICENSE_Ponder：MIT License / Copyright (c) 2022 The Create Team + 标准 MIT 段落。
- ✅ META-INF/neoforge.mods.toml：license = "MIT"。
- ✅ 上游：https://github.com/Creators-of-Create/Ponder/blob/mc1.21.1/dev/LICENSE → GitHub API MIT：https://api.github.com/repos/Creators-of-Create/Ponder/license

### 1.8 一页速查

| jar | 许可证（SPDX 口径） | 一手依据 | Modrinth 字段 |
|---|---|---|---|
| create | MIT（代码）+ All Rights Reserved（assets/） | jar 内 LICENSE.md_create-1.21.1；GitHub LICENSE.md | LicenseRef-Create-Mod-License |
| sable-neoforge | PolyForm-Shield-1.0.0 | jar 内 LICENSE.md；polyformproject.org | LicenseRef-PolyForm-Shield-License-1.0.0 |
| sable-companion-common | MIT | jar 内 LICENSE；GitHub | 不在 Modrinth（404） |
| veil-neoforge | LGPL-3.0-only | jar 内 LICENSE_Veil；GitHub | LGPL-3.0-only |
| Registrate | MPL-2.0（上游；jar 内无声明） | GitHub LICENSE | 不在 Modrinth（404） |
| flywheel | MIT | jar 内 META-INF/LICENSE.md；GitHub | 见 "Flywheel (Legacy)" |
| ponder | MIT | jar 内 LICENSE_Ponder；GitHub | 不在 Modrinth（404） |

---

## 2. 能不能"原样放进源码仓并公开"（逐 jar 判断）

**先给总答案**：7 个 jar 里**只有 Create 一个在许可层面被卡死**（素材 ARR，等于"未授权即禁止再分发"）；其余 6 个的许可**都授予了分发权**，但其中 Sable（PolyForm 附加义务 + noncompete）、Veil（LGPL 随附义务）、Registrate（MPL 3.2 源码可得义务）会让"把 jar 塞进自己的仓库"变成一项**你要长期承担的合规义务**。**工程结论仍然建议 7 个全部不入库**（理由见 §6）。

| jar | 许可允许入库并公开？ | 凭什么 |
|---|---|---|
| create | ❌ **不允许**（整包形式） | 代码段 MIT 只覆盖代码；assets/ 段是 All Rights Reserved，公开仓库分发 5 276 个 ARR 素材条目需要著作权人许可。MIT 段本身允许再分发，但"整 jar"含 ARR 部分 |
| sable-neoforge | ⚠️ **允许但带条件** | PolyForm Shield 有 Distribution License（明文授予分发副本），需随附协议/URL；另受 Noncompete 约束（不得用于提供与 Sable 竞争的产品）；No Other Rights 禁止转授 |
| sable-companion-common | ✅ 允许 | MIT：可 use, copy, modify, merge, publish, distribute, sublicense, and/or sell，条件是保留版权与许可声明 |
| veil-neoforge | ✅ 允许（附义务） | LGPL-3.0：分发未修改的库允许；需随附 GPL+LGPL 文本、显著声明使用了该库、并提供"如何取得源码" |
| Registrate | ⚠️ 允许但带条件 | MPL-2.0 §3.2：分发可执行形式时，必须同时使源码可得并**告知接收者如何取得源码**；jar 内无许可文件 → 入库就得你自己补 NOTICE |
| flywheel | ✅ 允许 | MIT，保留版权与许可声明即可 |
| ponder | ✅ 允许 | MIT，同上 |

**平台侧（顺带确认，不改变上面的结论）**

- ✅ Modrinth 规则第 4 条 Copyright and Reuploads：You must own or have the necessary licenses, rights, consents, and permissions to store, share, and distribute the Content that is uploaded under your Modrinth account. / Content may not be directly reuploaded from another source without explicit permission from the original author. —— https://modrinth.com/legal/rules （文本源：https://github.com/modrinth/code/blob/main/apps/frontend/src/pages/legal/rules.vue ）
- ✅ CurseForge 审核政策 Content Copyright：you must either be allowed to do so under their respective license or have explicit permission to do so. —— https://support.curseforge.com/en/support/solutions/articles/9000197279-moderation-policies
- ⚠️ 说明：这两条约束的是**往平台上传**，GitHub 仓库不在其管辖内；但"分发他人内容必须有许可"这个判断标准与许可法是同一个，所以引用它们只是佐证口径，**真正的依据仍是各 jar 的 LICENSE**。

---

## 3. 有没有"不得再分发 / 需作者许可"的明文条款？jarjar 内嵌 vs libs/ 直放有区别吗？

### 3.1 逐条查"禁止/许可要求"措辞

- ❌ **不存在**"不得再分发"字样：7 份许可文本里没有任何一个写 may not redistribute / no redistribution / redistribution prohibited。
- ✅ 唯一的**禁止性**表述是 Create 的 Assets License (All Rights Reserved)：All Rights Reserved 本身即"未授权即保留全部权利"，等价于"再分发素材需作者许可"。（原文见 §1.1）
- ✅ 唯一的**用途限制**是 Sable 的 PolyForm Noncompete（不是再分发限制，而是"不得用于提供竞争产品"）。原文：https://polyformproject.org/licenses/shield/1.0.0
- ✅ 唯一的**"须告知/须随附"**义务来自三处：PolyForm Notices（随附协议或 URL）、MPL-2.0 §3.2(a)（源码可得 + 告知获取方式）、LGPL-3.0 §4（随附 GPL+LGPL 文本 + 显著声明 + 源码可得）。原文分别在 §1.2 / §1.5 / §1.4 引用的文件里。
- ⚠️ 另注 Sable 的 PolyForm Violations 条：The first time you are notified in writing that you have violated any of these terms … your licenses can nonetheless continue if you come into full compliance … within 32 days —— 即违规有 32 天补救窗口，但不是免责。

### 3.2 META-INF/jarjar/ 内嵌 vs 直接放 libs/

- **法理上无区别**：判断只看"你是不是在向公众提供该作品副本"，与它被放在 zip 里第几层无关。✅ 证据：libs/jarjar/*.jar 与 Create jar 内 META-INF/jarjar/*.jar 的 **sha256 完全相同**（§0），是同一字节流 → 同一许可、同样结论。
- **义务归属上有区别**（这是唯一实质差别，⚠️ 推断但很硬）：
  - 当它们待在 **Create 自己的 jar 里**时，是 Create 作者在分发自己的发布物，FML 运行期解包是加载机制，不产生你的额外义务；
  - 当你**把它们抽出来、以你的仓库名公开**时，你是**再分发者**（distributor），PolyForm Notices / MPL §3.2 / LGPL §4 的义务就落在你（Tiankeng12279/displaywire）头上，而不是原作者头上。
  - 换句话说：libs/jarjar/ 这个目录**不是"绕过许可的中间层"**，它只是"你已经把它们抽出来了"的记录。
- ✅ 另一种更容易踩坑的形态是**用 MDG 的 jarJar 把它们打进你自己的 mod jar**：ModDevGradle README 原文 To embed external Jar-files into your mod file, you can use the jarJar configuration added by the plugin. 以及示例 jarJar(implementation("org.commonmark:commonmark")) { … } / jarJar files(pluginJar) —— https://github.com/neoforged/ModDevGradle#jar-in-jar 。一旦这样打包，你的发布 jar 里就**内嵌了 ARR 素材 / PolyForm / MPL / LGPL 作品**，义务全部随发布物走。**本工程不要对这些依赖启用 jarJar。**

---

## 4. 不入库的话，替代方案（都是官方能力，不是野路子）

### 4.1 Gradle 自己怎么说"能不能把 jar 放进版本库"

- ✅ Gradle 用户手册《Declaring dependencies》第 3 节 File dependencies，原文承认这种做法：In some projects, you might not rely on binary repository products … Instead, you might host these dependencies on a shared drive or to check them into version control alongside the project source code. —— https://docs.gradle.org/current/userguide/declaring_dependencies.html#sec:file_dependencies
- ✅ 同一节紧接着的推荐原文：It is recommended to use project dependencies or external dependencies over file dependencies.
- ✅ 同一节对 file dependency 的定义（说明为什么它劣后）：These are known as file dependencies because they represent files without any metadata (such as information about transitive dependencies, origin, or author) attached to them.
- ✅ 可用的形式：runtimeOnly(files("libs/a.jar", "libs/b.jar")) / runtimeOnly(fileTree("libs") { include("*.jar") }) —— 同上（本工程现在就是这种，属于"官方支持但不推荐"的一档）。

**结论**：把 jar 提交进 git **不是违规**，Gradle 明文承认；但官方**不推荐**，因为丢了元数据、传递依赖、来源与校验。

### 4.2 换成 maven 坐标（本机实测可用，逐个 206 验证）

我逐个用 curl -r 0-0 打了真实 jar 的 HTTP 状态（206 = 文件存在且支持 Range）：

| jar | 坐标 | 仓库 URL | 实测 |
|---|---|---|---|
| create | com.simibubi.create:create-1.21.1:6.0.10-281 | https://maven.createmod.net | ✅ 206 |
| create（备选） | maven.modrinth:create:6.0.10+mc1.21.1 | https://api.modrinth.com/maven | ✅ 206（与本地 sha512 同） |
| sable-neoforge | maven.modrinth:sable:2.0.5+mc1.21.1 | https://api.modrinth.com/maven | ✅ 206（与本地 sha512 同） |
| veil-neoforge | maven.modrinth:veil:4.0.0 | https://api.modrinth.com/maven | ✅ 206（与本地 sha512 同） |
| flywheel | dev.engine-room.flywheel:flywheel-neoforge-1.21.1:1.0.6 | https://maven.createmod.net | ✅ 206 |
| ponder | net.createmod.ponder:ponder-neoforge:1.0.82+mc1.21.1 | https://maven.createmod.net | ✅ 206 |
| Registrate | **无公开 maven** | — | ❌ 见下 |
| sable-companion-common | **无公开 maven** | — | ❌ 见下 |

- ✅ 元数据核对：https://maven.createmod.net/com/simibubi/create/create-1.21.1/maven-metadata.xml 里 6.0.10-217 … 6.0.10-281 全在；dev.engine-room.flywheel 的 flywheel-neoforge-1.21.1 元数据含 1.0.6；net.createmod.ponder 的 ponder-neoforge 元数据含 1.0.82+mc1.21.1。
- ✅ Modrinth Maven 命中：create / sable / veil 的 <slug>/maven-metadata.xml 均 200（https://api.modrinth.com/maven/maven/modrinth/<slug>/maven-metadata.xml）。
- ❌ **Registrate 没有可用的公开 maven**：https://maven.tterrag.com/com/tterrag/registrate/maven-metadata.xml → 404；Maven Central 搜索 registrate 命中 0（https://search.maven.org/solrsearch/select?q=registrate&rows=5&wt=json ）；Modrinth Maven registrate → 404。
- ❌ **sable-companion 也没有**：Modrinth Maven sable-companion / sable-companion-common 均 404，Modrinth 项目 sable-companion 不存在。
- → 这两个只能**从上游 jar 里取**（它们本来就是 META-INF/jarjar/ 内嵌副本，§0 已证明字节相同）。

### 4.3 因此：入库 → 改为"构建期获取"（推荐：maven 坐标 + 兜底脚本）

build.gradle 里把本地文件换成坐标（保留现有的"sable 可选""create 必需"逻辑）：

```groovy
repositories {
    maven { url = 'https://maven.createmod.net' }      // create / flywheel / ponder
    maven { url = 'https://api.modrinth.com/maven' }   // maven.modrinth:create|sable|veil
    mavenCentral()
}

dependencies {
    // 必需前置：坐标解析失败即构建失败，天然保留"缺 Create 就不能构建"的语义
    compileOnly "com.simibubi.create:create-1.21.1:6.0.10-281"
    compileOnly "dev.engine-room.flywheel:flywheel-neoforge-1.21.1:1.0.6"
    compileOnly "net.createmod.ponder:ponder-neoforge:1.0.82+mc1.21.1"

    // 可选依赖：默认不解析；需要时加 -Pdisplaywire.withSable=true
    if (providers.gradleProperty('displaywire.withSable').orNull == 'true') {
        compileOnly "maven.modrinth:sable:2.0.5+mc1.21.1"
        localRuntime "maven.modrinth:sable:2.0.5+mc1.21.1"   // 开发环境要真加载
    }
}
```

- ✅ 开发环境里让 mod 真正加载：ModDevGradle README 的 additionalRuntimeClasspath（1.21.8 及更早版本需要；带 META-INF/neoforge.mods.toml 或 FMLModType 的会自动加载）：https://github.com/neoforged/ModDevGradle#external-dependencies-runs
- ✅ 集中声明仓库的官方写法（net.neoforged.moddev.repositories + dependencyResolutionManagement）：https://github.com/neoforged/ModDevGradle#centralizing-repositories-declaration

**兜底脚本（Registrate / sable-companion 必须靠它；离线/被墙时也靠它）** —— ✅ 仓库里**已经有** displaywire/scripts/fetch_libs.py 干这件事（Python 3：按 version_number 钉死 create 6.0.10+mc1.21.1 / sable 2.0.5+mc1.21.1，下载后校验 sha1，再把上游 jar 内 META-INF/jarjar/ 的 flywheel / ponder / Registrate / sable-companion 解出来，并支持 --verify 只校验）。下面是等价的 bash 版本，给没有 Python 的环境或 CI 用（本次调研**未创建该文件**，只给内容）：

```bash
#!/usr/bin/env bash
# 从上游官方仓库取回编译期依赖并做校验。产物不入库（见 .gitignore）。
set -euo pipefail
cd "$(dirname "$0")/.."          # -> displaywire/
mkdir -p libs/jarjar

MV=https://api.modrinth.com/maven/maven/modrinth
CR=https://maven.createmod.net

get() { [ -f "$2" ] || curl -fL --retry 3 -o "$2" "$1"; }

get "$MV/create/6.0.10+mc1.21.1/create-6.0.10+mc1.21.1.jar" libs/create-1.21.1-6.0.10.jar
get "$MV/veil/4.0.0/veil-4.0.0.jar"                        libs/veil-neoforge-1.21.1-4.0.0.jar
get "$MV/sable/2.0.5+mc1.21.1/sable-2.0.5+mc1.21.1.jar"    libs/sable-neoforge-1.21.1-2.0.5.jar
get "$CR/dev/engine-room/flywheel/flywheel-neoforge-1.21.1/1.0.6/flywheel-neoforge-1.21.1-1.0.6.jar" \
    libs/jarjar/flywheel-neoforge-1.21.1-1.0.6.jar
get "$CR/net/createmod/ponder/ponder-neoforge/1.0.82+mc1.21.1/ponder-neoforge-1.0.82+mc1.21.1.jar" \
    libs/jarjar/ponder-neoforge-1.0.82+mc1.21.1.jar

# 上游没有公开 maven 的两个：从 Create / Sable 的内嵌 jarjar 副本抽出（与上游字节相同）
[ -f libs/jarjar/Registrate-MC1.21-1.3.0+67.jar ] || \
  unzip -p libs/create-1.21.1-6.0.10.jar 'META-INF/jarjar/Registrate-MC1.21-1.3.0+67.jar' \
  > libs/jarjar/Registrate-MC1.21-1.3.0+67.jar
[ -f libs/sable-companion-common-1.21.1-1.6.0.jar ] || \
  unzip -p libs/sable-neoforge-1.21.1-2.0.5.jar 'META-INF/jarjar/sable-companion-common-1.21.1-1.6.0.jar' \
  > libs/sable-companion-common-1.21.1-1.6.0.jar

# 校验：生成 sha256 清单（清单本身是文本，可以入库）
sha256sum libs/*.jar libs/jarjar/*.jar > libs/.sha256
```

> ⚠️ 最后一行只是生成清单，不是校验。要做强校验：把生成出的 libs/.sha256 提交进仓库（文本可以入库），之后脚本末尾改成 sha256sum -c --quiet libs/.sha256。

### 4.4 .gitignore 惯例写法

✅ Git 官方文档对模式语义的说明（* 不跨目录、dir/ 匹配目录、! 取反）：https://git-scm.com/docs/gitignore

```gitignore
# 第三方编译期依赖 jar：不入库（许可与体积原因，见 docs/research/2026-11-27-third-party-jar-redistribution.md）
# 取回方式：scripts/fetch-libs.sh，或直接用 build.gradle 里的 maven 坐标
displaywire/libs/*.jar
displaywire/libs/jarjar/

# 本地离线 maven 镜像
_deps/
```

- ⚠️ 惯例（非官方规则）：**不要**整目录忽略 displaywire/libs/，而是只忽略 *.jar —— 这样目录里可以保留 README.md / .sha256 / THIRD_PARTY_LICENSES.md 之类的说明文件，且"这里应该有什么 jar"这件事有文字记录。
- ✅ 已经进了索引的文件，.gitignore 对它**不生效**，必须先移出索引（git rm --cached …）。✅ 本仓已经处理好：基线提交 4d85c31 里 git ls-tree displaywire/libs 为空，说明这些 jar 在提交时就被排除了，当前无需再做 git rm --cached。

---

## 5. 就算许可允许（MIT / LGPL / MPL / PolyForm），仍然要注意什么

1. **保留版权与许可声明**（MIT 硬要求，逐字）：The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software. —— 见 §1.3 / §1.6 / §1.7 各自 jar 内文本；规范原文 https://opensource.org/license/mit
2. **标注来源**：仓库里应能查到"这个 jar 是哪个项目的哪个版本、从哪个 URL 取的、sha256 是多少"。⚠️ 这不是 MIT 的强制条款，而是"证明你没改过它 + 别人能复现"的最低成本做法（libs/THIRD_PARTY_LICENSES.md 一张表：文件名 / 版本 / 许可 / 上游 URL / 下载 URL / sha256）。
3. **MPL-2.0（Registrate）**：分发可执行形式必须同时使源码可得并告知获取方式 —— 原文 3.2. Distribution of Executable Form … (a) such Covered Software must also be made available in Source Code Form … and You must inform recipients of the Executable Form how they can obtain a copy of such Source Code Form by reasonable means in a timely manner（https://github.com/tterrag1098/Registrate/blob/1.21/dev/LICENSE ）。实操：至少随附 https://github.com/tterrag1098/Registrate 与该版本的 tag/commit。
4. **LGPL-3.0（Veil）**：分发需 (a) Give prominent notice … that the Library is used in it and that the Library and its use are covered by this License; (b) Accompany … with a copy of the GNU GPL and this license document，另外还要给出源码可得方式（§4(d)）。原文见 jar 内 LICENSE_Veil。⚠️ 推断：以"独立 jar、运行时由 FML 加载"的方式使用，属于 LGPL 第 4(d)(1) 条"合适的共享库机制"，不会传染你的代码；但**把 Veil 打进你的 jar** 就会落进 4(d)(0) 的 Minimal Corresponding Source 义务。
5. **PolyForm Shield（Sable）**：随附协议或 URL + 不违反 Noncompete（不得用于提供与 Sable 竞争的产品）。displaywire 是给 Create 的 DisplayTarget 拉线缆，不构成 Sable 的替代品 —— ⚠️ 这是我的判断，不是许可原文结论。
6. **Create 的 assets/（ARR）**：**没有任何条款**允许再分发素材；要分发必须取得 Create 团队许可。这条是 §2 里"create 不能入库"的全部理由。
7. **不要静默改版本**：仓库里现在 gradle.properties 写 create_mod_version=6.0.10，而 maven 上的 6.0.10-281 与 Modrinth 的 6.0.10+mc1.21.1 是不同构建号 —— ⚠️ 换坐标时要么钉 Modrinth 那个（与本地实测 sha512 相同），要么先验证 -281 与现有代码兼容。

---

## 6. 给 displaywire 的建议

### 6.1 结论：7 个 jar 全部不入库

| jar | 入库？ | 一句话理由 |
|---|---|---|
| create-1.21.1-6.0.10.jar | **不入库** | 代码 MIT 但 assets/ 是 All Rights Reserved，整包公开再分发 = 分发 5 276 个 ARR 素材 |
| sable-neoforge-1.21.1-2.0.5.jar | **不入库** | PolyForm Shield 允许分发但附 Notices/Noncompete 义务，12.9 MB 换不来收益 |
| sable-companion-common-1.21.1-1.6.0.jar | **不入库**（法律上可以） | MIT 允许；但它就是 Sable 的内嵌副本，跟 Sable 一起走 fetch 更一致 |
| veil-neoforge-1.21.1-4.0.0.jar | **不入库** | LGPL-3.0 允许，但入库即触发随附 GPL+LGPL 文本与源码可得说明的义务 |
| Registrate-MC1.21-1.3.0+67.jar | **不入库** | MPL-2.0 §3.2 源码可得义务，且 jar 内连许可文件都没有 —— 入库等于你替上游补合规 |
| flywheel-neoforge-1.21.1-1.0.6.jar | **不入库**（法律上可以） | MIT 允许；但有官方 maven 坐标，没必要存副本 |
| ponder-neoforge-1.0.82+mc1.21.1.jar | **不入库**（法律上可以） | 同上，MIT + 官方 maven 坐标 |

**一句话总纲**：这 7 个 jar 里没有一个写着"禁止再分发"，但 **Create 的素材段是 ARR（实质禁止）**，其余 3 个（Sable/Veil/Registrate）**允许再分发却把合规义务转移给你**。既然 5 个能从官方 maven 取、2 个能从上游 jar 里抽，就没有任何理由让仓库背上 36 MB 二进制与长期许可义务。

### 6.2 落地状态（已做到 / 还差什么）

**已经做到的（2026-11-27 复查核实）**

1. ✅ **jar 没进版本库**：git ls-tree -r --name-only HEAD displaywire/libs 为空；基线提交 4d85c31 就排除了它们 —— 本笔记开写时那 4 个"已在索引里"的 jar 已在提交前被剔掉，**无需再跑 git rm --cached**。
2. ✅ **.gitignore 已生效**：根 .gitignore 第 22–24 行是 displaywire/libs/*.jar 与 displaywire/libs/jarjar/*.jar，git check-ignore -v 命中 .gitignore:23。
3. ✅ **取回脚本已存在**：displaywire/scripts/fetch_libs.py（钉 version_number + sha1 校验 + 解上游 jar 内嵌 jarjar；--verify 只校验）。

**还差的（建议补，都是文本文件，可以入库）**

1. ⚠️ **displaywire/libs/README.md 还没有**：应写明"这些 jar 不入库、用 scripts/fetch_libs.py 取、来源与许可见 docs/research/2026-11-27-third-party-jar-redistribution.md"，并附一张「文件名 / 版本 / 许可 / 上游 URL / 下载 URL / sha256」表（§5 第 2 条）。这是 MIT/MPL/LGPL 归属信息的最低成本落点。
2. ⚠️ **veil-neoforge-1.21.1-4.0.0.jar 是孤儿**：displaywire/build.gradle 里**没有任何 veil 引用**（grep veil → 无命中），而 .gitignore 又忽略它 → 没有脚本会重新生成它。要么删掉这个文件（Sable 自己的 jarjar 里带 veil 4.3.2），要么在 fetch_libs.py 的 DEPS 里补上 maven.modrinth:veil:4.0.0 并在 build.gradle 真正用起来。现在这个状态最容易让人误以为"构建依赖 veil"。
3. ⚠️ **fetch_libs.py 未覆盖将来如果真要用的 veil**；另外它钉的是 sha1（够用），若要更强可换 sha512（Modrinth 两个都提供）。

### 6.3 依赖声明怎么写（推荐顺序）

1. **首选**：build.gradle 用 §4.3 的 maven 坐标（maven.createmod.net + api.modrinth.com/maven），删掉 def createJar = file('libs/…') 那一整段。
2. **兜底**（离线 / 墙内 / CI 断网）：已存在的 displaywire/scripts/fetch_libs.py（或 §4.3 的 bash 等价版）下载到 libs/ 并校验；libs/ 已在 .gitignore 里，脚本产物天然不入库。
3. **两者并存**：保留"Maven 优先、本地文件可选"的写法也可以，但这会让构建失败原因变模糊，不推荐。
4. **现状提醒**：本仓现在选的是"纯本地文件依赖 + 脚本取回"（build.gradle 第 84–113 行），这条路许可上完全成立（§4.1 Gradle 明文承认 file dependency），只是要在 README 里把来源写清楚。是否切到坐标属于工程取舍，不是合规要求。

### 6.4 发版红线

- **不要**对 create / sable / veil / registrate 用 MDG 的 jarJar（会把 ARR / PolyForm / LGPL / MPL 作品打进你的发布 jar，义务随发布物走）。依赖关系只写进 neoforge.mods.toml 的 [[dependencies]]（Create = required，Sable = optional），让玩家自己装。
- 将来真要内嵌一个小型 MIT 库（例如某个纯工具库），再单独评估 —— MIT 内嵌只需在该 jar 内保留版权声明。

---

## 7. 验证方法（可复现，供复核）

```bash
# 1) jar 内许可文件清单
cd displaywire/libs
for f in *.jar jarjar/*.jar; do echo "== $f"; unzip -l "$f" | grep -Ei 'LICENSE|LICENCE|COPYING|NOTICE|neoforge.mods.toml'; done

# 2) 许可原文
unzip -p create-1.21.1-6.0.10.jar 'LICENSE.md_create-1.21.1'
unzip -p sable-neoforge-1.21.1-2.0.5.jar 'LICENSE.md'
unzip -p veil-neoforge-1.21.1-4.0.0.jar 'LICENSE_Veil'
unzip -p 'jarjar/ponder-neoforge-1.0.82+mc1.21.1.jar' 'LICENSE_Ponder'
unzip -p 'jarjar/flywheel-neoforge-1.21.1-1.0.6.jar' 'META-INF/LICENSE.md'
unzip -l 'jarjar/Registrate-MC1.21-1.3.0+67.jar'        # 只有 MANIFEST，无许可文件

# 3) 内嵌副本与本地副本是否同一字节
unzip -p create-1.21.1-6.0.10.jar 'META-INF/jarjar/Registrate-MC1.21-1.3.0+67.jar' | sha256sum
sha256sum 'jarjar/Registrate-MC1.21-1.3.0+67.jar'

# 4) Create jar 里 ARR 素材规模
unzip -l create-1.21.1-6.0.10.jar | grep -c 'assets/create/'

# 5) 与平台发布记录对账（sha512 是否一致）
sha512sum create-1.21.1-6.0.10.jar   # 对比 https://api.modrinth.com/v2/version/UjX6dr61

# 6) maven 坐标是否真实存在（206 = 文件存在）
curl -s -o /dev/null -w '%{http_code}\n' -r 0-0 \
  'https://api.modrinth.com/maven/maven/modrinth/veil/4.0.0/veil-4.0.0.jar'
```

---

## 8. 来源清单

**许可原文（jar 内，一手）**

- displaywire/libs/create-1.21.1-6.0.10.jar!/LICENSE.md_create-1.21.1
- displaywire/libs/sable-neoforge-1.21.1-2.0.5.jar!/LICENSE.md
- displaywire/libs/sable-companion-common-1.21.1-1.6.0.jar!/LICENSE
- displaywire/libs/veil-neoforge-1.21.1-4.0.0.jar!/LICENSE_Veil
- displaywire/libs/jarjar/flywheel-neoforge-1.21.1-1.0.6.jar!/META-INF/LICENSE.md
- displaywire/libs/jarjar/ponder-neoforge-1.0.82+mc1.21.1.jar!/LICENSE_Ponder
- displaywire/libs/jarjar/Registrate-MC1.21-1.3.0+67.jar!/META-INF/MANIFEST.MF（仅 FMLModType: GAMELIBRARY，无许可文件）

**上游仓库 / 许可页（一手）**

- Create LICENSE.md：https://github.com/Creators-of-Create/Create/blob/mc1.21.1/dev/LICENSE.md （API：https://api.github.com/repos/Creators-of-Create/Create/license ）
- Sable LICENSE.md：https://github.com/ryanhcode/sable/blob/main/LICENSE.md （API：https://api.github.com/repos/ryanhcode/sable/license ）
- Sable Companion LICENSE：https://github.com/ryanhcode/sable-companion/blob/main/LICENSE （API：https://api.github.com/repos/ryanhcode/sable-companion/license ）
- Veil LICENSE：https://github.com/FoundryMC/Veil/blob/1.21/LICENSE （API：https://api.github.com/repos/FoundryMC/Veil/license ）
- Registrate LICENSE（MPL-2.0）：https://github.com/tterrag1098/Registrate/blob/1.21/dev/LICENSE （API：https://api.github.com/repos/tterrag1098/Registrate/license ）
- Flywheel LICENSE.md：https://github.com/Engine-Room/Flywheel/blob/1.21.1/dev/LICENSE.md （API：https://api.github.com/repos/Engine-Room/Flywheel/license ）
- Ponder LICENSE：https://github.com/Creators-of-Create/Ponder/blob/mc1.21.1/dev/LICENSE （API：https://api.github.com/repos/Creators-of-Create/Ponder/license ）
- PolyForm Shield 1.0.0 官方文本：https://polyformproject.org/licenses/shield/1.0.0
- MIT 官方文本：https://opensource.org/license/mit

**平台数据 / 规则（一手）**

- Modrinth 项目 license 字段：https://api.modrinth.com/v2/project/create 、/sable 、/veil 、/flywheel
- Modrinth 版本与发布哈希：https://api.modrinth.com/v2/version/UjX6dr61 、https://api.modrinth.com/v2/project/sable/version 、https://api.modrinth.com/v2/project/veil/version
- Modrinth 内容规则 §4：https://modrinth.com/legal/rules （文本源：https://github.com/modrinth/code/blob/main/apps/frontend/src/pages/legal/rules.vue ）
- CurseForge 审核政策（Content Copyright）：https://support.curseforge.com/en/support/solutions/articles/9000197279-moderation-policies

**Gradle / NeoForge（一手）**

- Gradle《Declaring dependencies》§3 File dependencies：https://docs.gradle.org/current/userguide/declaring_dependencies.html#sec:file_dependencies
- Git gitignore 语义：https://git-scm.com/docs/gitignore
- ModDevGradle README（jarJar / additionalRuntimeClasspath / 仓库集中声明）：https://github.com/neoforged/ModDevGradle

**仓库内来源**

- displaywire/build.gradle（第 15–22 行仓库、第 84–113 行本地 jar 依赖、第 104–107 行缺 Create 报错）
- displaywire/gradle.properties（create_mod_version=6.0.10、sable_mod_version=1.2.2、mod_license=All Rights Reserved）
- displaywire/settings.gradle（libs/m2 本地离线仓库）
- 根 .gitignore 第 22–24 行（已忽略 displaywire/libs/*.jar 与 displaywire/libs/jarjar/*.jar）
- displaywire/scripts/fetch_libs.py（钉 version_number + sha1 校验 + 解上游 jar 内嵌 jarjar，含 --verify）
