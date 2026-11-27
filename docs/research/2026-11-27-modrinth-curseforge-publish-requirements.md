# Modrinth / CurseForge 发布要求调研（NeoForge 1.21.1）

> 调研日期：2026-11-27
> 目标：本仓模组 `displaywire` / `Create: Display by Wire` 0.1.0（Minecraft 1.21.1 / NeoForge 21.1.244 / Java 21）
> 用途：直接照着填两个平台的发布表单。

**标注约定（全文遵守）**

- **✅ 官方明写**：官方文档、官方帮助中心、平台自有 API 文档、平台服务端源码（first-party source）里写明的硬性事实。后面紧跟来源 URL。
- **⚠️ 推断**：官方文档没有明说、由社区实践或从代码行为反推出来的内容。**不能当成硬性规则**，填表前需人工核对。
- 「官方未给出明确值」= 我把相关官方页面都查过，确实没有数字或明确说法，本文不编造。

---

## 0. 被测模组的真实元数据（填表输入）

| 字段 | 值 | 来源 |
|---|---|---|
| modid | `displaywire` | 仓库 `displaywire/gradle.properties` |
| 显示名 | `Create: Display by Wire` | 同上 |
| 版本 | `0.1.0` | 同上 |
| license | `All Rights Reserved` | 同上 + `displaywire/src/main/templates/META-INF/neoforge.mods.toml` |
| Minecraft | `1.21.1` | 同上 |
| NeoForge | `21.1.244`（`loader_version_range=[4,)`） | 同上 |
| Java | 21 | 仓库 `displaywire/docs/HANDOFF.md` |
| required 依赖 | `create` 6.0.10（`mods.toml` 里 `type="required"`, `[6.0.10,)`） | `neoforge.mods.toml` |
| optional 依赖 | `sable` 1.2.2（`type="optional"`） | 同上 |
| 内容规模 | 无方块；3 个物品：`data_cable` / `cable_cutter` / `display_wrench` | `displaywire/docs/HANDOFF.md` |

填表时注意：**两个平台都没有「Java 版本」字段**，Java 21 只能写进描述正文（并在 `mods.toml` 的 loader 约束里生效）。⚠️ 推断（无官方「Java 字段」说明，属表单结构观察）。

---

## 1. 项目图标（logo）

### 1.1 Modrinth

| 项 | 结论 | 依据 |
|---|---|---|
| 文件大小上限 | **≤ 256 KiB** | ✅ https://docs.modrinth.com/api/operations/changeprojecticon/ （原文：`The new icon may be up to 256KiB in size.`） |
| 允许格式 | `png` `jpg` `jpeg` `bmp` `gif` `webp` `svg` `svgz` `rgb`（查询参数 `ext` 的允许值） | ✅ 同上 |
| 上传方式 | 图标是**独立接口**，与建项目表单分开：`PATCH /project/{id\|slug}/icon?ext=...`，body 传二进制 | ✅ 同上 |
| 像素尺寸 | **官方未给出明确像素值**（该接口文档只约束 256 KiB 与格式） | ✅ 文档本身 |
| 内容限制 | 图标不得为生成式 AI 产出；不得侵权 | ✅ https://modrinth.com/legal/rules 第 6.2 条（页面为前端渲染，文本源：https://github.com/modrinth/code/blob/main/apps/frontend/src/pages/legal/rules.vue ） |

- ✅ 建项目接口 `POST /project` 的请求体里没有 icon 字段，图标必须随后单独上传：https://docs.modrinth.com/api/operations/createproject/
- ⚠️ 推断：尺寸方面社区一般给 512×512 或 1024×1024 正方形 PNG（平台会自行处理缩放）。官方无像素要求，**不要**把这条当审核规则引用。

**给 displaywire 的填法**：1024×1024 PNG、正方形、< 256 KiB、非 AI 生成、画面能看出「线缆连到显示器」的概念。

### 1.2 CurseForge

| 项 | 结论 | 依据 |
|---|---|---|
| 像素尺寸 | **必须 400×400 像素** | ✅ https://support.curseforge.com/en/support/solutions/articles/9000197279-moderation-policies （Project Avatar 行原文：`All avatars need to be 400x400 pixels.`） |
| 格式 | 官方未给允许格式清单；但明确说 **webp 当前有已知 bug，避免使用** | ✅ 同上（`There is a known bug currently with webp formats, avoid using those`） |
| 内容限制 | 不能是纯色、不能是简单渐变；不能 NSFW；不能用他人素材；不能用有版权素材 | ✅ 同上，以及 https://blog.curseforge.com/how-to-pass-moderation-review-on-curseforge-2/ |
| 文件大小上限 | **官方未给出明确值** | ✅ 上述页面均未出现体积上限 |
| 表单字段名 | `Logo Image` ——「A unique icon to identify your project by」 | ✅ https://support.curseforge.com/en/support/solutions/articles/9000197241-creating-and-submitting-a-project |

**给 displaywire 的填法**：400×400 PNG（避开 webp）、非纯色/非渐变、自制素材。

---

## 2. license 字段

### 2.1 Modrinth

- ✅ 字段名为 `license_id`，「The SPDX license ID of a project」；另有可选 `license_url`：https://docs.modrinth.com/api/operations/createproject/
- ✅ 许可证清单由官方接口给出，当前共 **747** 项 SPDX 条目：https://api.modrinth.com/v2/tag/license
- ✅ **`All Rights Reserved` 在 Modrinth 是可选的**，标识符为 `LicenseRef-All-Rights-Reserved`，标题 `All Rights Reserved`，正文 `All rights reserved unless explicitly stated.`：
  https://api.modrinth.com/v2/tag/license/LicenseRef-All-Rights-Reserved
  （注意：它**不在** `/v2/tag/license` 那 747 项 SPDX 列表里，是平台自有的 ref 型许可，因此按 SPDX 列表搜不到它是正常的。）
- ✅ 服务端代码里 ARR 就是默认值：`pub const DEFAULT_LICENSE_ID: &str = "LicenseRef-All-Rights-Reserved";`
  https://github.com/modrinth/code/blob/main/apps/labrinth/src/models/v3/projects.rs
- ✅ ARR 带来的分发限制（官方规则层面）：上传者必须拥有或有许可才能存储/分享/分发内容；**不得未经原作者明确许可直接转载**；「license-abiding fork」除外 —— 而 ARR 项目本身不具备可 fork 的许可：https://modrinth.com/legal/rules 第 4 条（同上 rules.vue 源）
- ⚠️ 推断：选 ARR 后在 Modrinth 上**只能由你自己发布**，别人 fork/搬运需要在描述里被你明确授权；Modrinth 不会替你解释许可。

**给 displaywire 的填法**：`license_id = LicenseRef-All-Rights-Reserved`；`license_url` 留空或填仓库 LICENSE 说明页。

### 2.2 CurseForge

- ✅ 字段名 `Project License`，「a drop down field that contains most of the common licenses in use in modding games」，下拉列表底部另有 **Custom License**（可自定义任意文本）：https://support.curseforge.com/en/support/solutions/articles/9000197241-creating-and-submitting-a-project
- ✅ 官方把 ARR 当作平台上既有的许可状态，并说明**未指定许可时默认就是 ARR**、ARR 内容做 fork 需要明确许可：
  「Licenses like All Rights Reserved (ARR) require explicit permission. If no license is specified, it defaults to ARR.」
  https://blog.curseforge.com/how-to-pass-moderation-review-on-curseforge-2/
  同口径亦见 https://support.curseforge.com/en/support/solutions/articles/9000197279-moderation-policies （Content Copyright / fork 条款）
- ⚠️ 推断：下拉里是否逐条列出名为 `All Rights Reserved` 的选项，官方帮助中心**未逐条公开**；但既然平台把 ARR 当作默认状态、且提供 Custom License 兜底，选择「ARR 或 Custom License 填 All Rights Reserved」都能得到同样效果。填表时按 UI 可见项选，选不到就用 Custom License 填 `All Rights Reserved`。
- ✅ ARR 对第三方分发的影响（官方口径）：CurseForge 在审核第三方 API key 申请时会评估「How it takes Authors' consent when it comes to third party distribution of their creations」，即作者的授权是第三方分发的前提：https://support.curseforge.com/en/support/solutions/articles/9000208346-about-the-curseforge-api-and-how-to-apply-for-a-key
- ✅ 另一条官方硬限制：**不允许外链下载**（`External download links for files are not allowed`），即不能拿 CurseForge 当个跳转页：https://support.curseforge.com/en/support/solutions/articles/9000197279-moderation-policies

**给 displaywire 的填法**：`Project License = All Rights Reserved`（若下拉无此项则 Custom License，正文写 `All Rights Reserved`）。

---

## 3. 依赖声明怎么写

### 3.1 Modrinth：依赖挂在「版本」上，不在项目上

- ✅ 依赖字段在**版本**对象里（`POST /version` 的 `dependencies` 数组），每条包含 `project_id` / `version_id` / `file_name` 之一 + `dependency_type`；`dependency_type` 允许值：`required` `optional` `incompatible` `embedded`：
  https://docs.modrinth.com/api/operations/createversion/
- ✅ 官方规则要求「所有依赖都必须写进每个版本的 Dependencies 区」：https://modrinth.com/legal/rules 第 5 条（同上 rules.vue 源）
- ✅ 游戏版本与加载器也是**版本级**字段：`game_versions`（数组，至少 1 项）、`loaders`（数组，至少 1 项）；服务端校验见 https://github.com/modrinth/code/blob/main/apps/labrinth/src/routes/v2/version_creation.rs （`length(min = 1)` 约束）
- ✅ 加载器取值 `neoforge` 在官方列表里：https://api.modrinth.com/v2/tag/loader
- ✅ 游戏版本 `1.21.1` 在官方列表里（release，2024-08-08）：https://api.modrinth.com/v2/tag/game_version
- ✅ Gradle 侧的等价写法（官方 Minotaur 插件 DSL）：`required.project "..."` / `optional.version "..."`，scope 可取 `required`/`optional`/`incompatible`/`embedded`：https://github.com/modrinth/minotaur
- ✅ 一个项目可以同时挂多加载器版本的官方建议（不要为一个模组建多个项目）：https://support.modrinth.com/en/articles/8824810-multiple-loaders-on-one-project

**给 displaywire 的填法（Modrinth 版本页 Dependencies 区）**

| 依赖 | Modrinth 填法 |
|---|---|
| Create | `create` → **required**（project 级；本仓实测依赖 `create` 6.0.10） |
| Sable | `sable` → **optional**（本仓 `optional` 依赖 1.2.2） |
| NeoForge | 不作为依赖项填，它是 `loaders = ["neoforge"]` |
| Minecraft | 不作为依赖项填，它是 `game_versions = ["1.21.1"]` |

（NeoForge / Minecraft 不写进 Dependencies 是 ⚠️ 推断：官方文档把加载器与游戏版本作为独立字段，未把它们列为 dependency_type 的示例对象。）

### 3.2 CurseForge：项目级「Relations」+ 文件级「版本/加载器标签」

- ✅ 项目/文件级 `Related Projects`：可挂 required project / recommended(optional) project / incompatible project；**Required Dependency 会被客户端自动下载**：https://support.curseforge.com/en/support/solutions/articles/9000197241-creating-and-submitting-a-project
- ✅ 关系类型共 5 种（官方上传 API 的枚举，最权威）：`embeddedLibrary` `incompatible` `optionalDependency` `requiredDependency` `tool`：
  https://support.curseforge.com/support/solutions/articles/9000197321
- ✅ 项目级还有 `Project / File Relations`（Default Relations），一次设置自动作用于该项目所有文件；文件级仍可单独设：https://support.curseforge.com/en/support/solutions/articles/9000197242-file-project-types-and-additional-fields
- ✅ 文件级字段：`Supported Version`（游戏版本，可多选）+ `Supported Modloader Versions`（加载器标签，Minecraft 专用）：同上
- ⚠️ **NeoForge 标签**：官方那篇文件标签文章的正文只举了 Forge / Fabric（2022–2026 年间多次更新仍未逐一列 NeoForge）；文件编辑页的「Supported Modloader Versions」实际是包含 NeoForge 的。这条属**社区经验/需人工核对**，不能当官方明文引用。

**给 displaywire 的填法（CurseForge）**

| 位置 | 填法 |
|---|---|
| 项目 Relations（或文件 Relations） | Create → `RequiredDependency`；Sable → `OptionalDependency` |
| 文件 Supported Version | Minecraft 1.21.1 |
| 文件 Supported Modloader Versions | **NeoForge**（需在 UI 里确认该项存在） |
| 版本号 | `loader_version_range=[4,)` 只在 `mods.toml` 生效，平台表单没有对应字段 |

---

## 4. 必填项目字段

### 4.1 Modrinth —— `POST /project`（文档 + 服务端源码双重口径）

文档明确标 `required` 的只有 `project_type`（以及整个 multipart 的 `data` 段）：https://docs.modrinth.com/api/operations/createproject/

服务端代码里没有默认值的字段实际上也必须传（否则反序列化失败），字段与长度限制如下：
https://github.com/modrinth/code/blob/main/apps/labrinth/src/routes/v2/project_creation.rs

| 字段 | 要求 | 限制 |
|---|---|---|
| `project_type` | 必填 | `mod` `modpack` `resourcepack` `shader` `plugin` `datapack` `minecraft_java_server`（实时值：https://api.modrinth.com/v2/tag/project_type ；文档示例页只列了 4 项，以实时接口为准） |
| `title` | 必填 | 3–64 字符，且过 `validate_name` |
| `slug` | 必填 | 3–64 字符，URL-safe 正则 |
| `description`（摘要） | 必填 | **≤ 255 字符** |
| `body`（正文） | 必填 | **≤ 65536 字符**，注释写明 *in markdown* |
| `categories` | 必填（数组） | **最多 3 个** featured 分类 |
| `additional_categories` | 可选（默认空） | 最多 256 项 |
| `license_id` | 必填 | 见 §2 |
| `client_side` / `server_side` | 必填 | `required` `optional` `unsupported`（文档标注为已弃用，改用 `environment`） |
| `is_draft` | 代码注释：**Must be true** —— 建项目一律先建草稿，再单独提交审核 | — |
| `issues_url` / `source_url` / `wiki_url` / `discord_url` / `license_url` | 可选 | 每条 ≤ 2048 字符且需合法 URL |
| `initial_versions` | 可选 | 最多 32 个初始版本 |

- ✅ mod 类分类 slug（实时）：`adventure` `cursed` `decoration` `economy` `equipment` `food` `game-mechanics` `library` `magic` `management` `minigame` `mobs` `optimization` `social` `storage` `technology` `transportation` `utility` `worldgen`：https://api.modrinth.com/v2/tag/category
- ✅ 版本级必填（`POST /version`）：`version_number`（1–32 字符、URL-safe relaxed）、`name`（≤256）、`changelog`（≤65536）、`game_versions`（≥1）、`loaders`（≥1）、至少 1 个文件（草稿状态例外）：
  https://docs.modrinth.com/api/operations/createversion/ + https://github.com/modrinth/code/blob/main/apps/labrinth/src/routes/v2/version_creation.rs
- ✅ 可上传的 文件类型：`.mrpack` `.jar` `.zip` `.litemod`：同上 createversion 文档
- ✅ 元数据准确性是审核项：license / environment / tags / content disclosures 必须填对且与别处一致；标题只能是项目名、摘要不要带格式也不要重复标题：https://modrinth.com/legal/rules 第 5 条

**给 displaywire 的填法**

| 字段 | 值 |
|---|---|
| project_type | `mod` |
| title | `Create: Display by Wire` |
| slug | `displaywire`（3–64 且 URL-safe，合规） |
| description（≤255） | 例：`Wire-based replacement for Create's Display Link: connect a data source block straight to a Display Target, no extra blocks needed.` |
| categories（≤3） | `technology` + `utility`（备选 `decoration`）——分类选择属 ⚠️ 建议，非官方指定 |
| client_side / server_side | 本模组含客户端渲染（`ClientCableRenderer`）→ client `required`；服务端逻辑存在 → server `required`（⚠️ 按代码判断，请自行确认） |
| environment | 与上同 |
| license_id | `LicenseRef-All-Rights-Reserved` |

### 4.2 CurseForge —— 建项目页逐步字段

✅ 官方逐步说明：https://support.curseforge.com/en/support/solutions/articles/9000197241-creating-and-submitting-a-project

| 表单步骤 | 字段 | 要求 |
|---|---|---|
| Getting Started | `Name` | 项目名，需唯一；重名会被拒 |
| | `Summary` | 列表页短描述（policy：最好 1 句，不要抄描述原文） |
| | `Description` | 长描述，**必须英文**、语法正确、说清加了什么 |
| | `Project License` | 下拉，见 §2 |
| | `Class` | 根分类（决定支持的文件类型） |
| | `Main category` | 主分类 |
| | `Additional categories` | **最多 4 个** |
| | `Logo Image` | 见 §1.2 |
| Description | 长描述编辑 | 见 §5 |
| License | 许可确认 | 见 §2 |
| Images | 预览图 | **仅材质包 / Sims 项目强制**，模组不强制 |
| Files | 上传文件 | 至少 1 个 **Release** 文件项目才会同步到 CurseForge App；文件 < 2GB；多数游戏要 zip（Minecraft 模组为 JAR） |

- ✅ 「至少一个 Release 文件」硬性：https://support.curseforge.com/en/support/solutions/articles/9000197242-file-project-types-and-additional-fields
- ✅ 文件大小上限 2GB + 上传后状态变为 `Under Review`：https://support.curseforge.com/en/support/solutions/articles/9000197241-creating-and-submitting-a-project
- ✅ 允许的 Minecraft 文件格式（官方审核口径）：`Mods/Bukkit plugins: Must be JAR files.`：https://blog.curseforge.com/how-to-pass-moderation-review-on-curseforge-2/
- ✅ 名称不得夹带元数据（加载器、版本号、游戏名）：同上 + Moderation Policies
- ✅ `Project Types` 在 CurseForge 是另一套含义（`Experimental` / `Abandoned` 等状态），不是 Modrinth 的 project_type：https://support.curseforge.com/en/support/solutions/articles/9000197242-file-project-types-and-additional-fields
- ⚠️ 推断：该建项目文章写于 2024-09，现行创建页可能多了若干字段（例如更细的 project type / 支持游戏版本勾选），以 UI 实见为准；但上表字段是官方文档承诺存在的核心集合。

**给 displaywire 的填法**

| 字段 | 值 |
|---|---|
| Name | `Create: Display by Wire` |
| Summary | 一句话卖点（英文，不重复标题） |
| Description | 英文正文，见 §5 结构建议 |
| Project License | `All Rights Reserved`（或 Custom License 填同名文本） |
| Class | `Mods` |
| Main category | `Technology`（若存在 Create 相关子类则优先）——⚠️ 建议值 |
| Additional categories | 最多 4 个，如 `Storage` / `Utility`——⚠️ 建议值 |
| Logo Image | 400×400 PNG |
| 文件 | `displaywire-0.1.0.jar`，Release 类型，Supported Version 1.21.1，Modloader NeoForge |

---

## 5. 描述正文长度 / Markdown 支持

### 5.1 Modrinth

- ✅ 正文 `body` **≤ 65536 字符**；摘要 `description` **≤ 255 字符**：https://github.com/modrinth/code/blob/main/apps/labrinth/src/routes/v2/project_creation.rs
- ✅ **支持 Markdown**，且是 **GitHub Flavored Markdown**：「Modrinth's text fields, including project bodies and version changelogs, use GitHub Flavored Markdown.」：
  https://support.modrinth.com/en/articles/8801962-advanced-markdown-formatting
- ✅ 同一篇官方文章还给出可用的 HTML 子集（`kbd`、YouTube/Discord 的 `iframe`、`input`、`map`、`picture`、`source`；可用样式 `float` / `image-rendering: pixelated` / `text-align`），并建议除无 Markdown 等价物外不要用 HTML
- ✅ **图片必须写 alt 文本，否则项目可能被拒**：同上（原文：`Your project may be rejected if you don't add alt text!`）
- ✅ 标题不得当正文用、不得整句放在标题里：同上，以及 rules 第 2.2 条
- ✅ 描述必须有纯文本可读版本、必须有英文（除非该内容只面向某语言）：https://modrinth.com/legal/rules 第 2.2 条

### 5.2 CurseForge

- ✅ 长度上限：**官方未给出明确值**。官方只有软性要求：「Avoid overly lengthy descriptions, walls of text, and excessive capitalization.」https://blog.curseforge.com/how-to-pass-moderation-review-on-curseforge-2/
- ✅ 描述是**最容易被打回**的部分（官方原文：`This section is by far the most common reason for requesting changes during moderation.`）：同上
- ⚠️ Markdown：CurseForge 描述字段的官方文档**没有声明支持 Markdown**；能确认支持多格式的只有 **changelog**（上传 API 的 `changelogType`：`text` / `html` / `markdown`）：
  https://support.curseforge.com/support/solutions/articles/9000197321
  推断：项目描述用手工排版 / 富文本编辑器，Markdown 语法不保证被渲染；若必须 Markdown 排版，可在描述里放 GitHub README 链接（但注意外链下载禁止、外链内容必须相关）。
- ✅ 描述硬性内容要求（官方 policy）：必须说明改了什么/加了什么；fork 必须说明与原作差异且**不得复制原作描述**；不得只写「changes the core game」这种空话；名字必须英文，描述/摘要可以多语言但英文必须在最前：https://support.curseforge.com/en/support/solutions/articles/9000197279-moderation-policies

**给 displaywire 的描述结构建议（两平台通用版本）**

1. 一句话：这是什么（取代 Create 的 Display Link，用线缆直连数据源与 Display Target）。
2. 怎么用：`data_cable` 建连 → `cable_cutter` 断开 → `display_wrench` 打开配置面板（贴图见 gallery）。
3. 前置条件：Create 6.0.10+（required）、Sable 1.2.2（optional，装了才有装配 remap 兼容）、Minecraft 1.21.1、NeoForge 21.1.244+、**Java 21**。
4. 已知限制 / 不做方块（玩家最常问）。
5. 图片：每张都写 alt 文本（Modrinth 硬要求）。

---

## 6. 首次发布的审核 / 扫描流程与耗时

### 6.1 Modrinth

- ✅ 建项目 = 草稿（`is_draft` 必须为 true），**审核是独立一步**（代码注释：`Projects are created as drafts and submitted for review separately.`）：
  https://github.com/modrinth/code/blob/main/apps/labrinth/src/routes/v2/project_creation.rs
- ✅ 项目状态枚举含 `processing` / `withheld` / `approved` / `rejected` / `scheduled` 等；`requested_status` 里 `approved` 即「Public」可见性：https://docs.modrinth.com/api/operations/createproject/
- ✅ **有自研 malware 扫描**，命中会转人工技术审核：
  「We use an in-house malware scanning tool that may have detected suspicious traces in your code, which means it needs to have its code manually reviewed by our technical moderator. This may extend your project's review time significantly」
  https://support.modrinth.com/en/articles/8793355-project-review-times
- ✅ 官方目标耗时：**24–48 小时**；但「with fluctuations averaging two to four weeks, sometimes longer」；modpack 单独 72–96 小时；不显示队列位置，不存在「掉出队列」：
  https://support.modrinth.com/en/articles/8793355-project-review-times
- ✅ 首次提交会因内容规则被退回（描述缺英文、缺 alt 文本、依赖没填全等）：https://modrinth.com/legal/rules
- ✅ 上传文件本身不做「人工预审」，是提交项目评审时才查：同上 review-times 文章口径。

### 6.2 CurseForge

- ✅ 流程 = 自动化检查 + 人工审核；文件上传后进入 `Under Review`：
  https://support.curseforge.com/en/support/solutions/articles/9000197279-moderation-policies （`all go through a series of processors, automated checks, and manual reviewing`）
  https://support.curseforge.com/en/support/solutions/articles/9000197241-creating-and-submitting-a-project
- ✅ 规模与产能（官方博客 2025-02-09）：审核团队每周处理约 **2000 个新项目**（不含已有项目的更新），同时用人工与自动化流程：
  https://blog.curseforge.com/how-to-pass-moderation-review-on-curseforge-2/
- **审核时长：官方未给出明确值。** 官方只给出规模数字，没有任何 SLA/小时数。
  ⚠️ 推断（无官方数字，仅社区普遍观察）：多数新项目在 1–3 天内出结果；被打回会要求改动而不是直接拒绝。这条**不要**当官方承诺用。
- ✅ 官方明确禁止的行为：被拒后**删项目重传**（`DO NOT delete your project or file and try to upload it all again`），会拖慢流程：https://support.curseforge.com/en/support/solutions/articles/9000197279-moderation-policies
- ✅ 若要人工介入只能开工单（支持门户回执写 48–72 小时，那是工单响应时间，不是审核时长）：https://support.curseforge.com/support/solutions/articles/9000197321

---

## 7. 上传方式差异（网页 / API / CLI / GitHub Actions）

### 7.1 Modrinth

| 方式 | 支持情况 | 依据 |
|---|---|---|
| 网页上传 | ✅ | https://modrinth.com/dashboard （官方站点） |
| HTTP API | ✅ v2：`POST /project`（建项目）、`POST /version`（发版本，multipart）、`PATCH /project/{id}/icon`（换图标） | https://docs.modrinth.com/api/operations/createproject/ 、/createversion/ 、/changeprojecticon/ |
| Token 权限 | `PROJECT_CREATE`（建项目）、`VERSION_CREATE`（发版本）、`PROJECT_WRITE`（改图标/同步正文） | 同上各接口的 Authorizations 段 |
| 官方 Gradle 插件 | ✅ **Minotaur**（`com.modrinth.minotaur`）：`modrinth` 任务上传版本，`modrinthSyncBody` 同步 `README.md` 到项目正文；token 走 `MODRINTH_TOKEN` 环境变量 | https://github.com/modrinth/minotaur 、https://docs.modrinth.com/contributing/minotaur/ |
| GitHub Actions | ✅ 能跑，但**没有官方专用 Action**：官方做法是在 workflow 里跑 Minotaur（secret 传 `MODRINTH_TOKEN`）。官方 README 明确提到第三方 `mc-publish`，并声明「Modrinth does not give support for `mc-publish` where we do for Minotaur」 | https://github.com/modrinth/minotaur |
| CLI | ⚠️ 无官方 CLI；等价手段是 `curl` 调 API 或 Minotaur Gradle 任务 | — |

### 7.2 CurseForge

| 方式 | 支持情况 | 依据 |
|---|---|---|
| 网页上传 | ✅ 唯一能**建项目**的入口：https://authors.curseforge.com/#/projects/create/choose-game | https://support.curseforge.com/en/support/solutions/articles/9000197241-creating-and-submitting-a-project |
| 作者上传 API | ✅ `POST /api/projects/{projectId}/upload-file`（multipart：`metadata` + `file`），鉴权头 `X-Api-Token`，token 在站点 API Tokens 页自助生成；另有 `/update-file` 改文件 | https://support.curseforge.com/support/solutions/articles/9000197321 |
| 该 API 能做什么 | 只能传/改**文件**（changelog、releaseType、gameVersions、relations）；**官方文档没有「通过 API 建项目」的端点** → ⚠️ 推断：建项目仍必须走网页 | 同上 |
| 第三方开发者 API key | 另一套：需提交申请并由 Overwolf 人工审核（评估对作者收益/CDN/作者授权的影响），通过后发 key | https://support.curseforge.com/en/support/solutions/articles/9000208346-about-the-curseforge-api-and-how-to-apply-for-a-key |
| 官方 Gradle 插件 | ⚠️ **没有官方 Gradle 插件**（`github.com/CurseForge/CurseForgeGradle` 返回 404）。社区常用 `Darkhax/CurseForgeGradle` | https://api.github.com/repos/CurseForge/CurseForgeGradle （404）+ https://github.com/Darkhax/CurseForgeGradle |
| GitHub Actions | ⚠️ **无官方 Action**；实践是用第三方 `mc-publish`（一个 Action 同时发 Modrinth + CurseForge）或直接 `curl` 调上传 API | https://github.com/Kir-Antipov/mc-publish （第三方，minotaur README 提及但不提供支持） |
| CLI | ⚠️ 无官方 CLI；等价手段 curl + X-Api-Token | — |

**结论（对 CI 的含义）**：Modrinth 可以**全自动**（建项目 + 发版本 + 同步正文都能 API 化，Minotaur 一条命令搞定）；CurseForge **首次建项目必须人工**，之后每次发版可以 API 化（token 存 secret，`curl` 或 mc-publish）。⚠️ 其中「CurseForge 无建项目 API」是从官方文档端点清单反推的。

---

## 8. 双平台一次性填表清单（可直接抄）

| 字段 | Modrinth | CurseForge |
|---|---|---|
| 项目类型 | `project_type = mod` | `Class = Mods` |
| 名称 | `Create: Display by Wire` | `Create: Display by Wire` |
| slug | `displaywire` | 由站点生成（`create-display-by-wire` 之类） |
| 摘要 | 一句话，≤255 字符 | 一句话（policy 要求尽量 1 句） |
| 正文 | 英文优先，GFM Markdown，≤65536 字符，图片带 alt | 英文优先，长度官方无明确值，重点说清「是什么/怎么用/前置」 |
| license | `LicenseRef-All-Rights-Reserved` | `All Rights Reserved`（或 Custom License 同名） |
| 图标 | ≤256 KiB，png/jpg/webp/svg 等；非 AI 生成 | **400×400**，PNG（避开 webp），非纯色 |
| 分类 | ≤3 个：`technology` + `utility`（⚠️ 建议） | Main `Technology`，Additional ≤4（⚠️ 建议） |
| 游戏版本 | 版本级 `game_versions = ["1.21.1"]` | 文件级 Supported Version = 1.21.1 |
| 加载器 | 版本级 `loaders = ["neoforge"]` | 文件级 Supported Modloader = NeoForge（⚠️ UI 核对） |
| required 依赖 | 版本 Dependencies：`create` = required | Relations：Create = `RequiredDependency` |
| optional 依赖 | 版本 Dependencies：`sable` = optional | Relations：Sable = `OptionalDependency` |
| 文件 | `displaywire-0.1.0.jar`（.jar 允许） | `displaywire-0.1.0.jar`，**Release** 类型（必须至少一个 Release） |
| 版本号 | `version_number = 0.1.0`，version_type = `release` | Release Type = Release |
| Java 21 | 写进正文 | 写进描述 |
| 环境 | client/server = required（⚠️ 按代码确认） | — （无对应字段） |

---

## 9. 「官方明写」vs「推断」一览（发布前逐条自查）

**必须按官方要求做（有明文）**

1. CurseForge 图标 400×400、非纯色、避开 webp。
2. Modrinth 图标 ≤256 KiB；不得用 AI 生成图。
3. Modrinth 正文 ≤65536 字符、摘要 ≤255、标题 3–64、分类 ≤3。
4. Modrinth 描述必须有英文 + 纯文本可读 + 图片有 alt。
5. Modrinth 每个版本的依赖必须写进 Dependencies 区。
6. CurseForge 至少一个 Release 文件，文件 <2GB，Minecraft 模组用 JAR。
7. CurseForge 名字/描述必须英文，名字不夹带版本号与加载器。
8. 两个平台都不允许外链下载（CurseForge 明文）。
9. 被拒后不要删了重传。

**属于推断 / 需人工核对（不可当规则引用）**

1. Modrinth 图标的像素尺寸要求（官方只约束 256 KiB 与格式）。
2. CurseForge 图标的文件体积上限。
3. CurseForge 描述的字数上限与 Markdown 支持。
4. CurseForge 的 NeoForge 加载器标签（官方文章只举 Forge/Fabric）。
5. CurseForge 审核时长（官方只有「每周约 2000 个新项目」，无 SLA）。
6. CurseForge 没有建项目 API（由端点清单反推）。
7. 分类建议值（technology/utility、Technology/Storage）。
8. 「Java 21 只能写进描述」（两个平台都没有 Java 字段）。

---

## 10. 来源清单（按平台归类）

**Modrinth（官方）**

- API 概览：https://docs.modrinth.com/api/
- 建项目：https://docs.modrinth.com/api/operations/createproject/
- 建版本：https://docs.modrinth.com/api/operations/createversion/
- 换图标：https://docs.modrinth.com/api/operations/changeprojecticon/
- 许可证列表：https://api.modrinth.com/v2/tag/license
- ARR 许可证文本：https://api.modrinth.com/v2/tag/license/LicenseRef-All-Rights-Reserved
- 加载器列表：https://api.modrinth.com/v2/tag/loader
- 项目类型：https://api.modrinth.com/v2/tag/project_type
- 分类：https://api.modrinth.com/v2/tag/category
- 游戏版本：https://api.modrinth.com/v2/tag/game_version
- 内容规则：https://modrinth.com/legal/rules （文本源：https://github.com/modrinth/code/blob/main/apps/frontend/src/pages/legal/rules.vue ）
- 审核时长与 malware 扫描：https://support.modrinth.com/en/articles/8793355-project-review-times
- Markdown 支持：https://support.modrinth.com/en/articles/8801962-advanced-markdown-formatting
- 多加载器单项目：https://support.modrinth.com/en/articles/8824810-multiple-loaders-on-one-project
- Minotaur（官方 Gradle 插件）：https://github.com/modrinth/minotaur 、https://docs.modrinth.com/contributing/minotaur/
- 服务端源码（字段限制/默认值）：https://github.com/modrinth/code/blob/main/apps/labrinth/src/routes/v2/project_creation.rs 、.../version_creation.rs 、.../models/v3/projects.rs

**CurseForge（官方）**

- 创建并提交项目：https://support.curseforge.com/en/support/solutions/articles/9000197241-creating-and-submitting-a-project
- 文件类型与附加字段（Relations / Modloader 标签）：https://support.curseforge.com/en/support/solutions/articles/9000197242-file-project-types-and-additional-fields
- 审核政策（图标 400×400 在此）：https://support.curseforge.com/en/support/solutions/articles/9000197279-moderation-policies
- 如何通过审核（官方博客，ARR 默认）：https://blog.curseforge.com/how-to-pass-moderation-review-on-curseforge-2/
- 项目页排版指南：https://blog.curseforge.com/how-to-create-the-best-project-page/
- 上传 API（X-Api-Token / relations 枚举）：https://support.curseforge.com/support/solutions/articles/9000197321
- API key 申请与第三方分发同意：https://support.curseforge.com/en/support/solutions/articles/9000208346-about-the-curseforge-api-and-how-to-apply-for-a-key
- 特殊项目/文件状态：https://support.curseforge.com/en/support/solutions/articles/9000198954-special-project-and-file-indicators

**仓库内来源**

- `displaywire/gradle.properties`（modid / 名称 / 版本 / MC / NeoForge / 依赖版本 / license）
- `displaywire/src/main/templates/META-INF/neoforge.mods.toml`（依赖 type、ordering、side）
- `displaywire/docs/HANDOFF.md`（Java 21、3 个物品、无方块）
