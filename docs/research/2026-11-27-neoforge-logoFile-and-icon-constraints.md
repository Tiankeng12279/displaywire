# NeoForge `logoFile` 与图标约束调研（NeoForge 21.1 / Modrinth / CurseForge / Create 许可）

> 调研日期：2026-11-27
> 目标：本仓模组 `displaywire` / `Create: Display by Wire` 0.1.0（Minecraft 1.21.1 / NeoForge 21.1.244 / Java 21）
> 用途：回答「图标画几张、画多大、`logoFile` 怎么写、能不能走纯 Create 视觉语言」这四个决策问题。

**标注约定（全文遵守）**

- **✅ 官方明写**：官方文档、官方帮助中心、平台自有 API 文档、平台/加载器服务端源码（first-party source，含本机 Maven 缓存里的官方构件）里写明的硬性事实。后面紧跟来源 URL 或本机文件路径。
- **⚠️ 推断**：官方没有明说、由源码行为或实测反推出来的内容。**不能当成硬性规则**，落地前需人工核对。
- 「官方未给出明确值」= 相关官方页面/源码都查过，确实没有数字或明确说法，本文不编造。
- 一手来源优先级：运行时行为（源码）> 官方文档文本 > 官方帮助中心文章。

---

## 0. 输入：本模组现状 + 本次核对用的官方构件

| 项 | 值 | 来源 |
|---|---|---|
| modid | `displaywire` | `displaywire/gradle.properties` |
| 显示名 | `Create: Display by Wire` | 同上 |
| Minecraft / NeoForge | `1.21.1` / `21.1.244` | 同上 |
| FancyModLoader（FML）版本 | **4.0.43**（NeoForge 21.1.244 的编译期依赖） | `_deps/m2/net/neoforged/neoforge/21.1.244/neoforge-21.1.244.pom` 中 `net.neoforged.fancymodloader:loader:4.0.43` |
| `mods.toml` 模板 | `displaywire/src/main/templates/META-INF/neoforge.mods.toml`，由 Gradle 任务 `generateModMetadata` 用 `expand` 展开 `${...}` | `displaywire/build.gradle`（`generateModMetadata` 块） |
| 当前 `[[mods]]` 块内容 | `modId` / `version` / `displayName` / `authors` / `description` —— **没有 `logoFile`** | 上述模板第 5–12 行 |
| 当前资源目录 | `assets/displaywire/{lang, models/item, textures/item}`，无任何 logo/icon 资源 | `find displaywire/src/main/resources -type f` |
| 本机官方源码 A | `_deps/m2/net/neoforged/fancymodloader/loader/4.0.43/loader-4.0.43.jar`（无 sources；用 `javap -p` 核对字段） | 本机 |
| 本机官方源码 B | `_deps/m2/net/neoforged/neoforge/21.1.244/neoforge-21.1.244-sources.jar`（NeoForge 客户端 GUI 源码） | 本机 |

**核对手段（可复现）**

```bash
# FML 4.0.43 的 ModInfo 里确实有 logoFile / logoBlur（字节码级）
javap -p net/neoforged/fml/loading/moddiscovery/ModInfo.class | grep -i logo
#  → private final java.util.Optional<java.lang.String> logoFile;
#  → private final boolean logoBlur;
#  → public java.util.Optional<java.lang.String> getLogoFile();
#  → public boolean getLogoBlur();

# NeoForge 21.1.244 源码里 logoFile 的读取与渲染
unzip -p neoforge-21.1.244-sources.jar net/neoforged/neoforge/client/gui/ModListScreen.java | grep -n logo
```

---

## 1. NeoForge 21.1（MC 1.21.1）的 `logoFile`

### 1.1 字段属于哪里、拼写是什么

- ✅ **它属于 `[[mods]]` 块内（Mod-Specific Properties），字段名精确拼写为 `logoFile`**（驼峰，全大写 Files 的 F 大写）。官方文档 `modfiles.md` 的「### Mod-Specific Properties」小节的表格里列出 `logoFile`：
  https://docs.neoforged.net/docs/gettingstarted/modfiles/
  该表格在 NeoForge 21.1 时期的文本（以及今天 main 分支的文本）都一致，源码位置：
  https://github.com/neoforged/Documentation/blob/7c42d8f3853a499bd6cbbd9485696fb69b82ba4b/docs/gettingstarted/modfiles.md
- ✅ **解析代码在这个位置**：`ModInfo` 构造器用 `config.getConfigElement("logoFile")` 读 —— `config` 就是当前 `[[mods]]` 条目的配置对象：
  https://github.com/neoforged/FancyModLoader/blob/4.0/loader/src/main/java/net/neoforged/fml/loading/moddiscovery/ModInfo.java （第 86–91 行）
- ✅ **源码允许「文件级回退」**：`[[mods]]` 里没写时，会退回读 TOML 顶层的 `logoFile`（`ownFile.flatMap(mf -> mf.getConfigElement("logoFile"))`）。官方文档只写了 `[[mods]]` 一种写法 —— 所以按文档写进 `[[mods]]` 是唯一被文档背书的形式；顶层回退属于「源码支持但文档未载」。
- ⚠️ 大小写：`logofile` / `logo_file` 都不会被识别（`getConfigElement` 按字面 key 匹配，无别名映射）。这条是从该 API 语义推断，不是官方明文警告。

### 1.2 配套字段 `logoBlur` 与默认值

- ✅ 配套字段名为 **`logoBlur`**（boolean），**默认值 `true`**。文档原文：`Whether to use GL_LINEAR* (true) or GL_NEAREST* (false) to render the logoFile`，默认列写 `true`。来源同 §1.1 的 modfiles.md 表格。
- ✅ 源码同默认：`config.<Boolean>getConfigElement("logoBlur").orElseGet(... orElse(true))` —— 见 `ModInfo.java` 第 89–91 行。
- ✅ 语义确认（源码注释）：上传贴图时把 `logoBlur` 当 `blur` 参数传给 `NativeImage.upload(...)`，注释原文 `// Use custom "blur" value which controls texture filtering (nearest-neighbor vs linear)`：
  https://github.com/neoforged/NeoForge/blob/1.21.1/src/main/java/net/neoforged/neoforge/client/gui/ModListScreen.java （第 394–401 行）
- ✅ **除 `logoFile` / `logoBlur` 之外没有第三个 logo 相关字段**：把 FML 4.0.31 sources 全量 grep `logo` 只命中 `ModInfo` 的这两个 key；NeoForge 21.1.244 sources 里也只有 `getLogoFile()` / `getLogoBlur()` 两个消费点。

### 1.3 路径语义（关键）

- ✅ **官方文档原文**：「The location must be an absolute path starting from the root of the JAR or source set (e.g. `src/main/resources` for the main source set). Valid filename characters are lowercase letters (`a-z`), digits (`0-9`), slashes, (`/`), underscores (`_`), periods (`.`) and hyphens (`-`). The complete character set is `[a-z0-9_-.]`.」示例值为 `logoFile="test/example_logo.png"`。来源同 §1.1。
- ✅ 也就是说：**路径是「JAR 根 / 资源根相对路径」，不是 `assets/<modid>/` 命名空间相对路径，也不需要前导斜杠**。文档里的「absolute」指的是「从 JAR 根起算的完整路径」，不是文件系统绝对路径。
- ✅ 运行时确实是「按 JAR 根取资源」：
  ```java
  IoSupplier<InputStream> logoResource = packResources.getRootResource(logoFile.split("[/\\]"));
  ```
  `packResources` 是 `ResourcePackLoader.getPackFor(modid)`（该模组自己的资源包 = 该 JAR），`getRootResource(...)` 即「包的根」，不经过 `assets/<ns>/` 前缀。同时按 `/` 与 `\` 两种分隔符拆段。（同 §1.2 的 ModListScreen.java 第 383–391 行）
- ⚠️ **两种写法在真实模组里都成立**（本机 jar 实证，属工程惯例、非文档明文）：
  - 根级文件：Sodium `mc1.21.1-0.6.13-neoforge` 的 `META-INF/neoforge.mods.toml` 写 `logoFile = "sodium-icon.png"`，jar 根确有 `sodium-icon.png`；
  - 放到 assets 下：Lithium `mc1.21.1-0.15.0-neoforge` 写 `logoFile = "assets/lithium/lithium-icon.png"`，jar 内有 `assets/lithium/lithium-icon.png`。
    → 结论：**`assets/displaywire/...` 这种写法可用**（因为 `assets/` 本身就在 JAR 根下），路径段全部小写即符合文档字符集。
- ⚠️ **不要写前导斜杠**：文档示例不含斜杠；代码把字符串按 `/` 拆成路径段后逐段取资源，前导 `/` 会多出一个空段。此为推断（未在官方文本中看到「禁止前导斜杠」的措辞）。
- ⚠️ 文档规定的字符集 `[a-z0-9_-.]` **不含大写字母**：`logoFile="assets/displaywire/Logo.png"` 违反文档；运行时 FML 代码并不做字符集校验（`ModInfo` 里没有对 `logoFile` 的正则校验，区别于 `modId`/`version`），所以大写「能跑但不符合文档」。落地按文档写全小写。

### 1.4 图片格式与像素尺寸

- ✅ **格式**：文档只说「The name and extension of an image file」，示例 `.png`；**没有格式白名单**。运行时读法是 `NativeImage.read(InputStream)`（ModListScreen.java 第 391 行）。
  → **官方未给出明确格式白名单**。⚠️ 实际以 PNG 为准（示例是 png；读取路径是 `NativeImage`）。
- ✅ **像素尺寸**：**官方未给出明确值**。官方文档、源码里都没有任何宽高限制、也没有推荐尺寸（例如 64×64 / 128×128 之类的数字在官方文本中不存在）。FML 侧完全不做尺寸校验：读进来后直接 `new Size2i(logo.getWidth(), logo.getHeight())`（同文件第 402 行）。
- ✅ **透明通道**：文档未提；源码在绘制前 `RenderSystem.enableBlend()`（第 185 行），贴图走 `NativeImage`（保留 alpha）。⚠️ 推断：**带透明底的 PNG 可用**，官方没有把这写成规则。
- ⚠️ 推断（工程建议，非官方）：因为渲染盒只有 50 GUI px 高（见 §1.5），母版给到 **256–512 px** 就足够；再大只是白占 jar 体积。

### 1.5 游戏内渲染位置与尺寸盒

- ✅ **只在客户端「模组列表」界面渲染**，具体是 NeoForge 的 `ModListScreen` 右侧信息面板（选中某个模组后显示的那一栏），文件位置 `net.neoforged.neoforge.client.gui`（客户端包）：
  https://github.com/neoforged/NeoForge/blob/1.21.1/src/main/java/net/neoforged/neoforge/client/gui/ModListScreen.java
- ✅ 绘制逻辑（第 183–191 行）：
  ```java
  int headerHeight = 50;
  // Draw the logo image inscribed in a rectangle with width entryWidth (minus some padding) and height 50
  guiGraphics.blitInscribed(logoPath, left + PADDING, relativeY, width - (PADDING * 2), headerHeight, logoDims.width, logoDims.height, false, true);
  ```
  → **渲染盒 = 面板宽 − 12 px（`PADDING = 6`，第 102 行）× 50 GUI px 高**；`blitInscribed` 是等比内接（letterbox），**不拉伸**。
- ✅ **没有任何一处对图标做缩放/裁剪/加边框的预处理**：`NativeImage` 原样注册成 `DynamicTexture`，尺寸由图片自身宽高决定（第 392–402 行）。
- ✅ 服务端不渲染：`getLogoFile()` 在 FML 里只是元数据 getter，唯一的渲染消费点在 `client` 包。⚠️「服务端会不会读这个字段」属实现细节（会解析、不渲染），不构成服务端约束。
- ⚠️ 推断（尺寸语义换算）：50 GUI px 在默认 GUI 缩放 2–3 下约等于 100–150 物理像素；**正方形图标在游戏内只占 50×50**，横向 wordmark（例如 4:1）能占满 50 高 × 最多 200 宽，可读性明显更高。

### 1.6 给 displaywire 的写法（可直接抄）

模板 `displaywire/src/main/templates/META-INF/neoforge.mods.toml` 的 `[[mods]]` 块加一行；`logoBlur` 按「硬边几何图形」选 `false`：

```toml
[[mods]]
modId = "${mod_id}"
version = "${mod_version}"
displayName = "${mod_name}"
authors = "${mod_author}"
logoFile = "${mod_logo}"   # 例：assets/displaywire/logo.png（全小写，无前导斜杠）
logoBlur = false           # false = GL_NEAREST，硬边/像素风更锐利；默认是 true
description = '''
${mod_description}
'''
```

配套两处改动（本仓模板机制决定的）：

1. `displaywire/gradle.properties` 增加 `mod_logo=assets/displaywire/logo.png`
2. `displaywire/build.gradle` 的 `generateModMetadata` 里 `replaceProperties` 增加一行 `mod_logo: mod_logo,`（否则 `${mod_logo}` 不会被替换）

（依据：本仓 `build.gradle` 的 `generateModMetadata` 块 + `replaceProperties` 现有 12 项键名清单。）

---

## 2. Modrinth：图标除「≤256 KiB + 格式白名单」之外还有没有尺寸/宽高比约束

**有 —— 但不在上传文档里，而在 labrinth 服务端的图片处理代码里。**

### 2.1 文档口径（对外承诺）

- ✅ 「The new icon may be up to 256KiB in size.」：https://docs.modrinth.com/api/operations/changeprojecticon/
- ✅ 允许的 `ext` 查询参数取值：`png, jpg, jpeg, bmp, gif, webp, svg, svgz, rgb`（同一页面 params 段）。
- ✅ 该文档页**只**约束体积与格式，**没有任何像素/宽高比要求**。

### 2.2 服务端源码口径（实际发生的事）

图标接口 `PATCH /project/{id|slug}/icon` → `v3::projects::project_icon_edit_internal`：

- ✅ 读取上限来自全局量 `GLOBALS.max_project_icon_size`：
  https://github.com/modrinth/code/blob/main/apps/labrinth/src/routes/internal/globals.rs
  ```rust
  /// Maximum project icon upload size, in bytes.
  pub max_project_icon_size: usize,
  ...
  max_project_icon_size: 2 * 1024 * 1024,
  ```
  → **源码默认值是 2 MiB，不是 256 KiB**。⚠️ 与 §2.1 文档文本冲突。本文不判定哪个在生产环境生效（文档可能是旧值，也可能是对外收紧的口径），落地按**更严的 256 KiB** 做。
- ✅ 上传后立刻调用 `upload_image_optimized(..., Some(96), Some(1.0), ...)`：
  https://github.com/modrinth/code/blob/main/apps/labrinth/src/routes/v3/projects/mod.rs （`project_icon_edit_internal`）
  形参签名：`upload_image_optimized(upload_folder, publicity, bytes, file_extension, target_width: Option<u32>, min_aspect_ratio: Option<f32>, file_host)`
  → **图标固定传 `target_width = 96`、`min_aspect_ratio = 1.0`**。
- ✅ 处理逻辑（`process_image`，https://github.com/modrinth/code/blob/main/apps/labrinth/src/util/img.rs ）：
  ```rust
  let aspect_ratio = orig_width as f32 / orig_height as f32;
  if let Some(target_width) = target_width && img.width() > target_width {
      let new_height = (target_width as f32 / aspect_ratio).round() as u32;
      img = img.resize(target_width, new_height, FilterType::Lanczos3);
  }
  if let Some(min_aspect_ratio) = min_aspect_ratio {
      if aspect_ratio < min_aspect_ratio {
          let crop_height = (img.width() as f32 / min_aspect_ratio).round() as u32;
          let y_offset = (img.height() - crop_height) / 2;
          img = img.crop_imm(0, y_offset, img.width(), crop_height);
      }
  }
  ```
  由这两段可以直接读出：

| 行为 | 结论 | 依据 |
|---|---|---|
| 像素上限 | **没有上限**；只按字节数限流 | ✅ globals.rs 只定义字节数；img.rs 无 max(width,height) 判断 |
| 宽于 96 px 的图 | **等比缩到宽 96 px**（Lanczos3），高度按原宽高比算 | ✅ img.rs `process_image` |
| 竖图（宽高比 < 1.0） | **被居中裁成方形**（`crop_height = width / 1.0`） | ✅ 同上 |
| 横图（宽高比 ≥ 1.0） | **不裁**，只按宽度缩到 96 | ✅ 条件只有 `aspect_ratio < min_aspect_ratio` |
| 输出编码 | 统一转 **WebP**（若处理结果比原图小就发处理版，否则发原图） | ✅ `convert_to_webp` + `if processed_image.len() < bytes.len()` |
| GIF | **完全跳过处理**，原样上传（尺寸/编码都不动） | ✅ `if content_type.to_lowercase() == "image/gif" { return Ok((image_bytes, "gif")) }` |

- ✅ 服务端能处理的扩展名白名单实际是 **`bmp` / `gif` / `jpeg|jpg` / `png` / `webp`**（`get_image_content_type`），`svg`/`svgz`/`rgb` 在文档里被列出但不在这个映射表里：
  https://github.com/modrinth/code/blob/main/apps/labrinth/src/util/ext.rs
  ⚠️ 文档与代码不一致（本次未实测 SVG 上传结果，不判定谁对）。
- ✅ 前端只做体积校验、不做裁剪：`icon.vue` 里 `:max-size="globals?.max_project_icon_size"`、`accept="image/png,image/jpeg,image/gif,image/webp"`，没有 crop 组件：
  https://github.com/modrinth/code/blob/main/apps/frontend/src/components/project-review/project-info/edit/icon.vue

### 2.3 结论（Modrinth）

- ✅ **有宽高比约束（服务端行为）**：竖图会被**居中裁成方形**；横图不裁。
- ✅ **有效像素尺寸是「宽 96 px」**：宽于 96 px 的图在 CDN 上有一个 96 px 宽的 WebP 派生版本（且通常就是被展示的那个）。官方文档没有写这件事，但代码是硬行为。
- ✅ **没有「必须方形」的强制校验**（不会拒绝上传），方形只是「不被裁」的那一类。
- ✅ 官方文档层面：**官方未给出像素尺寸/方形要求**（文档只有 256 KiB + 扩展名）。

---

## 3. CurseForge：图标内容的额外要求

### 3.1 官方帮助中心原文（Moderation Policies）

- ✅ `Project Avatar` 行的完整原文（逐字）：「Avatars must not be solid colors, contain anything NSFW or copyrighted imagery. All avatars need to be 400x400 pixels. Note - There is a known bug currently with webp formats, avoid using those」
  https://support.curseforge.com/en/support/solutions/articles/9000197279-moderation-policies
- ✅ 同一页 `Content Copyright` 之前的总则里还有一句涉及 avatar 的原文：「Your project should contain **distinct content and assets, including in its name, avatar, summary and description**.」
  （同上页面）
- ✅ 建项目页把该字段叫 `Logo Image`：「A unique icon to identify your project by.」
  https://support.curseforge.com/en/support/solutions/articles/9000197241-creating-and-submitting-a-project
- ✅ 官方博客（「How to Pass Moderation Review」）的 `Project Avatar` 段原文：「Your avatar should be **unique and recognizable** but doesn't have to be elaborate. We understand that not everyone can create a professional-looking graphical asset (and that's completely fine!). So no worries, simple images are perfectly acceptable. Just keep in mind: Avoid blank colors or simple gradients. Avoid NSFW content. Do not use someone else's assets without permission. Do not use any copyrighted material or images.」
  https://blog.curseforge.com/how-to-pass-moderation-review-on-curseforge-2/

### 3.2 「图标中不得夹带文字」——官方有没有？

- ✅ **官方未给出**。逐字检索上述三个官方页面（Moderation Policies 全文、建项目页、官方博客）都没有「avatar/logo 里不得有文字、字标、水印」这类规定。
- ✅ 官方关于「文字/语言」的明文只有 **名称** 层面的：「Names must be in English. Descriptions and Summaries can have other languages in addition…」「Names should not contain game name, class name versions, file versions ect....」（Moderation Policies）——约束对象是 **Name / Summary / Description**，不是图标。

### 3.3 「必须唯一、不得与其他项目撞图」——官方有没有？

- ✅ **没有逐字规则**，只有两条偏软的表述：
  1. 「Your project should contain **distinct** content and assets, including in its name, **avatar**, summary and description.」（Moderation Policies）
  2. 「Your avatar should be **unique and recognizable**…」（官方博客）
- ⚠️ 推断：这两条合起来的实际含义是「头像要与别的项目/其他作者素材区分开，不能挪用他人现成图」，属于**审核可援引但无量化标准**的条款；平台**不提供**「撞图检测」这类机制的官方说明。

### 3.4 其余官方明文（补齐现有认知）

- ✅ 尺寸硬要求：**400×400 像素**。
- ✅ 内容硬要求：不能纯色、不能 NSFW、不能用他人素材、不能用有版权素材；不能只是「简单渐变」（博客原文 `Avoid blank colors or simple gradients`）。
- ✅ webp：官方标注**当前有已知 bug，避开**。
- ✅ 体积上限：**官方未给出明确值**（三个页面均无数字）。
- ✅ 官方未给出：图标的文件格式白名单（只反向点名 webp 有 bug）、宽高比容差、是否允许透明、是否允许动图。

---

## 4. Create 的许可状态（代码 vs 美术资产）

### 4.1 官方 LICENSE 原文（仓库根 `LICENSE.md`）

来源：https://github.com/Creators-of-Create/Create/blob/mc1.21.1/dev/LICENSE.md （默认分支 `mc1.21.1/dev`）

- ✅ 文件标题为 `# License Overview`，**分成两段**：
  1. **`## Assets License (All Rights Reserved)`** —— 原文：「All Rights Reserved / Copyright (c) The Create Team / The Creators of Create / **This license applies to any files under the following directories: `./src/main/resources/assets/`**」
  2. **`## Code License (MIT)`** —— 原文：「**All other files are licensed under the MIT License**」+ 标准 MIT 全文。
- ✅ 也就是说：**美术资产（`src/main/resources/assets/` 下的贴图、模型、音效）是 All Rights Reserved；其余（Java 代码、构建脚本等）是 MIT**。
- ✅ GitHub API 侧对仓库 license 的识别结果是 `Other` / SPDX `NOASSERTION`（因为它把两段拼在一个文件里），见 `gh api repos/Creators-of-Create/Create --jq .license`。

### 4.2 README 是否另有声明

- ✅ README **没有**任何许可声明，只有项目介绍、徽章、贡献者名单（Authors 段落：simibubi、Jozufozu、Pepper、Zelophed、gamez7、Grimmauld、Snownee；Artists 段落：Kryppers、oaklineer、LeastReality、vectorwing）与链接：
  https://github.com/Creators-of-Create/Create/blob/mc1.21.1/dev/README.md
- ✅ 仓库根目录没有 `CONTRIBUTING`/`TRADEMARK`/`BRANDING` 类文件（`gh api repos/Creators-of-Create/Create/contents` 全量清单里没有）。

### 4.3 官方对「附属模组使用其名称 / 视觉标识」的态度

- ✅ **Create 官方未给出书面态度**。核查范围：
  - 仓库内 markdown（`README.md`、`LICENSE.md`、`AGENTS.md`、`changelog.md`）：无 addon 命名/视觉规范条款；
  - 官方开发者 wiki（`wiki.createmod.net`，源仓库 `Creators-of-Create/wiki`）：`developers/` 下只有「Depend on Create」「API docs」「Useful Tags」三类页面；全文 grep `licen|trademark|brand|naming|permission` **只命中 CC:Tweaked 脚本库的第三方许可标注**，没有任何「附属模组命名/视觉标识」规定；
  - Create 的 Modrinth 项目正文（`GET /v2/project/create` 的 `body`）：grep `addon|add-on|trademark|brand|logo|icon` **全部为 false**。
  → 结论：**官方未给出明确态度**，既没有书面授权，也没有书面禁止。
- ✅ 反过来，官方在开发者文档里是**中性使用「add-on developer」**这个词的（「If you are an add-on developer, you will need both a development environment dependency and a production environment dependency」）：
  https://wiki.createmod.net/developers/depend-on-create/neoforge-1.21.1

### 4.4 据此判断「黄铜 + 齿轮」原创图标

- ✅ **不构成「使用他人素材」**（就版权客体而言）：Create 的 ARR 只覆盖 `src/main/resources/assets/` 下的**具体文件**；自己用几何图形画一枚新图标，没有复制、改色、描改这些文件，就不涉及被许可的客体。
- ⚠️ 推断（一般法律常识，**不是**来自官方文本）：「黄铜配色 + 齿轮造型 + 工程风」属**风格/配色/题材**，不属于受版权保护的作品表达；风格本身不被垄断。所以「纯 Create 视觉语言」在版权层面没有障碍。
- ⚠️ 真正的风险点不在 Create，而在**平台规则**：
  - Modrinth `§1 Prohibited Content` 明文禁止「Infringe any patent, **trademark**…」与「**Impersonate** any person, or misrepresent your identity or affiliation…」，以及「Give the impression that they emanate from or are endorsed by us or any other person or entity, if this is not the case.」：
    https://modrinth.com/legal/rules （文本源 https://github.com/modrinth/code/blob/main/apps/frontend/src/pages/legal/rules.vue ）
  - CurseForge「distinct content and assets, including in its name, avatar…」（§3.1）。
  - 即：**图标可以长得像 Create 家族，但不能让人以为是 Create 官方出品**（不要直接叠 Create 的官方 logo、不要复刻它的成品贴图文件）。
- ⚠️ 项目名 `Create: Display by Wire` 用了 Create 名称这件事，Create 官方没有表态，平台也只按上面的「distinct / impersonation」条款裁量。本文不给结论，只给事实。

---

## 5. Modrinth 规则 6.2 的原文边界（生成式 AI）

### 5.1 条文原文（逐字）

来源：https://modrinth.com/legal/rules#prohibited-usage-of-ai
文本源：https://github.com/modrinth/code/blob/main/apps/frontend/src/pages/legal/rules.vue （`<h3 id="prohibited-usage-of-ai">6.2. Prohibited AI generated content</h3>`）

> **6.2. Prohibited AI generated content**
>
> a. No images uploaded to a gallery, icon, description, or any other part of a project page may be created or **derived from generative AI output**. Any such images may be removed.
> b. Projects may not be published publicly if the contents are primarily or entirely a product of AI output.

同章 `§6` 前言（同页）：

> Projects must be forthright and honest about the usage of generative AI in their production, publication, and within the project itself. Projects cannot be entirely or primarily comprised of content created or derived from generative AI output.

以及 `6.1 Disclosure of AI generated content` 的披露触发条件（同页）：substantial portion of code / assets primarily or entirely a product of AI output / design or functionality relies on generative AI / page elements rely on generative AI。

### 5.2 「用 Python/PIL 程序化绘制」是否落在禁令内

- ✅ **按原文措辞：不在。** 6.2(a) 的禁止对象被限定为「created or **derived from generative AI output**」；条文没有出现「automated」「programmatic」「algorithmic」「image generation tools」这类更宽的措辞，也没有禁止「非手工」的作图方式。用 PIL 画圆、矩形、渐变、拼几何图形，产出物**不是生成式模型的 output**，因此既不属于 (a) 的禁止对象，也不触发 6.1 的披露条件（6.1 的四个触发条件同样都以 `AI output` 为构成要件）。
- ✅ 从反面看，规则里唯一与「合成/非手绘」相关的条文是 6.2(b)：`Projects may not be published publicly if the contents are primarily or entirely a product of AI output` —— 判据仍然是 `AI output`，不是「非人类手绘」。
- ⚠️ 只能说到这一步：**规则没有定义「generative AI」的技术边界**（比如「用图像模型生成参考图再手工重绘」算不算 derived）。若图标制作流程里出现任何生成模型产物（哪怕只作参考层），按 6.2(a) 的宽解释就有被移除的风险 —— 这是解释空间，不是明文。
- ⚠️ 另有 CurseForge 一条口径（与 6.2 无关但常被混为一谈）：`AI Misleading Content Disclosure` —— 「Any AI-modified (generated, edited, or enhanced) **showcase image** that may misrepresent the mod's actual content must include a clear and visible disclaimer」： https://support.curseforge.com/en/support/solutions/articles/9000197279-moderation-policies —— 约束的是**展示图是否会误导**，不是禁止 AI 参与制作。

---

## 6. 对 displaywire 图标决策的直接影响

逐条列「这些事实约束了什么」：

1. **不能只做一张 1024 母版就同时喂三个位置。** 平台需要 1024/400 这种大图（CF 硬性 400×400），但游戏内渲染盒只有 **50 GUI px 高**（§1.5）。同一张 1024 方块图在 `ModListScreen` 里会被等比内接成 50×50 —— 细节全部糊掉。→ 至少两张：**平台母版（1024）+ 游戏内 logo（横版，按 50 px 高设计）**。
2. **游戏内 logo 建议单独出横版（wordmark）图。** 渲染盒是「面板宽 × 50 高」且等比内接，横版能占满 50 高、宽可到面板宽度；方形图标在游戏内天生吃亏（§1.5 的 `blitInscribed` 行为）。
3. **`logoFile` 写在 `[[mods]]` 块里，拼写 `logoFile`；路径从 JAR 根起算、全小写、不加前导斜杠。** 推荐值 `assets/displaywire/logo.png`（Lithium 同款写法，§1.3）。本仓要在 `gradle.properties` 加 `mod_logo`、在 `build.gradle` 的 `replaceProperties` 里加一行，模板里写 `logoFile = "${mod_logo}"`（§1.6）。
4. **`logoBlur` 明确写 false。** 默认是 `true`（GL_LINEAR，会糊）；本模组图标是硬边几何/黄铜块面，写 `false`（GL_NEAREST）更锐（§1.2）。
5. **游戏内 logo 的体积/像素不必跟平台母版一致**：FML 不做任何尺寸校验（§1.4），给 512×512 或 512×128 都行；反正只显示 50 高。透明 PNG 预期可用（`enableBlend`，§1.4 ⚠️）。
6. **Modrinth 交付规格**：方形母版（宽高比 1.0，竖图会被服务端居中裁方，§2.2）；实际展示宽 **96 px**，所以图形必须在 96 px 宽下可辨认（粗轮廓、少细节）；体积按 **256 KiB** 做（文档值，比源码默认 2 MiB 更严）；非 AI 生成。
7. **CurseForge 交付规格**：单独导出 **400×400 PNG**（政策硬性，不能靠平台缩放）；非纯色、非简单渐变、避开 webp；不得复用 Create 的资产文件（§3.1、§4.1）。
8. **「黄铜 + 齿轮 + Create 视觉语言」在版权上可行**：Create 的 ARR 只管 `src/main/resources/assets/` 里的具体文件；自绘不复刻文件即不侵权（§4.1、§4.4）。但**不要叠 Create 官方 logo / 复刻其成品贴图**，且图标不能造成「Create 官方出品」的印象（Modrinth §1 impersonation 条款）。
9. **PIL/程序化绘制路径合规**：Modrinth 6.2 只禁 `generative AI output`，几何图形拼接不在其内（§5.2）；因此「纯 Python/PIL 画图标」不需要 AI 披露，也不必在描述里声明。反之，只要引入生成模型产物（哪怕做参考层），就落入 6.2(a) 的解释空间，**图标这一格必须保持零生成模型参与**。
10. **官方没写的东西不要当规则用**：`logoFile` 的像素尺寸/格式白名单/透明支持、CF 图标的体积上限与「不得含文字」「必须唯一撞图检测」——这些**全部是官方未给出明确值**（§1.4、§3.2、§3.3、§3.4）。验收时按「可读、可辨、不侵权、方形、400×400、≤256 KiB」这套自定标准执行即可。

---

## 7. 「官方明写」vs「推断」一览（决策前逐条自查）

**有官方明文（可当规则引用）**

1. `logoFile` 属 `[[mods]]` 块，拼写 `logoFile`，路径从 JAR 根起算，字符集 `[a-z0-9_-.]`（NeoForge 文档）。
2. `logoBlur` 默认 `true` = GL_LINEAR，`false` = GL_NEAREST（文档 + `ModInfo` 源码默认值）。
3. 游戏内 logo 只渲染在客户端模组列表的信息面板，等比内接进「面板宽 − 12 × 50」的盒子（NeoForge 源码）。
4. Modrinth 文档：图标 ≤ **256 KiB**，扩展名 `png/jpg/jpeg/bmp/gif/webp/svg/svgz/rgb`。
5. Modrinth 服务端（源码硬行为）：图标按 **宽 96 px** 出 WebP 派生；**竖图居中裁方**；无像素上限；GIF 跳过处理。
6. Modrinth 6.2：`icon` 等页面图片不得 created/derived from **generative AI output**。
7. CurseForge：头像 **400×400**、非纯色、非 NSFW、非版权素材、避开 webp；项目名/摘要/描述必须英文。
8. Create：`src/main/resources/assets/` 下资产 **All Rights Reserved**，其余 **MIT**。

**属于推断 / 需人工核对（不可当规则引用）**

1. 前导斜杠会失效（文档只说「从 JAR 根起算」，没写前导斜杠会怎样）。
2. 大写字母「能跑但不合规」（`ModInfo` 不做 `logoFile` 字符集校验）。
3. 透明 PNG 可用（源码开了 blend，官方未声明）。
4. 游戏内 logo 的推荐像素（官方完全没给；50 GUI px 高是源码事实，256–512 母版是工程建议）。
5. Modrinth 图标上限到底是 256 KiB 还是 2 MiB（文档 256 KiB vs 源码全局量 2 MiB 冲突，未实测）。
6. Modrinth `svg/svgz/rgb` 是否真能上传（文档列了，`get_image_content_type` 不识别）。
7. CurseForge 图标的体积上限、是否允许透明/动图、是否禁止夹带文字（三个官方页面均无）。
8. 「黄铜+齿轮风格不侵权」这一结论的法律部分（风格/配色不受版权保护是通行法律常识，不是 Create 官方文本）。
9. 「Create 官方对附属模组命名/视觉标识没有态度」= 本次核查范围内未找到，不等于官方一定没有其他渠道表述（Discord 等非书面渠道未查）。

---

## 8. 来源清单

**NeoForge / FancyModLoader（官方）**

- mods.toml 文档页（`logoFile` / `logoBlur` 表格）：https://docs.neoforged.net/docs/gettingstarted/modfiles/
- 同一文档的源码快照（21.1 时期，与今天 main 一致）：https://github.com/neoforged/Documentation/blob/7c42d8f3853a499bd6cbbd9485696fb69b82ba4b/docs/gettingstarted/modfiles.md
- FML `ModInfo`（logoFile/logoBlur 解析 + 默认值 + 文件级回退）：https://github.com/neoforged/FancyModLoader/blob/4.0/loader/src/main/java/net/neoforged/fml/loading/moddiscovery/ModInfo.java
- NeoForge `ModListScreen`（渲染位置、50 px 盒子、PADDING=6、`getRootResource`、blur 参数）：https://github.com/neoforged/NeoForge/blob/1.21.1/src/main/java/net/neoforged/neoforge/client/gui/ModListScreen.java
- 本机官方构件：`_deps/m2/net/neoforged/fancymodloader/loader/{4.0.31,4.0.43}/`、`_deps/m2/net/neoforged/neoforge/21.1.244/neoforge-21.1.244-sources.jar`、`.../neoforge-21.1.244.pom`

**Modrinth（官方）**

- 换图标接口文档（256 KiB 原文）：https://docs.modrinth.com/api/operations/changeprojecticon/
- 图标路由与 `target_width=96 / min_aspect_ratio=1.0`：https://github.com/modrinth/code/blob/main/apps/labrinth/src/routes/v3/projects/mod.rs
- 图像处理（缩放/裁剪/WebP）：https://github.com/modrinth/code/blob/main/apps/labrinth/src/util/img.rs
- 图标体积全局量（2 MiB）：https://github.com/modrinth/code/blob/main/apps/labrinth/src/routes/internal/globals.rs
- 扩展名 → content-type 白名单：https://github.com/modrinth/code/blob/main/apps/labrinth/src/util/ext.rs
- 前端图标上传组件：https://github.com/modrinth/code/blob/main/apps/frontend/src/components/project-review/project-info/edit/icon.vue
- 内容规则（§1 侵权/冒充、§4 版权、§6 生成式 AI）：https://modrinth.com/legal/rules （文本源：https://github.com/modrinth/code/blob/main/apps/frontend/src/pages/legal/rules.vue ）

**CurseForge（官方）**

- Moderation Policies（400×400、非纯色、webp bug、distinct assets 条款）：https://support.curseforge.com/en/support/solutions/articles/9000197279-moderation-policies
- 创建并提交项目（`Logo Image: A unique icon…`）：https://support.curseforge.com/en/support/solutions/articles/9000197241-creating-and-submitting-a-project
- 官方博客·通过审核（avatar「unique and recognizable」段）：https://blog.curseforge.com/how-to-pass-moderation-review-on-curseforge-2/

**Create（官方）**

- LICENSE.md（资产 ARR / 代码 MIT 两段结构）：https://github.com/Creators-of-Create/Create/blob/mc1.21.1/dev/LICENSE.md
- README.md（无许可声明）：https://github.com/Creators-of-Create/Create/blob/mc1.21.1/dev/README.md
- 开发者 wiki「Depend on Create」(NeoForge 1.21.1)：https://wiki.createmod.net/developers/depend-on-create/neoforge-1.21.1
- 开发者 wiki 源码仓库（全文无命名/品牌条款）：https://github.com/Creators-of-Create/wiki
- Create 的 Modrinth 项目正文（无 addon/品牌条款）：https://api.modrinth.com/v2/project/create

**仓库内来源**

- `displaywire/gradle.properties`（modid / 名称 / 版本 / MC / NeoForge）
- `displaywire/src/main/templates/META-INF/neoforge.mods.toml`（`[[mods]]` 现有字段，无 `logoFile`）
- `displaywire/build.gradle`（`generateModMetadata` 的 `replaceProperties` 清单）
- 本机第三方 jar 实证：`_deps/m2/maven/modrinth/sodium/.../sodium-*.jar`（根级 logo）、`_deps/m2/maven/modrinth/lithium/.../lithium-*.jar`（`assets/<modid>/...` logo）
