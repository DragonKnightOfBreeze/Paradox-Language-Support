# `Options` 与 `Settings` 的定位边界及序列化实践

> - 模块：后端 > 基础设施与设置
> - 版本：v3.1.0+
> - 日期：2026-11-30
> - 状态：孵化中
> - 标签：`options` / `settings` / `serialization` / `credentials`

## 概述

统一规范插件中 `Options` 与 `Settings` 的概念边界、可变性约定与持久化模式，梳理从传统 `SimplePersistentStateComponent` + `BaseState` 向现代 `SerializablePersistentStateComponent` + `@Serializable` 不可变状态演进的方向与避坑约束。

## 概念与命名边界

### 1. 现有双轨语义

在插件既有实践中：
- **`Options`**：通常指**不可变数据类**（例如 `DownloadOptions`、`IoOptions`、`JsonOptions`、`MarkdownOptions`、`ParadoxMatchOptions`），带有合理默认值与预定义档位常量（如 `DEFAULT`），用于向服务或组件传入运行时行为参数。
- **`Settings`**：通常指**可变状态**（或绑定到 IntelliJ 平台持久化组件、设置表单的插件设置对象，如 `ChronicleSettings`、`ChronicleAiSettings`）。

### 2. 收敛后的分层准则

从更清晰的架构角度看，组件运行期理想状态下应当始终消费**不可变配置**，而持久化设置（`PersistentStateComponent`）只是配置值的一种来源（其他来源还包括预定义默认常量、环境变量或单元测试直接注入的实例）。但在命名与建模上，可以按主要用途区分两条自然路径：

1. **偏向“运行时参数 / 多源合并策略”时使用 `Options`**：
   - 适用于下载、IO、格式化、正则/相似度匹配、规则匹配、评估、渲染、外部工具调用等场景。
   - 插件设置只是 `Options` 的一种可选来源（例如从 `Settings` 转换而来）；无全局设置依赖的纯调用与测试可以直接构造 `Options` 或采用预定义常量。
2. **偏向“用户显式自定义、需持久化且直接作为组件输入”时使用不可变 `Settings`**：
   - 适用于模型提供商配置、模型配置、复杂可序列化用户配置清单等场景（如 AI 模块中的 `AiProviderSettings`、`AiModelSettings`）。
   - 如果该模型本身就是**不可变 `@Serializable data class`**，则它既能直接承担持久化存储模型，又能直接传入无状态组件或在单元测试中构造注入，无需为了兼容平台序列化而额外制造一套平行的 `State` 壳子或双份字段拷贝。
   - 当存在动态解析需求时（例如合并 `Settings` 中的环境变量开关、`PasswordSafe` 密钥与系统环境变量），可在进入传输/执行层之前由专门的解析器物化为运行时不可变的已解析入参（如 `ResolvedEndpoint` 或运行期 `Options`）。

## 基于 `SerializablePersistentStateComponent` 的现代持久化实践

### 1. 摆脱 `BaseState` 双模型负担

在升级至 IntelliJ Platform `2026.3`（`263`）与新版本 Kotlin / `kotlinx-serialization` 后，参考 `ParadoxDeclarativeHintsSettings` 已验证的做法：
- 直接使用 `SerializablePersistentStateComponent<State>` 配合 `@Serializable data class State(...)`（已不再需要 `@JvmField`）。
- 状态更新统一通过不可变副本 `updateState { it.copy(...) }` 完成，无需继承 `BaseState`，也无需在每个字段上堆砌 `@Property`、`@Tag`、`property(...)` 与 `string()` 委托。
- 列表、嵌套对象乃至可序列化多态结构（如多种协议/提供商配置）可以直接放进不可变 `State` 数据类中，避免平铺对称字段的重复复制。

### 2. 淘汰 `CredentialAttributes` 属性委托

早期代码（例如 `ChronicleAiSettings`）曾通过 `PlatformExtensions.kt` 中的 `CredentialAttributes.getValue` / `setValue` 扩展，在 `BaseState` 字段上直接声明 `var apiKey by CredentialAttributes(...)`。这一模式存在多处隐患：
- **EDT 同步阻塞风险**：每次读取或写入属性（包括在设置页构造与绑定 UI 时）都会在当前线程同步调用 `PasswordSafe.instance.getPassword` / `setPassword`，属于平台慢操作，容易引发界面卡顿或线程断言告警。
- **破坏数据模型纯洁性**：依赖 `PasswordSafe` 副作用的属性委托无法纳入 `BaseState` 变更追踪，也无法安全地进入不可变 `@Serializable data class` 的 `equals`、`copy` 与序列化流程。

**收敛准则**：
- 持久化状态对象（`@Serializable` `Settings`）**绝不直接保存明文密钥，也不挂载 `CredentialAttributes` 属性委托**，只保存稳定的凭据标识（例如基于提供商稳定 `id` 生成的键，而非可变的显示名称）。
- 敏感凭据（API Key、未来若需存储的代理密码等）统一收拢到专用凭据存储辅助类中，以挂起/异步方式在 `Dispatchers.IO` 上读写 `PasswordSafe`，UI 表单通过 `Dispatchers.EDT + ModalityState` 异步回填与提交。

### 3. 设置表单绑定方式取舍

切到不可变 `@Serializable data class` 后，在 `BoundConfigurable` 中有两种清晰绑定方式：
- 对于简单扁平字段：可通过 UI DSL 的 getter/setter 回调绑定（由 `DialogPanel` 在 `apply()` 时统一提交 `updateState`）。
- 对于嵌套列表、主从编辑或含异步密钥加载的复杂页面：在 `Configurable` 内部维护一份轻量局部草稿状态（draft），显式实现 `isModified`、`apply` 与 `reset`，避免将复杂的不可变集合硬塞进双向属性绑定中。

## 待验证与待测量项

在正式大规模推广 `SerializablePersistentStateComponent` 前（可先在 AI 模块试点验证）：
- 实测验证 IDEA `263` 下 `SerializablePersistentStateComponent` 对嵌套 `@Serializable`、`sealed class` 多态、`List`/`Map` 及后续版本增删字段默认值兼容性的实际 XML 存储格式与反序列化稳定性。
- 实测验证配置变更后的局部刷新通知机制（替代或配合原有的 `BaseState` 变更计数语义）。
