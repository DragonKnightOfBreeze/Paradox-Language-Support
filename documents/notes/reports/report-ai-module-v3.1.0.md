# AI 模块现状调研（3.1.0 快照）

> - 版本：`v3.1.0`
> - 日期：`2026-11-29`
> - 状态：`调研快照`
> - 调研范围：`icu.windea.pls.ai` 全量源码（`actions`、`intentions`、`manipulation`、`services`、`providers`、`model`、`prompts`、`ChronicleAiBundle`），以及跨包的 AI 设置、设置页面、资源包、提示词资源、平台/仓库可复用基础设施、AI 测试与环境契约、既有文档与想法条目。

## 摘要

- AI 模块当前共 49 个 Kotlin 源文件、约 3305 行（不含资源与测试），整体规模不大，但依赖面与职责面并不小。
- 生产代码直接依赖 LangChain4J 1.22.0 的 4 个显式模块与 8 个 JAR，连同传递依赖的 Jackson 2.22 与 Mutiny Zero，按本地 Gradle 缓存 JAR（不含 sources/javadoc）估算约 4.27 MB。
- `ChatFlowProducer`、`ChatFlowReply`、`ChatFlowExtensions` 已构成一层“半隔离”的流式抽象，但仍以 lc4j 的 `ChatResponse`、`TokenStream`、`Content`、`ToolExecutionRequest` 等类型出现在公开签名中；`services`、`providers`、`manipulation` 中的 lc4j 类型则是直接泄漏。
- 目录命名存在明显歧义：`services/` 是平台 `@Service`，`manipulation/` 是普通 `object` 却同样以 `Service` 命名，而 `providers/ChatModelManager` 又是 Manager；三者与 lc4j 自身的 “service” 语义并不对齐。
- 提供商当前是固定枚举 `OPEN_AI`、`ANTHROPIC`、`LOCAL`，分别绑定 lc4j 的具体模型类；OpenAI 兼容端点已可通过 `baseUrl` 复用（中文环境默认指向 DeepSeek），但设置层没有“端点 + 预设”的一等模型。
- API Key 实际通过 `CredentialAttributes` + `PasswordSafe` 存储，其余字段写入插件设置 XML；用户文档中关于“记忆窗口”的描述与实现存在偏差，因为实现只把用户消息加入记忆，没有把模型回复加入记忆。
- 提示词系统是自研的 455 行模板引擎 + 8 个 Markdown 文件，实际只使用了 `@include` 与 `@if`，未使用 `@elseif`、`@else`；变量注入存在“注入但未被模板消费”的冗余项。
- 分块按“条目数”硬切，不按字符数或 token 数；流式结果按换行拼装与解析，未校验富文本语法是否保留；`LocalisationAiResult.fromLine` 对缺少引号、输出多余行等情况缺少防护。
- 测试只有 1 个离线模板引擎单测与 3 个 `assume` 门控的真实端点集成测试；仓库中没有 `DEEPSEEK_KEY`，DeepSeek 通过 OpenAI 兼容端点与 `OPENAI_API_KEY` 使用。
- 既有文档、`ideas.md`、`roadmap/v3.1.0.md` 已提出 AI 模块瘦身与清理方向，但尚未形成 AI 模块专属 ADR 或端点/提供商契约文档。

## 调研方法与来源

本次调研仅基于当前仓库自身的代码、构建配置、测试、资源与维护者文档，并通过 `intellij-index` MCP 读取依赖库源码以核对 lc4j 的实际 HTTP/SSE 行为；未参考、搜索或克隆任何外部参考项目。

- 构建与依赖：`build.gradle.kts:155-173`，本地 Gradle 缓存的 `dev.langchain4j`、`com.fasterxml.jackson.core`、`io.smallrye.reactive` 等 JAR，以及 `./gradlew dependencies --configuration runtimeClasspath` 的解析结果。
- AI 源码：`src/main/kotlin/icu/windea/pls/ai/**`。
- 跨包设置与注册：`src/main/kotlin/icu/windea/pls/base/settings/ChronicleAiSettings.kt`、`ChronicleAiSettingsConfigurable.kt`、`src/main/resources/META-INF/chronicle-ai.xml`、`chronicle-base.xml`、`plugin.xml`、`src/main/resources/messages/ChronicleAiBundle*.properties`、`src/main/resources/prompts/**`。
- 平台与仓库基础设施：`JsonService`、`DownloadService`、`ProxyService`、`ChronicleCapabilities`、`ChronicleFacade`、`PasswordSafe` 扩展、协程 `chunked`/`toLineFlow`。
- 测试与契约：`src/test/kotlin/icu/windea/pls/ai/**`、`ChronicleAssume`、`ChronicleTestScope`、`ChronicleCapabilities.Test`、`documents/notes/guidelines/testing.md`。
- 既有文档与想法：`documents/design/prompt-template-engine.md`、`documents/notes/guidelines.md`、`documents/notes/ideas.md`、`documents/notes/roadmap/v3.1.0.md`、`docs/zh/ai.md`、`docs/en/ai.md`。

## 1. 依赖与包体积现状（LangChain4J 耦合面量化）

### 1.1 构建声明与打包方式

AI 依赖在 `build.gradle.kts:155-173` 中以 4 条 `implementation` 声明，版本统一为 `1.22.0`：

- `dev.langchain4j:langchain4j:1.22.0`。
- `dev.langchain4j:langchain4j-open-ai:1.22.0`。
- `dev.langchain4j:langchain4j-anthropic:1.22.0`。
- `dev.langchain4j:langchain4j-ollama:1.22.0`。

四条声明都排除了 `org.jspecify:jspecify` 与 `org.slf4j:slf4j-api`，后者由 `compileOnly` 提供（`build.gradle.kts:191`）。构建脚本没有引入 Shadow/relocate/shade 逻辑，也没有把 lc4j 加入任何排除清单；`excludesInJar` 为空，`excludesInZip` 只处理 SQLite（`build.gradle.kts:31-34`），因此 lc4j 及其传递 JAR 会以独立 JAR 形式进入插件分发包。

### 1.2 依赖树与 JAR 体积

`runtimeClasspath` 解析结果显示，lc4j 4 个显式模块会引入以下运行期模块：

| 来源 | 模块 | 本地 JAR 体积（KB） | 说明 |
| --- | --- | --- | --- |
| 显式 | `langchain4j` | 455.7 | 记忆、异常、通用内部类 |
| 显式 | `langchain4j-core` | 776.5 | `ChatModel`/`StreamingChatModel`/消息/响应模型 |
| 显式 | `langchain4j-open-ai` | 396.8 | OpenAI 兼容模型实现 |
| 显式 | `langchain4j-anthropic` | 167.8 | Anthropic 模型实现 |
| 显式 | `langchain4j-ollama` | 120.9 | Ollama 模型实现 |
| 传递 | `langchain4j-http-client` | 41.2 | HTTP 客户端抽象与 SSE 解析器 |
| 传递 | `langchain4j-http-client-jdk` | 19.0 | 基于 JDK `HttpClient` 的实现 |
| 传递 | `langchain4j-reactive-streaming` | 9.1 | 响应式流桥接（`mutiny-zero`） |
| 传递 | `jackson-annotations` 2.22 | 82.2 | lc4j 请求/响应 JSON |
| 传递 | `jackson-core` 2.22.1 | 580.2 | lc4j 请求/响应 JSON |
| 传递 | `jackson-databind` 2.22.1 | 1666.4 | lc4j 请求/响应 JSON |
| 传递 | `mutiny-zero` 1.3.1 | 57.8 | 流式背压 |

按上述本地缓存文件估算，lc4j 自身 8 个 JAR 约 1987 KB（约 1.94 MB），传递依赖约 2386.6 KB（约 2.33 MB），合计约 4373.6 KB（约 4.27 MB）。这是“JAR 文件字节”口径，不是压缩后的插件 ZIP 体积，也不是运行时内存占用。

值得注意的是，仓库自身处理结构化数据使用的是 `kotlinx-serialization-json` 与 `JsonService`（`src/main/kotlin/icu/windea/pls/core/data/JsonService.kt:24-94`），生产代码中没有 `com.fasterxml.jackson`/`tools.jackson` 的导入。因此 lc4j 引入的 Jackson 2.22 是纯粹为 AI 请求/响应服务的第二套 JSON 栈，而不是仓库既有 JSON 能力的复用。

### 1.3 LangChain4J 引用面盘点

生产代码中对 lc4j 的引用共 41 条 import，涉及约 26 个不同符号。按耦合方式可分为三类：

| 边界 | 位置 | 引用的 lc4j 符号 | 判断 |
| --- | --- | --- | --- |
| 提供商构造 | `providers/OpenAiChatModelProvider.kt:7-9` | `Capability`、`OpenAiChatModel`、`OpenAiStreamingChatModel` | 直接泄漏，绑定具体厂商模型类 |
| 提供商构造 | `providers/AnthropicChatModelProvider.kt:6-7` | `AnthropicChatModel`、`AnthropicStreamingChatModel` | 直接泄漏 |
| 提供商构造 | `providers/LocalChatModelProvider.kt:7-8` | `OllamaChatModel`、`OllamaStreamingChatModel` | 直接泄漏 |
| 提供商契约 | `providers/ChatModelProvider.kt:3-4`、`ChatModelProviderBase.kt:3-4`、`ChatModelManager.kt:3-4` | `ChatModel`、`StreamingChatModel` | 直接泄漏，接口签名即 lc4j 类型 |
| 业务服务 | `services/TranslateLocalisationAiService.kt:9-11`、`PolishLocalisationAiService.kt:9-11` | `SystemMessage`、`UserMessage`、`ChatRequest` | 直接泄漏，消息组装未抽象 |
| 业务服务 | `services/ManipulateLocalisationAiService.kt:3-4` | `ChatMemory`、`MessageWindowChatMemory` | 直接泄漏，记忆策略绑定 lc4j |
| 错误处理 | `manipulation/AiManipulationService.kt:3` | `LangChain4jException` | 直接泄漏，异常类型判定绑定 lc4j |
| 流式封装 | `model/ChatFlowProducer.kt:3-11` | `Markers`、`ChatResponse`、`CompleteToolCall`、`PartialThinking`、`StreamingChatResponseHandler`、`Content`、`TokenStream`、`BeforeToolExecution`、`ToolExecution` | 半隔离，`ChatFlowReply` 已把事件收敛为自研 sealed interface，但底部仍以 lc4j 类型构造事件 |
| 流式封装 | `model/ChatFlowReply.kt:3-5` | `ToolExecutionRequest`、`ChatResponse`、`Content` | 半隔离，自研事件的数据载荷仍暴露 lc4j 类型 |
| 流式封装 | `model/ChatFlowExtensions.kt:5-9` | `ChatMessage`、`UserMessage`、`StreamingChatModel`、`ChatRequest`、`TokenStream` | 半隔离，扩展函数挂在 lc4j 类型上 |
| 流式结果 | `model/ChatFlowCompletionResult.kt:3`、`ChatFlowCompletionException.kt:5` | `ChatResponse` | 半隔离，结果对象保存 lc4j 响应 |

可以客观地说，`ChatFlowProducer`/`ChatFlowReply`/`ChatFlowCompletionResult` 这组抽象已经把“流式事件”从业务层收敛了一层，但并未做到“业务层不感知 lc4j”：业务服务仍然直接构造 `SystemMessage`、`UserMessage`、`ChatRequest` 与 `ChatMemory`，提供商仍然直接返回 lc4j 的 `ChatModel`/`StreamingChatModel`。

### 1.4 观察与待探讨问题

- 当前依赖选择以“直接用现成模型实现”为主，代价是 4.27 MB 量级的额外 JAR 与第二套 JSON 栈；如果目标只是 OpenAI 兼容、Anthropic 兼容与 Ollama 三类 HTTP/SSE，自研传输层的依赖面理论上可以更小。
- 透明替换 lc4j 的主要障碍不在 HTTP 本身，而在于 `ChatModelProvider`、`services`、`manipulation` 三处的直接类型泄漏，以及 `ChatFlowReply` 载荷中的 lc4j 类型。
- 需要进一步裁决：是否保留 lc4j 作为“可选实现”，还是彻底移除并以 Kotlin-First 客户端替代；若保留，是否至少把提供商契约改为仓库自有类型，以避免 lc4j 版本升级造成跨模块影响。

## 2. AI 模块整体架构与“Service/服务”命名歧义

### 2.1 目录与角色

- `actions/localisation/`：批量动作，面向文件或目录，继承 `ManipulateLocalisationActionBase`，注册在 `chronicle-ai.xml:39-49`。
- `intentions/localisation/`：编辑器意向，面向光标位置或选区，继承 `ManipulateLocalisationIntentionBase`，注册在 `chronicle-ai.xml:3-36`。
- `manipulation/`：面向本地化操作的编排层与 UI 辅助，包含 `AiManipulationService`（描述/错误消息优化）与 `ParadoxLocalisationAiManipulationService`（结果收集、校验、弹窗）。
- `services/`：平台 `@Service`，含 `TranslateLocalisationAiService`、`PolishLocalisationAiService`，以及抽象基类 `ManipulateLocalisationAiService`。
- `providers/`：提供商枚举、契约、缓存基类、三个具体实现与 `ChatModelManager`。
- `model/`：请求、结果、错误信息、流式事件与常量。
- `prompts/`：模板引擎、加载器、指令与入口 `Prompts`。

`ChronicleAiBundle` 位于 `ai` 包根，资源包为 `messages.ChronicleAiBundle`（`ChronicleAiBundle.kt:9-25`）。

### 2.2 完整调用链

以“替换为翻译后的本地化”为例，调用链如下：

1. 动作 `AiReplaceLocalisationWithTranslationAction` 在 `isAvailable` 中检查 `ChronicleAiSettings.isEnabled()`（`actions/localisation/AiReplaceLocalisationWithTranslationAction.kt:32-34`）。
2. `createPopup` 调用 `ParadoxLocalisationAiManipulationService.createPopup`（同文件 `:36-38`；弹窗实现见 `manipulation/ParadoxLocalisationAiManipulationService.kt:74-117`）。
3. `doHandleAll` 在文件级并发中构造 `TranslateLocalisationAiRequest`，并调用 `handleTextWithAiTranslation`（同文件 `:41-92`）。
4. `ParadoxLocalisationAiManipulationService.handleTextWithAiTranslation` 取得 `TranslateLocalisationAiService.getInstance()` 并调用 `manipulate(request)`，再用 `collectResultFlow` 收集结果（`manipulation/ParadoxLocalisationAiManipulationService.kt:31-52`）。
5. `TranslateLocalisationAiService.manipulate` 通过 `ChatModelManager.getStreamingChatModel()` 取得 lc4j 流式模型，按 `localisationChunkSize` 分块，逐块构造 `ChatRequest` 并调用 `chatModel.chatFlow(...)`（`services/TranslateLocalisationAiService.kt:29-61`）。
6. `ChatFlowExtensions.chatFlow` 把 lc4j 回调转换为 `Flow<ChatFlowReply>`，再经 `toLineFlow` 变成逐行字符串，最后由 `LocalisationAiResult.fromLine` 解析（`model/ChatFlowExtensions.kt:24-30`、`:104-106`、`model/results/LocalisationAiResult.kt:13-23`）。
7. `collectResultFlow` 按 `request.index` 取对应上下文，校验键名并写入 `context.newText`，再回调动作层执行 `replaceText`（`manipulation/ParadoxLocalisationAiManipulationService.kt:43-71`；写回见 `lang/manipulation/ParadoxLocalisationManipulationService.kt:74-84`）。

意向路径与之镜像：单文件、元素范围、无文件级并发，其余步骤相同（例如 `intentions/localisation/AiReplaceLocalisationWithTranslationIntention.kt:44-108`）。

### 2.3 “Service/服务”命名歧义

当前存在至少四层“service”语义：

- 平台 `@Service`：`TranslateLocalisationAiService`、`PolishLocalisationAiService`（`services/*.kt:27-28`）由 IntelliJ 平台管理生命周期。
- 抽象业务服务：`ManipulateLocalisationAiService`（`services/ManipulateLocalisationAiService.kt:10`）提供分块大小、记忆大小与 `ChatMemory` 构造。
- 普通 Kotlin 单例却命名为 `Service`：`AiManipulationService`（`manipulation/AiManipulationService.kt:11`）与 `ParadoxLocalisationAiManipulationService`（`manipulation/ParadoxLocalisationAiManipulationService.kt:30`）并未注册为平台服务。
- lc4j 语义：`ChatFlowProducer` 引用了 `dev.langchain4j.service.TokenStream`（`model/ChatFlowProducer.kt:9`），但项目并未使用 lc4j 的 `AiServices` 代理式服务。

按 `documents/notes/guidelines.md:80-86` 的分层约定，`Service` 偏底层、`Manager` 偏高层、`Util` 偏特定用途；而当前 `ParadoxLocalisationAiManipulationService` 实际上承担了 UI 弹窗、流程编排与结果校验，更接近高层编排器，却仍以 `Service` 命名；`AiManipulationService` 更接近 `Util`。这会造成“看到 `*Service` 无法判断是否是平台服务、是否可注入、是否无状态”的阅读成本。

### 2.4 观察

- `AiService` 只是一个空标记接口（`services/AiService.kt:3`），没有定义任何能力契约，实际作用有限。
- `manipulation` 包名来自通用 `manipulation` 约定，但其中的 `createPopup` 属于 UI 关注点，与“操作本地化状态”的语义混在一起。
- 若后续瘦身，建议优先澄清 `providers`（传输与模型）与 `services`（业务编排）的边界，再决定 `manipulation` 中哪些方法上移为 `Manager`、哪些下移为 `Util`。

## 3. 提供商配置、模型选择与设置页面设计

### 3.1 类型与实现

`ChatModelProviderType` 是固定枚举，只有 `OPEN_AI`、`ANTHROPIC`、`LOCAL` 三项（`providers/ChatModelProviderType.kt:10-23`），`resolve` 对未知类型静默回退到 `OPEN_AI`（同文件 `:25-29`）。`ChatModelProvider` 是 sealed interface，要求实现 `getChatModel()`、`getStreamingChatModel()`、`checkStatus()`，并内嵌空 `Options` 与 `StatusResult`（`providers/ChatModelProvider.kt:14-37`）。

`ChatModelProviderBase` 以 `@Volatile` 缓存 `ChatModel`/`StreamingChatModel`，并在 `options` 变化时重建（`providers/ChatModelProviderBase.kt:11-44`）。`checkStatus` 在 `options == null` 时直接返回“缺失配置”（同文件 `:46-52`）。

`ChatModelManager` 是普通 `object`：单元测试模式读取系统属性 `chronicle.ai.providerType`，否则读取设置；`getProvider` 用 `when` 映射到三个单例（`providers/ChatModelManager.kt:9-32`）。

### 3.2 配置模型与状态存储

`ChronicleAiSettings` 是平台 `@Service` + `SimplePersistentStateComponent`，状态名为 `PlsAiSettings`，存储在 `ChronicleConstants.pluginSettingsFileName` 指定的 XML 中（`base/settings/ChronicleAiSettings.kt:20-23`）。状态字段包括：

- `enable`（默认 `false`）、`withContext`（默认 `false`）、`providerType`（默认 `OPEN_AI`）（同文件 `:35-38`）。
- `features.localisationChunkSize`（默认 100）、`localisationMemorySize`（默认 10000）（同文件 `:57-61`）。
- `openAI`/`anthropic`/`local` 三组独立字段（同文件 `:68-106`）。

API Key 并不以明文写入 XML：`apiKey` 使用 `CredentialAttributes("PLS_AI_OPEN_AI_API_KEY")` 与 `CredentialAttributes("PLS_AI_ANTHROPIC_API_KEY")`（同文件 `:72`、`:88`），其属性委托在 `core/PlatformExtensions.kt:675-681` 中落到 `PasswordSafe.instance.getPassword/setPassword`。因此更准确的说法是“API Key 存入 `PasswordSafe`，其余字段存入设置 XML”，而不是“明文 XML”。

`Options` 侧支持“设置值、默认值、环境变量、默认环境变量”四种来源，由 `OptionProvider` 按优先级解析（`core/options/OptionProvider.kt:17-51`）。三个提供商都各自复制了一套 `Options`、`Properties`、`AtomicProperties` 与 `forUnitTest`/`fromProperties`/`fromSettings` 逻辑（`providers/OpenAiChatModelProvider.kt:100-175`、`AnthropicChatModelProvider.kt:75-150`、`LocalChatModelProvider.kt:111-174`），重复度较高。

### 3.3 设置页面

`ChronicleAiSettingsConfigurable` 注册于 `chronicle-base.xml:27-29`，ID 为 `chronicle.ai`。页面结构为：

- `general`：`enable`、`withContext`、`providerType` 下拉框（`base/settings/ChronicleAiSettingsConfigurable.kt:43-62`）。
- `features`：分块大小（1..Int.MAX）、记忆大小（0..Int.MAX）（同文件 `:64-80`）。
- `openAI`/`anthropic`/`local`：模型名、API 端点、API Key、`fromEnv` 与环境变量名，三个分组结构基本对称（同文件 `:82-249`）。

设置页面同时绑定 `AtomicProperties` 与持久化 `settings`，因此“测试”按钮可以使用尚未保存的值（同文件 `:131-136` 等）。`providerType` 也在本地化操作弹窗中可切换，并立即写回设置（`manipulation/ParadoxLocalisationAiManipulationService.kt:82-83`、`:97-99`）。

### 3.4 连接测试与校验

- OpenAI：先请求 `$baseUrl/models` 检查端点与鉴权，再发送 `Say 'hello world'`（`providers/OpenAiChatModelProvider.kt:47-94`）。
- Anthropic：只发送 `Say 'hello world'`（`providers/AnthropicChatModelProvider.kt:42-69`）。
- Ollama：依次检查 `/api/version`、`/api/tags` 中是否存在指定模型，再发送 hello world（`providers/LocalChatModelProvider.kt:41-105`）。

`checkStatus` 在非单元测试模式下使用 `runWithModalProgressBlocking`，在单元测试模式下使用 `runBlocking`（例如 `OpenAiChatModelProvider.kt:60-63`）。`/models` 与 Ollama API 检查使用 `HttpRequests` 与固定 3000ms 连接/读取超时（同文件 `:74`、`LocalChatModelProvider.kt:70`、`:83`），hello world 则走 lc4j 默认超时。

校验方面，设置页面只对“模型名为空”“API Key 为空”给出 warning，并且注释明确说明“不强制通过验证”（`ChronicleAiSettingsConfigurable.kt:251-266`）；API Endpoint 的校验函数被注释掉（同文件 `:256-259`）。`checkStatus` 的失败也只通过对话框提示，不阻止保存。

### 3.5 局限与演进约束

- 固定枚举把“厂商”与“协议”绑在一起；虽然 OpenAI 提供商可以指向任意 OpenAI 兼容端点（中文环境默认 `https://api.deepseek.com`，见 `ai/model/AiConstants.kt:18-34`），但用户界面没有“预设 + 自定义端点”的概念，也没有独立的“协议类型”和“显示名称”。
- `ChatModelProviderType.resolve` 对未知值静默回退 `OPEN_AI`，会掩盖配置错误。
- 三个 `Options` 实现高度重复，且 `LocalChatModelProvider.forUnitTest` 要求同时提供 `OLLAMA_MODEL` 与 `OLLAMA_BASE_URL`，没有默认端点；OpenAI/Anthropic 则允许端点缺省。
- 连接测试是同步阻塞式，且问候请求没有显式短超时；在网络不佳时可能让设置页面等待较久。
- 若演进为“灵活端点驱动 + 预设”，需要先确定：协议枚举（OpenAI Chat Completions、Anthropic Messages、Ollama 及其他）与厂商预设是否分离；密钥、端点、模型、环境变量名是否统一为一张可重复的端点配置；默认模型/端点是否继续依赖界面语言。
- 需要进一步裁决：自定义端点是否允许任意 header、组织 ID、项目 ID、额外请求参数；这些在 lc4j 的 builder 中存在，但当前 `Options` 未暴露。

## 4. HTTP 请求组装、流式响应、错误处理与平台基础设施

### 4.1 LangChain4J 接管的范围

通过 `intellij-index` 读取 lc4j 1.22.0 源码，可以确认当前由 lc4j 接管的细节：

- 请求体序列化：lc4j 使用 Jackson 2.22 将 `ChatRequest` 序列化为厂商格式（`langchain4j-open-ai`、`langchain4j-anthropic`、`langchain4j-ollama`）。
- 传输：`langchain4j-http-client-jdk` 的 `JdkHttpClient` 基于 JDK `java.net.http.HttpClient`；非流式使用 `BodyHandlers.ofByteArray()`，流式使用 `BodyHandlers.ofInputStream()` 并把响应体交给 `ServerSentEventParser`（`JdkHttpClient.java` 的 `execute`/`execute(HttpRequest, ServerSentEventParser, ServerSentEventListener)`/`stream` 方法）。
- SSE 解析：`DefaultServerSentEventParser` 按行读取，识别 `event:` 与 `data:` 字段，空行触发事件；`Incremental` 变体按字节 `\n` 边界增量解析。
- 流式背压：`mutiny-zero` 的 `ZeroPublisher`/`Tube` 承载事件流。
- 错误封装：非 2xx 响应抛出 `HttpException(statusCode, body)`（`JdkHttpClient.java` 的 `execute` 与 `executeAsync`）。

项目侧只负责“把 lc4j 回调转换成协程 Flow”，不直接构造 HTTP 请求，也不解析 SSE。

### 4.2 项目侧流式封装

`ChatFlowProducer` 把 lc4j 的 `StreamingChatResponseHandler`/`TokenStream` 回调映射为 `ChatFlowReply`，并通过 `ProducerScope.trySend` 发送（`model/ChatFlowProducer.kt:17-87`）。`ChatFlowReply` 定义了 9 种事件：`PartialResponse`、`PartialThinking`、`Retrieved`、`IntermediateResponse`、`BeforeToolExecution`、`ToolExecuted`、`CompleteToolCall`、`CompleteResponse`、`Error`（`model/ChatFlowReply.kt:7-45`）。

`ChatFlowExtensions.chatFlow` 用 `callbackFlow` 包装 `StreamingChatModel.chat`，`awaitClose()` 负责取消（`model/ChatFlowExtensions.kt:24-30`）。`onCompletionResult` 汇总 thinking/text、状态与错误（同文件 `:48-84`）；`toTokenFlow` 只保留 `PartialResponse`，遇到 `Error` 抛出（同文件 `:90-102`）；`toLineFlow` 再委托给仓库通用的换行聚合（同文件 `:104-106`；`core/coroutines/FlowExtensions.kt:35-51`）。

需要指出，`ChatFlowProducer.applyTo(TokenStream)`、`asChatFlow`、`ChatFlowCompletionException`，以及 `ChatFlowReply` 中的 `Retrieved`、`IntermediateResponse`、`BeforeToolExecution`、`ToolExecuted`、`CompleteToolCall` 在当前本地化链路中没有消费者。这些是通用化预置能力，但对当前 MVP 而言属于未使用面。

### 4.3 错误处理

`AiManipulationService.getOptimizedErrorMessage` 对 `LangChain4jException` 的消息做启发式解析：先尝试 `JsonService.read<OpenAiErrorInfo>`，再尝试 `JsonService.read<AnthropicErrorInfo>`，成功则格式化为 `[code] message` 或 `[type] message`，否则回退到原始 `message`（`manipulation/AiManipulationService.kt:16-35`）。

`OpenAiErrorInfo` 期望 `{"error":{"code","type","message","param"}}`（`model/errors/OpenAiErrorInfo.kt:10-21`），`AnthropicErrorInfo` 期望 `{"type":"error","error":{"type","message"}}`（`model/errors/AnthropicErrorInfo.kt:9-18`）。该解析依赖 lc4j `HttpException` 的 `message` 恰好是响应体原文；一旦 lc4j 在消息中加入前缀、截断或非 JSON 内容，解析就会失败并回退为整段消息。对 Ollama 错误、代理错误、超时与 TLS 错误，则没有专门的错误模型。

### 4.4 现有可复用底座

- JSON：`JsonService` 基于 `kotlinx-serialization`，已支持 UTF-8 BOM 兼容与统一 `JsonOptions`（`core/data/JsonService.kt:24-94`）。
- HTTP：`DownloadService` 已使用 JDK `java.net.http.HttpClient`，实现重试、超时、限速、SHA-256、取消时关闭响应体与 watchdog（`core/util/net/DownloadService.kt:40-246`）。
- 代理：`ProxyService` 已实现 IDE 静态代理、环境变量、默认 `ProxySelector`、JVM 系统属性的优先级解析（`core/util/net/ProxyService.kt:15-35`），并在下载场景中显式应用（`DownloadService.kt:95`、`:227-235`）。
- 设置与密钥：`PasswordSafe` 属性委托（`core/PlatformExtensions.kt:675-681`）。
- 协程：`withBackgroundProgress`、`forEachConcurrent`、`checkCanceled`、`job.invokeOnCompletion`、`callbackFlow`/`awaitClose` 已在动作与下载链路中使用。

当前 AI 传输没有复用 `ProxyService`，而是依赖 lc4j 的 JDK `HttpClient` 默认 `ProxySelector`。`ChatModelProvider` 的注释声称“IDE 自身的代理设置会被自动应用”（`providers/ChatModelProvider.kt:6-12`），但从实现看，IDE 静态代理是否生效取决于平台是否安装了默认 `ProxySelector`，项目并未像 `DownloadService` 那样显式通过 `ProxyService` 注入代理。这是一个需要在替换传输层时明确处理的差异点。

### 4.5 局限

- 请求/SSE/错误三层都黑盒在 lc4j 内，项目无法在不升级 lc4j 的情况下定制重试、超时、代理、请求头、日志脱敏策略。
- `ChatFlowProducer` 使用 `org.slf4j` 的 `Markers.SENSITIVE` 记录 token（`model/ChatFlowProducer.kt:15-62`），但日志仍可能包含模型输出；需要确认平台日志配置是否按敏感标记脱敏。
- lc4j 与仓库使用两套 JSON 栈，错误模型又依赖字符串解析，整体一致性较弱。

## 5. 提示词系统（模板引擎 vs 代码拼接）

### 5.1 模板与变量使用密度

`src/main/resources/prompts/` 下共 8 个 Markdown 文件：

- 4 个主模板：`translate-localisation.md`、`translate-localisation_zh.md`、`polish-localisation.md`、`polish-localisation_zh.md`。
- 4 个 include：`includes/localisation-context.md`、`includes/localisation-context_zh.md`、`includes/localisation-text-syntax.md`、`includes/localisation-text-syntax_zh.md`。

按当前文件统计：

- 占位符共 16 处，去重后 8 个变量：`game_type_title`、`target_locale_text`、`description`、`mod_name`、`file_path`、`supports_concept_command`、`supports_text_format`、`supports_text_icon`。
- `@include` 共 8 处；`@if`/`@endif` 各 14 处；`@elseif`/`@else` 为 0 处。
- 模板实际只使用了“包含”和“单变量真假判断”两种控制流，没有使用多分支能力。

对应的变量注入位于 `model/requests/ManipulateLocalisationAiRequest.kt:23-41`、`TranslateLocalisationAiRequest.kt:22-28`、`PolishLocalisationAiRequest.kt:20-24`。其中 `index`、`total`、`game_type_id`、`target_locale_id` 被写入变量表，但当前 8 个模板均未消费，属于“注入但未使用”的冗余项。

### 5.2 模板引擎实现

`PromptTemplateEngine` 是入口，默认使用 `ClasspathPromptTemplateLoader`，`maxIncludeDepth` 默认为 16（`prompts/PromptTemplateEngine.kt:12-26`）。`PromptTemplateImpl` 约 455 行，负责：

- 去尾空白、按行解析注释指令（`PromptTemplateImpl.kt:29-99`）。
- 递归渲染 `@include`，检测循环与深度（同文件 `:103-160`）。
- 解析 `@if`/`@elseif`/`@else`/`@endif` 分支并渲染（同文件 `:161-234`、`:259-312`）。
- 一次性替换 `{{var}}` 占位符（同文件 `:351-359`）。
- 路径规范化、相对路径解析与越界防护（同文件 `:371-389`）。

指令注册表内置 5 个指令（`prompts/PromptTemplateDirectiveRegistry.kt:8-22`），指令定义见 `prompts/PromptTemplateDirectives.kt:9-50`。`PromptTemplateLoaders.kt` 同时提供类路径与文件系统加载器，并带 1 小时访问过期缓存（`prompts/PromptTemplateLoaders.kt:15-53`）。

### 5.3 两种方案的利弊

继续维护轻量模板引擎的利：

- 提示词以 `.md` 资源存在，便于非代码编辑、审阅与本地化（中英文两套）。
- 条件与 include 能让“语法说明”和“上下文说明”复用，避免在 Kotlin 中重复长字符串。
- 已有 655 行 `PromptTemplateEngineTest` 覆盖占位符、条件、include、循环、深度、换行与异常分支。

继续维护的弊：

- 引擎实现承担了远超当前使用面的复杂度：`@elseif`/`@else`、嵌套分支、换行模式、错误恢复、路径规范化等，但模板没有使用多分支。
- 455 行引擎 + 655 行测试相对于 8 个小模板而言维护成本偏高。
- 模板中的占位符名称与 Kotlin 变量表是弱契约，拼写错误只在运行时以“保留原样”或“条件为假”的方式体现。

改为代码直接组装/简化方案的利：

- 变量与模板在同一编译单元内，编译器可检查字段名与结构。
- 可以按请求类型构造类型安全的 prompt 片段，减少字符串键。
- 若模板收敛为“几段固定文本 + 少量条件”，代码组装的复杂度可能低于引擎。

改为代码直接组装的弊：

- 失去 `.md` 的外部可编辑性与中英文资源分离；提示词改动需要改 Kotlin。
- 长文本进入代码后会增加源码噪声，且不利于审阅 diff。
- 需要迁移或删除现有引擎与测试，短期成本明确。

### 5.4 迁移代价

若采用“保留模板但缩小引擎”的路线，可先移除未使用的 `@elseif`/`@else` 与嵌套分支，保留 `@include`、`@if`、占位符，测试面可显著缩小。若采用“代码组装”的路线，需要重写 `Prompts.kt` 的 4 个入口与 include 内容，删除 `PromptTemplateEngine`/`PromptTemplateImpl`/指令注册表/加载器与对应测试，并处理文件系统加载器是否还有其他用途。当前没有发现 `FilePromptTemplateLoader` 的生产调用，它更像是为未来扩展预留的能力。

## 6. 文本截断与批量分块策略

### 6.1 分块与记忆

`ManipulateLocalisationAiService.getChunkSize()` 读取 `features.localisationChunkSize` 并保证至少为 1；`getMemorySize()` 读取 `features.localisationMemorySize` 并保证至少为 0；`getMemory()` 用 `memorySize / chunkSize` 作为 `MessageWindowChatMemory.withMaxMessages(...)` 的参数（`services/ManipulateLocalisationAiService.kt:13-24`）。

`TranslateLocalisationAiService.manipulate` 与 `PolishLocalisationAiService.manipulate` 都用 `request.localisationContexts.asFlow().chunked(chunkSize)` 按“条目数量”切块（`services/TranslateLocalisationAiService.kt:36-40`、`services/PolishLocalisationAiService.kt:36-40`；`core/coroutines/FlowExtensions.kt:13-26`）。每个分块把一条 `UserMessage` 加入 memory，然后用 `ChatRequest.builder().messages(memory.messages())` 发送（`TranslateLocalisationAiService.kt:44-46`）。

这里有两个需要明确的事实：

- 分块只按条目数，不按字符数、token 数或富文本片段数；单条很长的本地化文本不会被单独截断或拆分。
- memory 只 `add` 用户消息，没有把模型回复加入 memory。因此所谓“记忆窗口”实际是“之前输入分块的窗口”，而不是完整对话记忆。用户文档中“AI 在处理后续分块时能参考之前的上下文”（`docs/zh/ai.md:82`）与实现存在偏差。

另外，`memorySize / chunkSize` 可能为 0：默认 `memorySize=10000`、`chunkSize=100` 时为 100，没有问题；但设置页面允许 `localisationMemorySize=0`（`ChronicleAiSettingsConfigurable.kt:76-79`），此时 `MessageWindowChatMemory.withMaxMessages(0)` 会在构造时触发 lc4j 的 `ensureGreaterThanZero` 校验（已通过 MCP 读取 lc4j 源码确认），从而抛出 `IllegalArgumentException`。这是一个可复现的边界缺陷。

### 6.2 截断与解析

当前与“截断”直接相关的只有：

- `AiManipulationService.getOptimizedDescription` 取描述的第一行（`manipulation/AiManipulationService.kt:12-14`），用于弹窗输入框的额外要求。
- `LocalisationAiResult.fromLine` 对每行做 `trim()`、取第一个 `:`、取第一个 `"`、`removeSuffix("\"")`（`model/results/LocalisationAiResult.kt:13-23`）。

除此之外没有按长度截断、token 估算或内容裁剪逻辑。`LocalisationAiResult.fromLine` 的健壮性边界包括：

- 行内没有 `"` 时，`lqIndex` 为 -1，`line0.substring(colonIndex + 1, lqIndex)` 会抛出 `StringIndexOutOfBoundsException`，而不是返回 `EMPTY`。
- 行内没有 `:` 时返回 `EMPTY`，随后 `checkResult` 会以“输出格式不正确”报错。
- `trim()` 会丢失译文首尾空白；`removeSuffix("\"")` 只去掉一个结尾引号。
- 不处理 Markdown 代码块、解释性前缀、模型附加的编号或注释。
- 若模型输出的行数多于输入条目数，`collectResultFlow` 在自增后仍会按 `request.index` 取 `localisationContexts[...]`，存在越界风险（`manipulation/ParadoxLocalisationAiManipulationService.kt:43-52`）。

### 6.3 富文本边界

模板会告诉模型保留 `§...§!`、`$...$`、`[...]`、`£...£`、概念命令、文本格式与文本图标（`src/main/resources/prompts/includes/localisation-text-syntax.md:1-45`）。但管线侧的保障仅限于“按行解析 + 键名匹配”：

- `toLineFlow` 以 `\n` 切行（`core/coroutines/FlowExtensions.kt:35-51`），若模型在引号内输出真实换行（而非字面量 `\n`），同一条本地化会被拆成多行，后续解析必然错位。
- 若译文本身包含 `"`，`fromLine` 只按第一个 `"` 作为开始、按结尾 `"` 去除，内部引号不会被转义或校验。
- `checkResult` 只校验键名非空且与输入一致（`manipulation/ParadoxLocalisationAiManipulationService.kt:64-71`），不校验 `§`、`$`、`[`、`£` 等特殊语法是否被保留。
- 概念命令、文本格式、文本图标是否允许出现由 `ParadoxSyntaxConstraint` 注入模板（`ManipulateLocalisationAiRequest.kt:36-38`），但管线不会在输出侧再次验证。

这些边界意味着：模型一旦不严格遵守“一行一条、格式固定”的输出契约，当前实现要么静默丢弃、要么抛异常，要么写入不完整的文本。

### 6.4 风险

- 按条目数分块无法防止单条超长文本撑爆上下文；也没有对分块总长度做估算。
- 记忆只存输入，不能真正帮助模型保持译文风格与术语的一致性，反而会重复输入历史原文。
- `memorySize=0` 的边界缺陷需要在设置层或 `getMemory()` 中增加下限保护。
- 解析器应对“缺少引号”“多余行”“代码块包裹”“前后解释”做显式容错，而不是依赖异常。

## 7. 上下文注入方式与可增强方向

### 7.1 当前注入的内容

`ManipulateLocalisationAiRequest.toPromptVariables` 当前注入：

- 始终注入 `index`、`total`（`model/requests/ManipulateLocalisationAiRequest.kt:24-25`）。
- 当 `ChronicleAiSettings.state.withContext` 为 true 时，注入 `game_type_id`、`game_type_title`、`mod_name`、`file_path`（同文件 `:27-34`）。
- 始终注入 `supports_concept_command`、`supports_text_format`、`supports_text_icon`（同文件 `:36-38`）。

`TranslateLocalisationAiRequest` 追加 `target_locale_id`、`target_locale_text`、`description`（`TranslateLocalisationAiRequest.kt:22-28`）；`PolishLocalisationAiRequest` 追加 `description`（`PolishLocalisationAiRequest.kt:20-24`）。

模板实际消费的是 `game_type_title`、`target_locale_text`、`description`、`mod_name`、`file_path` 与三个 `supports_*`；`game_type_id`、`index`、`total`、`target_locale_id` 当前未被模板使用。

### 7.2 “聊胜于无”的具体表现

- `withContext` 默认关闭（`ChronicleAiSettings.kt:36`），因此默认情况下连游戏类型、模组名、文件路径都不会注入；这与用户文档中“结合上下文（包括游戏类型、模组名称、文件路径等）”的描述存在默认行为差异（`docs/zh/ai.md:34`）。
- 即使开启，上下文也只是少量标量字符串，没有利用本地化键的命名空间、同文件相邻条目、引用关系、定义/作用域或使用位置。
- `index`/`total` 这类“当前处理到第几条”的变量没有进入模板；`game_type_id`、`target_locale_id` 也没有进入模板。
- `description` 被截断为第一行，长要求会被丢弃。

### 7.3 低成本、高信噪比的候选上下文点

以下仅做客观盘点，不预设优先级与最终方案：

- 本地化键的命名空间/前缀：可从 `ParadoxLocalisationProperty.name` 与键的层级结构直接获得，成本低，能提示“这是起源名、描述、政体名还是提示文本”。
- 同文件相邻条目：当前 memory 只保留输入分块，可在构造 `UserMessage` 时附带少量相邻键值，帮助术语与语气一致。
- 同一键在其他语言环境的现有文本：`ParadoxLocalisationManipulationService.searchTextFromLocale` 已展示按 locale 搜索的能力（`lang/manipulation/ParadoxLocalisationManipulationService.kt:57-66`），可作为参考译文或术语来源。
- 本地化键在脚本中的使用位置：可通过引用搜索/索引获得，用于判断文本语境（事件、政体、科技、提示等），但成本高于前两项。
- 引用的 `$key$` 目标文本：可通过本地化搜索或引用解析取得，帮助模型理解变量含义；需注意递归与长度控制。
- 富文本结构：可从 `ParadoxLocalisationText` PSI 提取颜色段、参数、命令、图标、概念命令、文本格式/图标，作为“不可翻译片段”的结构化提示，而不是仅靠自然语言规则。
- 游戏类型与模组元数据：当前已有 `game_type_title`、`mod_name`、`file_path`，可继续保留；`game_type_id` 也可作为稳定标识使用。
- 术语表/既有译法：若仓库后续提供术语数据或本地化记忆，可按项目/语言环境注入少量高相关条目。

## 8. 测试体系与环境变量验证契约

### 8.1 测试清单

`src/test/kotlin/icu/windea/pls/ai/` 下共 4 个测试类：

| 测试类 | 类型 | 门控 | 覆盖点 |
| --- | --- | --- | --- |
| `providers/ChatModelProviderTest.kt` | 真实端点集成 | `ChronicleAssume.includeAi()` | OpenAI/Anthropic/Ollama 的 `checkStatus`、非流式 `chat`、流式 `chatFlow` |
| `services/TranslateLocalisationAiServiceTest.kt` | 真实端点集成 | `markIntegrationTest()` + `includeAi()` | 读取 `ai/wilderness_l_simp_chinese_stellaris.test.yml`，执行翻译并断言条目数 |
| `services/PolishLocalisationAiServiceTest.kt` | 真实端点集成 | 同上 | 执行润色并断言条目数 |
| `prompts/PromptTemplateEngineTest.kt` | 离线单测 | 无 | 占位符、条件、include、循环、深度、换行、异常分支 |

离线单测的模板资源位于 `src/test/resources/prompts/`，包含 `template_*.md` 与 `include/`、`cycle/`、`deep/` 子目录。

### 8.2 环境变量与系统属性

提供商在单元测试模式下通过 `Options.forUnitTest()` 读取环境变量（`providers/OpenAiChatModelProvider.kt:113-121`、`AnthropicChatModelProvider.kt:88-96`、`LocalChatModelProvider.kt:123-129`）：

| 提供商 | 环境变量 | 是否必需 | 默认值 |
| --- | --- | --- | --- |
| OpenAI | `OPENAI_API_KEY` | 是（缺失则 options 为 null） | 无 |
| OpenAI | `OPENAI_MODEL` | 否 | `gpt-5.6-lunar`（非中文）或 `deepseek-v4-flash`（中文） |
| OpenAI | `OPENAI_BASE_URL` | 否 | `https://api.openai.com/v1`（非中文）或 `https://api.deepseek.com`（中文） |
| Anthropic | `ANTHROPIC_API_KEY` | 是 | 无 |
| Anthropic | `ANTHROPIC_MODEL` | 否 | `claude-haiku-5.0`（非中文）或 `deepseek-v4-flash`（中文） |
| Anthropic | `ANTHROPIC_BASE_URL` | 否 | `https://api.anthropic.com/v1`（非中文）或 `https://api.deepseek.com/anthropic`（中文） |
| Ollama | `OLLAMA_MODEL` | 是 | 无 |
| Ollama | `OLLAMA_BASE_URL` | 是 | 无（`LocalChatModelProvider` 的 `forUnitTest` 要求两者都存在） |

默认值定义见 `ai/model/AiConstants.kt:25-54`，其中中文环境通过 `DynamicBundle.getLocale()` 选择 DeepSeek 端点与模型（同文件 `:56-61`）。仓库中没有 `DEEPSEEK_KEY`；DeepSeek 是通过 OpenAI 兼容协议与 `OPENAI_API_KEY`/`OPENAI_BASE_URL` 使用的。

系统属性方面：

- `chronicle.ai.providerType`：单元测试模式下选择提供商，允许 `OPEN_AI`、`ANTHROPIC`、`LOCAL`（`providers/ChatModelManager.kt:10-15`；测试中通过 `System.setProperty` 设置，见 `TranslateLocalisationAiServiceTest.kt:44-52`）。
- `chronicle.test.include.ai`：控制 `ChronicleAssume.includeAi()`（`ChronicleCapabilities.kt:96`、`ChronicleAssume.kt:7-10`）。
- `chronicle.test.include.all`：总开关，可同时启用所有受限测试。
- 设置中的 `fromEnv` 与自定义环境变量名：允许用户在设置页面覆盖默认环境变量名（`ChronicleAiSettings.kt:73-76`、`OptionProvider.kt:26-33`）。

### 8.3 去掉 lc4j 后的双层测试基线

当前测试的“真实端点 + 离线模板”结构可以保留，但离线层需要从“只测模板引擎”扩展到“测传输与解析”。可行的双层基线如下：

- 离线 Mock HTTP/SSE 层：在替换 lc4j 后，定义仓库自有的传输接口（例如 `ChatTransport`），用 `com.sun.net.httpserver.HttpServer` 或内存 fake 实现返回固定的 SSE 事件序列，覆盖正常流、分块边界、空响应、非 2xx、超时、取消、错误 JSON、思考 token、工具调用事件等。
- 环境变量驱动的真实端点层：保留现有 `assume` 门控测试，用 `OPENAI_*`、`ANTHROPIC_*`、`OLLAMA_*` 验证真实端点的握手、流式输出与错误映射；这类测试继续依赖网络与密钥，默认跳过。
- 纯函数层：为 `LocalisationAiResult.fromLine`、`FlowExtensions.toLineFlow`、`AiManipulationService.getOptimizedErrorMessage`、`Prompts`/模板引擎补充无网络单测；尤其是 `fromLine` 的缺引号、空行、代码块、额外行、内部引号等边界。
- 设置层：为 `Options` 的“设置值/环境变量/默认值”优先级补充单测，避免三个提供商各自复制的逻辑出现行为漂移。

当前可用的测试缝包括 `PromptTemplateEngine`（纯函数）、`LocalisationAiResult`（纯函数）、`FlowExtensions`（纯函数）、`AiManipulationService`（依赖 `JsonService`）、`ChatModelProvider`（依赖 lc4j 与网络）。真正需要改造的是最后一层：`ChatModelProvider` 目前直接返回 lc4j 模型，无法在不引入网络的情况下断言请求组装与 SSE 解析。

### 8.4 观察

- 3 个集成测试都依赖真实密钥与网络，默认跳过，因此在 CI 中实际执行的 AI 覆盖只有模板引擎。
- `ChatModelProviderTest` 只断言“非空”与 `checkStatus().status`，没有断言请求格式、错误映射或流式事件顺序。
- `TranslateLocalisationAiServiceTest`/`PolishLocalisationAiServiceTest` 依赖 `assertEquals(contexts.size, request.index)`，但没有断言译文质量或特殊语法保留。
- 现有 `assume` 机制与 `ChronicleCapabilities` 已经提供了清晰的门控约定，替换传输层后可以复用，不需要重造测试开关。

## 9. 相关文档、既有遗留项与待探讨问题清单

### 9.1 相关文档核对

- `docs/zh/ai.md` 与 `docs/en/ai.md`：面向用户说明 AI 集成、设置页面、翻译/润色功能、执行流程与后台取消；整体与当前功能吻合，但存在以下偏差或陈旧引用：
  - `@see icu.windea.pls.ai.settings.PlsAiSettingsConfigurable` 与 `@see icu.windea.pls.ai.settings.PlsAiSettings` 指向不存在的类；实际类为 `icu.windea.pls.base.settings.ChronicleAiSettingsConfigurable` 与 `ChronicleAiSettings`（`docs/zh/ai.md:11-12`、`docs/en/ai.md:11-12`）。
  - `AiCopyLocalisationWithTransltionIntention` 拼写错误，实际类为 `AiCopyLocalisationWithTranslationIntention`（`docs/zh/ai.md:44`、`docs/en/ai.md:44`）。
  - “记忆窗口”被描述为让 AI 参考之前的上下文，但实现只把用户输入加入 memory（`docs/zh/ai.md:82`）。
- `documents/design/prompt-template-engine.md`：与当前 `PromptTemplateImpl` 的行为基本一致，覆盖占位符、指令、include、换行与错误处理；属于现行设计说明，而不是待办。
- `documents/notes/guidelines.md:80-86`：给出 `Service`/`Manager`/`Util` 分层约定，可作为第 2 节命名歧义的裁决依据。
- `documents/notes/ideas.md:702-707`、`:827-833`：提出清理和优化 AI 模块、保持 MVP、完善测试、调整提示与上下文注入、完善 AI 代理工作流。
- `documents/notes/roadmap/v3.1.0.md:104-106`：将“`icu.windea.pls.ai` 模块轻量化瘦身”列为弹性探索，明确提到剥离 LangChain4J、自研 Kotlin-First HTTP/SSE 客户端、统一端点与模型提供商配置模型。
- `documents/notes/guidelines/testing.md:130-134`：记录 `includeAi()` 与 `chronicle.test.include.ai` 的门控约定。

需要说明，`documents/notes/adr/ai-agent-workflow-v3.1.0.md` 与 `documents/notes/proposals/ai-agent-workflows.md` 讨论的是仓库内的 AI 代理协作工作流，不是插件内的 AI 功能模块；两者不应混淆。

### 9.2 既有遗留项

- 依赖瘦身：`roadmap/v3.1.0.md:104-106` 已列出，但尚处于弹性探索，未形成端点/提供商契约。
- 模块清理：`ideas.md:702-707` 提到代码风格、框架迁移、测试完善、提示调整、上下文注入。
- 文档同步：`docs/zh/ai.md`、`docs/en/ai.md` 的类名与拼写需要修正，记忆窗口描述需要与实现对齐。
- 边界缺陷：`memorySize < chunkSize` 导致的 `MessageWindowChatMemory.withMaxMessages(0)` 异常；`fromLine` 缺引号越界；多余输出行越界；特殊语法未校验。
- 未使用能力：`asChatFlow`、`ChatFlowCompletionException`、`ChatFlowReply` 中的 tool/RAG 事件、`FilePromptTemplateLoader` 在生产链路中没有调用方。
- 配置重复：三个提供商的 `Options`/`Properties`/`AtomicProperties` 高度重复，`AiConstants` 中同时存在厂商、模型、端点、环境变量常量。

### 9.3 待裁决问题清单

以下问题适合在后续结合外部参考项目进一步探讨时逐项裁决，本报告不预设结论：

- 传输层归属：继续使用 lc4j，还是以仓库自有 Kotlin-First HTTP/SSE 客户端替代；若替代，是否需要保留可插拔的 lc4j 实现。
- 提供商模型：是否把“协议（OpenAI Chat Completions、Anthropic Messages、Ollama）”与“厂商/预设（OpenAI、DeepSeek、Anthropic、Ollama、自定义）”拆成两个维度；是否允许用户保存多组端点预设。
- 端点契约：是否需要支持自定义请求头、组织 ID、项目 ID、额外请求参数、代理策略、超时与重试；这些字段如何在设置页面与 `Options` 中表达。
- 密钥与配置：是否继续使用 `PasswordSafe` 存储 API Key；是否统一环境变量命名；是否允许每个预设独立的密钥与环境变量名；默认模型/端点是否继续随界面语言变化。
- 流式协议：是否需要支持 OpenAI 的 `data:` SSE、Anthropic 的 event 流、Ollama 的 NDJSON 流，以及各家的 reasoning/thinking、tool call、usage 字段；统一事件模型应保留哪些字段。
- 错误模型：是否统一为仓库自有的错误类型，覆盖 HTTP 状态、厂商错误体、代理错误、超时、TLS、取消；是否仍然依赖异常消息字符串解析。
- 提示词系统：保留模板引擎并缩小指令集，还是改为代码组装；是否需要用户可编辑模板；中英文模板是否继续以资源文件维护。
- 上下文注入：优先注入哪些低成本高信噪比上下文（键命名空间、相邻条目、其他语言环境文本、引用目标、富文本结构、脚本使用位置）；`withContext` 是否应默认开启。
- 分块与记忆：是否改为按 token/字符估算分块；是否在 memory 中加入模型回复；`memorySize` 与 `chunkSize` 的关系如何定义与校验；是否需要单条超长文本的拆分或跳过策略。
- 输出解析：是否要求模型返回 JSON 而不是行文本；是否保留行文本但增加严格校验与容错；如何处理代码块、解释性文本、内部引号与真实换行。
- 测试基线：是否建立“离线 Mock HTTP/SSE + 环境变量真实端点”双层基线；是否把 `ChatModelProviderTest` 拆成请求组装、SSE 解析、错误映射三组单测。
- 模块命名：`services`/`manipulation`/`providers` 的职责与命名是否按 `guidelines.md` 重新收敛；`AiService` 空接口是否保留；`ParadoxLocalisationAiManipulationService` 是否改名为 `Manager` 或拆分 UI/编排。
- 文档同步：`docs/*/ai.md` 的陈旧类名、拼写与记忆窗口描述是否随本次瘦身一并修正；是否需要新增 AI 模块的 ADR 或端点/提供商契约文档。

## 附录：关键符号锚点

| 主题 | 锚点 |
| --- | --- |
| 依赖声明 | `build.gradle.kts:155-173` |
| 提供商枚举 | `src/main/kotlin/icu/windea/pls/ai/providers/ChatModelProviderType.kt:10-29` |
| 提供商契约 | `src/main/kotlin/icu/windea/pls/ai/providers/ChatModelProvider.kt:14-37` |
| 提供商缓存 | `src/main/kotlin/icu/windea/pls/ai/providers/ChatModelProviderBase.kt:11-55` |
| 提供商选择 | `src/main/kotlin/icu/windea/pls/ai/providers/ChatModelManager.kt:9-32` |
| OpenAI 实现 | `src/main/kotlin/icu/windea/pls/ai/providers/OpenAiChatModelProvider.kt:28-175` |
| Anthropic 实现 | `src/main/kotlin/icu/windea/pls/ai/providers/AnthropicChatModelProvider.kt:26-150` |
| Ollama 实现 | `src/main/kotlin/icu/windea/pls/ai/providers/LocalChatModelProvider.kt:27-174` |
| 翻译服务 | `src/main/kotlin/icu/windea/pls/ai/services/TranslateLocalisationAiService.kt:28-81` |
| 润色服务 | `src/main/kotlin/icu/windea/pls/ai/services/PolishLocalisationAiService.kt:28-81` |
| 记忆与分块 | `src/main/kotlin/icu/windea/pls/ai/services/ManipulateLocalisationAiService.kt:10-24` |
| 流式事件 | `src/main/kotlin/icu/windea/pls/ai/model/ChatFlowReply.kt:7-45` |
| 流式回调 | `src/main/kotlin/icu/windea/pls/ai/model/ChatFlowProducer.kt:17-87` |
| 流式扩展 | `src/main/kotlin/icu/windea/pls/ai/model/ChatFlowExtensions.kt:24-106` |
| 结果解析 | `src/main/kotlin/icu/windea/pls/ai/model/results/LocalisationAiResult.kt:5-24` |
| 错误解析 | `src/main/kotlin/icu/windea/pls/ai/manipulation/AiManipulationService.kt:16-35` |
| 编排与弹窗 | `src/main/kotlin/icu/windea/pls/ai/manipulation/ParadoxLocalisationAiManipulationService.kt:30-117` |
| 提示词入口 | `src/main/kotlin/icu/windea/pls/ai/prompts/Prompts.kt:10-35` |
| 模板引擎 | `src/main/kotlin/icu/windea/pls/ai/prompts/PromptTemplateImpl.kt:29-455` |
| 模板资源 | `src/main/resources/prompts/**` |
| AI 设置状态 | `src/main/kotlin/icu/windea/pls/base/settings/ChronicleAiSettings.kt:20-107` |
| 设置页面 | `src/main/kotlin/icu/windea/pls/base/settings/ChronicleAiSettingsConfigurable.kt:23-275` |
| AI 资源包 | `src/main/resources/messages/ChronicleAiBundle.properties` |
| AI 注册 | `src/main/resources/META-INF/chronicle-ai.xml:1-50`、`chronicle-base.xml:27-29`、`plugin.xml:39` |
| 分块/换行 | `src/main/kotlin/icu/windea/pls/core/coroutines/FlowExtensions.kt:13-51` |
| JSON 服务 | `src/main/kotlin/icu/windea/pls/core/data/JsonService.kt:24-94` |
| 下载与代理 | `src/main/kotlin/icu/windea/pls/core/util/net/DownloadService.kt:40-246`、`ProxyService.kt:15-35` |
| 测试门控 | `src/test/kotlin/icu/windea/pls/test/ChronicleAssume.kt:7-10`、`ChronicleCapabilities.kt:94-108` |
| 测试清单 | `src/test/kotlin/icu/windea/pls/ai/**` |
