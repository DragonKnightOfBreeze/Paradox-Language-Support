# 报告：测试覆盖度 - `icu.windea.pls.ai`

> - 版本：`v3.1.1`
> - 日期：`2026-12-12`
> - 状态：`调研快照`
> - 调研范围：`src/main/kotlin/icu/windea/pls/ai/` 全量生产代码（99 个 `.kt` 文件）、`src/test/kotlin/icu/windea/pls/ai/` 全量测试与支撑代码（15 个 `.kt` 文件，14 个测试类，94 个 `@Test` 方法）、`src/test/testData/ai/`（23 个测试数据文件）、`src/test/resources/ai/stream_traces/`（4 个流式轨迹文件）及 `src/main/resources/prompts/localisation/`（11 个提示词资源文件）
> - 基线说明：`v3.1.1` 轻量化重构已将底层传输协议适配与 HTTP 传输基础设施收敛至 `transport/` 与 `provider/`（`AiProtocol` 位于 `provider/`，`providers/` 与 `dialects/` 承载具体协议及方言适配），未单独设立 `protocol/` 子包

---

## 一、报告概述

### 1.1 报告目的

本报告围绕 `icu.windea.pls.ai` 模块开展只读测试覆盖度与测试结构规范调研，旨在：

- 全面盘点 `v3.1.1` 轻量化重构后 `icu.windea.pls.ai` 全部子包的生产源码、测试代码与夹具现状。
- 严格区分受 `ChronicleAssume.includeAi()` 与真实 API Key 门控的在线冒烟测试，以及可完全离线验证的纯单元测试和轻量平台集成测试。
- 识别高价值离线可测盲区（如模型方言思考参数、错误解析与重试边界、凭据解析与连接测试故障分支、审计会话幂等与异常隔离、富文本定界符校验及本地化编排异常分支），同时界定不建议投入重成本测试的高 UI 胶水与薄平台包装器。
- 依据 [testing.md](../guidelines/testing.md) 逐类审计既有测试类的结构规范，重点排查“一对多” `@Test` 方法、`@see` 标注、`// region ... // endregion` 分组与不必要继承 `BasePlatformTestCase` 等问题。
- 专题盘点 `src/test/testData/ai/` 现存测试数据集结构与耦合依赖，为后续清理旧测试夹具与重构 `stellaris_localisation/` 提供依据。

### 1.2 总体统计

| 指标 | 数值 | 说明 |
|---|---|---|
| 生产代码文件总数 | 99 | 根包 1、`model/` 10、`transport/` 10、`provider/` 26、`context/` 4、`prompt/` 2、`audit/` 8、`settings/` 6、`localisation/` 32 |
| 已有测试相关 `.kt` 文件总数 | 15 | 14 个测试类 + 1 个矩阵支撑文件（`AiTestMatrixSupport.kt`） |
| 已有 `@Test` 方法总数 | 94 | 纯单元测试 42、离线平台集成测试 31、受限在线冒烟测试 21 |
| 有直接测试覆盖的生产文件 | 46/99（~46%） | 含 45 个核心逻辑文件与 `AiSettingsConfigurable`；覆盖编排、4 套协议请求与流解码、提示词组装、审计落盘、设置模型与核心贡献者 |
| 无需单独单测的数据载体/枚举/接口/异常文件 | 33/99（~33%） | `model/` 9、`transport/` 3、`provider/` 11、`context/` 3、`audit/` 2、`localisation/` 5（部分含轻方法的载体已随调用链验证） |
| 高 UI 胶水或薄平台包装文件（不建议重投入） | 12/99（~12%） | `ChronicleAiBundle` 1、`AiSettingsConfigurable` 1、`AiSettingsDialogs` 1、`actions/` 3、`intentions/` 6（其中设置面板已有关键保存流集成覆盖） |
| 需重点关注的核心逻辑文件覆盖情况 | 45/54（~83%）已有直接覆盖；9/54 仅间接或零覆盖 | 仅间接或零覆盖的 9 个逻辑文件：`AiTokenEstimator`、`AiProviderSupport`、`AiModelDialectSupport`、`OpenAiModelDialect`、`QwenModelDialect`、`AiPromptMessages`、`LocalisationAiRequest`、`LocalisationAiContextContributor`、`LocalisationAiContextResolutionSupport`；已覆盖文件中仍有重要分支缺口的集中于 `AiErrorParser`、`*StreamDecoder`、`DeepSeekModelDialect`、`AiSettingsOperations`、`AiContextManager`、`LocalisationRichTextValidator`、`LocalisationAiManager` 等 |
| 跨包测试引用 | 0 | `src/test/` 下除 `icu.windea.pls.ai` 外无直接引用该模块符号的测试 |

### 1.3 测试形态分布与核心边界区分

`icu.windea.pls.ai` 的测试体系天然分为“完全离线验证”与“在线受限冒烟”两大阵营，其中离线验证又可进一步拆分为零平台依赖的纯单元测试与依赖 PSI/索引/配置容器的平台集成测试：

| 测试形态 | 现有文件数 | `@Test` 数量 | 代表文件 | 运行特征与边界说明 |
|---|---|---|---|---|
| **纯单元测试（JUnit4，离线）** | 6 | 42 | `LocalisationAiResultTest`、`LocalisationAiPromptManagerTest`、`AiProviderRequestsAndModelsTest`、`AiSettingsTest`、`AiHttpTransportOfflineMatrixTest`、`AiStreamDecoderTest` | 不继承 `BasePlatformTestCase`；其中传输层、协议层与设置操作通过 `com.sun.net.httpserver.HttpServer` 在本地回环端口实现全离线确定性仿真，毫秒级完成验证。 |
| **平台集成测试（`BasePlatformTestCase`，离线）** | 7 | 31 | `AiAuditTest`、`AiContextManagerTest`、`LocalisationAiManagerTest`、`LocalisationAiContextTest`、`LocalisationAiDatasetContextTest`、`LocalisationAiOfflineMatrixTest`、`AiSettingsPersistenceTest` | 依赖 IntelliJ 容器执行 `ParadoxLocalisationFile` 解析、CWT 定义检索、跨语言索引查询、`SerializablePersistentStateComponent` XML 持久化或 `smartReadAction`；网络调用同样走本地 `HttpServer` 或纯内存，无需外网与真实 Key。 |
| **外部/受限在线冒烟测试（`ChronicleAssume.includeAi()`）** | 1 | 21 | `LocalisationAiMatrixTest` | 默认跳过；仅当开启 `-Dchronicle.test.include.ai=true`（或 `include.all=true`）且配置对应环境变量 API Key（或 Ollama 自定义端点）时执行真实 HTTP 端到端翻译/润色与非法 Key 鉴权探针。 |
| **测试矩阵支撑工具** | 1 | 0 | `AiTestMatrixSupport.kt` | 提供 `AiTestDatasets`、`AiProviderMatrixTargets`、数据集装载及本地 `HttpServer` SSE/NDJSON 响应构造辅助。 |

> **关键测试分层原则**：持久化序列化、提示词模板加载与拼装、本地化条目流式解析（`fromLine`）、富文本定界符校验、Token 估算、SSE/NDJSON 帧解码、错误分类与密钥脱敏、快速模型启发式选择、思考参数方言生成、审计产物写出与分块阈值裁剪均**可完全离线验证**，不应混入 `LocalisationAiMatrixTest`；本地化参数/封装变量/游戏概念/跨语言索引提取需要 PSI 与索引环境，属于**离线平台集成测试**；`LocalisationAiMatrixTest` 仅承担真实外部服务协议兼容性与在线凭据报错形态的最终冒烟校验。

---

## 二、逐文件与逐子包覆盖度分析

### 2.1 根包 `icu.windea.pls.ai`（1 个生产文件）

| 生产文件 | 覆盖状态 | 已有测试覆盖内容 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `ChronicleAiBundle.kt` | **薄包装（已间接覆盖）** | `LocalisationAiManagerTest` 与 `AiSettingsPersistenceTest` 调用 `ChronicleAiBundle.message(...)` 读取键文本。 | `lazyMessage(...)` 与全量 properties 键完整性无专门扫描测试。 | **不建议重投入**：仅包装 `DynamicBundle`，保持现状或仅做轻量资源键校验即可。 |

### 2.2 `model/`（10 个生产文件）

| 生产文件 | 覆盖状态 | 已有测试覆盖内容 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `AiTokenEstimator.kt` | **仅间接覆盖** | `LocalisationAiManagerTest` 间接触发 CJK 分块估算；`AiContextManagerTest` 传入实例进行预算控制。 | 1. 空文本返回 `0`。<br>2. CJK（汉字、假名、谚文、注音）按 `1` Token/字 vs ASCII 按 `(otherCount + 3) / 4` 向上取整的独立精确断言。<br>3. 增补 Unicode 平面字符（`codePointAt` / `charCount`）与 `estimateTokens(Iterable<String>)`。 | **高价值纯单元测试**：零依赖纯算法，建议立即补全专项单测。 |
| `AiError.kt`、`AiException.kt` | **部分（载体含属性）** | `AiHttpTransportOfflineMatrixTest` 与 `LocalisationAiOfflineMatrixTest` 验证了 `Authentication`、`RateLimit`、`QuotaExceeded`、`ContentPolicy`、`InvalidRequest`、`ServerError` 的 `isRetryable` 及 `AiHttpException`。 | `AiError.Transport` 与 `MissingAiConfigurationException` 尚未在单测中显式断言。 | **纯单元测试**：随 `AiErrorParser` 与 `LocalisationAiUiSupport` 测试顺带覆盖即可。 |
| `AiChatRequest.kt`、`AiFinishReason.kt`、`AiMessage.kt`、`AiResult.kt`、`AiRole.kt`、`AiStreamChunk.kt`、`AiUsage.kt` | **不适用** | 纯数据类、枚举与标记接口，在协议、解码器与编排测试中充分使用。 | 无独立业务逻辑。 | 无需单独测试。 |

### 2.3 `transport/` 及其子包 `decoders/`（10 个生产文件）

| 生产文件 | 覆盖状态 | 已有测试覆盖内容 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `AiHttpTelemetry.kt`、`AiStreamDecoder.kt`、`AiStreamFraming.kt` | **不适用** | 遥测数据载体、解码器接口与分帧枚举，被解码器与传输测试直接使用。 | 无独立业务逻辑。 | 无需单独测试。 |
| `SseEvent.kt`（`SseParser`） | **较好** | `AiStreamDecoderTest` 覆盖了 BOM 剥离、注释行、`id:`、`event:`、多行 `data:`（含无空格）、`flush()` 与空 ping 忽略。 | 1. `id` 包含 `\u0000` 时被忽略的规则。<br>2. `retry:` 数值解析与非法数值忽略。<br>3. 无冒号字段行与 `\r\n` 行尾剥离。 | **纯单元测试**：在 `AiStreamDecoderTest` 中补充边缘用例即可。 |
| `AiErrorParser.kt` | **部分** | `AiHttpTransportOfflineMatrixTest` 覆盖 401/403/402/400/500/503 HTTP 状态分类；`AiStreamDecoderTest` 覆盖 4 协议基本流内错误。 | 1. `toHttpException` 处理非 JSON 纯文本、空白响应体回退 `"HTTP $statusCode"` 与 JSON 数组错误体。<br>2. `429` 命中 `quotaMarkers` 转为 `QuotaExceeded`（而非 `RateLimit`）。<br>3. `408` 超时、`404`/`413`/`422`（含 `413` 强制 `isContextOverflow = true`）及未归类状态码。<br>4. `redactSecrets` 边界（`secret.length < 4` 跳过、大小写无关 header 键、`?key=`/`&key=` 查询参数）与 `sanitizeHeadersForLog`（`cookie`/`set-cookie`/`x-auth-token`）。<br>5. `extractCode` 嵌套提取与 `parseStreamError`（`"overloaded"`、`contentPolicy`、`contextOverflow`、`quota`、`Unknown`）。 | **高价值纯单元测试**：可彻底脱离本地 `HttpServer`，直接输入状态码与字符串完成全分支覆盖。 |
| `AiHttpTransport.kt` | **较好（核心链路）** | `AiHttpTransportOfflineMatrixTest` 覆盖 4 协议 `listModels`/`streamChat`、401/403/402/400 不重试、429/503 重试恢复、500 耗尽重试、协程取消传播与快速断流。 | 1. **已发射首包后断流（`emitted == true`）不再重试**的核心保障路径。<br>2. 网络 `IOException` / `SocketTimeoutException` / `HttpTimeoutException` 包装为 `AiError.Transport(isTimeout = ...)` 并退避重试。<br>3. `Retry-After` 解析（有效整数秒、被 `maxRetryDelayMs` 钳位、非数字/负数忽略）。<br>4. `onTelemetry` 回调结构校验（`ttftMs`、`attemptLogs`、脱敏 URL 与 header）。<br>5. `readLimitedText` 超过 `64KB` 错误体截断保护。<br>6. 流式请求收到非 2xx 错误体处理与 `executeText` 取消关闭底层流。 | **纯单元测试（本地 `HttpServer`）**：均可在 `AiHttpTransportOfflineMatrixTest` 中用可控局部 `HttpServer` 或断流 socket 离线验证（`ProxyService.resolve` 默认保持 `includePlatformProxySettings = false` 避免耦合本机代理环境）。 |
| `decoders/OpenAiStreamDecoder.kt` | **部分** | `AiStreamDecoderTest` 轨迹回放覆盖了 `reasoning_content`、`content`、`null` 跳过、`finish_reason = stop`、`usage`（含缓存与推理 token）、`[DONE]` 与流内错误。 | 1. `message` 备选字段（替代 `delta`）、`reasoning`/`reasoning_text` 备选字段、`input_tokens`/`output_tokens` 备选字段。<br>2. `finish_reason` 为 `length`/`max_tokens`（`LENGTH`）、`content_filter`（`CONTENT_FILTER`）及未知值（`UNKNOWN`）。<br>3. 无 `[DONE]` 正常断流由 `onClosed()` 补发 `Finish(STOP)`、纯空流 `onClosed()` 返回空、非法 JSON 容错跳过。 | **高价值纯单元测试**：直接喂入单帧 JSON 字符串即可 100% 覆盖。 |
| `decoders/AnthropicStreamDecoder.kt` | **部分** | `AiStreamDecoderTest` 轨迹回放覆盖 `message_start`、`thinking_delta`、`text_delta`、`message_delta`、`message_stop` 与流内 `error`。 | 1. `stop_reason` 映射：`stop_sequence`（`STOP`）、`max_tokens`（`LENGTH`）、`refusal`（`CONTENT_FILTER`）、未知值（`UNKNOWN`）。<br>2. 未收到 `message_stop` 时 `onClosed()` 补发 `Finish(UNKNOWN)` 与空流返回空。<br>3. 忽略 `ping`/`content_block_start` 等无关事件与非法 JSON。 | **高价值纯单元测试**：同上。 |
| `decoders/GoogleStreamDecoder.kt` | **部分** | `AiStreamDecoderTest` 轨迹回放覆盖 `thought = true` 思考增量、文本 part、`STOP`、`usageMetadata`（含缓存与推理）与流内 429 错误。 | 1. `finishReason` 映射：`MAX_TOKENS`（`LENGTH`）、`SAFETY`/`RECITATION`/`BLOCKLIST`/`PROHIBITED_CONTENT`/`SPII`（`CONTENT_FILTER`）、未知值。<br>2. 单帧多 `parts` 混合思考与正文、`candidates` 为空仅返回 `usageMetadata`、空流 `onClosed()` 返回空。 | **高价值纯单元测试**：同上。 |
| `decoders/OllamaStreamDecoder.kt` | **部分** | `AiStreamDecoderTest` 轨迹回放覆盖 `thinking`、`content`、`done = true`、`stop`、`prompt_eval_count`/`eval_count` 与流内错误。 | 1. `done_reason` 映射：`length`（`LENGTH`）、`null`/空串（`STOP`）、未知值（`UNKNOWN`）。<br>2. `done = true` 但无 token 计数字段时不发射 `Usage`。<br>3. 未收到 `done = true` 时 `onClosed()` 补发 `Finish(UNKNOWN)` 与空流返回空。 | **高价值纯单元测试**：同上。 |

### 2.4 `provider/` 及其子包 `dialects/`、`presets/`、`providers/`（26 个生产文件）

| 生产文件 | 覆盖状态 | 已有测试覆盖内容 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `AiModality.kt`、`AiModelDescriptor.kt`、`AiModelDialect.kt`、`AiModelDialectModels.kt`、`AiModelOptions.kt`、`AiModelSelectionOptions.kt`、`AiProtocol.kt`、`AiProvider.kt`、`AiProviderOptions.kt`、`AiProviderPreset.kt`、`AiThinkingLevel.kt` | **不适用 / 已充分间接覆盖** | 枚举、接口与数据载体；其中 `AiProviderOptions.resolveApiKey`、`AiProviderPreset.toOptions` 与 `AiProvider` 默认方法均已有测试覆盖。 | `AiModelDescriptor.toOptions` 缺显式空模态集合回退 `DEFAULT_MODALITIES` 断言（极低风险）。 | 无需单独重投入。 |
| `AiProviderPresetRegistry.kt` | **较好** | `AiProviderRequestsAndModelsTest` 验证了 10 个内置预设注册表。 | `findById` 忽略大小写匹配与未知 ID 返回 `null`，以及 `forProtocol(...)`（`@Suppress("unused")`）。 | **纯单元测试**：补充 1 个轻单测即可。 |
| `AiProviderRegistry.kt` | **完整（核心）** | `AiProviderRequestsAndModelsTest` 覆盖 4 协议默认单例与自定义 `AiHttpTransport` 实例构造。 | 传入自定义 `providers` 覆盖映射与回退行为未测。 | **纯单元测试**：低成本顺带覆盖。 |
| `AiProviderSupport.kt` | **仅间接覆盖** | `buildEndpointUri`、`mergeHeaders`、`buildMergedJsonBody`、`collectSystemPrompt` 仅通过各协议 `buildChatRequest` 间接触发。 | 1. `mergeHeaders` 大小写不同键名冲突替换（如 `authorization` 覆盖 `Authorization`）与空白键跳过。<br>2. `buildMergedJsonBody` 3 层嵌套 `JsonObject` `deepMerge` 优先级。<br>3. `collectSystemPrompt` 过滤空白片段与全空返回 `null`。 | **高价值纯单元测试**：推荐新增独立单测保障多源参数合并语义稳定。 |
| `AiModelDialectSupport.kt` | **仅间接覆盖** | 通过各协议 `inferModelDescriptor` 与思考参数生成间接覆盖。 | 1. `normalizeModelId`（`models/`、斜杠路径前缀、大小写）。<br>2. `extractHost` 对合法/畸形 URL 的容错。<br>3. `normalizeModalities`（`completion`/`vision`/`speech` 等别名映射）。<br>4. `clampThinkingLevel`（就近 `ordinal` 钳位）与 `lowestNonAutoLevel`（`allowNone` 切换）。<br>5. `inferDescriptor` 显式参数覆盖方言推断的优先级边界。 | **高价值纯单元测试**：集中了全部模型能力推断与思考等级安全钳位算法，强烈建议补全纯单测。 |
| `AiModelSelector.kt` | **较好** | `AiProviderRequestsAndModelsTest` 覆盖了快关键字、版本号降序、`luna`、非对话排除、中转站家族排序、自定义 `AiModelSelectionOptions` 与空列表。 | 1. 上下文/参数规模词元排除（`32k`、`128k`、`7b`、`70b` 不被误认作版本号）。<br>2. 连字符 ISO 日期戳（如 `2024-09-12`）与连续 8 位日期戳（如 `20241022`）识别与版本排除。<br>3. 不稳定后缀（`preview`/`exp`/`alpha`/`beta`）降权排序验证。<br>4. `v` 前缀与多段数字版本比较（如 `v2.2` vs `v2.10`）。 | **纯单元测试**：补充边界回归用例即可。 |
| `presets/AiProviderPresets.kt` | **较完整** | 10 个预设全部通过元数据、环境变量顺序与聚合标识检查。 | 无实质逻辑缺口。 | 维持现状。 |
| `dialects/ClaudeModelDialect.kt` | **部分** | 覆盖了 `claude-sonnet-4-6`（adaptive）与 `claude-3-haiku`（非思考）。 | 缺失 `claude-3-7-*`、`claude-4-*`（非 4.6+，支持 `NONE` + 预算思考）推断断言与 `isAdaptive` 边界用例。 | **纯单元测试**。 |
| `dialects/DeepSeekModelDialect.kt` | **部分** | 覆盖了 `deepseek-reasoner`、`deepseek-flash`、`deepseek-v4.1-flash` 在官方与 AIHubMix 下的请求映射。 | 缺失 **`openrouter.ai`（及子域）主机下仅生成 `reasoning_effort`（含 `none`/`low`/`high`）而不生成 `thinking` 对象**的方言分支；缺 `deepseek-r1`/`deepseek-v3`/`deepseek-chat` 推断。 | **高价值纯单元测试**：OpenRouter 上 DeepSeek 协议差异极易回归。 |
| `dialects/GeminiModelDialect.kt` | **部分** | 覆盖了 `gemini-3.8-flash` 推断与 `gemini-2.0/2.5/3.0/3.8` 请求组装。 | 缺失 `gemini-2.5-pro`、`gemini-2.5-flash`、`gemini-4.*` 与 `*-thinking` 的独立 `inferThinking` 单元测试。 | **纯单元测试**。 |
| `dialects/OpenAiModelDialect.kt` | **缺失专项推断测试** | 仅通过 `OpenAiProvider` 间接测了 `o3-mini` 与 `gpt-5-mini`。 | 完全未直接验证 `o1`/`o3`/`o4`、`gpt-oss`、`gpt-5`/`gpt-6`、`gpt-5-pro`（最低 `MEDIUM`）与 `gpt-5-chat`（不支持思考）的 `inferThinking` 差异。 | **高价值纯单元测试**。 |
| `dialects/QwenModelDialect.kt` | **缺失** | 完全未在 `AiProviderRequestsAndModelsTest` 中直接或间接测试。 | `qwen3*` 支持思考 vs `qwen3-*-instruct` / `qwen3-*-embedding` 排除思考 vs `qwq*` 支持思考的推断逻辑零覆盖。 | **高价值纯单元测试**。 |
| `providers/OpenAiProvider.kt` | **部分** | 覆盖标准请求构造、OpenRouter/DeepSeek 模型列表解析与基本思考参数。 | 1. `parseListModelsResponse` 非法 JSON、空 `data`、缺失 `id` 跳过。<br>2. `openai.com` / `openrouter.ai` 下 `AUTO` 等级对 `NONE`/`MEDIUM`/`LOW` 钳位逻辑（如 `gpt-5-pro` 在 `AUTO` 下应选 `medium`）。 | **纯单元测试**。 |
| `providers/AnthropicProvider.kt` | **部分** | 覆盖基础请求、系统消息合并、models 解析及 `haiku`/`sonnet-4-6` 思考分支。 | 1. `buildListModelsRequest` 验证。<br>2. `claude-3-7`/`claude-4-5` 在 `MINIMAL`/`LOW`/`MEDIUM`/`HIGH` 下 `budget_tokens`（1024/4096/8192）与 `adjustedMaxTokens` 抬升逻辑。<br>3. `claude-sonnet-4-6` 在 `MEDIUM`/`HIGH` 下 `output_config.effort`。<br>4. 不支持思考模型（`claude-3-haiku`）不发送 `thinking` 字段。 | **纯单元测试**。 |
| `providers/GoogleProvider.kt` | **部分** | 覆盖基础请求、多轮角色映射（`ASSISTANT -> model`）、models 解析与 2.0/2.5/3.0/3.8 请求分支。 | 1. `buildListModelsRequest` 验证。<br>2. `gemini-2.5-pro` 与非 pro 在 `MINIMAL`（128 vs 256）、`LOW`/`MEDIUM`/`HIGH` 下的 `thinkingBudget`。<br>3. 非数字世代思考模型（`gemini-thinking`）回退 `thinkingLevel` 分支。<br>4. 非法 JSON 响应容错。 | **纯单元测试**。 |
| `providers/OllamaProvider.kt` | **部分** | 覆盖基础请求、`/api/tags` + `/api/show` 探测及 404 回退、`qwen3:8b`/`gpt-oss`/`qwen2.5` 请求分支。 | 1. 显式配置 `apiKey` 时附加 `Authorization: Bearer ...` 请求头。<br>2. `/api/tags` 直接携带 `capabilities`/`context_length` 解析。<br>3. `/api/show` 返回 `thinking.values` 决定 `isStringLevelModel` 开关。 | **纯单元测试**（含本地 `HttpServer`）。 |

### 2.5 `context/`（4 个生产文件）

| 生产文件 | 覆盖状态 | 已有测试覆盖内容 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `AiContextContributor.kt`、`AiContextModels.kt`、`AiContextOptions.kt` | **不适用** | 接口与不可变配置/结果模型；`itemsFor` 与 `formatSections` 已充分使用。 | 无独立复杂逻辑（`itemsFor` 空入参可顺带一测）。 | 无需单独测试。 |
| `AiContextManager.kt` | **部分** | `AiContextManagerTest` 覆盖了 `dedupKey` 高优先级胜出、`section.order` + `priority` 排序、预算裁剪、`isEnabled = false` 过滤、统计记录及 `AiContextOptions.DISABLED`。 | 1. **`accepted.isEmpty()` 时触发 `clipToBudget()` 截断并保留首条超大片段的分支完全未测**（含 `...` 省略号、字符与 Token 折半逼近循环）。<br>2. `maxContextChars <= 0 || maxEstimatedTokens <= 0` 直接返回 `EMPTY`。<br>3. 活跃贡献者全部返回空/纯空白片段时，`collected.isEmpty()` 仍保留 `activeContributorIds` 与 `contributorStats`。<br>4. 同优先级 `dedupKey` 保留首次出现条目。<br>5. `collectInReadAction` 同步入口直接调用。 | **纯逻辑 / 轻量平台测试**：仅向 `BasicAiContextRequest` 传入 `project` 且不访问 PSI，可在 `AiContextManagerTest` 中直接补全，或对 `collectInReadAction` 剥离验证。 |

### 2.6 `prompt/`（2 个生产文件）

| 生产文件 | 覆盖状态 | 已有测试覆盖内容 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `AiPromptManager.kt` | **较完整** | `LocalisationAiPromptManagerTest` 覆盖了 `load`、`extractPlaceholders`、缺失/多余变量抛 `IllegalArgumentException` 与单趟非递归替换。 | `normalizePath` 反斜杠替换与空/空白路径 `require` 异常边界。 | **纯单元测试**。 |
| `AiPromptMessages.kt` | **仅间接覆盖** | 在 `LocalisationAiManagerTest` 中调用 `toChatRequest()`。 | `toChatRequest()` 显式单测（确认 `AiRole.USER` 与 `systemPrompt` 透传）。 | **纯单元测试**（极轻量）。 |

### 2.7 `audit/`（8 个生产文件）

| 生产文件 | 覆盖状态 | 已有测试覆盖内容 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `AiAuditModels.kt`、`AiAuditSink.kt` | **不适用** | 可序列化快照模型与输出器契约接口。 | 无独立逻辑（`AiAuditUsageSnapshot.from` 已在 `AiAuditTest` 覆盖）。 | 无需单独测试。 |
| `AiAuditOptions.kt` | **较好** | `AiAuditTest` 验证 `defaultSessionDirectoryName("localisation/translate", ...)`。 | 全非法字符任务名回退 `"ai-task"`、空白 `sessionId` 回退 `"session"`、首尾 `-` 修剪。 | **纯单元测试**。 |
| `AiAuditManager.kt` | **较完整** | 已测禁用返回 `null`、启用创建 `AiAuditSession` 并触发 `onSessionStarted`。 | 未传 `sink` 时默认使用 `FileAiAuditSink` 与 `secretsToRedact` 过滤空/null 项。 | **纯单元测试**。 |
| `AiAuditSession.kt` | **部分** | `AiAuditTest` 覆盖了单分块记录、汇总与敏感凭据脱敏。 | 1. **`finish()` 幂等性（二次调用不重复触发 `onSessionFinished`）未测**。<br>2. **多分块累计 `contributorIds` 去重与 `aggregatedContributorStats` 数值累加未测**。<br>3. `recordChunk` 对 `attemptLogs[].error`、`warnings`、`error` 的脱敏边界（`AiAuditTest` 测了部分）。 | **纯单元测试**。 |
| `CompositeAiAuditSink.kt` | **部分** | `AiAuditTest` 验证了普通异常被记录警告日志而不阻断其他 sink。 | **`CancellationException` / `ProcessCanceledException` 必须直接重抛不吞掉的分支未测**。 | **纯单元测试**。 |
| `ConsoleAiAuditSink.kt` | **较好** | 验证了 start/chunk/finish 格式化输出与无明文密钥泄漏。 | `usage == null`（`N/A`）、`contributorRecords.isEmpty()`（`none`）、`sessionDirectoryResolver == null` 与 `record.error == null` 分支。 | **纯单元测试**。 |
| `FileAiAuditSink.kt` | **部分** | 验证了全量 `session.json`/`session.log`/7 项 chunk 产物写出及不可写路径静默降级。 | 1. **多分块（`001`、`002`）顺序追加 `session.log`** 与 `presetId == null` 格式化。<br>2. `attemptLogs`、`warnings`、`error` 落盘格式验证。<br>3. `CancellationException` 重抛分支。 | **纯单元测试**（临时目录 I/O，无需 `BasePlatformTestCase`）。 |

### 2.8 `settings/`（6 个生产文件）

| 生产文件 | 覆盖状态 | 已有测试覆盖内容 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `AiSettings.kt` | **部分** | `AiSettingsTest` 与 `AiSettingsPersistenceTest` 覆盖了默认状态、JSON 往返、`resolveSelection` 成功路径、`fromPreset`、`fromDescriptor` 与 `toOptions`。 | 1. `resolveEnabledProvider` / `resolveSelection` 禁用或缺失返回 `null`（provider 禁用、model 禁用、空白 ID、找不到 ID）。<br>2. `enabledProvidersWithModels()`。<br>3. `AiProviderSettings.findPreset()` 优先 `presetId` 回退 `id`、`effectiveIsAggregator()` 隐式识别预设聚合标记、非法 `extraBodyJson` 容错、超时/重试最小钳位。<br>4. `AiContextSettings.toOptions()` 负数钳位、逗号空白过滤与 `AiBehaviorSettings` 最小值钳位。 | **高价值纯单元测试**：完全离线，直接在 `AiSettingsTest` 中补齐。 |
| `AiSettingsService.kt` | **较完整** | `AiSettingsPersistenceTest` 覆盖 XML 序列化/反序列化、版本兼容、`isEnabled`/`isLocalisation*Enabled`、`save` 与 `updateDefaultSelection` 修改计数递增。 | `updateDefaultSelection` 传入空白字符串归一化为 `null` 的边界。 | **平台集成测试**（少量补充）。 |
| `AiCredentialManager.kt` | **部分** | `AiSettingsTest` 覆盖 `resolveEnvApiKey`、`resolveDraftApiKey(preferEnvApiKey = true)`、`redactSecrets`（Bearer/query key）与 `sanitizeHeadersForLog`。 | 1. `resolveEffectiveApiKey` 与 `resolveDraftApiKey` 在 `preferEnvApiKey = false` 下的 `PasswordSafe` 优先/环境变量回退链路。<br>2. `getApiKey`/`setApiKey`/`hasApiKey`/`removeApiKey` 在空白 `providerId` 下的安全跳过及平台容器下 `PasswordSafe` 读写往返。<br>3. `redactSecrets` 对 `x-api-key`、`x-goog-api-key`、短秘钥（`< 4` 字符）边界。 | **纯单测 + 平台测试**：环境变量与脱敏纯单测可补全；`PasswordSafe` 读写可在 `AiSettingsPersistenceTest` 中用测试容器内存实现覆盖。 |
| `AiSettingsOperations.kt` | **部分（缺口大）** | `AiSettingsTest` 仅覆盖了 `fetchModels` 成功与 `testConnection` 短路成功（自动挑选快速模型）。 | 1. `fetchModels` 非法 `baseUrl`（非 `http://`/`https://`）校验与异常摘要脱敏。<br>2. `testConnection` 全部故障与边界分支：空白 `baseUrl`、缺失 API Key（`requiresApiKey = true` vs Ollama `false`）、远端返回空模型列表、显式/已启用模型优先级、流内 `AiStreamChunk.Error`、流内 `Finish(ERROR)`、无有效响应关闭、仅返回 `ThinkingDelta` 短路成功、HTTP 错误摘要脱敏及 `CancellationException` 重抛。 | **极高价值纯单元测试**：注入本地 `HttpServer` 与自定义 `AiHttpTransport`，零平台依赖即可跑通全部分支。 |
| `AiSettingsConfigurable.kt` | **部分（关键持久化已测，高 UI 胶水不建议深挖）** | `AiSettingsPersistenceTest` 覆盖 `createComponent`/`reset`/`isModified`/checkbox 勾选/`apply()`/`disposeUIResources()` 端到端落盘。 | 下拉框联动、列表双击、弹窗调用及 EDT 按钮禁用状态刷新。 | **不建议投入高 UI 测试**：除保留 `AiSettingsPersistenceTest` 的持久化回归外，其余 Swing 事件联动 ROI 极低。 |
| `AiSettingsDialogs.kt` | **缺失（高 UI 胶水为主）** | 无直接测试。 | 三个 Swing `DialogWrapper` 类（`AiProviderDialog`、`AiModelDialog`、`AiFetchModelsDialog`）及其内部纯静态方法 `generateUniqueId`、`formatHeaders`、`parseHeaders`。 | **不建议投入 UI 弹窗测试**：仅可将 `generateUniqueId`、`formatHeaders`、`parseHeaders` 作为低优先级纯逻辑顺带单测。 |

### 2.9 `localisation/` 及其子包（32 个生产文件）

#### 模型、提示词与校验器（9 个生产文件）

| 生产文件 | 覆盖状态 | 已有测试覆盖内容 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `model/LocalisationAiOptions.kt`、`LocalisationAiProgressEvent.kt`、`LocalisationAiProgressStage.kt`、`prompt/LocalisationAiPromptModels.kt` | **不适用** | 配置模型、进度载体、操作枚举与富文本特征枚举。 | 无独立复杂逻辑。 | 无需单独测试。 |
| `model/LocalisationAiRequest.kt` | **部分（间接）** | 在各测试中构造使用。 | `init` 校验 `TRANSLATE` 操作缺失 `targetLocale` 时抛出 `IllegalArgumentException`（目前零直接测试）。 | **纯单元测试**（极轻）。 |
| `model/LocalisationAiSummary.kt` | **较完整** | `LocalisationAiManagerTest` 覆盖 `hasWarnings()` 全部 4 个条件。 | 无。 | 已充分覆盖。 |
| `model/LocalisationAiResult.kt` | **较好** | `LocalisationAiResultTest` 覆盖常规、`:0`、空串、内部冒号/引号/格式符、行尾注释、代码围栏、解释行、缺/重引号、列表前缀与行内反引号。 | 1. `!isValidKey(key)` 拒绝含空格/非 ASCII/非法符号的键。<br>2. 仅有左引号 `k: "`（`valuePart.length == 1`）与无引号且以冒号结尾的值（如 `Note: Subheading:`）。<br>3. 列表前缀 `1) ` / `* ` / `+ ` 与双反斜杠转义引号 `\\"` 边界。 | **纯单元测试**：在 `LocalisationAiResultTest` 中补齐即可。 |
| `prompt/LocalisationAiPromptManager.kt` | **较完整** | `LocalisationAiPromptManagerTest` 覆盖静态资源校验、占位符、系统前缀缓存稳定性、翻译/润色组装、`extraInstructions` 转义。 | `buildLocalisationPrompts(TRANSLATE, targetLocale = null)` 异常校验与 `formatEntries` 边界。 | **纯单元测试**。 |
| `validation/LocalisationRichTextValidator.kt` | **部分** | `LocalisationAiResultTest` 覆盖 1 组正常全语法样本与 1 组混合缺失样本。 | 1. `sourceText == resultText` 快速通过分支。<br>2. 转义美元符号 `\$` 不计入参数。<br>3. 各类定界符（`§`/`§!`、`[...]`、`$...$`、`£...£`、`#!`、`@...!`）的**单独拆分验证**，以及多重集乱序容忍与重复增删检测。<br>4. 换行符截断参数（`[^$\r\n]`）与 `@icon!` 排除 `$@var!` 的正则边界。 | **高价值纯单元测试**：零依赖纯字符串校验，适合拆分为清晰的单点测试。 |

#### 本地化上下文子包（12 个生产文件）

| 生产文件 | 覆盖状态 | 已有测试覆盖内容 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `context/LocalisationAiContextModels.kt`、`context/LocalisationAiContextContributorRegistry.kt` | **不适用 / 已覆盖** | 领域上下文载体与 8 位贡献者注册表（注册表已被全流程测试调度）。 | 无。 | 无需单独测试。 |
| `context/LocalisationAiContextContributor.kt` | **仅间接覆盖** | 各子类测试间接调用基类类型收窄逻辑。 | 传入通用 `BasicAiContextOptions` / `BasicAiContextRequest` 时安全返回 `false` / `emptyList()` 的保护分支。 | **纯单元测试**（可顺带验证）。 |
| `context/LocalisationAiContextResolutionSupport.kt` | **部分（间接）** | 语言优先级策略与常规解析经由参数/概念贡献者测试间接触达。 | 1. `resolveLocalisationProperty` 候选语言均未命中后回退至任意可用语言的分支。<br>2. `formatPreview` 多行 `\r\n`/`\n` 转 `\n` 与超过 220 字符截断行为。 | **平台集成测试 + 纯单测**（`formatPreview` 可纯单测）。 |
| `contributors/LocalisationMetadataContextContributor.kt` | **较好** | 覆盖 `Injected` 与 `ParadoxRootInfo.Mod` 元信息注入。 | 无 `fileInfo` 的纯内存文件回退使用 `file.name` 及 `targetLocale == null` 分支。 | **轻量平台测试**。 |
| `contributors/LocalisationRichTextSyntaxContextContributor.kt` | **较完整** | 覆盖纯文本零注入、Stellaris 特征与 Vic3（Jomini）特征按需扫描。 | 孤立闭合 token（`COLORFUL_TEXT_END`、`TEXT_FORMAT_END`）触发与全部 7 项找齐后提前短路逻辑。 | **轻量平台测试**。 |
| `contributors/LocalisationKeyNamespaceContextContributor.kt` | **部分** | 综合测试中仅验证了 `origin_*`、`trait_*`、`edict_*` 与 `_desc`/`_tt` 提示。 | 1. 点分命名空间（如 `event.*`）提取与混合排序。<br>2. 当 `prefixCounts.size > 3` 时过滤掉仅出现 1 次的前缀，以及 `MAX_PREFIX_HINTS = 5` 上限截断。<br>3. 16 种后缀映射与无前缀/无后缀返回 `emptyList()`。 | **轻量平台测试**（若构造轻量 `ParadoxLocalisationManipulationContext` 桩，甚至可测核心提取逻辑）。 |
| `contributors/LocalisationMemoryContextContributor.kt` | **部分** | 验证了 `maxMemoryAnchors` 尾部截断（保留最后 N 条）。 | `memoryAnchors` 为空、`maxMemoryAnchors <= 0`、超长文本 `180` 字符截断与 `\r\n`/`\n` 归一化。 | **纯单测 / 轻量平台测试**。 |
| `contributors/LocalisationOtherLocaleContextContributor.kt` | **较好** | 覆盖单语言命中、目标语言严格排除、第三语言优先与偏好开关。 | `refText == context.text` 原文一致跳过、`maxReferenceEntries` 上限截断、无效/空白 `referenceLocales` 忽略。 | **平台集成测试**。 |
| `contributors/LocalisationParameterResolutionContextContributor.kt` | **较好** | 覆盖多跳级联深度、`maxResolutionDepth`、封装变量、环/自环防重入、自引用防泄露、偏好语言策略。 | `maxResolvedReferences` 条数上限截断、`isSpecialLocalisation` 特殊条目过滤、同一参数在多条上下文中重复引用时的 `emittedKeys` 去重。 | **平台集成测试**。 |
| `contributors/LocalisationConceptResolutionContextContributor.kt` | **部分** | 覆盖 Stellaris `['alias']`/`['concept']`/`tooltip_override`（指向本地化键）与 Vic3 `[Concept(...)]`。 | 1. **`tooltip_override` 指向另一个 `ParadoxDefinitionElement` 的分支**。<br>2. `[scope.Concept(...)]` 动态作用域节点解析路径。<br>3. `maxResolvedReferences` 上限截断与非 `game_concept` 引用过滤。 | **平台集成测试**。 |
| `contributors/LocalisationNeighborContextContributor.kt` | **部分** | 覆盖基于 `allContexts` 的 `[before]` / `[after]` 邻近窗口提取。 | 1. **`collectFromPsiFile` 回退分支**（`allContexts` 为空或未命中 `batchKeys` 时直接从 `PsiFile` 提取）。<br>2. 首条无前驱、末条无后继、长邻近文本 `180` 字符截断与换行转义。 | **平台集成测试**。 |

#### 编排器、UI 辅助、动作与意向（11 个生产文件）

| 生产文件 | 覆盖状态 | 已有测试覆盖内容 | 主要缺口 | 可测试性与推荐形态 |
|---|---|---|---|---|
| `LocalisationAiManager.kt` | **较好** | `LocalisationAiManagerTest` 覆盖三重阈值分块、多块翻译 + 合成记忆 + 围栏容错 + `extra_key` 告警、润色定界符告警、`failOnKeyMismatch = true` 抛异常、进度阶段去重与审计落盘。 | 1. 空 `contexts` 早退返回空 `LocalisationAiSummary`。<br>2. **`failOnKeyMismatch = false` 时跳过错位条目并继续处理后续条目的宽容路径**。<br>3. 分块返回条数少于预期（`chunkCursor < chunk.size`）记录告警并进入 `PARTIAL_SUCCESS`。<br>4. 流内 `AiStreamChunk.Error`、`Finish(ERROR)` 或 HTTP 异常时写入 `AiAuditSessionStatus.FAILED`；协程 `CancellationException` 清理与重抛。<br>5. 仅含文本无思考流时的进度阶段（`STARTING -> STREAMING`）。 | **离线平台集成测试**（配合本地 `HttpServer` 在 `LocalisationAiManagerTest` 中补齐）。 |
| `LocalisationAiUiSupport.kt` | **部分** | `LocalisationAiManagerTest` 覆盖 `formatProgressText` 与 `Messages`（仅测了其中 2 个消息方法）。 | 1. **可离线测试的纯/轻逻辑**：`resolveRuntime`（缺失配置抛 `MissingAiConfigurationException`、缺失 API Key 抛异常、Ollama 免密钥放行、密码读取、合并 `extraInstructions`）、`buildRequest`、`mergeExtraInstructions`（空/单/双非空拼接）、`getSanitizedErrorMessage`、`Messages` 其余状态文案。<br>2. **高 UI 胶水部分**：`createPopup`、`createOutcomeNotification`、`attachFailureActions`。 | **分化处理**：`resolveRuntime`、`mergeExtraInstructions`、`getSanitizedErrorMessage`、`buildRequest` 推荐补纯/轻平台测试；弹窗与通知属于 UI 胶水，**不建议投入重 UI 测试**。 |
| `actions/` 3 个文件（`AiReplaceLocalisationWithPolishingAction`、`AiReplaceLocalisationWithTranslationAction`、`AiReplaceLocalisationWithTranslationFromLocaleAction`） | **缺失** | 无直接测试。 | 仅包含 `isAvailable` 开关判断、弹窗调用、进度条包装与通知胶水，核心逻辑已全部下沉至 `LocalisationAiManager` 与 `LocalisationAiUiSupport`。 | **不建议投入高 UI 测试**：属于薄平台 Action 包装；最多可做极轻量的 `isAvailable` 开关测试。 |
| `intentions/` 6 个文件（`AiCopyLocalisationWith*Intention` 3 个、`AiReplaceLocalisationWith*Intention` 3 个） | **缺失** | 无直接测试。 | 同上，主要协调 `runEntriesWithProgress`、剪贴板/文本替换服务及状态通知，逻辑高度同构。 | **不建议投入高 UI 测试**：属于薄平台 Intention 包装；最多可做极轻量的 `isAvailable` 与 `familyName` 元数据验证。 |

---

## 三、既有测试结构规范审计（重点）

依据 [testing.md](../guidelines/testing.md)，对 `src/test/kotlin/icu/windea/pls/ai/` 下全部 15 个 `.kt` 文件（14 个测试类 + 1 个支撑文件）进行结构规范审计，重点核查**单个 `@Test` 覆盖多个独立测试点（一对多）**、`@see <TestTarget>` 标注、`// region ... // endregion` 分组以及测试基类与门控稳定性。

### 3.1 逐类规范审计总表

| 测试文件 | `@Test` 数量 | 基类与形态 | `@see` 标注状态 | `// region` 分组 | “一对多”方法数 | 其他主要结构/稳定性隐患 |
|---|---|---|---|---|---|---|
| `AiAuditTest.kt` | 3 | `BasePlatformTestCase(), ChronicleTestScope` | 缺漏（已标 4 类，缺 `AiAuditSession`、`AiAuditOptions`） | 缺失 | 2/3 | 前 2 个纯单测级方法不依赖 `myFixture`/`project`，无需承担平台夹具开销。 |
| `AiContextManagerTest.kt` | 2 | `BasePlatformTestCase()` | 齐备（`@see AiContextManager`、`AiContextContributor`） | 缺失 | 1/2 | 仅用 `project` 传参，未用到 PSI/索引，可进一步细化用例粒度。 |
| `LocalisationAiManagerTest.kt` | 8 | `BasePlatformTestCase(), ChronicleTestScope` | 不完整（仅 `@see LocalisationAiManager`，缺 `LocalisationAiUiSupport`、`LocalisationAiSummary`） | 缺失 | 3/8 | 第 6、7 个测试方法完全不依赖 `myFixture`，可拆入独立纯单测。 |
| `LocalisationAiContextTest.kt` | 10 | `BasePlatformTestCase(), ChronicleTestScope` | 不完整（仅 `@see LocalisationAiContextContributorRegistry`、`AiContextManager`，缺各具体贡献者） | 缺失 | 5/10 | 第 1、2 个测试方法仍内联引用 `wilderness_l_simp_chinese.yml` / `origin_wilderness*` 命名。 |
| `LocalisationAiResultTest.kt` | 5 | 纯 JUnit4 | 齐备（`@see LocalisationAiResult`、`LocalisationRichTextValidator`） | **已分组**（2 组） | 5/5（按等价类聚合断言，其中第 5 个严重混测） | `richTextValidator_detectsMissingDelimiters` 将正例与 5 类错误混在 1 个方法中。 |
| `LocalisationAiPromptManagerTest.kt` | 6 | 纯 JUnit4 | 不完整（缺 `LocalisationAiRichTextFeature`、`CwtLocaleConfig`） | 缺失 | 5/6 | `systemPromptPrefixIsCacheFriendly...` 长达 82 行，耦合多项断言。 |
| `AiTestMatrixSupport.kt` | 0 | 支撑对象 | N/A | 缺失 | N/A | 保留了已边缘化的 `STELLARIS_WILDERNESS` 数据集声明。 |
| `LocalisationAiDatasetContextTest.kt` | 3 | `BasePlatformTestCase(), ChronicleTestScope` | 不完整（仅标 `STELLARIS_LOCALISATION`，缺 `HOI4_LOCALISATION`、`VIC3_LOCALISATION`） | 缺失 | 3/3 | 每个数据集只写 1 个全能 `@Test`，混测定义搜索、上下文收集与分块。 |
| `LocalisationAiMatrixTest.kt` | 21 | `BasePlatformTestCase(), ChronicleTestScope`（受 `ChronicleAssume.includeAi()` 门控） | 齐备 | **已分组**（2 组） | **0/21**（粒度优秀） | `KIMI`/`GLM`/`QWEN` 仅测了正常翻译，缺对应的非法 Key 失败探针；`OLLAMA` 二次 `Assume` 依赖本机环境变量。 |
| `LocalisationAiOfflineMatrixTest.kt` | 3 | `BasePlatformTestCase(), ChronicleTestScope` | 齐备 | 缺失 | 3/3（重度循环一对多） | 单个方法内循环 40/30 次“数据集 × 提供商”组合，首例失败会掩盖后续组合状态；仍跑 `STELLARIS_WILDERNESS`。 |
| `AiProviderRequestsAndModelsTest.kt` | 14 | 纯 JUnit4 | 不完整（缺 4 个 `*Provider`、5 个 `*ModelDialect`、`AiProviderSupport`、`AiModelDialectSupport`） | **已有但部分错位** | 11/14（其中第 11 个方法混测 20+ 场景） | 最后 4 个 `@Test`（含非选型类测试）错放在 `AiModelSelector Heuristics` 区域内。 |
| `AiSettingsPersistenceTest.kt` | 2 | `BasePlatformTestCase()` | 不完整（缺 `AiSettings`、`AiSettingsConfigurable`） | 缺失 | 1/2 | `xmlPersistenceRoundTrip...` 混测 4 个独立持久化切面。 |
| `AiSettingsTest.kt` | 5 | 纯 JUnit4 | **部分不准确**（标了 `AiSettingsService` 但该类实际未被测，反漏标 `AiSettings`、`AiSettingsOperations`） | 缺失 | 5/5 | 仅 5 个方法承载了 4 个不同类的单测逻辑。 |
| `AiHttpTransportOfflineMatrixTest.kt` | 5 | 纯 JUnit4 | 齐备 | **已分组**（4 组） | 4/5 | 矩阵循环、401/403、错误分类及重试恢复均可适度拆分；协程取消单测粒度良好。 |
| `AiStreamDecoderTest.kt` | 7 | 纯 JUnit4 | 不完整（缺 4 个具体 `*StreamDecoder` 类） | **已分组**（2 组） | 2/7 | 4 套 `.jsonl` 轨迹回放拆分优秀；`decoders_mapInStreamErrorPayloads` 混测 4 协议。 |

### 3.2 “一对多”测试方法明细与拆分建议

经逐文件核查，共有 13 个测试类存在不同程度的“单个 `@Test` 方法覆盖多个独立测试点（一对多）”问题（仅 `LocalisationAiMatrixTest` 全部 21 个方法保持 1 对 1）：

1. **`AiAuditTest`（2 处一对多）**
   - `auditManager_disabledReturnsNullAndDefaultFormatterUsesTaskAtUuid`：同时验证目录名格式化与禁用返回 `null`。建议拆为 `auditOptions_defaultSessionDirectoryName_formatsTaskAndUuid()` 与 `auditManager_startSession_returnsNullWhenDisabled()`。
   - `fileAndConsoleAndCompositeSinks_writeArtifactsRedactSecretsAndIsolateFailures`：在同一方法内同时验证 `CompositeAiAuditSink` 异常隔离、`FileAiAuditSink` 写出与反序列化、凭据脱敏、`ConsoleAiAuditSink` 输出与不可写目录静默降级。建议拆为 `compositeSink_isolatesSinkFailure()`、`fileSink_writesSessionAndChunkArtifacts()`、`auditSession_redactsSecretsAcrossArtifactsAndConsole()`、`fileSink_ignoresUnwritableDirectory()`。

2. **`AiContextManagerTest`（1 处一对多）**
   - `collect_dedupPrioritySectionOrderingBudgetStatsAndDisabledToggle`：同时验证去重、预算截断、贡献者开关过滤与统计，以及 `AiContextOptions.DISABLED`。建议拆为 `collect_deduplicatesByPriority()`、`collect_enforcesBudgetAndTracksStats()`、`collect_returnsEmptyWhenDisabled()`。

3. **`LocalisationAiManagerTest`（3 处一对多）**
   - `chunkContexts_dualThresholdsAndOversizedSingleEntry`：混测字符阈值 + 超长单条、条目数上限、CJK Token 上限 3 种策略。建议按阈值维度拆为 3 个独立方法。
   - `uiSupportFormatsProgressTextAndDetailsConsistently`：混测 `LocalisationAiUiSupport.formatProgressText`、`ParadoxLocalisationManipulationService` 进度详情与 `LocalisationAiUiSupport.Messages`。建议剥离至纯单测类（如 `LocalisationAiUiSupportTest`），并按方法拆开。
   - `summaryHasWarningsCoversCountMismatchAndWarningLists`：轻度一对多，建议拆分为无告警与 3 种触发告警场景（或保留为同一方法并移入 `LocalisationAiSummaryTest`）。

4. **`LocalisationAiContextTest`（5 处一对多）**
   - `collect_metadataNamespacesNeighborsAndMemory`：在 1 次调用中同时断言元数据、命名空间、邻近条目、记忆锚点与空语法提示 5 个维度。建议为 `Metadata`、`KeyNamespace`、`Neighbor`、`Memory` 各自建立独立单测（尤其是清理 `wilderness` 内联文本时同步拆分）。
   - `collect_otherLocaleReferences_excludesTargetLocaleAndPrefersThirdLocale`：混测 `preferPreferredLocaleForReferences` 开与关。建议拆为 2 个方法。
   - `collect_richTextSyntaxNotesOnDemand_stellarisAndJomini`：混测 Stellaris 纯文本、Stellaris 富文本与 Vic3 富文本 3 个场景。建议拆为 3 个方法。
   - `collect_parameterAndScriptedVariableResolutions_cascadeDepthCycleAndFormatModifiers`：混测 `maxResolutionDepth = 2`（含变量、环、自环、缺失）与 `maxResolutionDepth = 3`。建议拆为 `..._stopsAtDepth2AndGuardsCycles()` 与 `..._expandsDepth3()`。
   - `collect_parameterResolution_localePreferencePolicy`：混测 `preferPreferredLocaleForReferences = true` 与 `false`。建议拆为 2 个方法。

5. **`LocalisationAiResultTest`（5 处，其中 1 处严重一对多）**
   - `fromLine_*` 4 个方法分别按正常行、忽略行、异常引号、前缀/反引号聚合多组输入（属等价类集合，尚可接受；如进一步细化，可将 `fromLine_listPrefixAndInlineBackticks` 拆为列表前缀与反引号两类）。
   - `richTextValidator_detectsMissingDelimiters`：**典型一对多**，同时测试全通过用例与 5 种不同定界符缺失。建议拆为 `validator_passesValidRichText()` 及按定界符类别拆分的独立负例（颜色码、方括号、参数、文本格式、图标与文本图标）。

6. **`LocalisationAiPromptManagerTest`（5 处一对多）**
   - `staticResourcesHaveNoLegacyDirectivesAndStrictPlaceholders`：可拆为“无旧指令检查”与“占位符集合校验”。
   - `loaderValidatesMissingAndExtraVariables`：混测缺失变量异常、多余变量异常与单趟防嵌套替换。建议拆为 3 个方法。
   - `syntaxResourcesReflectCorrectedFormats`：按特征/格式拆或保留集中资源格式快照校验。
   - `systemPromptPrefixIsCacheFriendlyAndStableAcrossJobsAndBatches`：同时测静态前缀、跨批次完全一致、可选 `sourceLocale`、多行 `extraInstructions`、`</extra_instructions>` 转义与 User Prompt XML 组装。建议至少拆为 `systemPrompt_sharesStaticPrefixAcrossGamesAndBatches()`、`systemPrompt_escapesExtraInstructionsClosingTag()`、`userPrompt_rendersConditionalXmlSections()`。
   - `polishPromptUsesProfessionalEditorRoleAndOmitsTargetLocale`：混测无 `sourceLocale` 与有 `sourceLocale`，建议拆为 2 个方法。

7. **`LocalisationAiDatasetContextTest`（3 处一对多）**
   - `stellarisDataset_*`、`hoi4Dataset_*`、`vic3Dataset_*` 均把“CWT 定义检索”、“上下文全量提取与防泄露校验”、“分块策略”捆绑在一个方法内。建议每个数据集拆分为“CWT 定义与数据集完整性验证”和“上下文收集与防泄露验证”（以及独立分块测试）。

8. **`LocalisationAiOfflineMatrixTest`（3 处重度循环一对多）**
   - 3 个方法均通过双层 `for (dataset in ...)` × `for (target in ...)` 跑 30~40 个组合。当前一旦首个组合失败即中止循环，掩盖其余协议/数据集表现。建议评估引入 JUnit4 `Parameterized` 参数化测试（按 `dataset x target` 拆为独立测试用例），或至少按协议/数据集拆分子测试入口。

9. **`AiProviderRequestsAndModelsTest`（11 处一对多，含 1 个超长混测方法）**
   - `presets_coverMajorProtocolsAndMetadata` & `resolveApiKey_prefersExplicitThenCandidateEnvsInOrder`：建议各自拆为粒度更细的方法（如 `resolveApiKey_prefersExplicit()`、`resolveApiKey_fallbacksToEnvInOrder()`）。
   - `openAi_*`、`anthropic_*`、`google_*`、`ollama_*` 4 个方法均把 `buildChatRequest`、`buildListModelsRequest` 与 `parseListModelsResponse` 捆在一起，建议按“请求构造”与“模型列表解析”拆开。
   - `modelSelector_prefersFastKeywordsAndLatestVersion`：混合 8 种启发式规则，建议按版本排序、快词元、`luna`、非对话过滤、中转站家族排序、空集合分别拆分。
   - `parseListModels_extractsMetadataAndFamilyCapabilities`：混测 3 协议，建议分协议独立测试。
   - `buildChatRequest_appliesConservativeThinkingAcrossProtocols`：**全模块最严重的一对多方法**（100+ 行覆盖 4 套协议与 20 余种模型/等级组合）。强烈建议按协议拆分（如 `google_thinkingConfig_*`、`openAi_thinkingParams_*`、`anthropic_thinkingParams_*`、`ollama_thinkValue_*`），并与各 `*ModelDialect` 单测对应。
   - `providerRegistry_dispatchesCustomTransportAndDefaultApiKeyRequirement` & `dialects_inferExpectedCapabilitiesViaProviders`：建议各自按单一职责或单个方言拆分。

10. **`AiSettingsPersistenceTest`（1 处一对多）**
    - `xmlPersistenceRoundTrip_preservesNestedFlatModelsAndDefaults`：混测全量往返、部分 JSON 未知字段兼容、空元素默认值、`stateModificationCount` 递增 4 项验证。建议拆为 4 个方法。

11. **`AiSettingsTest`（5 处一对多）**
    - 将设置默认值、JSON 往返、环境变量解析、密钥脱敏、Header 脱敏、`fetchModels`、`testConnection`、`AiModelSettings.fromDescriptor` 全部压缩进 5 个方法中。建议按被测类拆出 `AiCredentialManagerTest` 与 `AiSettingsOperationsTest`，并令每个测试方法仅覆盖 1 个行为点。

12. **`AiHttpTransportOfflineMatrixTest`（4 处一对多）**
    - `offlineMatrix_protocolsTimesDatasets`（4×2 循环）、`nonRetryableAuthErrors_401And403DoNotRetry`（401/403 循环）、`errorParser_classifiesClientAndQuotaErrorsWithoutRetrying`（3 种错误循环）、`retryableErrors_429And5xxRetryUpToLimitAndRecover`（成功恢复与耗尽异常）。建议拆分为独立用例（尤其是重试恢复 vs 重试耗尽应分开断言）。

13. **`AiStreamDecoderTest`（2 处一对多）**
    - `sseParser_handlesBomCommentsMultilineAndFlush`（可视需要拆出 BOM、多行 data、`flush()`）与 `decoders_mapInStreamErrorPayloads`（建议按 4 个解码器分别编写流内错误测试）。

### 3.3 `@see`、`// region` 与稳定性核查结论

- **`@see <TestTarget>` 标注**：
  - `AiSettingsTest` 标注 `@see AiSettingsService` 但实际未测该类，遗漏了 `AiSettings` 与 `AiSettingsOperations`；`AiAuditTest` 漏标 `AiAuditSession` 与 `AiAuditOptions`；`LocalisationAiManagerTest` 漏标 `LocalisationAiUiSupport` 与 `LocalisationAiSummary`；`AiProviderRequestsAndModelsTest` 漏标 4 个 `*Provider`、5 个 `*ModelDialect`、`AiProviderSupport` 与 `AiModelDialectSupport`；`AiStreamDecoderTest` 漏标 4 个具体解码器实现；`LocalisationAiDatasetContextTest` 漏标 `HOI4_LOCALISATION` 与 `VIC3_LOCALISATION`。
- **`// region ... // endregion` 分组注释**：
  - 14 个测试类中仅 `LocalisationAiResultTest`、`LocalisationAiMatrixTest`、`AiHttpTransportOfflineMatrixTest`、`AiStreamDecoderTest` 规范使用了 `// region` 分组；`AiProviderRequestsAndModelsTest` 虽有分组但尾部 4 个方法错放在 `AiModelSelector Heuristics` 区域；其余 **9 个测试类（以及 `AiTestMatrixSupport`）完全缺失 `// region` 分组**（尤其是 826 行的 `LocalisationAiContextTest` 与 541 行的 `LocalisationAiManagerTest`）。
- **不必要继承 `BasePlatformTestCase`**：
  - `AiAuditTest` 中的 `auditManager_disabledReturnsNullAndDefaultFormatterUsesTaskAtUuid` 与 `fileAndConsoleAndCompositeSinks_writeArtifactsRedactSecretsAndIsolateFailures` 不使用 `myFixture` 或 `project`，可直接移出成为毫秒级纯单元测试，仅保留 `localisationExecute_writesFullAuditArtifactsAndCapturesHttpTelemetry` 在平台集成测试中。
  - `LocalisationAiManagerTest` 中的 `uiSupportFormatsProgressTextAndDetailsConsistently` 与 `summaryHasWarningsCoversCountMismatchAndWarningLists` 不依赖 `myFixture`，可剥离至纯单元测试。
  - `AiContextManagerTest` 仅通过 `BasicAiContextRequest` 传递 `project` 句柄以调用 `smartReadAction(request.project)`，未触及任何 PSI 或索引。
- **门控与假绿/静默跳过风险**：
  - 全包未发现类似 `if (findLoadedClass(...) != null) return` 的静默早退反模式；受限测试统一使用 `ChronicleAssume.includeAi()` 与 `Assume.assumeTrue(...)` 显式标记 *skipped*。
  - `LocalisationAiMatrixTest` 中 `KIMI`、`GLM`、`QWEN` 有 `validTranslation` 但缺少 `invalidApiKeyFailsWithAuthError`，且在线矩阵仅在开启环境变量时覆盖部分数据集组合。
  - `LocalisationAiOfflineMatrixTest` 内部循环导致单点异常会阻断同方法内后续组合执行，不利于快速定位具体协议或数据集缺陷。

---

## 四、测试数据现状盘点与改造建议

### 4.1 `src/test/testData/ai/` 现存文件结构与关联引用盘点

当前 `src/test/testData/ai/` 共包含 **23 个文件**（外加 `src/test/resources/ai/stream_traces/` 下 **4 个 `.jsonl` 轨迹文件**）：

| 目录 / 文件 | 文件数 | CWT 配置与脚本支撑 | 本地化夹具与条目特征 | 关联测试代码引用 |
|---|---|---|---|---|
| `wilderness_l_simp_chinese_stellaris.test.yml` | 1 | 无 `.config/`、无脚本定义、无对照语言文件 | 单文件 33 条 `l_simp_chinese`（无 `:0` 编号；含真实 `\n`、未声明外部概念引用） | 1. `AiTestMatrixSupport.kt`（L224-242、L248：`AiTestDatasets.STELLARIS_WILDERNESS`）<br>2. `LocalisationAiOfflineMatrixTest.kt`（随 `AiTestDatasets.all` 遍历）<br>3. `LocalisationAiContextTest.kt`（L62-80、L109、L115、L132-143、L176-177 内联沿用 `wilderness_l_simp_chinese.yml` 路径与 `origin_wilderness*` 键名） |
| `stellaris_localisation/` | 13 | `.config/stellaris/ai_test_types.cwt`（7 类定义）+ 8 个 `.txt`（变量、概念、特质、法令、建筑、岗位、飞升、事件） | `ai_fixture_l_english.yml` / `ai_fixture_l_simp_chinese.yml`（各 9 条）+ `ai_fixture_references_l_english.yml` / `l_simp_chinese.yml`（各 19 条） | `AiTestDatasets.STELLARIS_LOCALISATION`、`LocalisationAiDatasetContextTest`、`LocalisationAiContextTest`（L674）、`LocalisationAiMatrixTest`、`LocalisationAiOfflineMatrixTest` |
| `hoi4_localisation/` | 5 | `.config/hoi4/ai_test_hoi4.cwt`（`focus_tree`、`focus`、`event`）+ 2 个 `.txt`（国策、事件） | `old_world_l_english.yml` / `old_world_l_simp_chinese.yml`（各 11 条） | `AiTestDatasets.HOI4_LOCALISATION`、`LocalisationAiDatasetContextTest`、`LocalisationAiMatrixTest`、`LocalisationAiOfflineMatrixTest` |
| `vic3_localisation/` | 4 | `.config/vic3/ai_test_vic3.cwt`（`game_concept`、`concept`/`Concept` 链接）+ 1 个 `.txt`（概念） | `azeroth_l_english.yml` / `azeroth_l_simp_chinese.yml`（各 8 条） | `AiTestDatasets.VIC3_LOCALISATION`、`LocalisationAiDatasetContextTest`、`LocalisationAiContextTest`（L724）、`LocalisationAiMatrixTest`、`LocalisationAiOfflineMatrixTest` |
| `src/test/resources/ai/stream_traces/` | 4 | N/A | `openai_chat.jsonl`、`anthropic_messages.jsonl`、`google_gemini.jsonl`、`ollama_chat.jsonl` | `AiStreamDecoderTest` |

### 4.2 覆盖盲区与结构性问题排查

1. **`wilderness_l_simp_chinese_stellaris.test.yml` 的遗留孤立问题**：
   - 该文件平铺于 `src/test/testData/ai/` 根目录，缺少对应的 `.config/` 规则与脚本定义文件，无法验证真实引用解析或概念解析，也未被 `LocalisationAiMatrixTest` 采用，仅在 `LocalisationAiOfflineMatrixTest` 中被附带遍历。
   - 同时 `LocalisationAiContextTest` 的前两个用例仍保留 `wilderness_l_simp_chinese.yml` 与 `origin_wilderness*` 的内联文本残留，未与重构后的目录体系对齐。
2. **`stellaris_localisation/` 单文件结构过于扁平、缺少同文件多分组混排**：
   - 主目标文件 `ai_fixture_l_simp_chinese.yml` 仅包含 9 条，且按线性顺序逐条罗列，缺少**同一 `.yml` 文件内多分组交错混排**的真实结构。
   - 因此无法在基于数据集的集成测试中充分暴露以下场景：`LocalisationKeyNamespaceContextContributor` 在前 3 个以上前缀混杂时对单次出现前缀的过滤规则与 `MAX_PREFIX_HINTS = 5` 上限截断；`.` 分隔命名空间与 `_` 分隔命名空间同文件并存；`LocalisationNeighborContextContributor` 在空行/注释分隔的多分组边界滑动窗口及 `collectFromPsiFile` 回退；多批次连续分块时不同分组间的术语协同与记忆锚点滑动。
3. **三套多文件数据集均缺失第三语言对照目录**：
   - `stellaris_localisation/`、`hoi4_localisation/`、`vic3_localisation/` 均只有 `english` 与 `simp_chinese` 两个目录，而 `AiTestDatasets` 中均将 `targetLocaleId` 设为 `l_english`（`ParadoxLocaleManager.ID_FALLBACK`）。
   - 结果导致在 `LocalisationAiDatasetContextTest` 中，`LocalisationOtherLocaleContextContributor` 排除源语言（`l_simp_chinese`）与目标语言（`l_english`）后**无任何第三语言候选可命中**，仅能验证“不泄露目标语言”，无法通过真实数据集文件端到端验证“第三语言参考注入与 `preferPreferredLocaleForReferences` 策略”（目前该能力完全依靠 `LocalisationAiContextTest` 内联构建 4 个临时文件支撑）。
4. **跨数据集语法特征与规则定义对齐盲区**：
   - `AiTestDatasets.HOI4_LOCALISATION.expectedRichTextFeatures` 仅声明了 `PARAMETER` 与 `COMMAND`，但 `old_world_l_simp_chinese.yml` 第 8 行 `old_world.1.d` 实际包含 `£command_power£`（`ICON` 特征）；因 `sampleLimit = 4` 仅截取前 4 条未触及第 7 条，同时 `LocalisationAiDatasetContextTest.hoi4Dataset_*` 仅断言 `parameter` 和 `command` 存在，导致 `HOI4_LOCALISATION` 描述符与真实语料特征不同步。
   - `stellaris_localisation/` 主文件缺少“无需翻译的纯占位符/纯引用条目”、“含内部 `\"` 与 `\n` 的边界条目”、“同文件内前后定义交叉引用”、“多选项事件与多后缀同族条目”的完整混排样本（大部分定义本地化被剥离到了 `ai_fixture_references_*.yml` 中）。
   - `vic3_localisation/` 主文件仅 8 条，覆盖深度有限，缺少多批次分块、空参考/多跳参数及多分组对比样本。

### 4.3 后续清理与重构改造建议（含同文件多分组混排条目分布方案）

1. **清理 `wilderness_l_simp_chinese_stellaris.test.yml` 及关联旧测试**：
   - 删除 `src/test/testData/ai/wilderness_l_simp_chinese_stellaris.test.yml`。
   - 从 `AiTestMatrixSupport.kt` 中移除 `AiTestDatasets.STELLARIS_WILDERNESS` 及其在 `AiTestDatasets.all` 中的注册项。
   - 重构 `LocalisationAiContextTest` 中 `collect_metadataNamespacesNeighborsAndMemory` 与 `collect_otherLocaleReferencesFromSearch`（原 L61-178），去除对 `wilderness_l_simp_chinese.yml` 及 `origin_wilderness*` 键名的内联依赖，改用与通用中立命名一致的内联条目或直接复用重构后的 `stellaris_localisation/` 夹具。
2. **重构 `stellaris_localisation/` 主目标文件为“同文件内多分组混排”结构**：
   - 建议将 `ai_fixture_l_simp_chinese.yml` 与 `ai_fixture_l_english.yml` 从当前 9 条扩充至 **24~30 条**，在**同一文件内**通过 `# === Group ... ===` 注释与空行划分 4 个功能明确且存在跨组穿插的条目分组（同时补齐对应 `.txt` 脚本定义与 `ai_test_types.cwt` 类型）：
     - **分组一：连续前缀聚合与邻近窗口组（6~7 条）**：集中安排同一前缀的多种后缀变体（例如 `*_name`、`*_desc`、`*_tt`、`*_effects`、`*_warning`、`*_plural`），且刻意保留首尾锚点条目，用于验证 `KeyNamespace` 计数排序、后缀提示与 `Neighbor` 同族连续窗口。
     - **分组二：点分命名空间与级联解析组（6~7 条）**：包含多个点分键（如 `ai_chronicle.1.title`、`ai_chronicle.1.desc`、`ai_chronicle.1.a`、`ai_chronicle.2.title`、`ai_chronicle.2.desc`），覆盖多跳参数（`$ai_param_hop1|G$`）、封装变量（`$@ai_archive_cap$`）、命令作用域（`[Root.GetName]`）、概念别名（`['alias_...']`）与覆盖提示（`['concept_...']`），验证 `.` 前缀抽取与多跳深度控制。
     - **分组三：多类型混排与异构前缀组（6~8 条）**：在同一分组内交错放置 `trait_*`、`edict_*`、`building_*`、`job_*`、`ap_*` 及若干**仅出现 1 次的孤立前缀键**（刻意使同文件内唯一前缀总数超过 3 个），验证 `KeyNamespace` 单次前缀过滤规则、混排顺序稳定性以及不同类型定义的跨文件关联。
     - **分组四：长文本、转义边界与无译文锚点组（4~6 条）**：混合放置超长多句条目（用于稳定触发 `chunkMaxChars` / `chunkMaxEstimatedTokens` 单条独立成块）、包含 `\"` 与 `\n` 转义序列条目、纯占位符/纯图标条目（如仅由 `$VAR$` 与 `£icon£` 构成）以及跨批次记忆锚点样本。
3. **补充第三语言目录与修正元数据描述符**：
   - 为 `stellaris_localisation/` 补充第三语言参考文件（例如 `localisation/japanese/ai_fixture_l_japanese.yml` 或 `localisation/french/ai_fixture_l_french.yml`），覆盖分组一与分组二中的部分核心键（而非全部），使 `LocalisationAiDatasetContextTest` 能够端到端验证“严格排除 `l_english` 目标语言并命中第三语言参考”。
   - 核对 `AiTestDatasets.HOI4_LOCALISATION.expectedRichTextFeatures` 与 `old_world_l_simp_chinese.yml` 实际内容（`old_world.1.d` 含 `£command_power£`），补充对应特征或调整抽样范围，确保数据集描述符与断言完全对齐。

---

## 五、优先级评估与补测重构行动清单

### 5.1 高优先级（核心纯离线逻辑盲区与高风险边界）

1. **补齐 `provider/dialects/` 与 `AiModelDialectSupport`、`AiProviderSupport` 纯单元测试**
   - 对象：`OpenAiModelDialect`、`QwenModelDialect`、`DeepSeekModelDialect`（尤其是 `openrouter.ai` 路由分支）、`ClaudeModelDialect`（3.7/4.x 非 adaptive）、`GeminiModelDialect`、`AiModelDialectSupport`、`AiProviderSupport`（大小写无关 header 合并与 `deepMerge`）。
   - 收益：保护多厂商思考参数与多方言安全降级逻辑，全部可纯离线毫秒级运行。
2. **补齐 `AiSettingsOperations` 与 `AiCredentialManager` 离线故障及凭据优先链测试**
   - 对象：`AiSettingsOperations.fetchModels`（URL 校验、异常脱敏）、`AiSettingsOperations.testConnection`（空 URL、缺密钥、Ollama 免密钥、空模型列表、`AiStreamChunk.Error`、`Finish(ERROR)`、空流关闭、`ThinkingDelta` 短路）；`AiCredentialManager.resolveEffectiveApiKey` / `resolveDraftApiKey`（`preferEnvApiKey = false` 与 `PasswordSafe` 回退）。
   - 收益：直接防范设置页测试连接与模型拉取的空响应/静默假成功/密钥泄露缺陷。
3. **补齐 `AiTokenEstimator`、`AiErrorParser` 与 4 个 `*StreamDecoder` 边缘纯单测**
   - 对象：`AiTokenEstimator`（混合字符与增量取整）、`AiErrorParser`（`429`+quota 转 `QuotaExceeded`、`408`/`413`/`404`/`422`、非 JSON 回退、全敏感 header/查询参数脱敏）、4 个解码器对 `LENGTH`/`CONTENT_FILTER`/`UNKNOWN` 及 `onClosed()` 非正常断流的补发与空流幂等性。
4. **补齐 `AiHttpTransport` 与 `LocalisationAiManager` 异常/中断分支测试**
   - 对象：`AiHttpTransport` 在 `emitted == true` 后断流禁止重试、网络超时包装为 `AiError.Transport`、`onTelemetry` 与 `readLimitedText` 64KB 截断；`LocalisationAiManager` 的空输入、`failOnKeyMismatch = false` 跳过告警、缺条数 `PARTIAL_SUCCESS` 及失败审计 `FAILED` 状态落盘。

### 5.2 中优先级（平台上下文盲区、审计完整性与数据集重构）

5. **执行第 4.3 节测试数据集清理与 `stellaris_localisation/` 多分组混排重构**
   - 清理 `wilderness_l_simp_chinese_stellaris.test.yml`、`AiTestDatasets.STELLARIS_WILDERNESS` 与 `LocalisationAiContextTest` 中的旧名残留；扩充 `stellaris_localisation/` 同文件多分组混排条目与第三语言参考目录；对齐 `HOI4_LOCALISATION` 特征声明。
6. **补齐本地化上下文与富文本校验器的剩余分支测试**
   - `LocalisationRichTextValidator`：拆分正例与 6 类定界符独立校验、验证 `sourceText == resultText` 短路与转义 `\$` 排除。
   - `LocalisationConceptResolutionContextContributor`：补充 `tooltip_override` 指向另一个定义、`[scope.Concept(...)]` 动态作用域节点、`maxResolvedReferences` 截断。
   - `LocalisationNeighborContextContributor`：`collectFromPsiFile` 回退分支与超长截断；`LocalisationKeyNamespaceContextContributor`：`.` 前缀与超 3 前缀过滤；`LocalisationParameterResolutionContextContributor`：`isSpecialLocalisation` 与重复引用去重。
7. **补齐 `AiContextManager` 预算截断与 `audit/` 多分块/幂等/取消传播测试**
   - `AiContextManager.clipToBudget()`（`accepted.isEmpty()` 时单条超大内容折半截断保留）、`maxChars <= 0` 边界与 `collectInReadAction`。
   - `AiAuditSession.finish()` 幂等性、多分块贡献者统计累加、`CompositeAiAuditSink`/`FileAiAuditSink` 的 `CancellationException` 重抛校验。

### 5.3 低优先级（既有测试结构规范化重构）

8. **拆分第 3.2 节“一对多” `@Test` 方法并补充 `@see` 与 `// region`**
   - 优先拆解 `AiProviderRequestsAndModelsTest.buildChatRequest_appliesConservativeThinkingAcrossProtocols`、`AiAuditTest`、`AiSettingsTest`、`LocalisationAiPromptManagerTest`、`LocalisationAiResultTest.richTextValidator_detectsMissingDelimiters`、`LocalisationAiContextTest` 与 `LocalisationAiOfflineMatrixTest`。
   - 为全模块 14 个测试类补全精确 `@see` 标注与 `// region ... // endregion` 分组，并修复 `AiProviderRequestsAndModelsTest` 区域错位与 `AiSettingsTest` `@see` 偏差。
   - 将 `AiAuditTest` 前 2 个不依赖 `myFixture` 的测试方法与 `LocalisationAiManagerTest` 中纯 UI 文案/Summary 测试方法剥离为纯 JUnit4 单元测试，降低不必要 `BasePlatformTestCase` 启动开销。
9. **补充低风险边缘分支与线上矩阵对齐**
   - `AiSettings` 禁用/缺失否定路径、`AiProviderPresets`/`AiProviderPresetRegistry` 忽略大小写与 `forProtocol`、`LocalisationAiManager`/`LocalisationAiRequest` 参数校验。
   - 为 `LocalisationAiMatrixTest` 补全 `KIMI`/`GLM`/`QWEN` 的非法 Key 鉴权失败在线探针（同样受 `ChronicleAssume.includeAi()` 门控）。
   - 不建议投入高 UI 测试成本的组件保持现状：`AiSettingsConfigurable`（除已有持久化回归外）、`AiSettingsDialogs`（可仅测 3 个纯静态字符串辅助）、`actions/` 3 个动作与 `intentions/` 6 个意向（核心逻辑已由 `LocalisationAiManager` 与 `LocalisationAiUiSupport.resolveRuntime` 承接）。

---

## 六、数据来源与方法说明

- **生产代码盘点**：基于 `src/main/kotlin/icu/windea/pls/ai/` 全量 99 个 `.kt` 源文件的逐一阅读，并与 `src/main/resources/META-INF/chronicle-ai.xml`（1 个设置页扩展点、6 个意向动作、3 个操纵动作）及 `src/main/resources/prompts/localisation/`（11 个提示词资源文件）逐条核对。
- **测试代码盘点**：基于 `src/test/kotlin/icu/windea/pls/ai/` 全量 15 个 `.kt` 文件（94 个 `@Test` 方法）的逐类逐方法审计，并借助 IDE 语义索引检索 `src/test/**` 确认无跨包直接引用 `icu.windea.pls.ai` 的其他测试类。
- **测试数据盘点**：基于 `src/test/testData/ai/` 全量 23 个夹具文件及 `src/test/resources/ai/stream_traces/` 4 个 `.jsonl` 轨迹文件的逐一阅读与引用回溯。
- **调研限制**：本次调研严格限定为只读分析，未执行 Gradle 测试任务与代码修改；所有覆盖状态、缺口与规范结论均源自对源码分支、测试断言与夹具内容的直接比对。
