# 报告：测试覆盖度 - `icu.windea.pls.inject`

> - 版本：`v3.1.1`
> - 日期：`2026-12-12`
> - 状态：`调研快照`
> - 调研范围：`src/main/kotlin/icu/windea/pls/inject/` 全量生产代码（39 个 `.kt` 文件）、`src/test/kotlin/icu/windea/pls/inject/` 全量测试（7 个 `.kt` 文件）及跨包相关测试
> - 基线说明：覆盖度与注册统计已同步至移除 `ParadoxLocalisationPsiCodeInjectors` 中冗余 `ForPropertyKey` 与 `ForPropertyValue` 后的代码基线

---

## 一、报告概述

### 1.1 报告目的

本报告作为 `v3.1.1` 第 1 部分测试补充工作的试水样本，对 `icu.windea.pls.inject` 模块开展只读测试覆盖度与测试规范审计。报告旨在：

- 完整盘点 `icu.windea.pls.inject` 下全部生产文件、注入器注册项以及直接/间接测试覆盖现状。
- 逐文件与逐子包评估覆盖状态、核心盲区、可测试性及推荐测试形态，避免在共享测试 JVM 中因重定义已加载平台/生产类而引发类加载污染。
- 逐类审计 `src/test/kotlin/icu/windea/pls/inject/` 既有测试的结构规范，重点识别“单个 `@Test` 方法覆盖多个独立测试点（一对多）”问题、`@see` 目标标注缺失以及 `// region ... // endregion` 分组缺失。
- 结合实际崩溃与静默失效风险，给出面向后续补测与重构的高/中/低优先级行动清单。

### 1.2 总体统计

| 指标 | 数值 | 说明 |
|---|---|---|
| 生产代码文件总数 | 39 | 根包 6、`annotations/` 7、`model/` 2、`processors/` 1、`supports/` 4、`injectors/` 根包 9、`injectors/fix/` 5、`injectors/opt/` 5 |
| `META-INF/chronicle-inject.xml` 注册 `<codeInjector>` 总数 | 41 | 根包 9、`fix/` 5、`opt/` 27（含 26 个 PSI 缓存注入器类与 1 个字段优化注入器类） |
| 已有专用测试文件总数 | 7 | `supports/` 3 个、`injectors/` 4 个 |
| 已有 `@Test` 方法总数 | 33 | `supports/` 5 个、`injectors/` 28 个 |
| 有直接测试覆盖的生产文件 | 7/39（~18%） | 主要是 `CodeInjectorBase`、`CodeInjectorContext`、4 个 `CodeInjectorSupport` 以及 `BrowserLauncherApplessCodeInjector` |
| 有直接测试覆盖的具体注入器类（按 `<codeInjector>` 计） | 1/41（~2.4%） | 仅 `BrowserLauncherApplessCodeInjector` 有专用测试；其余 40 个注入器无直接测试 |
| 无需单独测试的基础设施/载体文件 | 12/39（~31%） | `CodeInjector`、`CodeInjectorSupport`、`ContinueInvocationException`、`annotations/` 7 文件、`model/` 2 文件（注：`InjectedFileProcessor` 为扩展点接口，由扩展实现与调用链路测试覆盖） |

### 1.3 测试类型分布与架构约束

| 测试形态 | 现有文件数 | 代表文件 | 特征与局限 |
|---|---|---|---|
| 纯单元测试（隔离 `ByteArrayClassLoader`） | 3 | `FieldCacheCodeInjectorSupportTest`、`OptimizedFieldCodeInjectorSupportTest`、`InlinedDelegateFieldCodeInjectorSupportTest` | 不依赖 `BasePlatformTestCase`，通过 `ClassPool` 修改字节码并在独立 `ClassLoader` 中定义测试模型，安全且可重复执行。 |
| 平台集成测试（继承 `BasePlatformTestCase`） | 4 | `BrowserLauncherApplessCodeInjectorTest`、`CodeInjectorsTest`、`CodeInjectorParameterBindingTest`、`CodeInjectorReturnValueTest` | 前 1 个真实涉及 `Application` 服务替换与文档链接处理器；后 3 个主要测试动态生成的 `CtClass` 注入语义，对平台重量级夹具并非强必需。 |
| 受限/外部间接测试（非 `pls.inject` 包） | 0（直接） / 5（仅下游或相关组件） | `Issue396Test`、`MarkdownCodeFenceInjectedFileProcessorTest`、`CwtCommenterTest`、`ImageServiceTest`、`SpecialUrlServiceTest` | 在单元测试模式下 `CodeInjectorLifecycleListener` 不会触发，常规平台测试中真实目标类并未被字节码注入。 |

> **关键运行机制约束**：`CodeInjectorLifecycleListener` 监听 `AppLifecycleListener.appFrameCreated` 与 `DynamicPluginListener.pluginLoaded`，在单元测试夹具（`BasePlatformTestCase`）启动过程中均不会自动触发；同时 `CodeInjectorContext.init()`、`CodeInjectorContext.cleanUp()` 与 `BaseCodeInjectorSupport.apply()` 均会根据 `ChronicleFacade.isUnitTestMode()` 切换调用方式（单元测试模式下直接生成 `CodeInjectorContext.applyInjection(...)` 调用而非通过 `Application` 的 `__applyInjectionMethod__` 反射句柄）。这意味着常规业务功能测试无法替代针对 `icu.windea.pls.inject` 的专项测试。

---

## 二、逐文件与逐子包覆盖度分析

### 2.1 根包 `icu.windea.pls.inject`（6 个生产文件）

| 生产文件 | 覆盖状态 | 已有测试覆盖内容 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `CodeInjector.kt` | **不适用** | 接口与 `EP_NAME` 声明，被所有注入测试间接使用。 | 无独立业务逻辑。 | 无需单独测试。 |
| `ContinueInvocationException.kt` | **不适用** | `RuntimeException` 轻量包装，被 `CodeInjectorContext.continueInvocation()` 使用并在 `Pointer.BEFORE` 测试中间接验证。 | 无独立业务逻辑。 | 无需单独测试。 |
| `CodeInjectorSupport.kt` | **不适用** | 接口与 `EP_NAME` 声明，由 4 个支持类测试间接覆盖。 | 无独立业务逻辑。 | 无需单独测试。 |
| `CodeInjectorBase.kt` | **部分** | `CodeInjectorsTest`、`CodeInjectorParameterBindingTest`、`CodeInjectorReturnValueTest` 覆盖了 `inject()` 主流程、`pluginId` 未启用跳过、`continueInvocation()`；`BrowserLauncherApplessCodeInjectorTest` 覆盖了 `execute()` 异常捕获回退。 | 1. 缺少 `@InjectionTarget` 注解时的日志报错与提前返回路径。<br>2. `pluginId` 为空走默认 `targetClass.toClass()` 与指定已启用 `pluginId` 走 `getPluginClassLoader(pluginId)` 的分支差异（后者在无真实插件加载器时回退 `PluginDescriptor::class.java.classLoader`）。<br>3. `CodeInjectorContext.classPool == null` 时的跳过行为。<br>4. `reportError()` 委托调用。 | **纯单元测试 / 轻量平台测试**：缺 `@InjectionTarget`、`classPool == null`、`reportError` 可用纯单测覆盖；`pluginId` 类加载器分支建议在平台测试中覆盖。 |
| `CodeInjectorContext.kt` | **部分** | `CodeInjectorParameterBindingTest`、`CodeInjectorReturnValueTest`、`CodeInjectorsTest` 覆盖了 `applyInjection()` 的参数个数前缀匹配、基本类型/装箱类型互转、基本数组匹配、`suspend` 目标方法与 `@InjectReturnValue` 位置绑定；`BrowserLauncherApplessCodeInjectorTest` 间接验证了 `execute()` 捕获异常并续行。 | 1. **`applyInjection()` 扩展接收者路径（`hasReceiver == true`）完全未测**：生产中 4 个注入器均使用扩展方法写法（如 `fun Any.read(...)`），但无测试覆盖 `target` 传入接收者及静态目标传 `null`。<br>2. **`applyInjection()` 异常与查找失败分支未测**：缺少 `codeInjectorId` 不存在、缺少 `methodId`、`argIndex >= args.size` 越界、非单元测试模式下对 `InvocationTargetException.targetException` 的解包。<br>3. **`applyCodeInjectors()` 完全未测**：包括遍历 `EP_NAME`、单个注入器抛异常被捕获记录 warn 日志而不阻断后续注入器、以及取消异常（`ProcessCanceledException`）重抛。<br>4. **`reportError()` 去重抑制未测**：同一 `(codeInjectorId, name)` 仅报告一次的 `reported` 集合逻辑。<br>5. **`init()` / `cleanUp()` 生命周期未测**：测试中手动组装 `classPool`，未验证 `init()` / `cleanUp()` 对 `ClassPool.defaultPool` 与状态集合的完整清理。 | **纯单元测试为主**：`applyInjection`、`execute`、`reportError` 均可在不依赖 `BasePlatformTestCase` 下用合成类或直接调用覆盖；`applyCodeInjectors` 可在平台测试中配合 `ExtensionTestUtil.maskExtensions` 覆盖。 |
| `CodeInjectorLifecycleListener.kt` | **缺失** | 无任何测试引用。 | `appFrameCreated` 触发初始化、`pluginLoaded`/`pluginUnloaded` 对 `ChronicleConstants.pluginId` 的过滤与非本插件事件忽略。 | **可测试（需谨慎隔离）**：`pluginLoaded`/`pluginUnloaded` 的 `pluginId` 过滤逻辑可用虚拟 `IdeaPluginDescriptor` 测试；触发 `init()`/`cleanUp()` 时若 `EP_NAME` 包含真实已加载平台类需注意使用 `ExtensionTestUtil.maskExtensions` 隔离。 |

### 2.2 `annotations/`（7 个生产文件）

| 生产文件 | 覆盖状态 | 说明 |
|---|---|---|
| `InjectionTarget.kt` | **不适用** | 运行时注解载体（`value`、`pluginId`），在 `CodeInjectorBase` 相关测试中充分使用。 |
| `InjectMethod.kt` | **不适用** | 运行时注解载体（`value`、`pointer`、`static` 与 `Pointer` 枚举），在 `BaseCodeInjectorSupport` 相关测试中充分使用。 |
| `InjectReturnValue.kt` | **不适用** | 显式标注 `@Retention(AnnotationRetention.RUNTIME)` 的参数标记注解，在 `CodeInjectorReturnValueTest` 中充分使用。 |
| `FieldCache.kt` | **不适用** | 运行时注解载体（`value`、`cleanUp`），在 `FieldCacheCodeInjectorSupportTest`、`CodeInjectorsTest` 中使用。 |
| `OptimizedField.kt` | **不适用** | 运行时注解载体（`value`、`type`、`initType`），在 `OptimizedFieldCodeInjectorSupportTest`、`CodeInjectorsTest` 中使用。 |
| `InlinedDelegateField.kt` | **不适用** | 运行时注解载体（`value`、`delegateExpression`），在 `InlinedDelegateFieldCodeInjectorSupportTest` 中使用（`delegateExpression` 参数尚无测试用例）。 |
| `InlinedDelegateFields.kt` | **不适用** | 运行时注解载体，在 `InlinedDelegateFieldCodeInjectorSupportTest` 中使用。 |

### 2.3 `model/`（2 个生产文件）

| 生产文件 | 覆盖状态 | 说明 |
|---|---|---|
| `InjectionTargetInfo.kt` | **不适用** | 3 属性纯 `data class`，在 `CodeInjectorBase` 中构造与读取。 |
| `InjectMethodInfo.kt` | **不适用** | 6 属性纯 `data class`，在 `BaseCodeInjectorSupport`、`CodeInjectorContext` 与 `BrowserLauncherApplessCodeInjectorTest` 中构造与断言。 |

### 2.4 `processors/`（1 个生产文件）

| 生产文件 | 覆盖状态 | 说明与缺口 |
|---|---|---|
| `InjectedFileProcessor.kt` | **部分（下游实现已测，EP 集成链路缺失）** | 接口本身仅定义 `process(file: PsiFile): Boolean` 与 `EP_NAME`。唯一生产实现 `MarkdownCodeFenceInjectedFileProcessor` 已由 `MarkdownCodeFenceInjectedFileProcessorTest` 测试，但通过 `InjectionRegistrarImplCodeInjector` 遍历 `InjectedFileProcessor.EP_NAME`（及 `process` 返回 `false` 短路逻辑）的端到端分发链路尚无测试。 |

### 2.5 `supports/`（4 个生产文件）

| 生产文件 | 覆盖状态 | 已有测试覆盖内容 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `BaseCodeInjectorSupport.kt` | **部分** | `CodeInjectorsTest`、`CodeInjectorParameterBindingTest`、`CodeInjectorReturnValueTest`、`BrowserLauncherApplessCodeInjectorTest` 已覆盖 `BODY`/`BEFORE`/`AFTER`/`AFTER_FINALLY`、`static`、前缀参数匹配、基本/装箱类型互转、基本数组匹配与 `@InjectReturnValue` 位置绑定。 | 1. **扩展接收者（`hasReceiver == true`）端到端链路未测**。<br>2. `InjectMethod.value` 留空时默认回退为注入方法名（`method.name`）的分支未测。<br>3. `isParameterCompatible` 中的 `targetParameterType.subclassOf(expectedParameterType)`（子类型/父类或 `Any` 接口兼容，含包装类型 `subclassOf`）未设专门单测。<br>4. 目标方法未找到（按名称、静态性、参数长度、参数类型不匹配）时仅 warn 并 `continue`、不影响其他 `@InjectMethod` 应用的路径未测。<br>5. `Pointer.AFTER_FINALLY` 在目标方法**抛出异常**时的拦截行为未测。<br>6. 目标存在多个重载方法时优先匹配首个兼容签名（`firstOrNull()`）的行为未测。<br>7. 无 `@InjectMethod` 方法或 `targetClassKey == null` 的早退路径未测。 | **纯单元测试**：建议采用 `FieldCacheCodeInjectorSupportTest` 的 `ClassPool` + 隔离 `ByteArrayClassLoader` 形态，无需继承 `BasePlatformTestCase`（单元测试模式下 `BaseCodeInjectorSupport` 直接生成 `CodeInjectorContext.applyInjection(...)` 字节码）。 |
| `FieldCacheCodeInjectorSupport.kt` | **部分** | `FieldCacheCodeInjectorSupportTest` 与 `CodeInjectorsTest` 覆盖了本类零参有返回值方法的缓存与 `cleanUp` 清理。 | 1. **父类方法代理生成路径（第 35-43、70-77 行）完全未测**：当目标方法或 `cleanUp` 方法（如 `subtreeChanged()`）位于父类而非当前类 `declaredMethods` 时，支持类会生成 `{ return super.<name>($$); }` 方法体再注入缓存/清理代码；这是 `opt/` 26 个 PSI 注入器的核心路径。<br>2. **多 `@FieldCache` 共享同一 `cleanUp` 方法**时批量清理多个缓存字段未测。<br>3. **`cleanUp = ""`（不指定清理方法）**的分支未测。<br>4. **目标方法返回 `null`** 时 `__EMPTY_OBJECT__` 哨兵区分“未缓存”与“缓存值为 `null`”的行为未测。<br>5. 跳过/异常路径：方法不存在、方法返回 `void`、有参方法不匹配、`cleanUp` 方法在子类与父类均不存在时提前 `return` 的边界行为。 | **纯单元测试**：JUnit4 + `ClassPool` + 隔离 `ByteArrayClassLoader`，可快速补全全部继承链与哨兵分支。 |
| `OptimizedFieldCodeInjectorSupport.kt` | **部分** | `OptimizedFieldCodeInjectorSupportTest` 与 `CodeInjectorsTest` 覆盖了私有字段替换为子类型（`OldType -> NewType`）并保持方法调用行为。 | 1. **`type != initType` 场景未测**（生产用例 `BasePresentation` 即为 `MutableSet` + `ObjectArraySet`）。<br>2. **非兼容类型的私有字段替换与 `MethodCall` 强转重写（第 115-120 行）未测**：当新类型不继承原类型但提供同名同签名方法（如实现同一接口）时，需触发 `(($typeName) this.$fieldName).method($$)` 重写。<br>3. **构造函数与普通方法中的字段写入重写（`FieldAccess` writer，第 87-90、108-111 行）未显式验证**（如方法中重新赋值该字段后仍应为新实现实例）。<br>4. **非私有字段处理分支（第 62-67、76 行）未测**：非私有字段兼容子类型时仅改字段声明并跳过构造函数/方法体重写；不兼容时跳过。<br>5. 跳过路径：字段不存在、静态字段、`type == oldTypeName && type == initTypeName`、类型在 `ClassPool` 中不可解析。 | **纯单元测试**：JUnit4 + `ClassPool` + 隔离 `ByteArrayClassLoader`，测试成本低且收益高。 |
| `InlinedDelegateFieldCodeInjectorSupport.kt` | **部分** | `InlinedDelegateFieldCodeInjectorSupportTest` 覆盖了 `@InlinedDelegateField` 自动推导 `GETSTATIC + INVOKEVIRTUAL`、`@InlinedDelegateFields` 全量模式及推导失败跳过（注意：当前生产中暂无注入器使用该支持类）。 | 1. **显式指定 `delegateExpression`**（跳过字节码推导）。<br>2. 自动推导另外 3 种指令模式：`GETSTATIC`（直接静态字段委托）、`INVOKESTATIC`（零参静态工厂）、`INVOKESPECIAL`（零参构造 `new T()`）。<br>3. 字段不存在、字段为 `static` 字段时的跳过路径。 | **纯单元测试**：JUnit4 + `ClassPool` + 隔离 `ByteArrayClassLoader`（补测优先级可适当低于生产在用的支持类）。 |

### 2.6 `injectors/` 根包（9 个生产文件）

| 生产文件 | 注入目标与时机 | 覆盖状态 | 已有/间接测试情况 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `LowLevelSearchUtilCodeInjector.kt` | `LowLevelSearchUtil.checkJavaIdentifier`（`BODY`，`static = true`） | **缺失** | 无直接或间接测试。 | **高价值纯单测 + 平台签名校验**：`StringSearcher` 可直接构造，注入逻辑几乎纯字符串边界判断，非常适合测试 `§`、`£`、`$`、转义反斜杠 `\` 边界，并辅以真实目标类方法签名与字节码变换校验。 |
| `LineCommentCopyPastePreProcessorCodeInjector.kt` | `LineCommentCopyPastePreProcessor.preprocessOnPaste`（`BODY`） | **缺失** | `CwtCommenterTest` 仅测 `CommentByLineCommentAction`，未测粘贴预处理器。 | **高价值平台集成测试**：需 `PsiFile`、`Editor`、`CodeStyle`；可用 `BasePlatformTestCase` 构造 CWT `#`/`##`/`###` 与其他语言文件，校验真实目标签名/字节码并在隔离调用或镜像中测试 `preprocessOnPaste` 全分支。 |
| `CommentByLineCommentHandlerCodeInjector.kt` | `CommentByLineCommentHandler.isLineCommented`（`BEFORE`，`static = true`） | **缺失** | `CwtCommenterTest` 未测 `##`/`###` 行注释状态判定。 | **平台集成测试（参考 `BrowserLauncherApplessCodeInjectorTest`）**：`block` 参数为平台内部类且通过 `memberProperty("editor", null)` 读取私有字段，需结合“真实目标类方法签名与私有字段存在性校验 + 含 `editor` 字段的镜像测试对象”验证。 |
| `PathReferenceManagerImplCodeInjector.kt` | `PathReferenceManagerImpl.createReferences`（`AFTER`，`@InjectReturnValue`） | **缺失** | `MarkdownLinkReferenceContributorTest` 已改走 `PsiReferenceContributor`，不再覆盖此路径。 | **平台集成测试**：可基于 `BasePlatformTestCase` 校验真实目标方法签名（含可变参数 `PathReferenceProvider...` 与返回数组）及字节码合法性，并用 mock `PsiDynaReference` / `ParadoxPathReference` 数组验证过滤与回退逻辑。 |
| `RefManagerImplCodeInjector.kt` | `RefManagerImpl.getGroupName`（`BEFORE`） | **缺失** | 无直接或间接测试。 | **平台集成测试（中等优先级）**：需 `RefFile` / 非 `RefFile`、语言注入顶层宿主及 `ChronicleTestScope` 文件信息，结合真实目标方法签名校验与轻量桩验证。 |
| `FileRenderCodeInjector.kt` | `FileRenderer.customize`（`AFTER`，`static = true`） | **缺失** | 无直接或间接测试。 | **平台集成测试（中等优先级）**：需 `SimpleColoredComponent`、`FileNode`/`VirtualFile`、`ParadoxRootInfo.MetadataBased` 与 `ChronicleSettings.renderRootFileComment` 开关，结合真实目标方法签名校验。 |
| `InjectionRegistrarImplCodeInjector.kt` | `InjectionRegistrarImpl.cacheEverything`（`AFTER`，`static = true`，`@InjectReturnValue`） | **缺失** | `MarkdownCodeFenceInjectedFileProcessorTest` 仅直接调用处理器，未经过注入器与 `InjectedFileProcessor.EP_NAME`。 | **平台集成测试（高价值兼容防线）**：目标类为包内内部实现且方法参数含 `DocumentWindowImpl` / `InjectedFileViewProvider`（以 `Any` 接收），需校验真实 `InjectionRegistrarImpl.cacheEverything` 签名绑定成功与字节码合法性，并用 `ExtensionTestUtil.maskExtensions` 测 `EP_NAME` 分发与 `returnValue` 透传。 |
| `DDSImageReaderCodeInjector.kt` | `DDSImageReader.read`（`BEFORE`，`pluginId = "icu.windea.pls"`，扩展接收者） | **仅下游间接覆盖** | `Issue396Test` 仅测下游 `ImageToolService.read`；`ImageServiceTest`/`ImageMetadataServiceTest` 显式调用 `ImageContext.init()` 但不启动代码注入。 | **平台集成测试（参考 `BrowserLauncherApplessCodeInjectorTest`）**：使用扩展接收者 + 父类字段 `imageInput` 反射读取。需注意若前置测试加载过 `DDSImageReader` 则不可再对真实类 `toClass()`，应对真实类做 `ClassPool` 字节码变换校验 + 用镜像类（含 `imageInput` 字段）配合替换 `ImageToolService` 验证委托、返回 `null` 回退与异常降级。 |
| `TGAImageReaderCodeInjector.kt` | `TGAImageReader.read`（`BEFORE`，`pluginId = "icu.windea.pls"`，扩展接收者） | **缺失** | `ImageServiceTest`/`ImageMetadataServiceTest` 同样未触发代码注入。 | **平台集成测试**：与 `DDSImageReaderCodeInjector` 同构，可复用测试镜像结构覆盖扩展接收者、`imageInput` 反射及 `ImageToolService` 回退。 |

### 2.7 `injectors/fix/`（5 个生产文件）

| 生产文件 | 注入目标与风险特征 | 覆盖状态 | 已有测试覆盖与缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `BrowserLauncherApplessCodeInjector.kt` | `BrowserLauncherAppless.browse(URI, WebBrowser?, Project?)`（`BEFORE`） | **完整（核心链路）** | `BrowserLauncherApplessCodeInjectorTest` 已覆盖真实目标未预加载、方法识别、字节码合法性、`steam://` 与标准 URL 分流及异常降级。主要问题在于单测方法粒度过粗（见第三节审计），且未覆盖非 `steam://` 自定义协议变体（若有）。 | 已建立双轨测试范式：真实类只验证签名解析与 `toBytecode()` 魔数，镜像类 `toClass()` 验证运行时注入行为。 |
| `IdentifierHighlightingComputerCodeInjector.kt` | `IdentifierHighlightingComputer.computeRanges`（`AFTER`，扩展接收者，`@InjectReturnValue`，反射字段 `myPsiFile`、`targets`；关联 `IJPL-231595` / p20） | **缺失** | 无任何测试。**高风险**：同时强依赖平台内部类名、私有字段名（`myPsiFile`、`targets`）以及 `targets` 集合可变性（`MutableCollection`），且使用了扩展接收者 `Any.computeRanges`。 | **高优先级平台集成测试（双轨策略）**：在 `BasePlatformTestCase` 中校验真实 `IdentifierHighlightingComputer` 类的目标方法与 `myPsiFile`/`targets` 字段存在性及字节码合法性；用镜像类验证 `ParadoxFile` 包含关系移除首项、非 `ParadoxFile`/不可变集合/`size <= 1`/无包含关系时保持原样。 |
| `SymbolNavigationServiceImplCodeInjector.kt` | `SymbolNavigationServiceImpl.getNavigationTargets`（`AFTER`，`@InjectReturnValue`，反射内部类 `PsiElementNavigationTarget.myElement`） | **缺失** | 无任何测试。**高风险**：依赖内部类 `SymbolNavigationServiceImpl` 与 `PsiElementNavigationTarget` 及其私有属性 `myElement`，平台重构后极易静默失效。 | **高优先级平台集成测试（双轨策略）**：校验真实 `SymbolNavigationServiceImpl.getNavigationTargets` 方法与 `PsiElementNavigationTarget.myElement` 反射路径可用性，并用自定义 `NavigationTarget` 桩验证 `LightElementBase` 过滤与普通目标保留。 |
| `WithAttributesPresentationCodeInjector.kt` | `WithAttributesPresentation.paint(Graphics2D, TextAttributes)`（`BEFORE`，扩展接收者，反射 3 个私有字段 `presentation`、`textAttributesKey`、`colorsScheme`） | **缺失** | 无任何测试（现有 `DeclarativeInlayHintsProviderTestCase` 测试不触发 Swing `paint` 且未注入）。**高风险**：强依赖 3 个内部私有字段名与扩展接收者。 | **高优先级平台集成测试（双轨策略）**：校验真实 `WithAttributesPresentation` 方法签名、3 个字段存在性及字节码合法性；用镜像类 + `BufferedImage(1, 1, TYPE_INT_ARGB).createGraphics()` 验证 `INLAY_DEFAULT`/`INLAY_TEXT_WITHOUT_BACKGROUND` 合并属性并委托 `presentation.paint`，其余情况走 `continueInvocation()`。 |
| `InjectLanguageActionCodeInjector.kt` | `InjectLanguageAction.isAvailable`（`BEFORE`，`pluginId = "org.intellij.intelliLang"`，反射静态方法 `findInjectionHost`） | **缺失** | 无任何测试。**中高风险**：依赖外部捆绑插件 `org.intellij.intelliLang` 类名与静态方法 `findInjectionHost`；在未启用 IntelliLang 的单测环境下会跳过。 | **中优先级平台集成测试**：在具备 IntelliLang 依赖的平台测试环境下校验目标类/静态方法反射与字节码变换，并用镜像类测试 `ParadoxScriptFile` 禁用拦截、允许放行与非脚本文件放行分支；同时在无插件环境下验证跳过行为。 |

### 2.8 `injectors/opt/`（5 个生产文件，27 个注册注入器类）

| 生产文件 | 注入器类数 & 注解数 | 覆盖状态 | 风险分析与缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `OptimizedFieldCodeInjectors.kt` | 1 个注入器类（`BasePresentation`），1 个 `@OptimizedField("listeners", MutableSet::class, ObjectArraySet::class)` | **缺失** | **高风险**：目标是平台类 `BasePresentation` 的 `listeners` 字段，一旦上游改变字段可见性、名称、类型或初始化方式，将直接导致字段优化静默失效或运行时异常；同时也是生产中唯一真实依赖 `OptimizedFieldCodeInjectorSupport` 处理 `type != initType` 的注入器。 | **高优先级平台集成测试（双轨策略）**：通过 `ClassPool` 校验真实 `BasePresentation` 字段识别与字节码变换无异常（不调用 `toClass()` 污染全局）；如有条件在独立 `ByteArrayClassLoader` 中加载变换后的 `BasePresentation` 校验 `listeners` 实际类型与增删监听行为。 |
| `CwtPsiCodeInjectors.kt` | 8 个类，13 个 `@FieldCache`（`cleanUp = "subtreeChanged"`） | **缺失** | **中高风险**：目标为生成的 `icu.windea.pls.cwt.psi.impl.*` PSI 实现类；`getText`/`getName`/`getValue`/`subtreeChanged` 大多继承自父类而非本类声明，强依赖 `FieldCacheCodeInjectorSupport` 父类代理生成与 Grammar-Kit 生成结果一致性。 | **高优先级参数化字节码测试**：可利用项目自身 PSI Impl 类，在隔离 `ByteArrayClassLoader` 或纯 `ClassPool` 校验中遍历全部 8 个注入器，验证：<br>1. `targetClass` 存在且所有 `@FieldCache` 目标方法与 `subtreeChanged` 均成功匹配（无遗漏/warn）；<br>2. 变换后字节码结构合法（并可在隔离 `ClassLoader` 中实例化或通过构造轻节点验证缓存与 `subtreeChanged` 失效）。 |
| `ParadoxScriptPsiCodeInjectors.kt` | 11 个类，19 个 `@FieldCache`（`cleanUp = "subtreeChanged"`） | **缺失** | 同上，涵盖 `ScriptedVariable`、`Property`、`Boolean`/`Int`/`Float`/`String` 与三类参数节点，数量最多。 | 同上，纳入统一的 PSI 缓存注入器批量参数化测试套件。 |
| `ParadoxLocalisationPsiCodeInjectors.kt` | 6 个类，10 个 `@FieldCache`（`cleanUp = "subtreeChanged"`） | **缺失** | 同上，涵盖 `Locale`、`Property`、`Parameter`、`Icon`、`TextFormat`、`TextIcon`。 | 同上，纳入统一的 PSI 缓存注入器批量参数化测试套件。 |
| `ParadoxCsvPsiCodeInjectors.kt` | 1 个类（`ForColumn`），2 个 `@FieldCache`（`cleanUp = "subtreeChanged"`） | **缺失** | 同上，针对 `ParadoxCsvColumnImpl`。 | 同上，纳入统一的 PSI 缓存注入器批量参数化测试套件。 |

---

## 三、既有测试结构规范审计（重点）

依据仓库测试规范（参见 [testing.md](../guidelines/testing.md)），对 `src/test/kotlin/icu/windea/pls/inject/` 下全部 7 个测试类逐一进行规范审计，重点核查**测试方法与测试点“一对多”问题**、**`@see <TestTarget>` 标注**以及 **`// region ... // endregion` 分组注释**。

### 3.1 逐类规范审计总表

| 测试文件 | `@Test` 数量 | `@see` 标注状态 | `// region` 分组 | “一对多”方法数 | 其他主要结构/稳定性隐患 |
|---|---|---|---|---|---|
| `FieldCacheCodeInjectorSupportTest.kt` | 1 | 齐备（`@see FieldCacheCodeInjectorSupport`） | 缺失 | 1/1（`testFieldCache_andCleanup`） | 类中含测试模型/注入器/ClassLoader，未分组。 |
| `InlinedDelegateFieldCodeInjectorSupportTest.kt` | 3 | 基本齐备（`@see InlinedDelegateFieldCodeInjectorSupport`，可补 `@InlinedDelegateField`/`@InlinedDelegateFields`） | 缺失 | 0/3（`testInlineDelegateFields_inlineAll` 测多属性但属同一模式；末尾含大段已注释的 smoke test） | 末尾存在 50 行已注释死代码（smoke test）。 |
| `OptimizedFieldCodeInjectorSupportTest.kt` | 1 | 齐备（`@see OptimizedFieldCodeInjectorSupport`） | 缺失 | 1/1（轻度：`testOptimizedField_replacesFieldTypeAndKeepsBehavior`） | 类中含模型/注入器/ClassLoader，未分组。 |
| `BrowserLauncherApplessCodeInjectorTest.kt` | 5 | 齐备（`@see BrowserLauncherApplessCodeInjector`） | 缺失 | 4/5（其中 `quickDocLinks_and_platformUrlChecks_smoke_test` 严重一对多） | 混入了应归属 `SpecialUrlServiceTest` 与文档渲染测试的逻辑。 |
| `CodeInjectorParameterBindingTest.kt` | 9 | 不完整（仅 `@see CodeInjector`，缺 `CodeInjectorContext`、`BaseCodeInjectorSupport`、`InjectMethod`） | 缺失 | 0/9（拆分粒度良好） | 继承了较重的 `BasePlatformTestCase`，其实并未用到 `myFixture`。 |
| `CodeInjectorReturnValueTest.kt` | 4 | 不完整（仅 `@see CodeInjector`，缺 `InjectReturnValue`、`CodeInjectorContext`、`BaseCodeInjectorSupport`） | 缺失 | 0/4（拆分粒度良好） | 继承了较重的 `BasePlatformTestCase`，其实并未用到 `myFixture`。 |
| `CodeInjectorsTest.kt` | 10 | 不完整（仅 `@see CodeInjector`，缺 `CodeInjectorBase`、`CodeInjectorContext` 及三个 `Support`） | 缺失 | 3/10（`baseSupport_before_continueInvocation_test`、`fieldCache_support_cache_and_cleanup_test`、`optimizedField_support_replaceType_and_init_test`） | 1. 3 个测试包含 `if (findLoadedClass(...) != null) return`，存在静默跳过假绿风险。<br>2. 与 `supports/*Test`、`CodeInjectorParameterBindingTest` 存在用例重叠。<br>3. 继承了不必要的 `BasePlatformTestCase`。 |

### 3.2 “一对多”测试方法明细与拆分建议

1. **`FieldCacheCodeInjectorSupportTest.testFieldCache_andCleanup`**
   - **现状问题**：同一方法内同时验证了（1）`getAndInc()` 首次计算与二次调用命中缓存；（2）`cleanUp()` 清理缓存后再次调用触发重新计算。
   - **拆分建议**：拆分为两个独立测试方法（1 对 1）：
     - `fieldCache_cachesReturnValue_test()`：专注验证未清理前重复调用只执行一次原方法并复用缓存值。
     - `fieldCache_cleanUpResetsCache_test()`：专注验证调用 `cleanUp()` 后缓存被重置为哨兵值，下次访问重新计算并缓存新值。

2. **`OptimizedFieldCodeInjectorSupportTest.testOptimizedField_replacesFieldTypeAndKeepsBehavior`**
   - **现状问题**：同一方法内同时断言了目标方法行为等价（`compute(1) == 2`）与字段运行时实际类型已更换为 `NewType`（`getFieldClassName()`），耦合了两个独立验证维度。
   - **拆分建议**：拆分为两个独立测试方法，并便于后续扩展不兼容类型/非私有字段用例：
     - `optimizedField_replacesRuntimeFieldInstanceType_test()`：验证字段实例化类型被替换为 `initType`。
     - `optimizedField_preservesMethodInvocationBehavior_test()`：验证原有方法调用在字段类型替换后结果保持一致。

3. **`BrowserLauncherApplessCodeInjectorTest`（4 个方法存在一对多）**
   - **`realTarget_resolution_and_bytecode_transformation_test`**：同时检查（1）平台类未预加载前提；（2）`BaseCodeInjectorSupport` 解析方法并生成 `InjectMethodInfo`；（3）字节码长度增加及 `0xCAFEBABE` 魔数校验。建议拆分为 `realTarget_notPreloaded_test()` 与 `realTarget_bytecodeTransformation_test()`。
   - **`injectedBehavior_customAndStandardUrls_routing_test`**：同时测试自定义 `steam://` URL（含大写、复合格式、`project = null`）路由至 `SpecialUrlService.openCustomUrl` 与标准 `https://`/`mailto:` URL 回流原方法。建议拆分为 `injectedBehavior_customUrls_routedToSpecialUrlService_test()` 与 `injectedBehavior_standardUrls_continueOriginalFlow_test()`。
   - **`specialUrlService_blankAndInvalidBoundaries_test`**：同时测试 `SpecialUrlServiceImpl.openUrl` 与 `SpecialUrlServiceImpl.openCustomUrl` 两套入口的空串/空白边界（且归属上更偏向 `SpecialUrlServiceTest`）。如保留在此类应拆为 `specialUrlService_openUrl_blankAndWhitespace_test()` 与 `specialUrlService_openCustomUrl_blankAndWhitespace_test()`，更推荐迁入 `SpecialUrlServiceTest`。
   - **`quickDocLinks_and_platformUrlChecks_smoke_test`**：**最典型的一对多用例**，同一方法内混测了 4 个独立测试点：（1）`BrowserUtil.isAbsoluteURL` 校验；（2）`VfsUtil.toUri` 解析与 scheme 校验；（3）`ParadoxDocumentationLinkHandler` 与 `CwtDocumentationLinkHandler` 对 `steam://` 返回 `null`；（4）`buildDocumentation` 渲染快速文档链接与外链图标 HTML。建议至少拆分为 `platformUrlChecks_acceptSteamUrls_test()`、`documentationLinkHandlers_delegateSteamUrls_test()`、`quickDocLinks_renderSteamLinkAndIcon_test()`（前两者也可按需按服务/处理器进一步拆分或归属到文档测试包）。

4. **`CodeInjectorsTest`（3 个方法存在一对多）**
   - **`baseSupport_before_continueInvocation_test`**：同时覆盖 `Pointer.BEFORE` 提前拦截返回与调用 `continueInvocation()` 回流原方法两条对立路径。建议拆分为 `baseSupport_before_interceptAndReturn_test()` 与 `baseSupport_before_continueInvocation_test()`。
   - **`fieldCache_support_cache_and_cleanup_test`**：与 `FieldCacheCodeInjectorSupportTest.testFieldCache_andCleanup` 同病，同时测试缓存命中与 `cleanUp` 清理失效（且与 `supports` 测试重叠）。建议拆分为缓存命中与清理失效两个独立测试，或收敛到 `FieldCacheCodeInjectorSupportTest`。
   - **`optimizedField_support_replaceType_and_init_test`**：同时验证方法行为、反射字段 `type` 类型变更以及实例化类型（且与 `OptimizedFieldCodeInjectorSupportTest` 重叠）。建议按“字段声明类型替换”与“初始化类型/方法行为保持”拆分，或收敛到 `OptimizedFieldCodeInjectorSupportTest`。

### 3.3 `@see` 与 `// region` 规范核查结论

- **`@see <TestTarget>` 标注**：
  - `supports/` 下 3 个测试类均已标注对应 `*Support` 类，建议在 `InlinedDelegateFieldCodeInjectorSupportTest` 中按需补充 `@see InlinedDelegateField` 与 `@see InlinedDelegateFields`。
  - `BrowserLauncherApplessCodeInjectorTest` 已正确标注 `@see BrowserLauncherApplessCodeInjector`。
  - `CodeInjectorsTest`、`CodeInjectorParameterBindingTest`、`CodeInjectorReturnValueTest` 均只笼统标注了 `@see CodeInjector`，未能精确指向实际被测类（`CodeInjectorBase`、`CodeInjectorContext`、`BaseCodeInjectorSupport`、`InjectMethod`、`InjectReturnValue` 等），建议补全。
- **`// region ... // endregion` 分组注释**：
  - 当前 `src/test/kotlin/icu/windea/pls/inject/` 下**全部 7 个测试类均未使用 `// region ... // endregion` 分组**。
  - 尤其是 `CodeInjectorsTest`（390 行、10 个 `@Test` + 5 个模型类 + 4 个辅助方法）、`CodeInjectorParameterBindingTest`（323 行、9 个 `@Test`）、`BrowserLauncherApplessCodeInjectorTest`（243 行、5 个 `@Test`）和 `InlinedDelegateFieldCodeInjectorSupportTest`（242 行、3 个模型类 + 3 个 `@Test`），强烈建议按“测试模型与注入器定义 / 辅助方法 / 按功能维度划分的测试用例”补充 `// region ... // endregion`（风格可参照 `SpecialUrlServiceTest`）。
- **其他结构性建议**：
  - **消除静默跳过风险**：`CodeInjectorsTest` 第 319、342、371 行使用 `if (findLoadedClass(...) != null) return` 作为前置保护，但目标类属于 `CodeInjectorsTest` 自身内部类，一旦同 JVM 内加载顺序变化就会静默跳过而不报错。建议改为向 `supports/*Test` 一样使用独立 `ByteArrayClassLoader`（或 `Assume` 显式标记跳过），从根本上避免假绿与类污染。
  - **收敛重复测试与过重基类**：`CodeInjectorsTest`、`CodeInjectorParameterBindingTest`、`CodeInjectorReturnValueTest` 均继承了 `BasePlatformTestCase` 且使用 `pluginId = "icu.windea.pls"` 触发插件类加载器定义动态类，其实如果改为 `ByteArrayClassLoader` 隔离加载，即可成为毫秒级纯单元测试，大幅降低执行成本并消除类加载器状态耦合。

---

## 四、优先级评估与后续补充建议

### 4.1 按实际风险与测试价值分级

#### 高优先级（兼容防线与核心运行时盲区）

1. **补充 `injectors/fix/` 内部 API 强依赖注入器测试（4 个零覆盖文件）**
   - 对象：`IdentifierHighlightingComputerCodeInjector`、`SymbolNavigationServiceImplCodeInjector`、`WithAttributesPresentationCodeInjector`、`InjectLanguageActionCodeInjector`。
   - 理由：这类注入器修复 IDE 自身缺陷或行为偏差，普遍依赖非公开类名、反射私有字段（`myPsiFile`、`targets`、`myElement`、`presentation`、`textAttributesKey`、`colorsScheme`）或反射静态方法，且其中 2 个使用扩展接收者（`Any.computeRanges`、`Any.paint`）。IDE 基线升级后最易发生静默失效或崩溃。
   - 建议形态：全面推广 `BrowserLauncherApplessCodeInjectorTest` 的双轨测试范式——① `BasePlatformTestCase` 下用 `ClassPool` 校验真实平台类的方法签名、私有字段存在性与字节码魔数合法性；② 用独立 `ClassPool` 镜像类（不污染真实类）验证各分支逻辑与异常降级。

2. **补充 `injectors/opt/` 批量兼容与行为验证（5 个文件，27 个注入器类）**
   - 对象：`OptimizedFieldCodeInjectors$BasePresentation`，以及 `CwtPsiCodeInjectors`（8）、`ParadoxScriptPsiCodeInjectors`（11）、`ParadoxLocalisationPsiCodeInjectors`（6）、`ParadoxCsvPsiCodeInjectors`（1）。
   - 理由：`BasePresentation` 是唯一真实使用 `OptimizedFieldCodeInjectorSupport` 处理平台类非私有/接口字段优化的注入器，存在线上运行风险；而 26 个 PSI 缓存注入器紧耦合 Grammar-Kit 生成代码（`src/main/gen/`）及父类继承链（`getText`/`getName`/`getValue`/`subtreeChanged`），一旦重新生成语法就可能失效。
   - 建议形态：
     - 为 26 个 PSI 缓存注入器编写参数化字节码校验测试（验证全部 44 个 `@FieldCache` 注解均能在目标类中找到对应方法与 `subtreeChanged`，并输出合法字节码）。
     - 为 `OptimizedFieldCodeInjectors$BasePresentation` 编写真实类 `ClassPool` 变换校验 + 隔离加载行为验证。

3. **补齐 `CodeInjectorContext` 与 `BaseCodeInjectorSupport` 高风险盲区**
   - 重点补充：**扩展接收者（`hasReceiver == true`）端到端测试**（填补生产中 4 个扩展接收者注入器未被框架测试覆盖的空白）、`applyCodeInjectors()` 异常隔离与取消传播测试、`reportError()` 单次抑制去重测试、`applyInjection()` 找不到注入器/方法/参数越界异常测试、`InjectMethod.value` 默认方法名回退、`Pointer.AFTER_FINALLY` 目标抛异常场景、`subclassOf` 参数兼容测试。
   - 建议形态：纯单元测试（`ClassPool` + 隔离 `ByteArrayClassLoader`）。

4. **补齐 `FieldCacheCodeInjectorSupport` 与 `OptimizedFieldCodeInjectorSupport` 核心路径**
   - `FieldCacheCodeInjectorSupport`：优先补测**父类方法代理生成（`super.<method>` 与 `super.subtreeChanged`）**、多 `@FieldCache` 共用同一 `cleanUp` 方法、目标方法返回 `null` 的 `__EMPTY_OBJECT__` 哨兵区分、以及 `cleanUp = ""` 与方法/清理方法缺失分支。
   - `OptimizedFieldCodeInjectorSupport`：优先补测 **`type != initType`（如接口声明 + 具体实现初始化）**、不兼容私有字段替换时的 `MethodCall` 强制转型重写、非私有字段替换约束、以及构造函数/方法中字段写操作重建。

#### 中优先级（核心功能注入器与生命周期）

5. **补充 `injectors/` 根包核心编辑器与语言功能注入器测试**
   - `LowLevelSearchUtilCodeInjector`：纯逻辑分支丰富（`§`、`£`、`$`、转义符），补测成本低且能直接保障查找用法正确性。
   - `LineCommentCopyPastePreProcessorCodeInjector` & `CommentByLineCommentHandlerCodeInjector`：保障 CWT `#`/`##`/`###` 三级注释编辑体验与 `CodeStyle` 协同。
   - `InjectionRegistrarImplCodeInjector`：验证与 `InjectedFileProcessor.EP_NAME` 的真实分发链路及真实平台方法签名兼容性。
   - `DDSImageReaderCodeInjector` & `TGAImageReaderCodeInjector`：补充真实类字节码变换校验及镜像类（含 `imageInput` 字段）委托/回退/异常降级测试，与 `Issue396Test` 形成完整闭环。

6. **补充 `CodeInjectorBase` 异常分支与 `CodeInjectorLifecycleListener` 过滤逻辑测试**
   - 覆盖缺失 `@InjectionTarget` 报错、`classPool == null` 跳过、以及 `CodeInjectorLifecycleListener` 对 `ChronicleConstants.pluginId` 的加载/卸载过滤。

#### 低优先级（次要功能注入器、已保留基础设施与现有测试重构）

7. **补充剩余功能注入器与保留基础设施测试**
   - `PathReferenceManagerImplCodeInjector`（验证 `PsiDynaReference` 与 `ParadoxPathReference` 过滤及 `returnValue` 原样回退）。
   - `FileRenderCodeInjector`（验证开关开启/关闭、`FileNode`/`VirtualFile` 与 `MetadataBased` 根信息过滤）。
   - `RefManagerImplCodeInjector`（验证 `RefFile` 相对路径分组与回退）。
   - `InlinedDelegateFieldCodeInjectorSupport`（补充显式 `delegateExpression` 与 `GETSTATIC`/`INVOKESTATIC`/`INVOKESPECIAL` 推导分支，因当前无生产使用而排在低优先级）。

8. **现有测试结构规范化重构**
   - 拆分第 3.2 节列出的 9 个“一对多”测试方法，使所有测试满足“一对一或多对一”原则。
   - 补全所有 7 个测试类的 `@see` 标注与 `// region ... // endregion` 分组，清理 `InlinedDelegateFieldCodeInjectorSupportTest` 末尾已注释的 smoke test。
   - 评估将 `CodeInjectorsTest`、`CodeInjectorParameterBindingTest`、`CodeInjectorReturnValueTest` 中的纯动态类注入测试去重并迁移到隔离 `ByteArrayClassLoader`（脱离 `BasePlatformTestCase`）。

---

## 五、报告数据来源与方法说明

- **生产代码盘点**：基于 `src/main/kotlin/icu/windea/pls/inject/` 全部 39 个 `.kt` 源文件的逐一阅读，并与 `src/main/resources/META-INF/chronicle-inject.xml`（4 个 `<codeInjectorSupport>`、41 个 `<codeInjector>`、1 个 `<injectedFileProcessor>` 扩展点）逐条核对。
- **测试代码盘点**：基于 `src/test/kotlin/icu/windea/pls/inject/` 全部 7 个 `.kt` 测试文件的逐方法审计，以及通过 IDE 语义索引检索 `src/test/` 下跨包引用 `icu.windea.pls.inject`、`InjectedFileProcessor`、`ImageToolService`、`Commenter`、`SpecialUrlService`、`ParadoxPathReference` 与 `LightElementBase` 的相关测试。
- **覆盖度与规范判定**：以各生产文件实际分支、反射路径与注入注解语义为基准进行人工比对，同时结合 `ChronicleFacade.isUnitTestMode()` 与 `CodeInjectorLifecycleListener` 运行时行为界定跨包测试的真实触达边界。
