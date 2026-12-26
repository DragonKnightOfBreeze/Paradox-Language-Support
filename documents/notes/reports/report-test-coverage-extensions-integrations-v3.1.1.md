# 报告：测试覆盖度 - `images`、`extensions` 与 `integrations`

> - 版本：`v3.1.1`
> - 日期：`2026-12-12`
> - 状态：`调研快照`
> - 调研范围：`src/main/kotlin/icu/windea/pls/{images,extensions,integrations}/` 全量生产代码（143 个 `.kt` 文件）、`src/test/kotlin/icu/windea/pls/{images,extensions,integrations}/` 全量测试（32 个 `.kt` 文件）以及 `issues/`、`lang/` 等跨包相关测试（本报告覆盖范围不含 `tools` 模块）

---

## 一、报告概述

### 1.1 报告目的

本报告对 `icu.windea.pls.images`、`icu.windea.pls.extensions` 与 `icu.windea.pls.integrations` 三个模块开展只读测试覆盖度与既有测试规范审计。报告旨在：

- 完整盘点三个目标模块下全部 143 个生产源文件、扩展点注册项以及现有直接/跨包测试覆盖现状。
- 按“可纯离线单测或轻量平台测试验证的核心逻辑”“受 `ChronicleAssume`（外部工具、本地游戏目录、网络访问）门控的场景”以及“高 UI 胶水或强依赖可选插件界面而不宜强写测试的包装器”进行可测试性分层。
- 重点核查 `extensions/markdown/` 等模块在 `v3.1.0` 补测之后是否仍存在遗漏测试点与职责重复风险。
- 逐类审计既有 29 个测试类的结构规范，重点识别“单个 `@Test` 方法覆盖多个独立测试点（一对多）”问题、`@see` 目标标注缺失、`// region ... // endregion` 分组缺失及稳定性隐患，并输出分优先级补测与重构行动清单。

### 1.2 总体统计

| 指标 | `images` | `extensions` | `integrations` | 合计 | 说明 |
|---|---|---|---|---|---|
| 生产代码文件总数 | 52 | 62 | 29 | 143 | 含接口、载体、UI 胶水、分游戏特化与核心逻辑文件 |
| 已有测试目录文件总数 | 6 | 20 | 6 | 32 | 含 29 个测试类与 3 个测试基础类/服务（`JsonTestBase`、`MarkdownTestBase`、`ExternalToolDownloadTestService`） |
| 已有 `@Test` 方法总数 | 71 | 136 | 18 | 225 | 仅统计目标包内测试类；跨包 `issues/` 与 `lang/` 另有 23 个相关 `@Test` |
| 有直接/跨包测试覆盖的生产文件 | 9/52（~17%） | 22/62（~35%） | 8/29（~28%） | 39/143（~27%） | 含仅在 `ChronicleAssume` 外部工具门控下触发的 8 个文件 |
| 无需单测的载体/接口/常量文件 | 12 | 9 | 13 | 34 | 纯 `data class`、`enum`、`typealias`、EP 接口、Bundle、常量容器与空实现基类 |
| 不建议投入的高 UI/外部插件胶水 | 9 | 6 | 1 | 16 | 平台编辑器复制类、DialogWrapper、Ultimate Diagram Swing UI、TranslationPlugin EDT 回调包装 |
| 离线可测但仍完全空白的核心逻辑文件 | 17 | 22（含分游戏） | 7 | 46 | 如 `DdsInfoReader`/`DdsPixelFormat`、`DdsDocumentationProvider`、`TigerLintToolUtil`、`TigerLintResult`、`TigerConfFileChangeCollector`、`TranslationToolService` 等 |

### 1.3 测试形态分布与跨包触达

| 测试形态 | 现有测试类数 | `@Test` 数量 | 代表文件 | 特征与局限 |
|---|---|---|---|---|
| 纯单元测试（JUnit4，无平台夹具） | 3 | 13 | `ImageCacheCleanerTest`、`ParadoxDiagramModelTest`、`ExternalToolDownloadServiceTest` | 毫秒级执行，隔离度高，适合文件清理、颜色/元数据计算、二进制头解析、JSON 反序列化与状态映射。 |
| 离线平台集成测试（`BasePlatformTestCase`） | 23（含 2 个混合类） | 197 | `ImageRenderServiceTest`、`ConvertImageFormatActionTest`、`JsonExtensionManagerTest`、`MarkdownExtensionManagerTest`、`CommandLineBasedImageToolProviderTest` | 依赖项目/VFS/PSI/索引/协程作用域与 `ChronicleTestScope`；其中 2 个图片类同时含外部工具矩阵用例，且部分测试继承了过重的平台夹具。 |
| 受 `ChronicleAssume.includeExternalTools()` 门控测试 | 3（独立）+ 2（混合） | 15 | `ExternalToolDownloadTest`、`ImageToolProviderExternalTest`、`LintToolProviderExternalTest` | 默认跳过（*skipped*），需联网下载 `texconv`/`magick`/`tiger` 或依赖特定 OS；其中 `ImageToolProviderExternalTest` 将内置策略用例误置于类级门控之下。 |
| 跨包相关测试（`issues/` 与 `lang/`） | 4（跨包） | 23 | `Issue396Test`（6）、`Issue396TigerLintTest`（2，外部+本地 CK3）、`Issue464Test`（4）、`ParadoxImageServiceTest`（11） | 覆盖了 `ImageToolService` EDT/readAction 守卫、`ImageRenderService.applyImageScaling`、非会话 `ImageDescriptor.resolveUrl` 失败策略及 `TigerLintToolService` 端到端集成。 |

---

## 二、逐文件与逐子包覆盖度分析

### 2.1 `icu.windea.pls.images`（52 个生产文件）

#### 2.1.1 根包 `images/` 与 `supports/`（15 个生产文件）

| 生产文件 | 覆盖状态 | 已有/间接测试覆盖内容 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `ImageMetadata.kt` | **不适用** | 双属性纯 `data class`。 | 无独立逻辑。 | 无需单独测试。 |
| `ImageStrategy.kt` | **不适用** | 双值枚举（`Direct` / `Delegated`）。 | 无独立逻辑。 | 无需单独测试。 |
| `ImageSupport.kt` | **不适用** | 扩展点接口与 `EP_NAME` 声明。 | 无独立逻辑。 | 无需单独测试。 |
| `ImageCacheCleaner.kt` | **完整** | `ImageCacheCleanerTest`（8 个测试）覆盖 `None`/`ByTtl`/`BySize`/`ByTtlAndSize`、孤儿 `_tmp` 清理、空目录清理与保留根目录/`_tmp`/`_tool`/`_placeholder.png`。 | `maxFiles` 超限驱逐触发（现测试均设 `maxFiles = 10`）、`imagesPath` 不存在时安全返回、非图片扩展名文件保留。 | **纯单元测试**：在 `ImageCacheCleanerTest` 补充 `maxFiles` 与非图片文件边界。 |
| `ImageDescriptor.kt` | **部分** | `ImageRenderServiceTest` 测 `strategy`/`renderRequired`/`sourceFormat`/`targetFormat`、`resolveUrl`；`ParadoxImageServiceTest` 测非会话 `resolveUrl` 三种失败策略。 | 委托方法 `canResolve()`、`createImage()`、`createImageIcon()` 及无扩展名文件 `sourceFormat` 为空字符串。 | **轻量平台测试 / 纯单测**：扩展 `ImageRenderServiceTest`。 |
| `ImageMetadataReader.kt` | **部分（仅间接）** | `ImageMetadataServiceTest` 间接覆盖 PNG/DDS/TGA `VirtualFile` 与 `Path` 成功读取及缺失/损坏文件回退。 | `read(VirtualFile, project = null)` 跳过索引回退自定义 `Reader`、`read(file)` 在自定义 `Reader` 返回 `null` 时回退 `read(file.inputStream)`、`read(InputStream)` 多 `ImageReader` 失败继续尝试。 | **轻量平台测试 + 纯单测**：`read(InputStream)` 与多 Reader 回退可纯单测。 |
| `ImageMetadataService.kt` | **部分** | `ImageMetadataServiceTest`（9 个测试）覆盖 `VirtualFile`/`Path` 读取、缺失抛 `IllegalStateException`、无效文件返回 `null`。 | 缓存命中复用（修改文件但保留相同大小与时间戳时的缓存行为、变更后失效）、`dispose()` 清空缓存。 | **轻量平台测试**：在 `ImageMetadataServiceTest` 补充缓存命中与失效用例。 |
| `ImageRenderService.kt` | **高** | `ImageRenderServiceTest`（27 个测试）+ `Issue464Test` + `ParadoxImageServiceTest` 覆盖缩放、`Direct`/`Delegated`、缓存校验删重建、节流 Touch、`.part` 原子落位、内存与图标缓存复用、`createImageIcon` 并发共享、渲染会话与失败策略。 | 1. **`requestImageRender()` 在 EDT 中跳过并返回 `null`**。<br>2. **`requestImageRenderAsync()` 同描述符请求合并**与 `project.isDisposed` 返回完成 `null`。<br>3. **`decodeImage()` 轻校验通过但解码失败时的删缓存自愈重试**（`Delegated` 重试 vs `Direct` 抛异常）。<br>4. **`awaitOrDecodeImage()` 取消隔离**（前置请求取消时不连累当前正常等待线程）。<br>5. `renderImage()` 失败时删除残缺目标文件、`frameInfo` 切分与无可用写入器异常、`applyImageScaling` 命中 `imageCache` 宽高优化与 `textIconSizeLimit <= 0`、`dispose()`。 | **轻量平台测试**：延续 `ImageRenderServiceTest` 补充并发取消隔离、自愈与 EDT 保护测试。 |
| `ImageRenderSession.kt` | **部分（仅间接）** | `ImageRenderServiceTest` 覆盖 `launch`/`awaitAll`/`failedDescriptors` 收集与 `markTextIcon`。 | `descriptors()` 返回完整请求集合、`CancellationException` 直接重抛而不记录进 `failedDescriptors()`。 | **轻量平台测试**：可在 `ImageRenderServiceTest` 补充。 |
| `ImageRenderContext.kt` | **缺失** | 无任何测试引用。 | `getSession()`、`setSession()`、`getOrCreateSession()` 对 `UserDataHolder` 的会话读写与懒创建。 | **纯单元测试**：使用 `UserDataHolderBase` 即可脱离平台测试。 |
| `ImageContext.kt` | **缺失（仅充当前置夹具）** | 多个测试在 `@Before` 中调用 `ImageContext.init()` 注册内置 SPI。 | `cleanUp()`、`deregisterImageIOSpi()`、以及 **`setFileNameMap()` / `resetFileNameMap()` 对 `.dds`/`.tga` 内容类型映射与原映射回退**。 | **纯单元测试 / 轻量平台测试**：验证 `URLConnection.getFileNameMap().getContentTypeFor(...)` 与清理恢复。 |
| `ImageLifecycleListener.kt` | **缺失** | 无任何测试引用。 | `appFrameCreated` 与 `pluginLoaded`/`beforePluginUnload` 对 `ChronicleConstants.pluginId` 的过滤。 | **低优先级测试**：可用 mock `IdeaPluginDescriptor` 验证过滤分支（需注意恢复 `ImageContext` 状态）。 |
| `ImageService.kt` | **部分** | `ImageServiceTest`（5 个测试）+ `ImageFormatConversionTest` 覆盖 `Path` 重载格式转换、同格式直拷与 `DefaultImageSupport` 基本转换。 | 1. **`isImageFileType()`、`isBasicImageFileType()`、`isExtendedImageFileType()`**。<br>2. **`InputStream`/`OutputStream` 重载**。<br>3. **EP 链式回退逻辑**（首个 `ImageSupport` 返回 `false` 或抛异常时回退下一个，全部失败对 `UnsupportedOperationException` 原样重抛 vs 包装异常）。<br>4. `checkTargetPath()` 删除空输出文件。 | **轻量平台测试**：用 `ExtensionTestUtil.maskExtensions(ImageSupport.EP_NAME, ...)` 即可高效覆盖回退链。 |
| `supports/DefaultImageSupport.kt` | **部分** | `ImageFormatConversionTest`（4×4 矩阵）+ `ImageServiceTest` 覆盖 `Path` 重载成功与写 DDS 失败。 | `InputStream`/`OutputStream` 重载、转换抛异常时 `targetPath.deleteQuietly()` 清理残余文件。 | **纯单元测试**：无平台依赖，可直接补测流重载与失败删档。 |
| `supports/ToolBasedImageSupport.kt` | **缺失** | 仅在 `ImageService` 遍历 EP 时顺带经过（工具禁用时直接返回 `false`）。 | 委托 `ImageToolService` 流/路径转换、同格式快速返回、异常时 `targetPath.deleteQuietly()`。 | **轻量平台测试**：配合模拟 `ImageToolProvider` 测试委托与失败删档。 |

#### 2.1.2 `images/dds/` 与 `images/dds/info/`（17 个生产文件）

| 生产文件 | 覆盖状态 | 已有/间接测试覆盖内容 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `dds/_types.kt`、`DdsMetadata.kt`、`info/DdsHeader.kt`、`info/DdsHeaderDxt10.kt`、`info/DdsInfo.kt` | **不适用** | 类型别名与纯数据载体（`DdsInfo` 仅含简单派生属性 `format`）。 | 仅 `DdsInfo.format` 需随 `DdsInfoReader` 一并覆盖 DXGI vs D3D 格式化分支。 | 无需单独测试（随 `DdsInfoReader` 一并断言）。 |
| `dds/info/DdsInfoReader.kt` | **缺失（仅 1 个夹具间接经过）** | 仅 `mod_unknown.dds` 通过 `ImageMetadataServiceTest` 间接读取宽高。 | 1. 非法魔数 `dwMagic`、非法 `HEADER_SIZE`（!=124）、非法 `PIXEL_FORMAT_SIZE`（!=32）、DXT10 `arraySize == 0` 异常与截断流 `EOFException`。<br>2. **DXT10 扩展头（`DX10` FourCC）解析与 `DXGI_FORMAT_*` 输出**。 | **高价值纯单元测试**：完全不依赖平台，构造字节数组即可覆盖全部合法与畸形 DDS 头分支。 |
| `dds/info/DdsPixelFormat.kt` | **缺失（仅间接经过）** | 仅 `mod_unknown.dds` 对应格式走过单一分支。 | `shouldLoadHeader10()` 与 `d3dFormat()` 的 5 大类分支（`DDS_RGBA` 16/32 位掩码、`DDPF_RGB` 16/24/32 位掩码、`DDPF_ALPHA`、`DDPF_LUMINANCE`、`DDPF_FOURCC` 合法与未知 FourCC 回退 `UNKNOWN`）。 | **高价值纯单元测试**：纯数学位掩码分支，无任何外部依赖。 |
| `dds/info/DdsConstants.kt`、`D3dFormat.kt`、`DxgiFormat.kt`、`D3d10ResourceDimension.kt` | **缺失** | 枚举查找与 FourCC 工具函数未被直接测试。 | `DdsConstants.make4CC` 长度非 4 校验与 `getStringFrom4CC`；三个枚举 `get(value)` 正常命中与未知值抛 `NoSuchElementException`。 | **纯单元测试**：可与 `DdsInfoReaderTest` 合并成轻量套件。 |
| `dds/DdsMetadataReader.kt` | **缺失（仅间接经过）** | 仅 `DdsMetadataIndex` 间接调用 `readOrNull(file)`。 | `read(file)` / `read(InputStream)` 失败抛 `IllegalStateException`、`readOrNull(InputStream)` 正常与损坏流。 | **纯单元测试**（`InputStream` 重载）+ **轻量平台测试**（`VirtualFile` 重载）。 |
| `dds/DdsMetadataIndex.kt` | **部分（仅间接）** | `ImageMetadataServiceTest.getMetadata_byFile_dds_test` 间接触发 Gist 读取。 | `DataExternalizer` 序列化往返、非本地文件系统跳过、非 `DdsFileType` 跳过、`ide.index.image.max.size` 超限跳过。 | **轻量平台测试**：主要验证非 DDS 文件跳过与序列化正确性。 |
| `dds/DdsFileType.kt` | **缺失** | 仅作为文件类型识别间接使用。 | `name`/`defaultExtension`/`contentTypeString` 与 `.dds` 文件类型绑定契约。 | **轻量平台测试**：极薄载体，可低优先级顺带断言。 |
| `dds/DdsLookupInfoProvider.kt` | **缺失** | 无任何测试引用。 | `getFileTypes()`、`project == null` 返回 `null`、正常返回 `Pair(file.name, "${w}x${h}")`。 | **轻量平台测试**：测试成本低。 |
| `dds/DdsDocumentationProvider.kt` | **缺失** | 无任何测试引用。 | 非文件/目录返回 `null`、正常输出 `<img src="..." width="..." height="..."/>` 与 `{w}×{h}, {format}`、大图按 `quickDocMaxImageDisplaySize` 等比缩放计算。 | **高性价比轻量平台测试**：含图像缩放与 HTML 生成逻辑，可直接 `generateDoc(psiFile, null)` 验证。 |
| `dds/DdsFileEditorProvider.kt` | **缺失** | 无任何测试引用。 | 仅实现 `FileEditorProvider`（`accept`/`createEditor`/`getEditorTypeId`/`getPolicy`），创建重型 Swing 编辑器 `ImageFileEditorImpl`。 | **低 ROI 薄包装**：`accept()` 与常量可测，`createEditor()` 不建议强写 UI 测试。 |

#### 2.1.3 `images/tga/`（8 个生产文件）

| 生产文件 | 覆盖状态 | 已有/间接测试覆盖内容 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `tga/_types.kt`、`TgaMetadata.kt` | **不适用** | 类型别名与纯 3 属性 `data class`。 | 无独立逻辑。 | 无需单独测试。 |
| `tga/TgaMetadataReader.kt` | **缺失（仅间接经过）** | 仅 `TgaMetadataIndex` 间接调用 `readOrNull(file)`。 | `read(file)` / `read(InputStream)` 失败抛 `IllegalStateException`、`readOrNull(InputStream)` 及异常 TGA 流回退。 | **纯单元测试**（`InputStream` 重载，需前置 `ImageContext.init()`）+ **轻量平台测试**。 |
| `tga/TgaMetadataIndex.kt` | **部分（仅间接）** | `ImageMetadataServiceTest.getMetadata_byFile_tga_test` 间接触发 Gist 读取。 | `DataExternalizer` 序列化往返、非本地/非 `TgaFileType`/超限跳过。 | **轻量平台测试**。 |
| `tga/TgaFileType.kt` | **缺失** | 仅间接文件类型识别。 | `contentTypeString` 与扩展名注册。 | **轻量平台测试**（低优先级）。 |
| `tga/TgaLookupInfoProvider.kt` | **缺失** | 无任何测试引用。 | `project == null` 返回 `null`、正常返回 `Pair(file.name, "${w}x${h}")`。 | **轻量平台测试**。 |
| `tga/TgaDocumentationProvider.kt` | **缺失** | 无任何测试引用。 | 非文件/目录返回 `null`、正常生成 `<img>`（含缩放计算）与 `{w}×{h}, {bpp}bpp` 文本。 | **轻量平台测试**（与 `DdsDocumentationProvider` 同步补齐）。 |
| `tga/TgaFileEditorProvider.kt` | **缺失** | 无任何测试引用。 | 薄 `FileEditorProvider` 包装，创建 `ImageFileEditorImpl`。 | **低 ROI 薄包装**：仅 `accept()` 可测，`createEditor()` 不建议强测。 |

#### 2.1.4 `images/actions/` 与 `images/editor/`（12 个生产文件）

| 生产文件 | 覆盖状态 | 已有测试覆盖内容 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `actions/ConvertImageFormatAction.kt` | **高** | `ConvertImageFormatActionTest`（14 个动作相关测试）覆盖 `update` 可见性、取消交互、单文件端到端、批量部分失败通知、4 种 `SkipOverwriteChoice`、同路径跳过、同格式直拷、非 EDT/无读写锁约束及策略矩阵。 | `CommonRefactoringUtil.checkReadOnlyStatus` 只读目录拒绝、未捕获异常触发 `showErrorDialog`、`findFiles` 混合目录/非图片过滤与 `targetDirectory == null`。 | **轻量平台测试**：可在 `ConvertImageFormatActionTest` 补齐只读拒绝与异常弹窗钩子验证。 |
| `actions/ConvertImageFormatDialog.kt` | **部分** | `ConvertImageFormatActionTest` 覆盖默认目标格式推断（含记忆格式、`PNG` 冲突回退、`JPEG` 规范化）与切换格式联动文件名。 | `doOKAction()` 空文件名/空目录报错弹窗、自动创建目录及记忆写入。 | **高 UI 胶水（适度即可）**：核心推导逻辑已测，`doOKAction` 等模态弹窗交互不建议过度强测。 |
| `actions/EditExternalImageEditorAction.kt` | **缺失** | 无任何测试。 | 纯 `DialogWrapper` + `FileChooserDescriptor` + `PropertiesComponent` 绑定。 | **高 UI 胶水，不建议投入单测**。 |
| `actions/EditExternallyAction.kt` | **缺失** | 无任何测试。 | `actionPerformed()` 启动外部进程或 `Desktop.open`；仅 `update()` 的 `isExtendedImageFileType` 为薄逻辑。 | **高 OS/UI 胶水，不建议强测**（至多低优先级测 `update()`）。 |
| `actions/SetBackgroundImageAction.kt` | **缺失** | 无任何测试。 | `BackgroundImageDialog` 弹窗胶水。 | **高 UI 胶水，不建议投入单测**。 |
| `editor/ImageEditorActions.kt`、`ImageFileLoader.kt` | **不适用** | 常量对象与单方法接口。 | 无独立逻辑。 | 无需单独测试。 |
| `editor/ImageFileEditorState.kt` | **缺失** | 无任何测试。 | `canBeMergedWith`、`setCopiedFromMasterEditor`、`getTransferableOptions`/`setTransferableOptions` 属性映射序列化。 | **纯单元测试**：零依赖纯逻辑，可低优先级补充。 |
| `editor/ImageFileEditorImpl.kt`、`ImageEditorImpl.kt`、`ImageEditorUI.kt`、`ImageFileService.kt` | **缺失** | 无任何测试。 | 重度 fork 自平台 `org.intellij.images.editor.impl.*` 的 Swing/AWT/滚轮缩放/剪贴板/VFS 监听 UI 组件（仅 `ImageEditorUI.updateInfo()` 含少量 DDS/TGA 信息格式化）。 | **高 UI 胶水，不建议投入单测**（维护成本远高于收益）。 |

---

### 2.2 `icu.windea.pls.extensions`（62 个生产文件）

#### 2.2.1 根包与 `extensions/json/`（5 个生产文件）

| 生产文件 | 覆盖状态 | 已有测试覆盖内容 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `ChronicleExtensionsBundle.kt` | **不适用** | `DynamicBundle` 资源载体。 | 无独立逻辑。 | 无需单独测试。 |
| `json/JsonExtensionManager.kt` | **完整** | `JsonExtensionManagerTest`（14 个测试）全面覆盖 `getLauncherSettingsJsonSchemaPath`、`getMetadataJsonSchemaPath`、`isLauncherSettingsJson` 与 `isMetadataJson` 的文件名、非 JSON 文件、缺失 `fileInfo`、Game/Mod/Injected 根类型分支。 | 无实质缺口（仅 `launcher-settings.json` 校验宽松注释路径均已测）。 | 维持现状即可。 |
| `json/ParadoxJsonSchemaProviderFactory.kt` | **完整** | `ParadoxJsonSchemaProviderFactoryTest`（2 个测试）验证返回 2 个 Provider 实例类型及返回列表引用稳定性。 | 无实质缺口。 | 维持现状即可。 |
| `json/ParadoxLauncherSettingsJsonSchemaProvider.kt` | **完整** | `ParadoxLauncherSettingsJsonSchemaProviderTest`（5 个测试）覆盖 `name`、`schemaType`、`schemaFile` 有效性及 `isAvailable` 正反例。 | 仅可按需补充 `schemaFile` 文本可被 JSON 解析的轻量契约检查。 | 维持现状即可。 |
| `json/ParadoxMetadataJsonSchemaProvider.kt` | **完整** | `ParadoxMetadataJsonSchemaProviderTest`（5 个测试）覆盖 `name`、`schemaType`、`schemaFile` 有效性及 `isAvailable` 正反例。 | 同上。 | 维持现状即可。 |

#### 2.2.2 `extensions/markdown/`（14 个生产文件，含 `v3.1.0` 后遗漏点专项核查）

`v3.1.0` 之后，`extensions/markdown/` 已补齐 11 个测试类与 104 个 `@Test`，覆盖了主要 PSI 引用解析、重命名、高亮检查与代码块注入路径。但逐行比对生产代码与测试代码后，仍发现以下明确遗漏测试点与架构风险：

| 生产文件 | 覆盖状态 | 已有测试覆盖内容 | `v3.1.0` 后仍存在的遗漏测试点 / 风险 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `MarkdownExtensionSettings.kt` | **缺失** | 无直接测试引用（测试直接访问 `ChronicleExtensionSettings.getInstance().state.markdown`）。 | `getInstance()` 仅返回持久化设置对象，逻辑极薄。 | 无需专门单测（或随设置测试顺带访问）。 |
| `MarkdownExtensionManager.kt` | **高（核心分支覆盖）** | `MarkdownExtensionManagerTest`（34 个测试）覆盖 `getIdentifierFromInlineCode`、`getPathInjectionInfo`、`getInjectedFileInfoFromInjectedFile`、`getCodeFenceFromInjectedFile`、`resolveInfoFromInlineCode`、`resolveTargetFromInlineCode`、`resolveTargetNameFromInlineCode`。 | 1. **`resolveTargetFromInlineCode` 遗漏**：本地化 **`preferredLocale` 偏好选区**（该分支仅在 `MarkdownInlineCodeManagerTest` 和 `MarkdownInlineCodeReferenceProviderTest` 测试，未在 `MarkdownExtensionManagerTest` 测试）；同名同时存在**定义与本地化时优先返回定义**的优先级分支。<br>2. **`resolveTargetNameFromInlineCode` 遗漏**：`ParadoxDefinitionElement` 无 `definitionInfo` 时回退 `element.name`、`ParadoxScriptScriptedVariable` 为 `null` 名回退 `""`、非 `PsiNamedElement` 回退 `""`。<br>3. **`getPathInjectionInfo` / `getInjectedFileInfoFromInjectedFile` 遗漏**：**`PARADOX_CSV` 语言与 `.csv` 文件组（`ParadoxFileGroup.Csv`）**、`path=` 首尾 `/` 裁剪（`trimFast('/')`）、多个元信息词元（如 `foo=bar path=...`）、以及宿主 Markdown 位于**真实 `Game`/`Mod` 根目录**（非 `Injected` 根）时复用宿主 `rootInfo`。<br>4. **`getCodeFenceFromInjectedFile` 遗漏**：普通非注入文件返回 `null`、非 `MarkdownCodeFence` 宿主的注入文件返回 `null`。<br>5. **架构风险**：与 `MarkdownInlineCodeManager` 长期并存重复实现。 | **平台集成测试**：在 `MarkdownExtensionManagerTest` 直接补齐上述分支。 |
| `MarkdownInlineCodeInfo.kt` | **完整** | `MarkdownInlineCodeInfoTest`（7 个测试）覆盖 `from()` 与结果一致性。 | 无实质缺口（依赖 `MarkdownExtensionManager.getIdentifierFromInlineCode`）。 | 维持现状即可（可评估是否收敛至轻量测试）。 |
| `MarkdownInlineCodeManager.kt` | **高（但生产零引用）** | `MarkdownInlineCodeManagerTest`（16 个测试）覆盖其 3 个方法。 | **注意**：该类在 `v3.1.0` 抽取后，生产扩展点仍全部调用 `MarkdownExtensionManager`，当前除本测试外生产零引用；测试存在与 `MarkdownExtensionManagerTest` 重复的维护成本。 | 建议先确定去留并收敛单一权威入口，再决定移除该类或迁移测试。 |
| `injection/MarkdownCodeFenceInjectedFileProcessor.kt` | **部分** | `MarkdownCodeFenceInjectedFileProcessorTest`（3 个测试）直接调用 `process(injectedFile)` 测注入成功、设置关闭、缺少 `path=`。 | 1. **未走 `InjectionRegistrarImplCodeInjector -> InjectedFileProcessor.EP_NAME` 端到端链路**（测试手工触发 `process()`）。<br>2. `VirtualFileService.isStubFile(vFile)` 早退分支未测。<br>3. `PARADOX_CSV` / `PARADOX_LOCALISATION` 注入后的配置上下文未测，及含非法后缀时调用 `injectFileInfo(vFile, null)` 的清理路径未显式断言。 | **平台集成测试**：补齐 `CSV`/本地化代码块与 stub 文件分支；EP 端到端链路配合 `inject` 模块测试验证。 |
| `inspections/MarkdownUnresolvedReferenceLinkInspection.kt` | **部分** | `MarkdownUnresolvedReferenceLinkInspectionTest`（3 个测试）测 `pdx.l:` 合法/未解析高亮、普通链接忽略与开关关闭。 | 未测 `pdx.s:`（定义链接）、`pdx.c:` 或文件路径类型的 `ParadoxPathReference` 链接未解析高亮。 | **平台集成测试**：补充 `pdx.s:` / 文件路径链接测试用例。 |
| `psi/MarkdownInlineCodeReferenceProvider.kt` | **完整** | `MarkdownInlineCodeReferenceProviderTest` 覆盖 3 类目标解析、`preferredLocale` 与 `resolveInlineCodes = false` 关闭返回 `null`。 | 非 `CODE_SPAN` 元素（或空白内联代码）调用 `getImplicitReference()` 返回 `null`。 | **平台集成测试**：补充 1 个无效元素返回 `null` 用例即可。 |
| `psi/MarkdownInlineCodeSymbol.kt` | **部分（存在重要 API 缺口）** | `MarkdownInlineCodeReferenceProviderTest` 测试 `documentationTarget`、`getNavigationTargets`、`targetName`、`validator()`。 | 1. **`createPointer()`（含元素删除/失效后 `dereference()` 返回 `null`）完全未测**。<br>2. **`symbol.presentation()` 完全未测**（现有测试仅测了 `documentationTarget.computePresentation()`）。<br>3. **`usageHandler`、`maximalSearchScope`、`equals()`、`hashCode()`、`toString()` 均未测**。 | **平台集成测试**：在 `MarkdownInlineCodeReferenceProviderTest` 或新增 `MarkdownInlineCodeSymbolTest` 补齐符号完整契约。 |
| `psi/MarkdownInlineCodeSymbolReference.kt` | **部分** | `MarkdownInlineCodeReferenceProviderTest` 通过 `Provider` 间接测了正常解析。 | 1. **未传 `rangeInElement` 时回退 `TextRange(0, element.textLength)` 未测**。<br>2. **`resolveReference()` 解析不到目标时直接返回 `emptyList()` 未测**。 | **平台集成测试**：直接构造 `MarkdownInlineCodeSymbolReference` 测试默认范围与空集合返回。 |
| `refactoring/rename/MarkdownInlineCodeRenameUsageSearcher.kt` | **部分** | `MarkdownInlineCodeRenameUsageSearcherTest`（2 个测试）+ `MarkdownInlineCodeReferenceProviderTest` 覆盖无名元素、封装变量/定义/本地化收集与 `ModelUpdater`。 | 1. **`parameters.target` 非 `MarkdownInlineCodeSymbol` 时早退 `emptyList()` 未测**。<br>2. **声明用法 `MarkdownInlineCodeDeclarationUsage` 的 `createPointer()`、`equals()`、`hashCode()` 未测**。<br>3. 同一目标同时在脚本/本地化引用与多个 Markdown 文件内联代码中被重命名时的多文件用法收集未测。 | **平台集成测试**：在 `MarkdownInlineCodeRenameUsageSearcherTest` 补充上述分支。 |
| `refactoring/rename/MarkdownInlineCodeRenameValidator.kt` | **完整** | `MarkdownInlineCodeRenameValidatorTest`（14 个测试）全面覆盖 3 类目标名称校验、非目标兜底与 `Symbol` 集成。 | 无实质缺口（仅本地化含不支持字符的负例可顺带补齐）。 | 维持现状即可。 |
| `references/MarkdownInlineCodeReference.kt` | **完整** | `MarkdownInlineCodeReferenceTest`（7 个测试）覆盖 `resolve()`、有效/失效目标、`rangeInElement` 不含 `@`、及 4 种 `handleElementRename` 场景。 | 无实质缺口。 | 维持现状即可。 |
| `references/MarkdownInlineCodeReferencesSearcher.kt` | **部分** | `MarkdownInlineCodeReferencesSearcherTest`（3 个测试）覆盖封装变量与本地化搜索、前缀不匹配过滤。 | 1. **`ParadoxDefinitionElement`（定义元素）在 `MarkdownInlineCodeReferencesSearcherTest` 中缺乏直接搜索用例**（仅被重命名集成测试间接走过）。<br>2. 非目标 PSI 类型早退、偏移不在 `rangeInElement` 内过滤、定义无 `definitionInfo` 跳过分支未测。 | **平台集成测试**：在 `MarkdownInlineCodeReferencesSearcherTest` 补充定义搜索与边界过滤。 |
| `references/MarkdownLinkReferenceContributor.kt` | **完整** | `MarkdownLinkReferenceContributorTest`（4 个测试）覆盖 `pdx.l:` 解析/未解析、普通链接忽略与设置开关关闭。 | 多链接或 `pdx.s:` 链接目标解析（参考检查侧一起补齐即可）。 | 维持现状即可。 |

#### 2.2.3 `extensions/diagram/`（43 个生产文件）

| 子包 / 文件 | 文件数 | 覆盖状态 | 已有测试覆盖内容 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|---|
| `ChronicleDiagramBundle.kt`、`_reflectionAccessors.kt`、`DiagramElementManagerEx.kt`、`ParadoxDiagramEdge.kt`、`ParadoxDiagramNode.kt`、`ParadoxRelationshipManager.kt` | 6 | **不适用** | 资源 Bundle、反射私有字段委托、极薄基类与空关系实现（`ParadoxDiagramNode.getTooltip` 有轻量逻辑）。 | 无实质可测业务逻辑。 | 无需单独测试。 |
| `ParadoxDiagramModels.kt` | 1 | **完整** | `ParadoxDiagramModelTest` + `ParadoxDiagramElementManagerTest` 覆盖模型属性、`cardAssets` 缓存与 `getDiagramNodeModel` 读取。 | `getDiagramNodeModel` 在非 `ParadoxDiagramDataModel` 或元素不存在时返回 `null`。 | 纯单测/轻量测试即可补齐微缺口。 |
| `OrderedDiagramNodeContentManager.kt` | 1 | **缺失** | 无任何测试。 | **`_enabledCategories` 按 `contentCategories` 索引顺序而非字典序排序**、`isCategoryEnabled` / `setCategoryEnabled` / `getEnabledCategories` 开关切换。 | **高性价比纯单元测试**：构造轻量子类即可验证有序性。 |
| `ParadoxRootVfsResolver.kt` | 1 | **缺失** | 无任何测试。 | `getQualifiedName()`（`MetadataBased` 返回根路径 vs 非法/`null`）、`resolveElementByFQN()`（存在目录返回 `PsiDirectory` vs 不存在返回 `null`）。 | **轻量平台测试**：无需 Diagram UI，依赖项目与 `ChronicleTestScope` 即可测试。 |
| `ParadoxDiagramDataModel.kt` | 1 | **极少** | `ParadoxDiagramDataModelTest` 仅测 `refreshDataModel` 不在外部持读锁。 | `getNodeName()`、`addElement()`、`dispose()` 清理、`schedulePresentationRefresh()` 防重入合并与 disposed 保护、`cleanAllNodeAndEdges()`。 | **轻量平台测试**：可在 `ParadoxDiagramDataModelTest` 补充。 |
| `ParadoxDiagramElementManager.kt` | 1 | **缺失** | 无直接测试。 | `findInDataContext()` 对 `MetadataBased` 与 `gameType` 匹配过滤、`isAcceptableAsNode()`、`getEditorTitle()`、`getElementTitle()`。 | **轻量平台测试**：使用 `SimpleDataContext` 即可验证。 |
| `provider/ParadoxDiagramProvider.kt`、`ParadoxDefinitionDiagramProvider.kt` | 2 | **缺失** | 仅其 `Node` 辅助在局部测试中隐式使用。 | **`DataModel.showNodeBySettings()`（单值与集合多分支过滤）**、`DataModel.getDefinitions()`（`scopeType` 在 `File`/其他/非脚本宿主下的选择逻辑）、`Node.getTooltip()`。 | **高性价比纯单测 + 轻量平台测试**：`showNodeBySettings` 为纯集合过滤逻辑，适合单测覆盖。 |
| `provider/ParadoxEventTreeDiagramProvider.kt` | 1 | **部分** | `ParadoxDiagramElementManagerTest` 覆盖 `ElementManager` 零读锁读取预加载模型。 | **`DataModel.updateDataModel()`（事件节点收集、调用边 `Relations.Invoke` 构建、属性预加载 `preloadData`）**、`NodeContentManager.isInCategory()`、`ElementManager.getItemIcon()` 与无读锁非 `ParadoxScriptProperty` 回退。 | **高价值轻量平台测试**：可复用 `features/diagram` 测试数据构造最小事件树验证节点、边与类别过滤。 |
| `provider/ParadoxTechTreeDiagramProvider.kt` | 1 | **部分** | `ParadoxDiagramElementManagerTest` 覆盖 `ElementManager` 零读锁组装卡片；`ParadoxDiagramModelTest` 覆盖边框色工厂。 | **`DataModel.updateDataModel()`（前置科技边 `Relations.Prerequisite`、循环科技自环边 `Relations.Repeat` 的 `max level: inf` / `max level: N` 逻辑、`showPresentation` 开关控制第 5 步预物化）**、`NodeContentManager.isInCategory()`、`ElementManager.buildPresentation()` 在 EDT/读锁下懒调度后台物化而不阻塞。 | **高价值轻量平台测试**：重点覆盖边关系生成与后台懒物化并发保护。 |
| `provider/ParadoxDefinitionDiagramProviders.*.kt`（9 文件） | 9 | **极少（仅 Stellaris 边框色）** | `ParadoxDiagramModelTest` 测 `StellarisTechTreeDiagramProvider.Factory.resolveNodeBorderColor`；`ParadoxDiagramElementManagerTest` 实例化两个 Stellaris Provider。 | 9 个分游戏 `DataModel.showNode(definition, settings)` 过滤逻辑（含 Stellaris 科技树按 `tier`/`area`/`category`/`attribute` 4 维过滤，以及 Eu5/Vic3 扩展的 `itemPropertyKeys`）、`StellarisTechTreeDiagramProvider.ColorManager`。 | **参数化轻量平台测试**：建议覆盖全 9 个分游戏 Provider 的 ID/名称/设置联动与典型 `showNode` 过滤。 |
| `settings/ParadoxDiagramSettings.kt`、`ParadoxEventTreeDiagramSettings.kt`、`ParadoxTechTreeDiagramSettings.kt` & 分游戏设置（9 文件） | 12 | **缺失** | 无任何测试引用。 | `retainSettings()`（保留已有键布尔状态、补全新增键默认 `true`、剔除过期键）；**特别风险：`ParadoxDiagramSettings.Stellaris.kt` 第 98 行在配置 `attributes` 时误写了 `settings.area.retainSettings(attributes)`（而非 `settings.attribute.retainSettings(attributes)`）**，反映该区域缺乏测试保护。 | **中等优先级纯单测/轻量测试**：`retainSettings` 易单测；`groupBuilder` UI DSL 仅作轻量构造校验即可。 |
| `actions/`（3）、`components/`（1）、`extras/`（2）、`settings/ChronicleDiagramSettingsConfigurable.kt`（1） | 7 | **缺失** | 无任何测试。 | `ParadoxDiagramChangeScopeTypeAction`、`ParadoxDiagramScopeTypesActionGroup`、`ParadoxDiagramOpenSettingsAction`、`DiagramNodeItemComponentEx`（依赖私有字段反射 `myLeft`/`myRight`）、`DiagramExtrasEx`（依赖私有字段 `myItemComponent`）、`ParadoxDiagramExtras`（yWorks 布局器与工具栏扩展）、`ChronicleDiagramSettingsConfigurable`。 | **高商业版 Diagram UI 胶水，不建议强写测试**（仅 `ParadoxDiagramChangeScopeTypeAction` 的 `scopeType` 推导若后续抽离可单测）。 |

---

### 2.3 `icu.windea.pls.integrations`（29 个生产文件）

#### 2.3.1 根包 `integrations/`（4 个生产文件）

| 生产文件 | 覆盖状态 | 已有测试覆盖内容 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `ChronicleIntegrationsBundle.kt`、`ExternalToolDownloadDescriptor.kt`、`ExternalToolProvider.kt` | **不适用** | Bundle、7 属性纯 `data class`、接口。 | 无独立逻辑。 | 无需单独测试。 |
| `ExternalToolDownloadService.kt` | **部分（离线仅测 `check`）** | `ExternalToolDownloadServiceTest`（纯单测，2 个测试）覆盖 `check()`；`ExternalToolDownloadTest`（外部受限）覆盖真实工具下载。 | 1. **`download()` 在非空目录调用时 `require(check(targetDirectory))` 抛 `IllegalArgumentException`（可离线直测）**。<br>2. **`download()` 成功落位与解压后缺失目标可执行文件抛 `IllegalStateException`（可用本地 `file://` URI 或本地临时文件做离线单测）**。 | **纯单元测试 / 轻量平台测试**：不依赖外网即可覆盖 `download` 核心异常处理与流程编排。 |

#### 2.3.2 `integrations/images/`（7 个生产文件）

| 生产文件 | 覆盖状态 | 已有/间接测试覆盖内容 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `ImageToolConstants.kt`、`ImageToolProvider.kt`、`ImageToolSettings.kt` | **不适用（极薄载体）** | 接口、设置委托与常量提示（`Texconv.pathTip`、`Magick.pathTip`）。 | `pathTip` 逻辑极薄。 | 无需单独测试。 |
| `ImageToolService.kt` | **部分（跨包 + 外部）** | `Issue396Test`（6 个测试）覆盖 `read()` 在 EDT/readAction/`strictContext`/池化线程及 `convertImageFormat(InputStream)` 在 EDT 跳过；`ImageFormatConversionTest` 覆盖 EDT 下同格式 `convertImageFormat(Path)` no-op。 | 1. **`findTool()` 多可用 Provider 时选择最后一个（`findLast`）**。<br>2. **`convertImageFormat(Path, Path)` 在 EDT/readAction 跳过与 `strictContext` 抛错**。<br>3. **`doRead` / `doConvertImageFormat` 抛非取消异常时的 `warnedStacks` 日志去重与异常重抛、`CancellationException` 传播、`dispose()`**。 | **高价值轻量平台测试**：复用 `Issue396Test` 的 `ExtensionTestUtil.maskExtensions` 测试替身即可全离线覆盖。 |
| `providers/CommandLineBasedImageToolProvider.kt` | **部分** | `CommandLineBasedImageToolProviderTest`（5 个测试）覆盖 `read` 与 `convertImageFormat(InputStream)` 的 SHA-256 缓存复用、损坏缓存重建、内容变更失效与节流 Touch。 | 1. **`isAvailable()` 组合判断（`isEnabled && isSupported && isValid`）**。<br>2. **并发锁 `cachePathLocks` 对同一 `cachePath` 并发解码的 Single-flight double-check**。<br>3. **`decodeCachedImage()` 轻校验通过但解码抛异常时删缓存并返回 `null` 回退重建**。<br>4. **外部命令输出不合法抛 `IllegalStateException("Invalid image file after conversion")`、以及 `convertImageFormat(Path, Path)` 失败删除 `targetPath`**。 | **轻量平台测试**：直接在 `CommandLineBasedImageToolProviderTest` 使用测试子类即可 100% 离线覆盖。 |
| `providers/MagickToolProvider.kt` | **仅外部受限测试** | `ImageFormatConversionTest.magickStrategy_matrix_test` & `ImageToolProviderExternalTest.magickStrategy_jpgToPng_test`（均受 `ChronicleAssume.includeExternalTools()` 门控）。 | **离线逻辑 0 测试**：`isEnabled()`、`isSupported()`、`getExecutablePath()`（未配置返回 `null` vs 配置解析）、`validateExecutablePath()`（常规文件 vs 目录/不存在）、`doConvertImageFormat` 未配置路径抛 `IllegalStateException`、命令非零退出码/缺失输出文件异常处理。 | **高价值离线测试**：前三项纯配置/文件逻辑可直接离线测；进程错误分支可用跨平台轻量脚本或封装测试覆盖。 |
| `providers/TexconvToolProvider.kt` | **极少（主要外部受限）** | `ImageFormatConversionTest.noOpToolProvider_test` 测同格式直拷；`texconvStrategy_*` 受 `ChronicleAssume` 门控。 | **离线逻辑缺口**：`isEnabled()`、`isSupported()`（`SystemInfo.isWindows`）、`getExecutablePath()`（配置路径优先 vs 默认 `texconvExePath` 回退）、**`validateExecutablePath()` 对文件名须为 `texconv`（忽略大小写）且为常规文件的严格校验**、以及同名输出文件 `moveTo(targetPath)` 与异常分支。 | **高价值离线测试**：`validateExecutablePath` 与 `getExecutablePath` 非常适合作为离线单测补充。 |

#### 2.3.3 `integrations/lints/`（14 个生产文件）

| 生产文件 | 覆盖状态 | 已有/间接测试覆盖内容 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `LintRequest.kt`、`LintResult.kt`、`LintToolProvider.kt`、`LintToolSettings.kt`、`LintToolConstants.kt` | **不适用（载体/接口/常量）** | 接口、轻量默认属性与设置委托、`LintToolConstants` 提示路径。 | 仅 `LintToolConstants.pathTip`/`confPathTip` 含轻量拼接。 | 无需单独测试。 |
| `LintHighlightSeverity.kt` | **缺失** | 无任何测试引用。 | `getAll()`（5 项）、`getAllSpecific()`（排除 `Merged` 剩 4 项）、各枚举值 `level`/`displayName`/`icon` 映射。 | **轻量平台测试**：无外部依赖。 |
| `TigerLintToolUtil.kt` | **缺失** | 无任何测试引用。 | **`getHighlightSeverity()`、`getConfiguredHighlightSeverity()`（5×3 = 15 种 `Severity × Confidence` 配置属性绑定）、`getDefaultHighlightSeverity()`（15 种默认映射矩阵）、`getConfidenceDisplayName()` / `getSeverityDisplayName()`**。 | **高价值纯单测/轻量平台测试**：纯规则映射，可 100% 参数化覆盖。 |
| `TigerLintResult.kt` | **部分（仅双重门控）** | 仅 `Issue396TigerLintTest` 调用 `fromPath()`（且同时受外部工具 + 本地 CK3 游戏目录双重门控）。 | 1. **`computeItemGroups()` 核心聚合与跨文件拆分逻辑**（单路径直接聚合 vs 同一 `Item` 含多个不同路径 `locations` 时按路径分组拆分出保留对应 `locations` 的新 `Item`、路径标准化）。<br>2. `fromPath()` 命中与不存在返回 `null`。<br>3. **`kotlinx.serialization` JSON 反序列化（含 `Severity`/`Confidence` 枚举及可空字段）**。 | **极高性价比纯单元测试**：不依赖任何平台服务或外部工具，仅需 JSON 样本与对象构造即可 100% 覆盖。 |
| `TigerLintRequest.kt` | **缺失** | 仅被 `Issue396TigerLintTest` 构造。 | **自定义 `equals()` 与 `hashCode()` 契约**（故意忽略 `workingDirectory` 与 `rootFile` 字段，直接决定 `TigerLintToolService` 缓存与锁键命中）。 | **纯单元测试**：用虚拟/临时 `VirtualFile` 验证相等性与哈希一致性。 |
| `TigerConfFileChangeCollector.kt` & `TigerConfFileListener.kt` | **缺失** | 无任何测试引用。 | 1. **6 种 `VFileEvent` 处理**（`Create`、`Delete`、`Copy`、`Move`、`PropertyChange(PROP_NAME)`、`ContentChange`）与非 `.conf` 文件忽略。<br>2. 按已启用 `TigerLintToolProvider` 的配置文件名（自定义 `confPath.name` vs 默认 `${provider.name}.conf`）过滤。<br>3. **`afterVfsChange()` 仅递增匹配游戏类型的 `ModificationTracker`**。 | **高价值轻量平台测试**：可用 `ExtensionTestUtil.maskExtensions` + 轻量 `VFileEvent` 桩离线验证全事件分支。 |
| `TigerLintToolService.kt` | **部分（仅双重门控）** | 仅 `Issue396TigerLintTest`（默认跳过）覆盖 `collectRequest` 与 `getTigerLintResult` 单一成功路径。 | 1. **`collectRequest()` 全部早退分支**：全局未启用、非 `ParadoxLanguage`、无 `fileInfo`、非 `ParadoxRootInfo.Mod`、`disableTiger == true`、无可用工具、无可执行路径、`DescriptorModBased` vs `MetadataJsonBased` 的 `modPath` 差异。<br>2. **`validateRootDirectory()` 无可用工具抛 `UnsupportedOperationException`、EDT/readAction 的 `strictContext` 行为**。<br>3. **`getTigerLintResult()` 缓存命中、`ModificationTracker` 失效、`lintResultStatuses` 失败通知防重去重**、`dispose()`。 | **高价值轻量平台测试**：使用模拟 `LintToolProvider` 即可脱离真实 Tiger 可执行文件覆盖几乎全部服务逻辑。 |
| `providers/CommandLineBasedLintToolProvider.kt` & `providers/TigerLintToolProvider.kt` | **部分（仅外部门控且缺 2 个游戏）** | `LintToolProviderExternalTest`（外部工具门控）仅测试了 `Ck3`、`Ir`、`Vic3` 的路径与可用性。 | 1. **`Eu5` 与 `Hoi4` 两个 `v3.1.0` 新增 Provider 零测试覆盖**。<br>2. **离线路径校验逻辑**：`isEnabled`/`isSupported`/`validateExecutablePath`（文件名匹配 + 常规文件）、`validateConfPath`（`.conf` 扩展名 + 常规文件）完全可离线测而无需下载真实二进制。<br>3. **`validateRootDirectory()`**：非 `TigerLintRequest` 抛 `IllegalArgumentException`、命令参数拼装（`--json`/`--config`/`--game`）、非零退出码与 JSON 反序列化失败异常。 | **离线平台测试**：拆分并下沉路径校验为离线测试，补齐 `Eu5`/`Hoi4`，并用轻量假脚本/替身覆盖参数与 JSON 解析错误。 |

#### 2.3.4 `integrations/translation/`（4 个生产文件）

| 生产文件 | 覆盖状态 | 已有测试覆盖内容 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `TranslationToolConstants.kt`、`TranslationToolProvider.kt` | **不适用** | 常量对象与扩展点接口。 | 无独立逻辑。 | 无需单独测试。 |
| `TranslationToolService.kt` | **缺失（0 测试）** | 无任何测试引用。 | 1. `findTool()` 选择最后一个可用 `TranslationToolProvider`。<br>2. 两个 `translate` 重载在无可用工具时抛 `UnsupportedOperationException`。<br>3. 正常委托返回值、异常日志去重（`warnedStacks`）与重抛、`CancellationException` 传播、`dispose()`。 | **高性价比轻量平台测试**：通过 `ExtensionTestUtil.maskExtensions(TranslationToolProvider.EP_NAME, ...)` 注入测试替身即可 100% 离线覆盖。 |
| `providers/TranslationPluginToolProvider.kt` | **缺失（0 测试）** | 无任何测试引用。 | 依赖第三方插件 `cn.yiiguxing.plugin.translate` 的 `TranslateService`（需切换到 `Dispatchers.UI` 并通过 `TranslateListener` 回调恢复协程）及 `toLang` 语言码映射。 | **外部插件重度耦合胶水（不建议强写端到端 UI 测试）**：仅 `toLang` 映射若后续抽为纯辅助可单测，端到端调用不建议纳入常规离线 CI。 |

---

## 三、既有测试结构规范审计（重点）

依据仓库测试规范（参见 [testing.md](../guidelines/testing.md)），对目标包下全部 29 个既有测试类（共 225 个 `@Test`）逐一核查**测试方法与测试点“一对多”问题**、**`@see <TestTarget>` 标注**、**`// region ... // endregion` 分组注释**以及**稳定性/夹具选型问题**（目标原则为测试方法与测试点“一对一”或“多对一”）。

### 3.1 逐类规范审计总表

| 测试类 | `@Test` 数 | 基类 / 形态 | `@see` 标注状态 | `// region` 分组 | “一对多”方法数 | 主要结构 / 稳定性隐患 |
|---|---|---|---|---|---|---|
| `ImageCacheCleanerTest` | 8 | 纯 JUnit4 | 齐备（`ImageCacheCleaner`） | 缺失 | 1/8（轻度） | 前 3 个方法建 `build/tmp` 目录前未执行 `deleteQuietly`，重复运行易受残留文件污染。 |
| `ImageFormatConversionTest` | 6 | `BasePlatformTestCase` | 基本齐备（可补 `ImageService`、`ImageToolService`） | 缺失 | 3/6（严重） | **未调用 `ImageContext.init()`，单独执行时依赖隐式 SPI 初始化**；矩阵循环与 `ConvertImageFormatActionTest` 高度重叠。 |
| `ImageMetadataServiceTest` | 9 | `BasePlatformTestCase`, `ChronicleTestScope` | 不完整（缺 `ImageMetadataReader`） | 仅 Helpers 分组 | 0/9 | 拆分粒度优秀；`getMetadataOrNull_invalidImage_test` 写入临时坏文件后未清理。 |
| `ImageRenderServiceTest` | 27 | `BasePlatformTestCase` | 不完整（缺 `ImageDescriptor`、`ImageRenderSession`） | 缺失（594 行） | 5/27 | 用例众多却完全未分 `region`；2 个 `removeImage`/`replaceImage` 用例实质在测 `DocumentationBuilder`。 |
| `ImageServiceTest` | 5 | `BasePlatformTestCase` | 不完整（缺 `DefaultImageSupport`） | 缺失 | 3/5 | 部分测试与 `ImageFormatConversionTest`、`ImageToolProviderExternalTest` 重叠。 |
| `ConvertImageFormatActionTest` | 16 | `BasePlatformTestCase` | 齐备（`ConvertImageFormatAction`、`ConvertImageFormatDialog`） | 齐备（8 组） | 5/16 | 矩阵测试（25 组合循环）耦合多对多断言；`dialog_default_target_format_test` 一测三场景。 |
| `ParadoxDiagramModelTest` | 3 | 纯 JUnit4 | 齐备 | 缺失 | 2/3 | 颜色方法把多个分支合并在同一 `@Test` 中断言。 |
| `ParadoxDiagramDataModelTest` | 1 | `BasePlatformTestCase` | 齐备 | 无需（仅 1 方法） | 0/1 | 规范良好。 |
| `ParadoxDiagramElementManagerTest` | 2 | `BasePlatformTestCase`, `ChronicleTestScope` | 齐备 | 仅 Helpers 分组 | 1/2（轻度） | 事件树管理器单方法同时验证 4 个 UI 数据获取接口。 |
| `JsonExtensionManagerTest` | 14 | `JsonTestBase` | 齐备 | 齐备（3 组） | 0/14 | 标杆级规范（一对一清晰，分组完整）。 |
| `ParadoxJsonSchemaProviderFactoryTest` | 2 | `BasePlatformTestCase` | 齐备 | 缺失 | 0/2 | 规范良好。 |
| `ParadoxLauncherSettingsJsonSchemaProviderTest` | 5 | `JsonTestBase` | 齐备 | 缺失 | 0/5 | 规范良好，可补 `region`（或保持精简）。 |
| `ParadoxMetadataJsonSchemaProviderTest` | 5 | `JsonTestBase` | 齐备 | 缺失 | 0/5 | 同上。 |
| `MarkdownExtensionManagerTest` | 34 | `MarkdownTestBase` | 齐备 | 齐备（7 组） | 0/34 | 标杆级规范（34 个方法全部严格一对一，region 清晰）。 |
| `MarkdownInlineCodeInfoTest` | 7 | `MarkdownTestBase` | 齐备 | 齐备（1 组） | 0/7 | 继承了全量加载 Stellaris CWT 规则的 `MarkdownTestBase`，对纯解析测试偏重。 |
| `MarkdownInlineCodeManagerTest` | 16 | `MarkdownTestBase` | 齐备 | 齐备（3 组） | 0/16 | 被测类生产零引用，存在与 `MarkdownExtensionManagerTest` 的双轨测试负担。 |
| `MarkdownCodeFenceInjectedFileProcessorTest` | 3 | `MarkdownTestBase` | 齐备 | 缺失 | 1/3（轻度） | `testProcess_injectsFileInfoAndConfigContext` 同时测注入元数据与下游脚本配置上下文。 |
| `MarkdownUnresolvedReferenceLinkInspectionTest` | 3 | `MarkdownTestBase` | 齐备 | 缺失 | 1/3（轻度） | 规范良好。 |
| `MarkdownInlineCodeReferenceProviderTest` | 11 | `MarkdownTestBase` | 基本齐备（可补 `MarkdownInlineCodeSymbolReference`） | 齐备（4 组） | 1/11 | `testInlineCodeSymbol_documentationAndNavigation` 一对多；`collectRenameUsages` 辅助方法与 `MarkdownInlineCodeRenameUsageSearcherTest` 重复。 |
| `MarkdownInlineCodeRenameUsageSearcherTest` | 2 | `MarkdownTestBase` | 齐备 | 缺失 | 1/2 | `testCollectSearchRequests_includesDeclarationAndReferences` 混测收集与执行 `ModelUpdater` 更新。 |
| `MarkdownInlineCodeRenameValidatorTest` | 14 | `MarkdownTestBase` | 齐备 | 齐备（5 组） | 2/14 | `testOtherTarget_acceptsAnyNonEmptyName` 与 `testSymbolValidator` 混测合法与非法名称。 |
| `MarkdownInlineCodeReferenceTest` | 7 | `MarkdownTestBase` | 齐备 | 齐备（2 组） | 0/7 | 标杆级规范。 |
| `MarkdownInlineCodeReferencesSearcherTest` | 3 | `MarkdownTestBase` | 齐备 | 缺失 | 0/3 | 缺少 `ParadoxDefinitionElement` 测试。 |
| `MarkdownLinkReferenceContributorTest` | 4 | `MarkdownTestBase` | 齐备 | 缺失 | 0/4 | 规范良好。 |
| `ExternalToolDownloadServiceTest` | 2 | 纯 JUnit4 | 齐备 | 缺失 | 1/2 | `setUp()` 创建临时目录但缺少 `@After` 清理。 |
| `ExternalToolDownloadTest` | 5 | `BasePlatformTestCase` | 齐备 | 缺失 | 0/5 | 仅受外部工具与 OS 门控，规范较好。 |
| `CommandLineBasedImageToolProviderTest` | 5 | `BasePlatformTestCase` | 齐备 | 缺失 | 1/5 | 继承 `BasePlatformTestCase` 但未使用 `project`/`myFixture`（仅隐式依赖 `Application` 下的 `ProgressManager`）。 |
| `ImageToolProviderExternalTest` | 3 | `BasePlatformTestCase` | 齐备 | 缺失 | 0/3 | **`@Before` 全局调用 `ChronicleAssume.includeExternalTools()`，导致纯内置 `defaultStrategy_jpgToPng_test` 在常规运行中被误跳过**。 |
| `LintToolProviderExternalTest` | 3 | `BasePlatformTestCase` | 齐备 | 缺失 | 3/3（严重） | 3 个测试均将“外部工具下载”与“完全可离线测的 `validateExecutablePath`/`validateConfPath`/`isAvailable`”捆绑在同一个外部测试方法内。 |

> 跨包相关测试简况：`Issue396Test`（6 `@Test`）拆分粒度严格一对一，建议补充 `// region`；`Issue396TigerLintTest`（2 `@Test`）与 `Issue464Test`（4 `@Test`）KDoc 与注释符合回归规范；`ParadoxImageServiceTest`（11 `@Test`）`isImageFile_test` 同时测正反例且缺 `// region`。

### 3.2 “一对多”测试方法明细与拆分建议

1. **`ImageCacheCleanerTest.cleanup_removesEmptyDirectories_test`**（轻度）
   - **现状问题**：同时测试“嵌套空目录被自底向上删除”与“根目录、`_tmp`、`_tool` 空目录被保留”。
   - **拆分建议**：保持“清空目录后仅清理普通空目录”为主断言，将“保留空的 `_tmp` 与 `_tool` 特殊目录”拆为 `cleanup_preservesSpecialDirectoriesWhenEmpty_test`。

2. **`ImageFormatConversionTest`（3 个一对多方法）**
   - **`defaultStrategy_matrix_test`**：单方法嵌套循环测试 16 个格式组合（含 12 个成功与 4 个失败）。建议拆分为 `defaultStrategy_supportedConversions_test` 与 `defaultStrategy_toDds_unsupported_test`（或参数化）。
   - **`texconvStrategy_matrix_test` & `magickStrategy_matrix_test`**：各自在单方法中循环 16 个组合，建议按常规标准格式转换与 DDS/TGA 转换拆为独立 `@Test`（或收敛与 `ConvertImageFormatActionTest` 的重复矩阵）。

3. **`ImageRenderServiceTest`（5 个一对多方法）**
   - **`descriptorStrategy_test`**：同时断言 `Direct` 与 `Delegated` 两种模式及其格式推导。建议拆分为 `descriptorStrategy_direct_test` 与 `descriptorStrategy_delegated_test`。
   - **`canResolve_test`**：同时测试 `Path`、`String`、`ImageDescriptor` 3 个重载的正向存在与负向缺失（6 组断言）。建议拆分为 `canResolve_existingFile_test` 与 `canResolve_missingFile_test`（或按重载拆分）。
   - **`renderImage_test`**：同时验证渲染产出、缓存查询命中以及 `ImageMetadataService` 读取结果。建议拆出元数据检查或将其聚焦于渲染与文件产出。
   - **`getCachedImagePath_delegatedTouch_test`**：同一方法测“超过 1 天刷新 mtime”与“1 天内不刷新 mtime”两个独立时间分支。建议拆分为 `getCachedImagePath_delegatedTouchRefreshesAfterOneDay_test` 与 `getCachedImagePath_delegatedTouchSkipsWithinOneDay_test`。
   - **`createImageIcon_heightLimitAppliesOnCacheHit_test`**：同时验证“命中内存缓存但超限返回 `null`”与“命中内存缓存且未超限复用同实例”。建议拆分为 `createImageIcon_cacheHitExceedsHeightLimitReturnsNull_test` 与 `createImageIcon_cacheHitWithinHeightLimitReusesInstance_test`。

4. **`ImageServiceTest`（3 个一对多方法）**
   - **`convertImageFormat_toTga_test`** & **`convertImageFormat_standardFormats_test`**：各自在单方法循环 4 种源格式，建议按独立格式或参数化拆分，避免首个格式失败掩盖后续格式结果。
   - **`convertImageFormat_roundTrip_test`**：连续测试 `png -> tga` 与 `tga -> png` 两段转换（属同链路往返验证，可保留或拆为 `tgaToPng` 独立用例）。

5. **`ConvertImageFormatActionTest`（5 个一对多方法）**
   - **`defaultStrategy_matrix_test` / `texconvStrategy_matrix_test` / `magickStrategy_matrix_test`**：各自循环 `5×5 = 25` 组格式对，建议与 `ImageFormatConversionTest` 去重收敛，或按“支持/不支持”拆解。
   - **`update_visibility_test`**：同方法验证 6 种图片格式可见与 `.txt` 不可见，建议拆分为 `update_visibleForSupportedImages_test` 与 `update_hiddenForNonImageFile_test`。
   - **`dialog_default_target_format_test`**：同方法依次测试 3 套独立分支（无记忆且源为 PNG 改推 DDS、记忆 JPG 优先、源 `.jpeg` 规范化后回避回退 PNG），建议拆分为 3 个独立 `@Test`。

6. **`ParadoxDiagramModelTest`（2 个一对多方法）**
   - **`nodeBorderColor_bySubtypes`**：同时验证 `dangerous+rare`、`dangerous`、`rare` 三种组合。建议拆分为 `nodeBorderColor_dangerous_test`（含优先级覆盖 `rare`）与 `nodeBorderColor_rare_test`。
   - **`nodeBorderColor_byArea`**：同时验证 `physics`、`society`、`engineering` 与 `null` 四个分支，建议拆分为对应分支测试或使用参数化。

7. **`ParadoxDiagramElementManagerTest.eventElementManager_readsPreloadedModelWithoutReadAccess`**（轻度）
   - **现状问题**：在同一池化线程中验证了 `getElementTitle`、`getNodeItems`、`getItemName`、`getItemComponent` 4 个方法的无锁行为。
   - **拆分建议**：保持聚焦或按“标题与属性列表”与“展示名称组件”拆为两个方法。

8. **`MarkdownCodeFenceInjectedFileProcessorTest.testProcess_injectsFileInfoAndConfigContext`**（轻度）
   - **现状问题**：同一方法内既断言 `ParadoxAnalysisInjectionManager.getInjectedFileInfo` 注入元数据，又断言下游 PSI 规则上下文解析。
   - **拆分建议**：可保留为端到端集成用例，或拆分为“注入文件元数据”与“解析注入块规则上下文”。

9. **`MarkdownUnresolvedReferenceLinkInspectionTest.testInspection_validAndUnresolvedLinks`**（轻度）
   - **现状问题**：同一文档内同时验证合法链接不报警告与未解析链接报警告两条对照预期。
   - **拆分建议**：可保留为正反对照高亮用例，或拆分为 `testInspection_validLink` 与 `testInspection_unresolvedLink`。

10. **`MarkdownInlineCodeReferenceProviderTest.testInlineCodeSymbol_documentationAndNavigation`**
    - **现状问题**：同一方法耦合了 `documentationTarget`（含 `computePresentation()`）、`getNavigationTargets()` 与 `targetName` 三个独立接口能力。
    - **拆分建议**：拆分为 `testInlineCodeSymbol_documentationTarget`、`testInlineCodeSymbol_navigationTargets` 与 `testInlineCodeSymbol_targetName`（并在此 region 补测 `symbol.presentation()`、`createPointer()`、`equals`/`hashCode`）。

11. **`MarkdownInlineCodeRenameUsageSearcherTest.testCollectSearchRequests_includesDeclarationAndReferences`**
    - **现状问题**：同方法同时验证“收集声明与内联代码引用”以及“执行 `ModelUpdater.updateModel` 修改源文件”。
    - **拆分建议**：拆分为 `testCollectSearchRequests_includesDeclarationAndReferences`（仅断言收集到的用法与文本范围）与 `testDeclarationModelUpdater_renamesTargetElement`。

12. **`MarkdownInlineCodeRenameValidatorTest`（2 个一对多方法）**
    - **现状问题**：见下。
    - **拆分建议**：`testOtherTarget_acceptsAnyNonEmptyName` 拆分为 `testOtherTarget_validName` 与 `testOtherTarget_emptyName`；`testSymbolValidator` 拆分为 `testSymbolValidator_validName` 与 `testSymbolValidator_invalidName`。

13. **`ExternalToolDownloadServiceTest.check_empty_test`**
    - **现状问题**：同方法混测“空目录/空文件返回 `true`”与“非空文件/非空目录返回 `false`”。
    - **拆分建议**：拆分为 `check_emptyDirAndFile_returnsTrue_test` 与 `check_nonEmptyDirAndFile_returnsFalse_test`。

14. **`CommandLineBasedImageToolProviderTest.read_cacheHit_touchesThrottled_test`**
    - **现状问题**：同方法混测“超过 1 天刷新 mtime”与“1 天内节流不刷新 mtime”。
    - **拆分建议**：拆分为 `read_cacheHit_touchesAfterOneDay_test` 与 `read_cacheHit_skipsTouchWithinOneDay_test`。

15. **`LintToolProviderExternalTest`（3/3 全部一对多）**
    - **现状问题**：`ck3TigerToolProvider_test`、`irTigerToolProvider_test`、`vic3TigerToolProvider_test` 通过 `assertTigerProvider` 把外部下载、可用性开关判断、可执行文件路径正反校验与 `.conf` 文件正反校验全部打包在同一外部测试方法中，导致纯离线可测的校验逻辑也被锁死在 `ChronicleAssume.includeExternalTools()` 门控之后。
    - **拆分建议**：将 `isEnabled`/`isSupported`/`isAvailable`/`validateExecutablePath`/`validateConfPath`（包括 `Eu5` 与 `Hoi4`）拆出至独立的离线 `TigerLintToolProviderTest`；本类仅保留真实下载后 `isAvailable()` 与路径衔接验证（或直接收敛到 `ExternalToolDownloadTest`）。

### 3.3 `@see`、`// region` 与稳定性核查汇总

- **`@see <TestTarget>` 标注**：
  - 全部 29 个测试类均已提供基础 `@see` 标注，其中 `ImageMetadataServiceTest`（缺 `ImageMetadataReader`）、`ImageRenderServiceTest`（缺 `ImageDescriptor`、`ImageRenderSession`）、`ImageServiceTest`（缺 `DefaultImageSupport`）、`ImageFormatConversionTest`（缺 `ImageService`、`ImageToolService`）及 `MarkdownInlineCodeReferenceProviderTest`（缺 `MarkdownInlineCodeSymbolReference`）建议进一步补全关联目标类。
- **`// region ... // endregion` 分组注释**：
  - 29 个测试类中**有 18 个完全未用 `// region` 分组**，另有 2 个仅对 `Helpers` 分组（`ConvertImageFormatActionTest` 与多数 `markdown/`、`json/` 头部测试分组规范，而 594 行的 `ImageRenderServiceTest` 等大型测试文件完全未分组，亟需按功能主题分 region）。
- **稳定性与架构隐患**：
  - **`ImageFormatConversionTest` 缺失 `ImageContext.init()`**：单独执行 `defaultStrategy_matrix_test` 时未注册内置 DDS/TGA SPI，依赖前置测试副作用，存在运行顺序耦合风险。
  - **`ImageToolProviderExternalTest` 误门控**：`@Before` 统一触发 `ChronicleAssume.includeExternalTools()`，使纯内置策略 `defaultStrategy_jpgToPng_test` 无法随常规测试执行。
  - **临时目录清理不一致**：`ImageCacheCleanerTest` 前 3 个方法未做预清理，`ImageMetadataServiceTest`、`ExternalToolDownloadServiceTest`、`CommandLineBasedImageToolProviderTest` 缺少 `@After` 清理。
  - **重复测试与辅助代码**：`ImageFormatConversionTest`、`ImageServiceTest`、`ConvertImageFormatActionTest`、`ImageToolProviderExternalTest` 四处存在策略矩阵/基础转换重叠；`MarkdownInlineCodeReferenceProviderTest` 与 `MarkdownInlineCodeRenameUsageSearcherTest` 重复定义 `collectRenameUsages`。

---

## 四、优先级评估与后续补充建议

### 4.1 高优先级（高故障风险、纯逻辑盲区与稳定性修复）

1. **修复既有测试稳定性与门控错配**
   - 为 `ImageFormatConversionTest` 的 `@Before` 补充 `ImageContext.init()`，消除对其他测试运行顺序的隐式依赖。
   - 移除 `ImageToolProviderExternalTest` `@Before` 中的类级 `ChronicleAssume.includeExternalTools()`（下沉至外部工具方法，或删除重复的 `defaultStrategy_jpgToPng_test`）。
   - 为 `ImageCacheCleanerTest`（前 3 个方法）、`ExternalToolDownloadServiceTest` 等补全测试前后临时目录清理。

2. **补齐 `images/dds/info/` 二进制头解析纯单元测试（零平台依赖）**
   - 对象：`DdsInfoReader`、`DdsPixelFormat`、`DdsConstants`、`D3dFormat`、`DxgiFormat`、`D3d10ResourceDimension`。
   - 内容：构造字节数组覆盖标准 DXT1/DXT5 头、DXT10 扩展头（`DXGI_FORMAT_*` 格式化）、20+ 种 `DdsPixelFormat.d3dFormat()` 位掩码分支，以及非法魔数/头尺寸/`arraySize == 0`/截断流 `EOFException` 等防御路径。

3. **补齐 `integrations/lints/` 离线核心逻辑（零外部工具依赖）**
   - 新建纯单测覆盖 `TigerLintResult`（`computeItemGroups()` 多 `locations` 跨文件拆分、`fromPath()`、JSON 反序列化）与 `TigerLintRequest`（`equals`/`hashCode` 缓存键契约）。
   - 新建测试覆盖 `TigerLintToolUtil`（5×3 严重度×置信度配置绑定与默认映射矩阵）与 `LintHighlightSeverity`。
   - 将 `TigerLintToolProvider` 路径/配置校验（含 **`Eu5` 与 `Hoi4`**）从外部测试解耦，补充离线测试，并覆盖 `TigerConfFileChangeCollector`/`TigerConfFileListener` 的 6 类 `VFileEvent` 监听与 `TigerLintToolService.collectRequest` 全部早退/缓存失效/通知去重分支。

4. **补齐 `ImageRenderService`、`ImageService` 与 `ImageToolService` 高风险运行时边界**
   - `ImageRenderService`：`requestImageRender` EDT 拦截、`requestImageRenderAsync` 请求合并、`decodeImage` 损坏缓存自愈重试一次、以及 `awaitOrDecodeImage` 并发取消隔离。
   - `ImageService` & `ToolBasedImageSupport`：EP 链式回退（`false`/抛异常传递与 `UnsupportedOperationException` 包装）、流式重载与 `checkTargetPath` 空文件清理。
   - `ImageToolService`：`findTool()` 末尾优先选择、`convertImageFormat(Path, Path)` 的 EDT/readAction 守卫与 `strictContext`、异常日志去重与 `dispose()`。

### 4.2 中优先级（`extensions/markdown` 遗漏点、`diagram` 核心数据模型与 `translation` 服务）

5. **补全 `extensions/markdown/` 在 `v3.1.0` 后的遗漏测试点与入口收敛**
   - 在 `MarkdownExtensionManagerTest` 补充 `preferredLocale`、定义优先于本地化、匿名元素兜底名称、`PARADOX_CSV`/`.csv` 代码块注入、真实 `Game`/`Mod` 宿主注入及 `getCodeFenceFromInjectedFile` 负例。
   - 在 `MarkdownInlineCodeReferenceProviderTest`（或独立符号测试）补齐 `MarkdownInlineCodeSymbol` 的 `createPointer()`（含失效）、`presentation()`、`usageHandler`、`maximalSearchScope`、`equals`/`hashCode` 与 `MarkdownInlineCodeSymbolReference` 的默认范围与空解析分支。
   - 在 `MarkdownInlineCodeReferencesSearcherTest`、`MarkdownInlineCodeRenameUsageSearcherTest`、`MarkdownUnresolvedReferenceLinkInspectionTest`、`MarkdownCodeFenceInjectedFileProcessorTest` 分别补齐定义引用搜索、非 `MarkdownInlineCodeSymbol` 早退与多文件重命名、`pdx.s:` 链接检查以及 `isStubFile` 短路（`InjectionRegistrarImplCodeInjector` 端到端链路与 `inject` 模块协同补测）。
   - 评估清理或统一生产零引用的 `MarkdownInlineCodeManager` 与 `MarkdownExtensionManager` 双实现分叉。

6. **补全 `extensions/diagram/` 可测数据模型与解析器（避开商业版 UI 胶水）**
   - 新增测试覆盖 `OrderedDiagramNodeContentManager`（分类排序契约）、`ParadoxRootVfsResolver`、`ParadoxDiagramElementManager.findInDataContext` 与 `ParadoxDefinitionDiagramProvider.DataModel.showNodeBySettings` / `scopeType` 推导。
   - 使用 `features/diagram` 夹具测试 `ParadoxEventTreeDiagramProvider.DataModel` 与 `ParadoxTechTreeDiagramProvider.DataModel` 的真实 `updateDataModel()`（事件调用边、前置科技边、循环科技边 `max level`、后台卡片资产懒物化与 `showPresentation` 控制）及 9 个分游戏 `showNode` 过滤。
   - 修复并补充 `ParadoxDiagramSettings`（特别是 `StellarisTechTreeDiagramSettings` 第 98 行 `settings.area.retainSettings(attributes)` 误用风险排查）与 `retainSettings` 状态保留测试。

7. **补齐 `integrations/images/` 与 `integrations/translation/` 离线服务测试**
   - `CommandLineBasedImageToolProviderTest` 补充 `isAvailable()`、并发 `cachePathLocks` double-check、解码损坏删缓存重建与校验异常。
   - `TexconvToolProvider` / `MagickToolProvider` 补充 `validateExecutablePath`、`getExecutablePath`、未配置异常与错误返回测试。
   - 新增 `TranslationToolServiceTest`，利用 `ExtensionTestUtil.maskExtensions` 覆盖工具选择、无工具抛 `UnsupportedOperationException`、异常去重日志与 `CancellationException` 传播。
   - `ExternalToolDownloadServiceTest` 补充非空目录 `require` 校验及本地离线 `file://` URI 下载解压/缺失可执行文件异常测试。

### 4.3 低优先级（次要平台集成、状态类与既有测试规范重构）

8. **补充次要图像功能测试**
   - `DdsDocumentationProvider` / `TgaDocumentationProvider` 与 `DdsLookupInfoProvider` / `TgaLookupInfoProvider`、`ImageContext` 的 `setFileNameMap`/`cleanUp`、`ImageMetadataReader` 的 `InputStream` 与回退链路、`ImageFileEditorState` 序列化。
   - 保持对 `images/actions/`（除 `ConvertImageFormatAction`）、`images/editor/`（除 `ImageFileEditorState`）、`diagram/components/`、`diagram/extras/`、`ChronicleDiagramSettingsConfigurable` 与 `TranslationPluginToolProvider` 的低测试投入策略，避免维护脆弱的 Swing/UI/第三方插件胶水测试。

9. **既有测试规范化重构**
   - 拆分第 3.2 节列出的 15 个测试类中的 31 个“一对多”测试方法，消除 `ImageFormatConversionTest`、`ImageServiceTest`、`ConvertImageFormatActionTest`、`ImageToolProviderExternalTest` 之间的重叠矩阵用例。
   - 为 `ImageRenderServiceTest` 等 18 个完全缺失分组的测试类补全 `// region ... // endregion`，补全缺失的关联 `@see` 标注，并抽取 `MarkdownInlineCodeReferenceProviderTest` 与 `MarkdownInlineCodeRenameUsageSearcherTest` 中重复的 `collectRenameUsages` 辅助方法。

---

## 五、报告数据来源与方法说明

- **生产代码盘点**：基于 `src/main/kotlin/icu/windea/pls/{images,extensions,integrations}/` 下全部 143 个 `.kt` 源文件的读取与结构梳理，并与 `META-INF/chronicle-images.xml`、`META-INF/chronicle-integrations.xml`、`META-INF/chronicle-extension-diagram.xml`、`META-INF/chronicle-extension-json.xml`、`META-INF/chronicle-extension-markdown.xml` 与 `META-INF/chronicle-extension-translation.xml` 中的扩展点及注册声明逐项核对（范围明确排除 `tools` 模块）。
- **测试代码盘点**：基于 `src/test/kotlin/icu/windea/pls/{images,extensions,integrations}/` 下全部 32 个 `.kt` 测试文件的逐文件逐方法审计，并借助 IDE 语义索引检索 `src/test/kotlin/` 下跨包引用目标模块符号的相关测试（覆盖 `Issue396Test`、`Issue396TigerLintTest`、`Issue464Test` 与 `ParadoxImageServiceTest`）。
- **覆盖度与规范判定**：以生产文件各实际代码分支、`ChronicleAssume` 门控条件、UI/可选插件耦合度以及 [testing.md](../guidelines/testing.md) 规范条款为基准进行静态只读分析与人工比对；因本报告仅作只读调研快照，未修改任何代码或执行 Gradle 测试任务。
