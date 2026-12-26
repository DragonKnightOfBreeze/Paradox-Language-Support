# 参考项目 RikkaHub 的 AI 提供商与传输层调研（3.1.0 快照）

> - 版本：`v3.1.0`
> - 日期：`2026-11-29`
> - 状态：`调研快照`
> - 参考对象：`rikkahub/rikkahub`（公开 GitHub 仓库，快照 commit `c08d720`，提交时间 2026-11-27）
> - 调研范围：`ai` 模块的 provider、model、registry、stream、agent、ui、util；`common` 模块的 HTTP/SSE；`app` 模块中提供商设置页、模型列表、连接测试、请求组装与上下文裁剪；以及 `ai` 模块的 Kotlin 单元测试与流轨迹回放测试。

## 摘要

- RikkaHub 把 AI 能力抽成独立 Gradle 模块 `ai`，核心是 `interface Provider<T : ProviderSetting>` 的无状态客户端抽象：提供商实现不保存用户配置，每次调用都把 `providerSetting` 作为参数传入（`ai/src/main/java/me/rerere/ai/provider/Provider.kt:17-55`）。
- 提供商类型用 `kotlinx.serialization` 的 `sealed class ProviderSetting` 加 `@SerialName` 建模，`OpenAI`、`Google`、`Claude`、`ChatGPT`、`Grok` 是并列子类型，`ProviderSetting.ApiKey` 与 `ProviderSetting.Account` 再区分“API Key + 自填地址”和“官方账号”两种鉴权形态（`ProviderSetting.kt:51-332`）。
- “协议”与“厂商/预设”分成两层：`ProviderSetting.OpenAI` 既服务官方 OpenAI，也服务 DeepSeek、OpenRouter、硅基流动等兼容端点；预设在 `DefaultProviders.kt` 与 `RecommendedProviders.kt` 中以固定 UUID 的内置实例表达，不额外引入“厂商枚举”。
- 传输层用 OkHttp 5.5.0 与 `okhttp-sse`，但把“SSE 分帧”“协议解码”“统一事件模型”拆成三层：`SseEvent`（与传输无关的 SSE 事件）、`StreamChunkDecoder`（有状态协议解码器）、`StreamChunk`（跨厂商统一流事件），`StreamChunkHandler` 再把这些事件合并回一条消息（`ai/src/main/java/me/rerere/ai/provider/stream/`、`ui/StreamChunk.kt`、`ui/StreamChunkHandler.kt`）。
- 错误处理统一到 `HttpException` 与 `parseErrorDetail()`：从 JSON 错误体递归寻找 `error`、`detail`、`message`、`description`，取不到时序列化整个对象（`util/ErrorParser.kt:10-51`）；流式响应在 `onFailure` 中读取非 2xx 响应体并复用同一套解析（`ChatCompletionsAPI.kt:194-215`）。
- 模型能力不靠用户手填：`ModelRegistry` 用“token 序列匹配 DSL”从模型 ID 推导输入/输出模态、工具/推理能力与上下文长度，并允许 `models.dev` 目录数据覆盖（`registry/ModelRegistry.kt:730-785`、`registry/ModelDsl.kt`、`registry/ModelsDevCatalog.kt`）。
- 分层与命名相对清晰：`Provider`（无状态客户端）、`ProviderManager`（注册表）、`*Provider`/`*API`（协议实现）、`*StreamDecoder`（协议解析）、`StreamChunkHandler`（事件合并）、`ModelRegistry`（能力表）、`ChatRequestFactory`（业务编排）、`ChatService`（会话状态）、`Repository`（持久化）；没有把普通 `object` 命名为 `Service` 的情况。
- 对 Paradox Chronicle Spike 1 最可迁移的是“协议/预设二分 + 统一流事件 + 错误体解析 + 模型能力表 + 连接测试交互 + 明确命名”，不适用的是 OkHttp/okhttp-sse、Android `Context`/Compose、多模态与工具循环、ChatGPT/Grok OAuth、Vertex 服务账号、models.dev 远程目录等 Android 聊天应用特有复杂度。

## 调研方法与来源

本次调研只读参考仓库 `rikkahub/rikkahub`，不修改任何文件；以 commit `c08d720` 为快照锚点，优先阅读 `ai` 模块，再按需追踪 `common` 与 `app` 的调用方。

- 构建与依赖：`ai/build.gradle.kts`、`gradle/libs.versions.toml`。
- 提供商建模：`ai/src/main/java/me/rerere/ai/provider/Provider.kt`、`ProviderSetting.kt`、`Model.kt`、`ProviderManager.kt`。
- 传输与流式：`common/src/main/java/me/rerere/common/http/SSE.kt`、`Request.kt`、`sse/`，`ai/src/main/java/me/rerere/ai/provider/stream/`、`providers/openai/ChatCompletionsAPI.kt`、`ChatCompletionsStreamDecoder.kt`、`providers/claude/ClaudeProvider.kt`、`ClaudeStreamDecoder.kt`、`providers/google/GoogleProvider.kt`、`GoogleStreamDecoder.kt`。
- 预设与能力：`ai/src/main/java/me/rerere/ai/registry/ModelRegistry.kt`、`ModelDsl.kt`、`ModelsDevCatalog.kt`，`app/src/main/java/me/rerere/rikkahub/data/datastore/DefaultProviders.kt`、`RecommendedProviders.kt`。
- 设置与交互：`app/src/main/java/me/rerere/rikkahub/ui/pages/setting/SettingProviderPage.kt`、`SettingProviderDetailPage.kt`、`components/ProviderConfigure.kt`、`components/ProviderConnectionTester.kt`。
- 编排与上下文：`app/src/main/java/me/rerere/rikkahub/data/ai/ChatRequestFactory.kt`、`ai/src/main/java/me/rerere/ai/agent/Agent.kt`、`AgentLoop.kt`、`ai/src/main/java/me/rerere/ai/ui/Message.kt`。
- 测试：`ai/src/test/java/me/rerere/ai/**` 与 `ai/src/test/resources/stream-traces/`。

## 1. 依赖与模块边界

### 1.1 模块依赖

`ai` 模块只依赖 `common` 与少量通用库（`ai/build.gradle.kts`）：

- OkHttp 5.5.0、`okhttp-sse`、`logging-interceptor`，以 `api` 暴露（`gradle/libs.versions.toml:118-120`）。
- `kotlinx-serialization-json` 1.12.0、`kotlinx-coroutines-core` 1.11.0、`kotlinx-datetime`，同样以 `api` 暴露（`gradle/libs.versions.toml:133-135`）。
- 测试使用 JUnit 4.13.2 与 `kotlinx-coroutines-test`。

值得注意的是，该模块同时编译了 Android 与 Compose 依赖（`androidx.compose.material3`），`ProviderSetting` 甚至把 `@Composable` 的说明文案放进数据模型（`ProviderSetting.kt:60-65`、`:96-99`）。这说明它是“面向 Android 聊天应用”的 SDK，而不是纯 JVM 库，直接迁移到 IntelliJ 插件时需要剥离这部分。

### 1.2 与 Paradox Chronicle 的差异

- RikkaHub 的 HTTP 栈是 OkHttp + `okhttp-sse`；Paradox Chronicle 的现有底座是 JDK `java.net.http.HttpClient`（`DownloadService`、`ProxyService`），Spike 1 的目标是 Kotlin-First 自研传输层而非再引入 OkHttp。
- RikkaHub 依赖 `kotlin.uuid.Uuid`、Android `Context`、Compose 运行时；Paradox Chronicle 只应复用数据建模与协议解码思想，不应把 UI 依赖带入 `icu.windea.pls.ai`。

## 2. Kotlin-First 提供商建模与预设体系

### 2.1 无状态的 `Provider` 契约

`Provider<T : ProviderSetting>` 定义了统一能力面（`ai/src/main/java/me/rerere/ai/provider/Provider.kt:17-55`）：

- `listModels(providerSetting)`：拉取远端模型列表。
- `getQuota(providerSetting)`：可选，默认返回 `null`。
- `generateText(providerSetting, messages, params)` 与 `streamText(...)`：文本生成。
- `generateEmbedding`、`generateImage`、`editImage`：默认 `error("... not supported")`，由具体提供商按需覆盖。

关键设计点是“提供商实现无状态，配置随调用传入”。这与 Paradox Chronicle 当前把 `ChatModel`/`StreamingChatModel` 缓存在实现里、并在 `Options` 变化时重建（`providers/ChatModelProviderBase.kt`）形成对照：无状态实现更容易做多端点、多预设与并发调用，也避免“缓存与配置不一致”。

但 RikkaHub 的接口面很宽，包含图像、嵌入与额度查询；Paradox Chronicle 的本地化翻译只需要文本与流式文本，直接照搬会把 Spike 1 做胖。

### 2.2 用 `sealed class` 表达提供商类型

`ProviderSetting` 是抽象密封类（`ProviderSetting.kt:51-86`），公共字段是：

- `id: Uuid`、`enabled`、`name`、`models: List<Model>`、`customHeaders: List<CustomHeader>`、`builtIn`。
- `description`/`shortDescription` 是 Compose lambda，仅用于界面。
- `addModel`、`editModel`、`delModel`、`moveMove` 与抽象 `copyProvider(...)` 提供统一的不可变更新。

子类型包括（`ProviderSetting.kt:88-322`）：

- `OpenAI`：`apiKey`、`baseUrl`、`chatCompletionsPath`、`useResponseApi`、`responsesPath`、`includeHistoryReasoning`。
- `Google`：`baseUrl`、`vertexAI`、`useServiceAccount`、`privateKey`、`serviceAccountEmail`、`location`、`projectId`、`useInteractionsApi`。
- `Claude`：`apiKey`、`baseUrl`、`promptCaching`、`promptCacheTtl`。
- `ChatGPT`、`Grok`：继承 `ProviderSetting.Account`，只有 `credential: OAuthCredential?`。
- `ProviderSetting.ApiKey` 抽出 `apiKey`、`baseUrl`、`quotaQuery` 与 `withQuotaQuery`（`ProviderSetting.kt:222-232`）。

序列化通过 `@Serializable` 与 `@SerialName("openai")`、`"google"`、`"claude"`、`"chatgpt"`、`"grok"` 完成，因此持久化时是一个带类型标签的 JSON 对象，而不是“枚举 + 三套平铺字段”。`ProviderSetting.Types` 显式列出可创建的三种 API Key 类型（`ProviderSetting.kt:324-332`），供设置页生成类型切换按钮。

### 2.3 预设是一等数据，而不是枚举分支

RikkaHub 没有“DeepSeek 枚举项”；DeepSeek 是一个 `ProviderSetting.OpenAI` 实例：

- `DefaultProviders.kt:22-330` 用固定 UUID 定义 OpenAI、Gemini、AiHubMix、APIMart、硅基流动、DeepSeek、月之暗面、OpenRouter、Vercel AI Gateway、阿里云百炼、火山引擎、智谱、阶跃星辰、302.AI、腾讯 Hunyuan、xAI、随想 AI 网关、MaruCode、STA1N、MiniMax、MIMO 等内置项。
- 每个预设只覆盖 `name`、`baseUrl`、`apiKey`、`enabled`、`builtIn`、`quotaQuery` 等字段，必要时覆盖 `useResponseApi`。
- `RecommendedProviders.kt:21-150` 维护另一份“推荐提供商”清单，在设置页的推荐 Sheet 中展示，添加时复制为一个新的 `ProviderSetting`。

这直接回应了 Paradox Chronicle 的痛点：当前固定枚举 `OPEN_AI`、`ANTHROPIC`、`LOCAL` 把“厂商”和“协议”绑死，而 RikkaHub 用“协议子类型 + 预设实例”表达“OpenAI 兼容协议 + 任意厂商端点”。代价是预设数据量大、`DefaultProviders` 容易膨胀，因此 Paradox Chronicle 只应保留少量默认预设，并把自定义端点作为一等入口。

### 2.4 模型能力表

`Model` 是模型元数据（`ai/src/main/java/me/rerere/ai/provider/Model.kt:7-22`）：

- `modelId`、`displayName`、`id: Uuid`、`type: ModelType`。
- `customHeaders`、`customBodies`，允许模型级覆盖。
- `inputModalities`、`outputModalities`、`abilities`、`tools`、`providerOverwrite`、`contextLength`。

能力推导由 `ModelRegistry` 完成（`registry/ModelRegistry.kt:730-785`）：

- `MODEL_INPUT_MODALITIES`、`MODEL_OUTPUT_MODALITIES`、`MODEL_ABILITIES`、`MODEL_CONTEXT_LENGTH` 都是 `ModelData` 函数式接口。
- 先查 `ModelsDevCatalog`（`installCatalog`），命中则以目录为准；未命中再走 token 规则。
- `resolveModels` 以“匹配得分最高”的方式选择定义，支持 `tokens`、`notTokens`、`exact`、`tokenRegex`（`ModelDsl.kt:40-99`）。
- `tokenize` 把模型 ID 切成字母、数字与符号 token，`isMagnitude` 把 `8b`、`32k` 这类参数量/上下文长度排除出版本号匹配（`ModelDsl.kt:193-231`）。

`ModelsDevCatalog` 会从 `https://models.dev/api.json` 读取数据，按完整 id、去前缀名称与 canonical id 建索引，并在同一 key 下用“多数投票”合并（`ModelsDevCatalog.kt:21-58`、`:105-155`）。

对 Paradox Chronicle 的启示是：模型能力可以做成“可覆盖的推导表”，而不是让用户在每个端点手填工具/推理/上下文。但 models.dev 远程目录、复杂投票合并属于应用级能力，Spike 1 不宜引入。

### 2.5 与当前插件重复 `Options`/`Properties` 的对比

Paradox Chronicle 当前三个提供商各自复制一套 `Options`、`Properties`、`AtomicProperties` 与 `forUnitTest`/`fromProperties`/`fromSettings`（见 `report-ai-module-v3.1.0.md` 第 3.2 节）。RikkaHub 用“一个密封基类 + 子类型特有字段 + 统一 `copyProvider`”避免了这种重复：

- 公共字段在基类，子类型只声明差异字段。
- 设置、模型、请求头都通过不可变 `copy` 更新，不维护三套 `Properties`。
- 模型级覆盖放在 `Model.providerOverwrite`，而不是再造一个 `ProviderOptions`。

可直接借鉴的是“单一 `ProviderSetting` 层级 + 模型级覆盖”，但要避免把 Compose lambda 与 `Uuid` 放进核心模型。

## 3. HTTP 请求组装、流式解析与错误处理

### 3.1 分层：传输、分帧、解码、事件

RikkaHub 的流式链路可以概括为：

```text
OkHttp call / EventSource
        ↓  (common/http/SSE.kt)
SseEvent(id, type, data)
        ↓  (provider/*StreamDecoder)
StreamChunk (统一事件)
        ↓  (ui/StreamChunkHandler)
UIMessage (消息 parts)
```

- `common/http/SSE.kt:16-92` 把 OkHttp 的 `EventSource` 回调转成 `Flow<SseEvent>`；`Open`、`Event`、`Closed`、`Failure` 是四种事件，`awaitClose` 负责取消时 `eventSource.cancel()`。
- `ai/provider/stream/SseEvent.kt:11-17` 是另一份“与具体 HTTP 客户端无关”的 SSE 事件数据类，流轨迹测试记录的是这一层。
- `StreamChunkDecoder` 是“每条响应流一个实例”的有状态解码器，`accept(SseEvent): DecodeResult`，`onClosed(): List<StreamChunk>`，并要求 `Finish` 幂等（`StreamChunkDecoder.kt:9-22`）。
- `StreamChunk` 是跨厂商事件模型，覆盖文本、推理、工具调用、服务端工具、图片、注解、用量与结束（`ui/StreamChunk.kt:15-164`）。
- `StreamChunkHandler` 按事件 id 把 `Start`/`Delta`/`End` 合并到消息 parts，容忍 Provider 漏发 `Start`（`ui/StreamChunkHandler.kt:57-113`）。

这套分层的关键不是 OkHttp，而是“分帧与协议解码解耦”。Paradox Chronicle 可以保留同样的三接口，只把 `common/http/SSE.kt` 换成基于 JDK `HttpClient` 的行读取器。

### 3.2 请求组装

以 OpenAI Chat Completions 为例（`providers/openai/ChatCompletionsAPI.kt`）：

- `buildChatCompletionRequest` 用 `buildJsonObject` 组装 `model`、`messages`、`temperature`、`top_p`、`max_tokens`、`stream`、`stream_options`、`tools` 等（`:232-451`）。
- `messages` 由 `buildMessages` 从 `UIMessage` 转成厂商 JSON（`:463-545`），并按“工具边界”把 assistant 消息拆成多个消息段，确保 `tool_calls` 与 `tool` 结果顺序正确（`providers/ProviderMessageUtils.kt` 的 `groupPartsByToolBoundary`）。
- 请求头由 `ProviderSetting.mergeCustomHeaders(params.customHeaders)` 合并：提供商级请求头优先级最低，同名时被请求级覆盖（`util/Request.kt:29-35`）；`configureReferHeaders` 与 `configureSessionHeaders` 追加站点与会话头（`:37-61`）。
- 请求体在发送前统一 `logRequestBody`，并用 `json.encodeToString(...)` 序列化（`ChatCompletionsAPI.kt:94-106`、`:149-162`）。
- 非流式路径用 `client.newCall(request).await()`，非 2xx 直接抛出 `Exception("Failed to get response: code body")`（`:108-111`）；`listModels` 用 `${baseUrl}/models` 与 `Authorization: Bearer`，解析 `data[].id`（`OpenAIProvider.kt:61-89`）。

Claude 的请求头与模型列表也类似：`x-api-key`、`anthropic-version`、`${baseUrl}/models`（`ClaudeProvider.kt:245-258`）。Google 则用 `x-goog-api-key` 与 `models/{id}:generateContent` / `:streamGenerateContent`（`GoogleProvider.kt:133`、`:196-211`、`:244-269`）。

### 3.3 SSE 增量解析

`ChatCompletionsStreamDecoder`（`providers/openai/ChatCompletionsStreamDecoder.kt:38-84`）的要点：

- `event.data == "[DONE]"` 时收尾并标记 `completed`。
- 有些中转会在流里夹杂 `data: null` 或非对象行，因此先 `jsonObjectOrNull` 判空再继续（`:43-46`）。
- `payload["error"]` 存在时直接 `throw it.parseErrorDetail()`（`:46`）。
- `choices[0].delta` 或 `message` 中的文本、推理、工具调用分别交给 `ChatCompletionsStreamState.append` 处理。
- 工具调用按 `index` 维护 `toolIdsByIndex`，缺 `id` 时生成 `${responseId}:tool-$index` 作为稳定 id（`:55-76`）。
- `usage` 每次出现都发 `StreamChunk.Usage`（`:80`）。
- `onClosed()` 调 `finish()`，补齐所有 `End` 与 `Finish`（`:86-92`）。

`ChatCompletionsStreamState` 负责“交错事件”的顺序：文本、推理、图片、工具调用在切换时先关闭前一组，再开新组；`nextId` 生成 `responseId:kind-sequence` 的稳定 id（`:183-271`）。

`ClaudeStreamDecoder`（`providers/claude/ClaudeStreamDecoder.kt:28-156`）用 `event.event` 区分 `content_block_start`、`content_block_delta`、`content_block_stop`、`message_stop`：

- `thinking`/`redacted_thinking` 映射到 `ReasoningStart`/`ReasoningDelta`，签名可跨多个 `signature_delta` 拼接（`:56-62`、`:125-133`）。
- `input_json_delta` 映射到工具参数增量（`:134-141`）。
- `message_stop` 时把 `chunks + finish()` 一起返回并标记 `completed`（`:151-155`）。
- `usage` 从 `message.usage` 或顶层 `usage` 读取，并把 `cache_read_input_tokens`/`cache_creation_input_tokens` 计入 `promptTokens`（`:181-196`）。

Google 的 `GoogleStreamDecoder` 采用同样的 `accept(event)` 结构，读取 `candidates[0].content.parts`，按 `thought`、`functionCall`、`thoughtSignature` 分流（`GoogleStreamDecoder.kt:37-93`）。

### 3.4 错误处理

统一错误类型是 `HttpException`（`util/ErrorParser.kt:10-12`），`parseErrorDetail()` 的规则是：

- `JsonObject`：按 `error`、`detail`、`message`、`description` 的顺序找第一个存在的字段并递归；都找不到就序列化整个对象。
- `JsonArray`：取第一个元素递归；空数组返回 `Unknown error: Empty JSON array`。
- `JsonPrimitive`：直接取 `content`。
- 其他：序列化整个元素。

流式失败时，`onFailure` 会读取 `response.body.stringSafe()`，尝试 `Json.parseToJsonElement(bodyRaw).parseErrorDetail()`，失败则回退到原始异常（`ChatCompletionsAPI.kt:194-215`）。非流式 `fetchBody` 则把路径、状态码与响应体拼进异常消息（`util/Request.kt:64-72`）。

这比 Paradox Chronicle 当前“对 `LangChain4jException.message` 做 JSON 解析”更稳：它不依赖某个框架异常的字符串格式，而是直接拿到响应体再解析。可借鉴的是“错误类型 + 错误体解析器”，而不是照搬具体字段。

### 3.5 与 Paradox Chronicle 现有底座的衔接

Paradox Chronicle 已有 `JsonService`（`kotlinx-serialization`）、`DownloadService`（JDK `HttpClient`）、`ProxyService`（代理优先级）与协程工具。RikkaHub 的 `Json` 配置可作为参考：`ignoreUnknownKeys = true`、`encodeDefaults = true`、`explicitNulls = false`（`util/Json.kt:6-10`）。但传输层应继续用仓库自有 `HttpClient` 与 `ProxyService`，而不是 OkHttp。

## 4. 设置页面与交互设计

### 4.1 提供商列表

`SettingProviderPage.kt` 的组织方式：

- 顶部是搜索框，按名称/模型过滤提供商（`:120-132`、`:195`）。
- 提供商列表用 `ReorderableItem` 支持长按排序，每项展示名称、启用状态、模型数量等（`:227-257`）。
- 右上角“推荐”Sheet 展示 `RECOMMENDED_PROVIDERS`，添加时复制为新的 `ProviderSetting`（`:303-325`）。
- 支持通过分享/二维码导入提供商配置（`:522-559`）。

### 4.2 单端点配置

`ProviderConfigure`（`app/.../components/ProviderConfigure.kt:81-135`）按 `when (provider)` 分派到 `ProviderConfigureOpenAI`、`ProviderConfigureGoogle`、`ProviderConfigureClaude`、`ProviderConfigureAccount`。每个子配置页用 `CardGroup` 分段：

- 通用段：名称、启用开关。
- OpenAI 段：名称、API Key（密码框）、Base URL（带“恢复默认”按钮与 URL 校验）、API 路径、Response API 开关、历史推理回传开关（`:307-360`）。
- Claude 段：名称、API Key、Base URL、Prompt Caching 与 TTL（`:508-553`）。
- Google 段：名称、API Key、Base URL、Vertex AI、服务账号导入、Interactions API（`:555-667`）。

值得借鉴的交互细节：

- `textFieldItem` 统一处理标题、密码显隐、等宽字体、错误提示与辅助文案（`:247-285`）。
- Base URL 非法时 `isError = true`，但不阻止保存（`:322-325`）。
- 非默认地址时显示“恢复默认”按钮，默认地址来自 `DEFAULT_PROVIDERS` 或类型默认值（`:176-204`）。
- 提供商类型在创建后固定，只有“模型级提供商覆盖”允许切换类型（`:94-106`、`:137-174`）。

### 4.3 模型列表与 `/models` 拉取

`SettingProviderDetailPage.kt` 用三个分页标签组织：配置、模型、高级设置（`:155-165`）。

- 模型页 `ModelList` 用 `produceState` 调 `providerManager.getProviderByType(...).listModels(...)`，失败时保留上次结果（`:479-573`）。
- `ModelPicker` 在底部 Sheet 中展示远端模型，支持关键词过滤、刷新、全选/取消全选（`:908-1109`）。
- 添加模型时会用 `ModelRegistry` 自动填充输入/输出模态与能力（`:744-807`）。
- 模型表单分“基本设置 / 高级设置 / 内置工具”三页（`:167-177`、`:575-735`），高级页里可以设置模型级 `customHeaders`、`customBodies` 与 `providerOverwrite`。
- 模型顺序用长按拖拽调整（`:505-547`）。

### 4.4 连接测试

`ProviderConnectionTestDialog`（`app/.../components/ProviderConnectionTester.kt:54-223`）并行跑三项测试：

- 非流式：`generateText` 发 `system + user("hello")`，拼接文本结果。
- 流式：`streamText` 收集 `StreamChunk.TextDelta`。
- 工具调用：给一个 `get_current_time` 测试工具，检查模型是否发起工具调用。

结果用 `UiState` 展示成功/失败，失败可点开查看完整堆栈（`:225-317`）。测试使用当前未保存的 `internalProvider` 与模型级 `findProvider` 重写，因此可以在保存前验证（`:120-123`）。

对 Paradox Chronicle 的启示是：设置页不必做“大而全”的三套对称表单，而应做“提供商列表 + 单端点配置 + 模型列表 + 连接测试”四块；连接测试至少覆盖“非流式握手”，流式与工具调用可按需增加。Compose 组件不能直接复用，但交互结构可以映射到 IntelliJ 的 `DialogWrapper`/`FormBuilder`。

## 5. 模块分层与去 `Service` 命名歧义

### 5.1 RikkaHub 的命名谱系

| 角色 | 代表符号 | 位置 |
| --- | --- | --- |
| 无状态客户端契约 | `Provider<T : ProviderSetting>` | `ai/.../provider/Provider.kt:17-55` |
| 提供商注册表 | `ProviderManager` | `ai/.../provider/ProviderManager.kt:15-69` |
| 协议实现 | `OpenAIProvider`、`ClaudeProvider`、`GoogleProvider` | `ai/.../provider/providers/**` |
| 单协议 API 组装 | `ChatCompletionsAPI`、`ResponseAPI`、`InteractionsAPI` | `ai/.../provider/providers/**` |
| 协议流解码 | `ChatCompletionsStreamDecoder`、`ClaudeStreamDecoder`、`GoogleStreamDecoder` | `ai/.../provider/providers/**` |
| 统一事件合并 | `StreamChunkHandler` | `ai/.../ui/StreamChunkHandler.kt` |
| 模型能力表 | `ModelRegistry`、`ModelsDevCatalog` | `ai/.../registry/**` |
| Agent 循环 | `Agent`/`AgentLoop` | `ai/.../agent/**` |
| 业务编排 | `ChatRequestFactory` | `app/.../data/ai/ChatRequestFactory.kt` |
| 会话状态 | `ChatService` | `app/.../service/ChatService.kt` |
| 持久化 | `Repository`、`DAO` | `app/.../data/repository/**` |

### 5.2 对照 Paradox Chronicle 的三层

Paradox Chronicle 当前有 `services/`（平台 `@Service`）、`manipulation/`（普通单例却叫 `Service`）、`providers/`（`ChatModelProvider` + `ChatModelManager`）。RikkaHub 的命名给出更清晰的映射：

- **传输与协议**：`providers/` 下只放“无状态客户端 + 协议组装 + 流解码”，对应 Paradox 的 `providers/`。
- **业务编排**：RikkaHub 用 `*Factory`（`ChatRequestFactory`）与 `*Service`（`ChatService`）区分“组装请求”和“持有会话状态”；Paradox 可把 `ParadoxLocalisationAiManipulationService` 中的弹窗/编排拆成 `...AiRequestFactory` 与 `...Manager`，把纯函数下沉为 `Util`。
- **平台生命周期**：RikkaHub 的 `ChatService` 确实是一个有状态的业务服务；Paradox 的平台 `@Service` 应只用于需要 IDE 生命周期的对象，不应把普通 `object` 也叫 `Service`。

RikkaHub 没有出现“空标记接口 `AiService`”，也没有“`ProviderManager` 与 `ChatModelManager` 职责重叠”。对 Paradox 的可操作建议是：保留 `Service` 给平台服务，`Manager` 给高层编排，`Provider` 给传输/协议，`Factory` 给请求组装，`Decoder` 给流解析，`Util` 给纯函数。

### 5.3 类型分派方式

`ProviderManager.getProviderByType` 用 `when (setting)` 做类型分派并 `as Provider<T>` 强转（`ProviderManager.kt:60-69`）。这比“固定枚举 + `when` 返回单例”灵活，但仍依赖未检查强转；Paradox Chronicle 可以改成“`sealed class` + 每个子类型自带 `createProvider()`”，或把 `Protocol` 与 `Preset` 分开后用 `when (protocol)` 分派，避免 `as`。

## 6. 提示词拼装、上下文窗口与测试方式

### 6.1 提示词拼装

RikkaHub 的提示词不是运行时模板引擎，而是“配置字符串 + 代码拼接 + 转换器管线”：

- `Assistant.systemPrompt` 是用户配置的字符串（`app/.../data/model/Assistant.kt:24`）。
- `ChatRequestFactory.buildStep` 先决定生效的系统提示词（会话级覆盖或助手级），再追加记忆提示与工具提示，最后把历史消息与 `limitContext` 结果拼进请求（`app/.../data/ai/ChatRequestFactory.kt:227-287`）。
- 输入转换器是一个列表：`TimeReminderTransformer`、`PromptInjectionTransformer`、`PlaceholderTransformer`、`DocumentAsPromptTransformer`、`OcrTransformer`、`TemplateTransformer`、`WorkspaceReminderTransformer`（`:87-95`）。
- 输出转换器是另一列表：`ThinkTagTransformer`、`Base64ImageToLocalFileTransformer`、`RegexOutputTransformer`（`:97-101`）。
- `TemplateTransformer` 用 Pebble 模板处理用户消息中的变量，而不是自研指令引擎（`app/.../data/ai/transformers/TemplateTransformer.kt`）。

对照 Paradox Chronicle 的 455 行模板引擎 + 8 个 Markdown 文件，RikkaHub 的路线更“代码优先”：提示词主体是字符串，动态部分交给转换器或模板库。对 Paradox 的启示是：如果没有“用户可编辑模板”的硬需求，Spike 1 可以把提示词收敛为“类型安全的 Kotlin 片段 + 少量资源文本”，而不必维护完整指令引擎。

### 6.2 上下文窗口与历史截断

RikkaHub 的上下文控制有两层：

- **按消息条数截断**：`UIMessage.limitContext(limit)` 先保留最后一个“压缩检查点”，再对检查点之后的消息做阶梯式截断（`ai/src/main/java/me/rerere/ai/ui/Message.kt:195-225`）。
- **压缩**：`ChatService` 在上下文 token 超过 `model.contextLength * autoCompressThreshold` 时触发自动压缩（`app/.../service/ChatService.kt:1086-1087`）；`ChatRequestFactory.generateCompressionSummary` 复用正常请求的前缀，只在末尾追加压缩指令，以命中提示词缓存（`:184-224`）。

`limitMessageCount` 的细节值得注意（`Message.kt:212-225`）：

- 截断点只在消息数越过 `limit` 时前进一大步（`stride = limit - target`），在一个台阶内保持不动，因此请求前缀稳定，容易命中提示词缓存。
- 保留条数落在 `[limit * 0.5, limit)` 区间。
- `alignContextStart` 会把起点回退到安全边界，避免把 tool call 与 tool 结果拆散（`:233-...`）。

Paradox Chronicle 当前按“条目数”分块、且 memory 只存用户消息。RikkaHub 的“阶梯式按条数截断 + 安全检查点”可以借鉴其“稳定前缀”思想，但本地化翻译是批量独立条目，不是多轮对话，直接套用消息条数意义有限；更合适的是“按字符/token 估算分块 + 稳定批次边界”。

### 6.3 Kotlin 单元测试方式

`ai` 模块的测试以纯 JVM 单测为主，不依赖 Android 设备：

- **请求组装测试**：`ChatCompletionsRequestMessageTest` 通过反射调用私有 `buildMessages`/`parseMessage`，断言 JSON 结构与顺序（`ai/src/test/.../ChatCompletionsRequestMessageTest.kt:32-71`）。
- **流解码轨迹回放**：`StreamTraceReplayTest` 从 `stream-traces/<provider>/<case>/events.jsonl` 逐行读 `SseEvent`，喂给 `StreamChunkDecoder` 与 `StreamChunkHandler`，再与 `expected.json` 快照比对；支持 `UPDATE_STREAM_TRACE_SNAPSHOTS=true` 重生成（`StreamTraceReplayTest.kt:139-170`、`stream-traces/README.md:1-23`）。
- **模型能力表测试**：`ModelRegistryTest` 直接断言 `match(...)` 与 `MODEL_*` 输出（`ModelRegistryTest.kt:10-70`）。
- **上下文截断测试**：`MessageContextLimitTest` 覆盖 `limit=0`、负数、刚好等于上限、极小上限退化、台阶内起点稳定等性质（`MessageContextLimitTest.kt:8-70`）。
- **错误/请求头/序列化**：`RequestHeadersTest`、`JsonTest`、`UIMessageSerializationTest` 等。

这套“请求 JSON 快照 + SSE 轨迹回放 + 能力表/纯函数断言”的结构，正好补上 Paradox Chronicle 当前“只有模板引擎离线单测 + 真实端点 assume 集成测试”的缺口。

## 7. 对 Paradox Chronicle Spike 1 的收敛建议与不适用边界

### 7.1 可直接迁移的设计

- **协议与预设二分**：把 `ChatModelProviderType` 拆成“协议类型（OpenAI Chat Completions、Anthropic Messages、Ollama/NDJSON）”与“端点预设（名称、baseUrl、默认模型、鉴权方式）”。预设用数据类实例表达，不用枚举分支。
- **单一配置层级**：用一个 `AiProviderSetting` 密封层级承载公共字段与协议特有字段，模型级覆盖放在 `AiModel.providerOverwrite`，替代三套 `Options`/`Properties`。
- **统一流事件**：定义插件自有的 `AiStreamChunk`（文本、推理、结束、错误、用量）与 `AiStreamDecoder` 接口，协议实现只负责把 SSE/NDJSON 转成事件；这样业务层不感知具体厂商。
- **错误体解析**：定义 `AiHttpException(statusCode, body)` 与 `parseErrorDetail()`，覆盖 OpenAI `{"error":{...}}`、Anthropic `{"type":"error","error":{...}}`、Ollama 纯文本/JSON 与代理错误。
- **模型能力表**：用“模型 ID 规则 + 可覆盖字段”推导上下文长度与能力，避免用户为每个端点手填；规则可以是简单的正则/前后缀匹配，不必引入 models.dev。
- **连接测试交互**：设置页提供“配置 / 模型 / 高级”三块；“测试连接”至少验证 `/models` 与非流式握手，流式可作为可选步骤。
- **命名收敛**：`providers/` 放传输与协议，`services/` 只放平台 `@Service`，业务编排改为 `...Manager` 或 `...Factory`，纯函数下沉为 `Util`，流解析用 `...Decoder`。

### 7.2 不适用边界（防止过度设计）

- **OkHttp/okhttp-sse 不适用**：Paradox Chronicle 应继续使用 JDK `HttpClient` 与 `ProxyService`；只借鉴“SSE 分帧与协议解码解耦”，不引入 OkHttp 依赖。
- **Android/Compose 依赖不适用**：`ProviderSetting` 中的 `@Composable` 文案、`Uuid`、`Context`、`KeyRoulette`（依赖 Android LRU 缓存）都应剥离。
- **多模态与工具循环不适用**：`StreamChunk` 的图片、服务端工具、RAG 注解，`AgentLoop` 的工具审批与多步循环，`ChatCompletionsAPI` 的 `tool_calls` 分组，对本地化翻译属于超范围。
- **账号体系不适用**：`ChatGPT`/`Grok` 的 OAuth、`OAuthCredential`、`AccountCredentialProvider`、Vertex 服务账号与 `ServiceAccountTokenProvider` 不应进入 Spike 1。
- **Remote catalog 不适用**：`ModelsDevCatalog` 的远程下载、索引合并与多数投票，属于应用级模型目录；插件可以只保留本地规则表。
- **按消息条数的上下文策略不适用**：`limitContext` 针对多轮聊天；本地化翻译更适合按字符/token 估算分块，并保持批次边界稳定。
- **按主机分支的推理参数不适用**：`ChatCompletionsAPI.kt:282-428` 针对 OpenRouter、Dashscope、火山、Mistral、SiliconFlow、Moonshot、DeepSeek 等主机写死了不同思考参数，维护成本高；Spike 1 只需 OpenAI 兼容的最小公共字段，特殊参数用“额外请求体”或预设字段表达。
- **预设清单不宜照搬**：`DefaultProviders.kt` 有二十多个商业中转预设，属于 RikkaHub 的运营内容；Paradox Chronicle 只需少量官方/常见端点，避免把设置页做成广告列表。

### 7.3 建议的落地顺序

1. 先定义 `AiProviderSetting` 密封层级与 `AiModel`，把“协议、端点、鉴权、模型能力”四件事分开。
2. 再定义 `AiTransport`（发送请求、返回字节流/行流）、`AiSseReader`（分帧）、`AiStreamDecoder`（协议解码）、`AiStreamChunk`（统一事件）。
3. 用 OpenAI Chat Completions 与 Anthropic Messages 两条协议验证解码器；Ollama 可作为 NDJSON 变体最后接入。
4. 把业务层从 `ChatModel`/`ChatRequest` 迁移到自有事件流，删除 `ChatFlowProducer`/`ChatFlowReply` 中的 lc4j 载荷。
5. 最后收敛设置页：提供商列表 + 单端点表单 + 模型列表 + 连接测试；高级参数折叠，不默认展开。

## 8. 事实锚点

| 主题 | 锚点 |
| --- | --- |
| 模块依赖 | `ai/build.gradle.kts`、`gradle/libs.versions.toml:118-135` |
| 无状态契约 | `ai/src/main/java/me/rerere/ai/provider/Provider.kt:17-55` |
| 生成参数 | `ai/src/main/java/me/rerere/ai/provider/Provider.kt:66-77` |
| 自定义头/体 | `ai/src/main/java/me/rerere/ai/provider/Provider.kt:117-127` |
| 提供商密封类 | `ai/src/main/java/me/rerere/ai/provider/ProviderSetting.kt:51-86` |
| OpenAI 设置 | `ai/src/main/java/me/rerere/ai/provider/ProviderSetting.kt:88-130` |
| Google 设置 | `ai/src/main/java/me/rerere/ai/provider/ProviderSetting.kt:132-178` |
| Claude 设置 | `ai/src/main/java/me/rerere/ai/provider/ProviderSetting.kt:180-220` |
| 账号设置 | `ai/src/main/java/me/rerere/ai/provider/ProviderSetting.kt:240-322` |
| 模型元数据 | `ai/src/main/java/me/rerere/ai/provider/Model.kt:7-56` |
| 提供商注册表 | `ai/src/main/java/me/rerere/ai/provider/ProviderManager.kt:15-69` |
| 模型能力表 | `ai/src/main/java/me/rerere/ai/registry/ModelRegistry.kt:624-785` |
| 能力匹配 DSL | `ai/src/main/java/me/rerere/ai/registry/ModelDsl.kt:32-99`、`:199-231` |
| models.dev 目录 | `ai/src/main/java/me/rerere/ai/registry/ModelsDevCatalog.kt:21-58` |
| JSON 配置 | `ai/src/main/java/me/rerere/ai/util/Json.kt:6-10` |
| 请求头合并 | `ai/src/main/java/me/rerere/ai/util/Request.kt:29-35` |
| 非 2xx 读取 | `ai/src/main/java/me/rerere/ai/util/Request.kt:64-72` |
| 错误体解析 | `ai/src/main/java/me/rerere/ai/util/ErrorParser.kt:10-51` |
| SSE Flow | `common/src/main/java/me/rerere/common/http/SSE.kt:16-92` |
| SSE 读取器 | `common/src/main/java/me/rerere/common/http/sse/ServerSentEventReader.kt` |
| 传输无关 SSE 事件 | `ai/src/main/java/me/rerere/ai/provider/stream/SseEvent.kt:11-17` |
| 解码器契约 | `ai/src/main/java/me/rerere/ai/provider/stream/StreamChunkDecoder.kt:9-22` |
| 统一流事件 | `ai/src/main/java/me/rerere/ai/ui/StreamChunk.kt:15-164` |
| 事件合并 | `ai/src/main/java/me/rerere/ai/ui/StreamChunkHandler.kt:57-113` |
| Chat Completions 流 | `ai/src/main/java/me/rerere/ai/provider/providers/openai/ChatCompletionsAPI.kt:137-231` |
| Chat Completions 请求体 | `ai/src/main/java/me/rerere/ai/provider/providers/openai/ChatCompletionsAPI.kt:232-451` |
| Chat Completions 解码 | `ai/src/main/java/me/rerere/ai/provider/providers/openai/ChatCompletionsStreamDecoder.kt:38-84`、`:183-271` |
| Claude 请求头/模型 | `ai/src/main/java/me/rerere/ai/provider/providers/claude/ClaudeProvider.kt:245-258` |
| Claude 流解码 | `ai/src/main/java/me/rerere/ai/provider/providers/claude/ClaudeStreamDecoder.kt:28-156` |
| Google 请求 | `ai/src/main/java/me/rerere/ai/provider/providers/google/GoogleProvider.kt:133-269` |
| Google 流解码 | `ai/src/main/java/me/rerere/ai/provider/providers/google/GoogleStreamDecoder.kt:37-93` |
| 默认预设 | `app/src/main/java/me/rerere/rikkahub/data/datastore/DefaultProviders.kt:22-330` |
| 推荐预设 | `app/src/main/java/me/rerere/rikkahub/data/datastore/RecommendedProviders.kt:21-150` |
| 提供商配置页 | `app/src/main/java/me/rerere/rikkahub/ui/pages/setting/components/ProviderConfigure.kt:81-135` |
| 连接测试 | `app/src/main/java/me/rerere/rikkahub/ui/pages/setting/components/ProviderConnectionTester.kt:54-223` |
| 提供商详情页 | `app/src/main/java/me/rerere/rikkahub/ui/pages/setting/SettingProviderDetailPage.kt:155-295` |
| 模型列表 | `app/src/main/java/me/rerere/rikkahub/ui/pages/setting/SettingProviderDetailPage.kt:479-573` |
| 模型表单 | `app/src/main/java/me/rerere/rikkahub/ui/pages/setting/SettingProviderDetailPage.kt:575-735` |
| 模型选择器 | `app/src/main/java/me/rerere/rikkahub/ui/pages/setting/SettingProviderDetailPage.kt:908-1109` |
| 请求组装/提示词 | `app/src/main/java/me/rerere/rikkahub/data/ai/ChatRequestFactory.kt:227-287` |
| 上下文截断 | `ai/src/main/java/me/rerere/ai/ui/Message.kt:195-225`、`:233-...` |
| Agent 循环 | `ai/src/main/java/me/rerere/ai/agent/Agent.kt:105-108`、`AgentLoop.kt:49-68` |
| SSE 轨迹回放 | `ai/src/test/java/me/rerere/ai/provider/stream/StreamTraceReplayTest.kt:139-170` |
| 请求组装测试 | `ai/src/test/java/me/rerere/ai/provider/providers/openai/ChatCompletionsRequestMessageTest.kt:32-71` |
| 能力表测试 | `ai/src/test/java/me/rerere/ai/registry/ModelRegistryTest.kt:10-70` |
| 上下文截断测试 | `ai/src/test/java/me/rerere/ai/ui/MessageContextLimitTest.kt:8-70` |
| 轨迹夹具说明 | `ai/src/test/resources/stream-traces/README.md:1-23` |
