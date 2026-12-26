# 参考项目 opencode 的 AI 架构评估（3.1.0 快照）

> - 版本：`v3.1.0`
> - 日期：`2026-11-29`
> - 状态：`调研快照`
> - 参考对象：`anomalyco/opencode`（只读快照，提交 `1564bd56`）
> - 调研范围：`anomalyco/opencode` 中与 AI 提供商、模型元数据、协议/路由/传输、流式事件、重试与错误、提示词组织、上下文压缩、命名分层与测试相关的源码，面向 Paradox Chronicle `Spike 1（icu.windea.pls.ai 模块轻量化瘦身）` 做议题化取舍评估。

## 摘要

- `anomalyco/opencode` 的 AI 能力并不集中在单一 `packages/opencode/src` 下；提供商与协议位于 `packages/ai`，可序列化契约位于 `packages/schema`，会话编排、模型解析、压缩与提示词组装位于 `packages/core`。这与 `report-ai-module-v3.1.0.md` 中预设的“`packages/opencode/src/...` 单体路径”不同，调研以实际布局为准。
- 提供商、协议与预设是三层解耦：`Provider` 描述“谁”（`id`、`package`、可用性），`Route` 描述“用哪种协议 + 哪个端点 + 哪种鉴权/分帧”，`protocol` 负责请求体降级与响应帧解析。`anomalyco/opencode` 复用一个 OpenAI Chat 协议给任意 OpenAI 兼容端点，提供商入口只做参数接线。
- 模型元数据来自 `models.dev` 目录，含 `env`、`baseURL`、`sdk.aisdk/opencodeai`、`compatibility（reasoning_field、max_tokens_field、media_input）` 等键，经 `packages/core/src/models-dev.ts` 归一化为 `Provider.Info` 与 `Model.Info`；环境变量名随目录条目下发，再注册为集成鉴权方法。
- 请求组装以“先归一化为 `LLMRequest`，再逐协议降级”的方式完成；流式事件统一为请求无关的 `LLMEvent` 标签联合（text/reasoning/tool/usage/finish），并以 `ResponseFold` 支持“失败前已到达的部分输出”。
- 重试与错误是分离的两层：`packages/ai` 负责把厂商响应分类为稳定错误类型并给出 `isRetryable`、`retryAfterMs`、`retryHint`；`packages/core/src/model-retry.ts` 负责退避调度、不可达网络单独预算、一次性调用的保守重试。
- 提示词采用“静态 `.txt` 资源 + 少量 TypeScript 条件拼接 + 结构化指令源”的组合，而不是自研模板引擎；指令源以 `key`、`codec`、`read`、`render.initial/changed/removed` 表达增量，服务于提示词缓存前缀稳定。
- 截断与上下文控制的分层清晰：工具输出用“行数 + 字节”双阈值并按字形安全切断，超限内容落盘保留；上下文压缩用“测量值 + 估算值”、溢出触发、分级精简（整段 → 裁剪工具输出 → 去工具输出 → 仅用户 → 省略）与收缩阶梯，而不是单一 token 阈值。
- 命名刻意避免泛化 `Service`：领域对象使用 `Provider`、`Model`、`ModelResolver`、`ModelRetry`、`Route`、`Protocol`、`Endpoint`、`Framing`、`Transport`、`RequestExecutor`、`SessionCompaction`、`SessionModelRequest`，Effect 服务标签带域前缀。
- 测试以“录制回放的 HTTP cassette + 纯路由映射断言 + 纯函数单测”为主，真实密钥仅在重录制时需要；这与 Paradox Chronicle 现有“离线模板单测 + assume 门控真实端点”的方向一致，但把离线层扩展到了请求与流式解析。
- 对 Spike 1 的结论：值得借鉴思路的是协议/预设分层、统一流式事件、错误分类与可重试判定、双阈值截断、结构化指令源、领域化命名与 cassette 测试；不应引入的是多包 monorepo、Effect/Schema 运行时、上百个提供商包、图像/视频/语音/决策/嵌入等多模态子系统、后台预计算压缩、WebSocket/TLS/压缩等通用编码代理的重型复杂度。

## 调研方法与来源

本次调研仅对 `anomalyco/opencode` 做只读阅读，不修改参考仓库，也不在其内运行构建或测试。事实锚点以提交 `1564bd56` 的源码路径与符号为准，行号为该快照下的静态行号。

- 契约层：`packages/schema/src/provider.ts`、`packages/schema/src/model.ts`、`packages/schema/src/models-dev.ts`、`packages/schema/src/config/provider.ts`。
- AI 层：`packages/ai/src/providers/**`、`packages/ai/src/protocols/**`、`packages/ai/src/route/**`、`packages/ai/src/schema/events.ts`、`packages/ai/src/schema/errors.ts`、`packages/ai/src/provider-error.ts`、`packages/ai/src/llm.ts`。
- 核心层：`packages/core/src/provider.ts`、`packages/core/src/model.ts`、`packages/core/src/models-dev.ts`、`packages/core/src/model-resolver.ts`、`packages/core/src/model-retry.ts`、`packages/core/src/session/**`、`packages/core/src/instructions/**`、`packages/core/src/tool-output.ts`、`packages/core/src/util/token.ts`。
- 测试：`packages/ai/test/**`、`packages/ai/test/fixtures/recordings/**`、`packages/core/test/**`。
- 仓库约定：根 `AGENTS.md`、`packages/ai/AGENTS.md`、`packages/schema/AGENTS.md`、`packages/core/AGENTS.md`。

需要说明，`packages/ai/AGENTS.md` 明确要求“AI 包与 Session 无关”，鉴权、权限、插件与编排属于 Core；`packages/schema/AGENTS.md` 明确依赖方向为 `schema ← protocol ← server`，并要求保持浏览器安全契约。这些约定本身即是可借鉴的边界划分材料。

## 1. 仓库分层与命名风格

### 1.1 包分层

- `packages/schema`：浏览器安全的线上/存储契约，定义 `Provider`、`Model`、`ModelsDev`、`Config.Provider` 等 `Schema` 值，不含运行时副作用。
- `packages/ai`：提供商包、协议、路由、传输与流式事件。按 `packages/ai/AGENTS.md`，它“Independent of Session”，`ai.stream`/`ai.generate` 只跑一次模型调用。
- `packages/core`：会话编排、模型解析、上下文、压缩、指令、工具与插件；它把 `schema` 与 `ai` 组合为领域门面。
- 其上是 `packages/protocol`、`packages/server`、`packages/client`、`packages/sdk` 等，与 `Spike 1` 关系较弱。

`packages/core/src/provider.ts:1-20` 与 `packages/core/src/model.ts:1-12` 展示了“领域门面 re-export 规范值”的写法：门面可以补充运行时，但必须复用同一个 `Schema` 身份。

### 1.2 命名

`anomalyco/opencode` 把“职责”写进类型名，而不是把所有类都叫 `Service`：

| 概念 | 符号/文件 | 说明 |
| --- | --- | --- |
| 提供商定义 | `Provider`（`packages/core/src/provider.ts:342`） | 以 `@opencode/Provider` 为标签的 Effect 服务 |
| 模型目录 | `Model`（`packages/core/src/model.ts:87`） | 以 `@opencode/Model` 为标签 |
| 模型解析 | `ModelResolver`（`packages/core/src/model-resolver.ts:163`） | 把目录身份解析为可执行模型 |
| 重试策略 | `ModelRetry`（`packages/core/src/model-retry.ts:1`） | 只管退避与可重试判定 |
| 路由 | `Route.make`（`packages/ai/src/route/client.ts:693`） | 组合协议、端点、分帧、鉴权 |
| 协议 | `OpenAIChat.protocol`（`packages/ai/src/protocols/openai-chat.ts:1392`） | 请求降级与响应帧解析 |
| 端点 | `Endpoint.path`（`packages/ai/src/route/endpoint.ts`） | 路径与 `baseURL` 组合 |
| 分帧 | `Framing.sse`、`Framing.sseWithDone`（`packages/ai/src/route/framing.ts`、`openai-chat.ts:1422`） | SSE 与 `[DONE]` 处理 |
| 传输 | `httpJson`、`sseJson`（`packages/ai/src/route/transport/http.ts:67,100`） | HTTP JSON 与 SSE 传输 |
| HTTP 执行 | `RequestExecutor`（`packages/ai/src/route/executor.ts`） | 统一超时、TLS、中间件、错误分类 |
| 压缩 | `SessionCompaction`（`packages/core/src/session/compaction.ts`） | 会话级上下文压缩 |
| 请求组装 | `SessionModelRequest`（`packages/core/src/session/model-request.ts`） | 输出限额与请求准备 |

对比 `report-ai-module-v3.1.0.md` 中指出的 `services/`、`manipulation/`、`providers/` 三类 `Service` 语义混用，这种命名能让读者直接判断“这是解析器、策略、传输，还是平台服务”。**可借鉴点**是：插件内即使不引入依赖注入框架，也可用 `ProviderResolver`、`ChatRoute`、`ChatTransport`、`ChatErrorClassifier` 之类的职责名替代空泛的 `*Service`。

## 2. 提供商、模型、协议与预设解耦

### 2.1 四层模型

`anomalyco/opencode` 把一个可用的聊天端点拆成四层：

1. `Provider.Info`：`id`、`canonical`、`integrationID`、`name`、`activation`、`package`、`compatibility`，以及 `settings`、`headers`、`body` 三个覆盖层（`packages/schema/src/provider.ts:119-136`）。
2. `Provider.Settings`：命名设置只包含平台自己读取的 `timeout`、`headerTimeout`、`chunkTimeout`、`compaction`、`cache`、`transport`、`encoding`、`tls`，其余键通过 `StructWithRest` 原样作为“提供商选项”透传（`packages/schema/src/provider.ts:91-104`）。
3. 提供商包：例如 `DeepSeek`（`packages/ai/src/providers/deepseek.ts:25-47`）用 `Route.make` 组合 `OpenAIChat.protocol`、`/chat/completions`、`DEEPSEEK_API_KEY` 与 `{ maxTokensField: "max_tokens" }`。
4. 协议：`OpenAIChat.protocol` 负责把统一 `LLMRequest` 降级为 OpenAI Chat 请求体，并把 SSE 帧还原为统一事件。

`packages/core/src/provider.ts:228-239` 用 `nativeSettings` 与 `modelSettings` 明确切分“平台读取的设置”和“模型继承的设置”，避免提供商专属键与模型覆盖层混淆。这比 Paradox Chronicle 当前三个提供商各自复制 `Options`、`Properties`、`AtomicProperties` 的做法更收敛。

### 2.2 提供商与协议复用

- `packages/ai/src/protocols/openai-compatible-chat.ts:14-20` 直接复用 `OpenAIChat.protocol`，只覆盖 `route id` 为 `openai-compatible-chat`，说明“协议”与“厂商”可以分离。
- `packages/ai/src/providers/openai-compatible.ts:19-82` 是通用 OpenAI 兼容入口：要求 `baseURL`，允许 `provider` 覆盖显示/元数据键，并把同一协议接到 chat、embedding、image、decision 等多个能力入口。
- `packages/ai/src/providers/settings.ts:12-29` 的 `toConfig` 把扁平的 `Settings` 拆成 `apiKey`、`baseURL`、`headers`、`http.body` 与其余 `providerOptions`，从而让“连接参数”和“协议扩展参数”分离。
- `packages/ai/src/providers/settings.ts:37-54` 的 `bearerRouteDefaults` 统一处理 `baseURL` 回退与 `Authorization: Bearer`，避免每个提供商各写一套。

对 Paradox Chronicle 的启发是：应把“协议类型（OpenAI Chat、Anthropic Messages、Ollama NDJSON）”与“预设/厂商（DeepSeek、OpenAI、Ollama、自定义）”拆成两个维度，而不是继续用 `OPEN_AI`、`ANTHROPIC`、`LOCAL` 把二者绑定。当前 `report-ai-module-v3.1.0.md:183-185` 已指出固定枚举的局限，这里给出了可参考的拆分方式。

### 2.3 模型目录与兼容元数据

`packages/core/src/models-dev.ts` 是模型元数据的归一化中心：

- `SourceProvider` 含 `env` 数组（`packages/core/src/models-dev.ts:134-139`），每个模型含 `type`、`modalities`、`capabilities`、`limit`、`cost`、`api`、`recommended_api`（`packages/core/src/models-dev.ts:102-132`）。
- `SourceApi` 含 `base_url`、`sdk.aisdk`、`sdk.opencodeai`、`compatibility.reasoning_field/max_tokens_field/media_input`、能力开关（`packages/core/src/models-dev.ts:71-92`）。
- `route()` 依据模型类型与可用入口选择协议与包；`BUILDS_OWN_URL` 标记自行拼接 URL 的包（`packages/core/src/models-dev.ts:202-218`）。
- `modelInfo()` 把目录的 `baseURL`、`provider`、请求级 `settings/body/headers` 落到模型（`packages/core/src/models-dev.ts:615-673`）。
- 目录默认来自 `https://models.opencode.ai`，并有 `snapshot.txt` 内置快照与 KV 缓存（`packages/core/src/models-dev.ts:706-730`、`:743-907`）。

这套机制的根本前提是“远程目录 + 大量厂商”，对 Paradox Chronicle 属于过度设计。**可借鉴点**仅是字段设计：把 `reasoning_field`、`max_tokens_field`、`media_input` 这类“协议方言差异”做成小枚举/布尔，而不是为每个厂商写一套模型类。**不适用边界**是远程目录、多 MB 快照、ETag 与后台刷新。

### 2.4 环境变量契约

`anomalyco/opencode` 的密钥优先级是“显式设置 → 环境变量（可多候选）→ 无鉴权”：

- `packages/ai/src/route/auth-options.ts:42-60`：若传入 `auth` 覆盖则直接用；若 `apiKey: false` 则 `Auth.none`；否则按 `apiKey` 与一组环境变量名构造 `Credential`，多个名字用 `orElse` 串联。
- `packages/ai/src/route/auth.ts:92-99` 用 `Config.Redacted(name)` 读取环境变量，空值视为缺失。
- 各提供商声明自己的变量：`OPENAI_API_KEY`（`packages/ai/src/providers/openai.ts:86`）、`ANTHROPIC_API_KEY`（`packages/ai/src/providers/anthropic.ts:32`）、`DEEPSEEK_API_KEY`（`packages/ai/src/providers/deepseek.ts:37`）。
- 目录条目的 `env` 会被注册为集成鉴权方法（`packages/core/src/plugin/models-dev.ts:44-62`），因此环境变量名是“数据”而不是“硬编码分支”。

对 Paradox Chronicle 的可借鉴点是：每个预设应自带“环境变量名列表 + 是否必需 + 是否允许无鉴权”，并让用户可在设置中覆盖变量名；这比当前 `fromEnv` 加单一变量名的做法更完整，但仍可用很小的实现完成。

## 3. 请求组装、流式响应、重试取消与错误映射

### 3.1 请求组装

`packages/ai/src/llm.ts:319-342` 的 `request()` 是归一化入口：要求 `prompt` 与 `messages` 恰好给一个；把 `system` 归一为 `SystemPart`；把工具归一为 `ToolEntry`；合并生成参数、`providerOptions`、`headers`、`timeout`、`http`、`cache` 等。

`packages/ai/src/route/client.ts:545-560` 的 `prepareRequest()` 在编译前做平台级整理：解析请求选项、清理代理对（surrogate）字符、去重工具、投影工具 schema、应用缓存策略与 effort 更新、合并路由级 headers。

`packages/ai/src/route/client.ts:570-597` 的 `compile()` 再执行 `route.body.from()` 与 `route.prepareTransport()`，形成“请求 → 请求体 → 传输预备”的三段式。

协议内的参数细节集中在 `packages/ai/src/protocols/openai-chat.ts`：

- `fromRequest()`（`:873-922`）决定 `stream_options.include_usage`、`max_tokens` 与 `max_completion_tokens` 的选择、`tool_choice`、`parallel_tool_calls` 等。
- `lowerOptions()`（`:849-871`）把 `reasoningEffort` 落到 `reasoning_effort`。
- `detectMaxTokensField()`（`:773-804`）按提供商名与 `baseURL` 推断字段名，也可被 `compatibility.maxTokensField` 覆盖。
- reasoning 字段有多种方言：`reasoning_content`、`reasoning`、`reasoning_text`、`reasoning_details`、`reasoning_opaque`（`:114-152`、`:487-600`），并在回放时按配置字段选择。

对 Paradox Chronicle 的启发是：请求组装应先归一化为插件自有请求对象，再由“协议适配器”决定字段名与方言；`reasoning/thinking` 不应泄漏到业务服务，而应作为统一事件或统一请求字段暴露。

### 3.2 流式事件抽象

`packages/ai/src/schema/events.ts:152-405` 定义了请求无关的 `LLMEvent` 标签联合：

- `step-start`、`step-finish`、`finish`；
- `text-start`、`text-delta`、`text-end`；
- `reasoning-start`、`reasoning-delta`、`reasoning-end`；
- `tool-input-start`、`tool-input-delta`、`tool-input-end`、`tool-input-error`、`tool-call`、`tool-result`；
- `media`、`raw`、`compaction`。

`packages/ai/src/schema/events.ts:64-95` 的 `Usage` 同时提供“包含式总量”和“互不重叠分解”，并说明每个协议映射器负责补齐缺失一侧；`visibleOutputTokens` 只在此处做一次减法并夹紧到零。`ResponseFold`（`:699-744`）负责把事件折叠为 `LLMResponse`，并在失败时通过 `partial` 返回“已到达但未完成”的输出。

这比 Paradox Chronicle 当前 `ChatFlowReply` 的九种事件更进一步：事件是协议中立的，且明确区分“部分输出”和“完成输出”。**可借鉴点**是：即使只做翻译/润色，也应有 `TextDelta`、`ReasoningDelta`、`Finish(reason, usage)`、`Error` 这几类稳定事件，并保留“失败前已到达文本”的能力。

### 3.3 重试与取消

重试策略在 `packages/core/src/model-retry.ts`：

- 通用调度：从 2 秒指数增长、每段封顶 10 秒、抖动、最多 10 次，失败总等待约 84 秒（`:22-36`）。
- 提供商请求的 `retry-after` 被夹紧到 15 分钟（`:11-20`）。
- 不可达网络（`ENOTFOUND`、`EAI_AGAIN`、`ENETUNREACH`、`EHOSTUNREACH`、`ENETDOWN`）单独预算，2 秒起、每段封顶 30 秒、最长 1 小时（`:38-61`）。
- 超时重试最多 3 次（`:63-65`、`:82-87`）。
- `retry()` 用于可整体重放的缓冲调用；`retryOneShot()` 只在“提供商明显没跑”时重试（限流、503/529、未送达）（`:91-132`）。

取消方面，Promise 入口把 `AbortSignal` 转为 Effect 失败原因，并用 `Effect.raceFirst` 或 `Stream.interruptWhen` 中断（`packages/ai/src/index.ts:89-100`、`:108`、`:117`）；Core 的 AI SDK 适配用 `AbortSignal.any` 合并外部信号、头超时、块超时与总超时（`packages/core/src/aisdk.ts:141-155`）。默认头超时 300 秒、块超时 900 秒，并明确提到 DeepSeek 要求至少 15 分钟不产出（`packages/core/src/provider.ts:244-265`）。

对 Paradox Chronicle 的启发是：Kotlin 协程取消天然对应 `AbortSignal`，但需要区分“取消”与“超时”，并把“提供商建议的重试等待”夹紧；批量本地化还应考虑“单条重试”与“整批重试”的计费差异。

### 3.4 错误分类

`packages/ai/src/provider-error.ts:220-293` 的 `classifyProviderFailure()` 把厂商错误归为稳定类型：

- `InvalidRequest`（含 `context-overflow`、`payload-too-large` 子类）；
- `ContentPolicy`、`QuotaExceeded`、`Authentication`、`RateLimit`、`ProviderInternal`、`UnknownProvider`。

判定综合状态码、错误码集合、错误文本与原始响应体；`isContextOverflow()`（`:74-76`）用一组正则识别各厂商的“上下文过长”措辞，并有排除项避免把限流误判为溢出。

`packages/ai/src/schema/errors.ts:156-243` 的 `AIError` 提供 `status`、`code`、`retryAfterMs`、`retryHint`（`x-should-retry`）、`isRetryable`；`TransportError`（`:107-120`）额外记录 `transport`、`operation`、`delivery`（未发送/被拒/不确定/已接受）、`recovery`。这比 Paradox Chronicle 当前“依赖异常消息字符串解析 OpenAI/Anthropic 错误体”更稳：分类与展示分离，未知错误默认按可重试处理，而确定性拒绝依据状态码或错误码。

**可借鉴点**是：定义插件自有的 `ChatError` 密封类，至少覆盖鉴权、限流、配额、内容策略、请求非法（含上下文溢出）、提供商内部、传输、未知；并让解析器只做“错误体 → 统一错误”，UI 再做文案。**不适用边界**是 `delivery`/`recovery` 这类为 WebSocket 与可恢复流设计的字段。

## 4. 提示词组织与组装方式

### 4.1 静态资源 + 少量代码拼接

`anomalyco/opencode` 没有自研模板引擎。它把静态文本放在资源里，再用少量 TypeScript 做条件替换：

- `packages/core/src/session/system-prompt.ts:1-28` 导入 `system.txt`，`render()` 根据工具列表把若干条工具使用规范拼进 `${OPENCODE_TOOL_GUIDANCE}` 占位。
- `packages/core/src/session/runner/prompt/system.txt` 是 16 行的基础系统提示，包含“优先并行独立工具调用”等通用约束。
- 面向具体模型的提示放在 `packages/core/src/plugin/system-prompt/*.txt`（`anthropic.txt`、`gpt.txt`、`gpt-6.2.txt`、`meta.txt`、`trinity.txt` 等）。
- 工具说明也是 `.txt` 资源，例如 `packages/core/src/tool/patch.txt`、`patch-grammar.txt`、`todowrite.txt`。

这与 Paradox Chronicle 当前“455 行模板引擎 + 8 个 Markdown”形成鲜明对比。`report-ai-module-v3.1.0.md:265-288` 已列出模板引擎的利弊；`anomalyco/opencode` 的选择是：静态文本保留外部可编辑性，条件逻辑用代码表达，不引入通用指令语言。

### 4.2 结构化指令源与增量渲染

更值得参考的是 `packages/core/src/instructions/index.ts` 的指令源模型：

- 每个 `Source` 有 `key`、`read`，以及 `initial`、`changed`、`removed` 三个渲染函数（`:34-54`）。
- `make()` 把带类型的定义闭合为统一 `Source`，用 `codec` 编解码（`:88-124`）。
- `combine()` 按顺序拼接并拒绝重复 `key`（`:126-134`）。
- `diff()`、`renderInitial()`、`renderUpdate()` 支持“首次全量、后续增量”的渲染（`:144-203`）。
- `listUpdate()` 支持“替换/新增/变更/删除”的列表增量（`:244-268`）。

`packages/core/src/session/context.ts:210-231` 进一步按“从最共享到最局部”的顺序组合指令源（用户级目录与指南 → 项目指令 → 日期/环境 → agent 指令），目的正是让提示词前缀稳定、复用提示词缓存。

对 Paradox Chronicle 的启发是：翻译/润色提示词可以保留 `.md` 资源，但把 `@if`/`@include` 收敛为代码里的“片段选择”，并把“游戏类型、目标语言、语法能力、术语表”等上下文做成带 `key` 的片段源；若未来需要多轮分块，增量渲染比每块重建整段提示更利于缓存与一致性。

### 4.3 对 455 行模板引擎的取舍

结合 `report-ai-module-v3.1.0.md:271-291`，`anomalyco/opencode` 的做法支持“缩小引擎、保留资源”的中间路线：

- 保留 Markdown/文本资源，继续支持中英文两套文件。
- 删除未使用的 `@elseif`/`@else` 与嵌套分支，仅保留 `@include`、`@if` 与占位符，或直接改为代码片段拼接。
- 若需要“变更时只发送差异”，再引入 `key` 与 `initial/changed/removed` 的轻量概念，而不必一次性实现完整模板语言。

## 5. 截断、上下文压缩与输出控制

### 5.1 工具输出的双阈值截断

`packages/core/src/tool-output.ts:13-16` 定义 `MAX_LINES = 2_000`、`MAX_BYTES = 50 * 1024`。`truncate()`（`:83-152`）的行为是：

- 先按行数与 UTF-8 字节数判断是否超限；
- 取“行上限位置”和“字节上限位置”的较小者，一次性切断；
- 把完整输出写入带保留期的文件，并在预览末尾加 `[showing lines 1-x of N; full output saved to ...]` 标记；
- 用 `byteBoundary()`（`:228-241`）确保不切断代理对、组合字符或 emoji，必要时回退到字形簇起点。

这正是“条目数 vs 字符/字节双阈值”的成熟实现。Paradox Chronicle 当前只按条目数分块（`report-ai-module-v3.1.0.md:297-306`），可借鉴“行/字节双阈值 + 落盘保留 + 字形安全切断”，但应改为按“本地化条目 + 字符/token 双阈值”，因为本地化文本通常没有稳定的行结构。

### 5.2 估算与压缩

- `packages/core/src/util/token.ts:3-5` 用 `CHARS_PER_TOKEN = 4` 做粗略估算；`compaction.ts` 对图片与 PDF 分别用 1500 与 2000 token 估算（`compaction.ts:153-154`）。
- `packages/core/src/session/compaction.ts` 的关键常量包括：预留 `RESERVE_MIN = 16_000`、预留比例 `RESERVE_SHARE = 0.15`、未知窗口 `UNKNOWN_WINDOW = 200_000`、摘要输出下限 `SUMMARY_OUTPUT_FLOOR = 32_000`、收缩阶梯 `SHRINK_STEPS = [0.85, 0.7, 0.5, 0.35]`、转录裁剪 `TRANSCRIPT_CLIP = 2_000`（`:128-173`）。
- 转录精简分五级：整段保留 → 裁剪工具输出 → 移除工具输出 → 仅保留用户 → 省略（`:143-153`）；从最旧历史开始丢细节，最新一轮尽量保留。
- `calculateCeiling()` 与 `summaryRoom()`（`:1209-1233`）把“窗口、预留、摘要输出”三者关系显式化；`fitOutput()`（`:1267-1280`）在发送前把输出上限压到剩余窗口内。
- 触发方式既包括“估算接近阈值”，也包括“提供商明确拒绝为上下文过长”（`isContextOverflowFailure`，`packages/ai/src/provider-error.ts:80-83`）。
- 后台预计算摘要（`PRECOMPUTE_LEAD = 60_000`、`CACHE_LIFETIME = 5 分钟`、`CACHE_MARGIN = 30_000`，`compaction.ts:156-164`）与原生压缩（provider-native compaction）属于编码代理的多轮复杂度。

对 Paradox Chronicle 的启发是：

- 引入“测量值（上次响应报告）+ 估算值（自那以后新增）”的双量，而不是单一估算。
- 分块采用“条目数 + 字符/token”双阈值，并对单条超长文本单独处理（拆分、跳过或截断）。
- 保留完整原文到临时文件或可回溯缓存，避免模型输出错位后无法恢复。
- 若未来做“术语延续”，可参考其“保留最新一轮 + 从最旧开始丢细节”的裁剪顺序，而不是只保留输入历史。

**不适用边界**是：后台预计算摘要、原生压缩检查点、跨模型的加密压缩窗口、服务端压缩端点。批量本地化不需要这些。

### 5.3 输出控制

`packages/core/src/session/model-request.ts:95-104` 的 `outputLimit()` 把目录的 `limit.output` 夹到“剩余窗口”之内，并有 `WINDOW_HEADROOM` 作为余量。这与 Paradox Chronicle 当前“只设记忆窗口、不设输出上限”的做法相比，能避免“输入已接近窗口、仍要求长输出”导致整体失败。对翻译/润色而言，输出上限可按“条目数 × 平均长度”估算，而不必精确 token。

## 6. 上下文注入、按需解析与测试策略

### 6.1 上下文按需注入

`packages/core/src/session/context.ts:60-85` 把上下文解析分为两阶段：

- `select(sessionID)`：确定 Session、agent、指令源与工具快照，不解析模型与历史。
- `load(selection)`：在选定结果上再解析模型与活动历史。

`selectTitle()`（`:123-158`）明确“不做事先的指令与工具预检”，只用标题所需的能力。`Loaded` 类型（`:51-58`）把 `session`、`agent`、`model`、`initial`、`messages`、`tools` 分开，避免把全部上下文塞进一个可变对象。

对 Paradox Chronicle 的启发是：把“请求需要什么上下文”做成显式选择，而不是在每个服务里随手读取设置。例如翻译只需“目标语言、游戏类型、语法能力、术语片段”，润色只需“目标语言、风格要求、语法能力”；UI 弹窗参数不应进入请求对象之外的层。

### 6.2 指令与工具边界

`packages/core/src/instructions/builtins.ts` 把日期与环境做成两个独立 `Source`；`packages/core/src/instructions/agent.ts` 用 `Selected` 结构同时保存“选中时、未选中时、变更时”三段文本，以便 agent 切换时只发送必要差异。这种“把变化频率不同的内容拆成不同 key”的做法，可直接映射到 Paradox Chronicle 的“静态语法说明、游戏类型说明、本次任务说明、术语表”四类片段。

### 6.3 测试策略

`anomalyco/opencode` 的 AI 测试有三条基线：

1. 录制回放：`packages/ai/test/recorded-test.ts`、`recorded-runner.ts` 用 `@opencode/http-recorder` 回放 `packages/ai/test/fixtures/recordings/**` 的 HTTP 交换；默认回放不需要密钥，重录制时才设 `RECORD=true` 并提供对应密钥（`packages/ai/AGENTS.md` 的 Tests 段）。
2. 纯映射断言：`packages/ai/test/provider-package.test.ts` 直接断言 `model(modelID, settings)` 产出的 `route.id`、`route.endpoint.baseURL`、`options.headers`、`options.http.body`、`options.providerOptions`，无需网络。
3. 纯函数/行为单测：`provider-error.test.ts`、`error-partial.test.ts`、`request-transport.test.ts`、`http-timeout.test.ts`、`http-hooks.test.ts`、`llm.test.ts`、`loop.test.ts` 等覆盖错误分类、部分输出、传输、超时与循环。

此外，`packages/ai/src/route/client.ts:599-610` 暴露了仅测试用的 `compileRequest` 投影，让测试可以断言“请求编译结果”而不真正发送。仓库约定还明确“尽量不用 mock、测试真实实现、测试不能从仓库根运行”（根 `AGENTS.md` 的 Testing 段）。

对 Paradox Chronicle 的双层测试基线（`report-ai-module-v3.1.0.md:416-423`）而言，这套做法可以直接借鉴：

- 离线层用本地 HTTP/SSE fake 或录制夹具，覆盖请求体、流式事件顺序、错误体、超时与取消。
- 纯函数层覆盖 `LocalisationAiResult.fromLine`、换行聚合、错误映射、设置优先级。
- 真实端点层继续用 `assume` 门控，只验证握手与端到端形状，不断言译文质量。

**不适用边界**是 `HttpRecorder`、`testEffect`、Effect Layer 组合等 TypeScript 生态工具；Paradox Chronicle 可用 Kotlin 的本地 `HttpServer` 或 `MockWebServer` 实现同等能力。

## 7. 对 Spike 1 的收敛建议与明确排除项

### 7.1 值得借鉴的思路

| 主题 | 可借鉴点 | 对 Paradox Chronicle 的落点 |
| --- | --- | --- |
| 协议/预设分层 | `Route = protocol + endpoint + framing + auth`，提供商入口只接线 | 拆分“协议枚举”与“厂商预设”，OpenAI 兼容端点复用同一协议 |
| 设置模型 | 命名设置 + 其余键透传，提供商与模型各有一层覆盖 | 用一张可重复的端点配置替代三套重复 `Options` |
| 请求归一化 | 先归一为自有请求，再逐协议降级 | 业务服务只构造自有请求，不直接构造 lc4j/厂商类型 |
| 流式事件 | 请求无关的 `Text/Reasoning/Finish/Error` + 部分输出 | 统一 `ChatStreamEvent`，保留失败前已到达文本 |
| 错误分类 | 稳定错误类型 + `isRetryable` + `retryAfterMs` | 用密封类替代字符串解析，UI 与分类分离 |
| 取消语义 | 外部取消、头超时、块超时分离 | 协程取消与超时分离，单条与整批重试区分计费 |
| 截断 | 行 + 字节双阈值、字形安全、完整内容落盘 | 条目数 + 字符/token 双阈值，单条超长单独处理 |
| 压缩顺序 | 测量 + 估算、从最旧开始丢细节、保留最新 | 分块预算与术语延续的裁剪顺序 |
| 提示词 | 静态资源 + 少量代码拼接 + 结构化指令源 | 缩小 455 行引擎，保留 `.md` 资源与中英文分离 |
| 命名 | 职责化命名，避免泛化 `Service` | `ProviderResolver`、`ChatRoute`、`ChatTransport` 等 |
| 测试 | 录制回放 + 纯映射断言 + 纯函数单测 | 离线 Mock HTTP/SSE + 纯函数层 + assume 真实端点 |

### 7.2 明确排除项（避免过度设计）

- **多包 monorepo 与 Effect/Schema 运行时**：`anomalyco/opencode` 用 `packages/schema`、`packages/ai`、`packages/core` 与 Effect 的 `Context.Service`、`Layer`、`Stream`、`Schedule`、`Semaphore` 编排。Paradox Chronicle 是单个 IntelliJ 插件，使用 Kotlin 协程与平台服务，不应引入这套运行时。
- **上百个提供商包与动态 npm 加载**：`packages/core/src/provider.ts:31-226` 的动态 `import()` 与 `npm.add` 是为“任意第三方提供商”设计；插件只需少量内建协议与自定义端点。
- **多模态子系统**：图像、视频、语音、转写、嵌入、决策、实时语音等入口（`packages/ai/src/providers/**`、`packages/ai/src/*-client.ts`）与本地化无关，不应进入插件 AI 模块。
- **远程模型目录与大快照**：`models.dev` 的远程目录、多 MB `snapshot.txt`、KV 缓存、ETag、后台刷新（`packages/core/src/models-dev.ts`）对插件是负担；静态预设足够。
- **后台预计算压缩与原生压缩**：`compaction.ts` 的后台摘要、加密压缩窗口、provider-native compaction 属于长会话编码代理需求，批量本地化不需要。
- **WebSocket、TLS 客户端证书、zstd/gzip、缓存预热**：`Transport = ["http","websocket"]`、`Tls`、`Encoding`、`CacheWarming`（`packages/schema/src/provider.ts:46-88`）是通用代理的传输复杂度，插件可固定 HTTP + SSE/NDJSON。
- **工具循环、权限、MCP、codemode**：`packages/core/src/tool/**`、`packages/core/src/permission.ts`、`packages/core/src/mcp/**` 与插件翻译/润色无关，不应因“参考”而引入。
- **完整 usage 会计**：`Usage` 的“包含式总量 + 互不重叠分解”（`packages/ai/src/schema/events.ts:64-95`）对计费与诊断有用，但插件只需粗粒度 token 预算；可保留字段，不必实现全部协议映射。

### 7.3 建议的最小收敛路径

1. **先定契约，再换实现**：定义插件自有的 `ChatProtocol`（OpenAI Chat、Anthropic Messages、Ollama）、`ChatEndpoint`（`baseURL`、`headers`、`body`、`apiKey`、环境变量名）、`ChatStreamEvent`、`ChatError`，让业务服务只依赖这些类型。
2. **拆分预设与协议**：用“协议 + 预设”替代固定枚举；OpenAI 兼容端点复用同一协议实现，DeepSeek 只是预设。
3. **缩小提示词引擎**：保留 `.md` 资源与中英文分离，删除未使用的 `@elseif`/`@else` 与嵌套分支；若需要增量，再引入 `key` 与 `initial/changed/removed`。
4. **改分块与解析**：条目数 + 字符/token 双阈值；单条超长单独处理；解析器对缺引号、代码块、多余行、内部引号做显式容错，而不是依赖异常。
5. **建双层测试**：离线 Mock HTTP/SSE 覆盖请求与流式解析，纯函数覆盖解析与错误映射，真实端点继续 `assume` 门控。
6. **命名收敛**：按 `guidelines.md` 的 `Service`/`Manager`/`Util` 约定重命名，或采用 `Resolver`/`Transport`/`Classifier` 等职责名，避免“看到 `Service` 无法判断生命周期”。

## 8. 待探讨问题清单

以下问题适合在 Spike 1 后续裁决时逐项确认，本报告不预设最终方案：

- 协议与预设的边界：协议枚举是否只保留 OpenAI Chat、Anthropic Messages、Ollama 三种；预设是否允许用户新增“名称 + 协议 + 端点 + 模型 + 环境变量名”。
- 端点契约：是否需要自定义 header、组织 ID、项目 ID、额外 body、代理、超时；哪些进入设置页面，哪些只进入高级配置。
- 密钥与环境变量：是否继续用 `PasswordSafe`；是否每个预设独立密钥与变量名；是否允许“无鉴权本地端点”。
- 流式事件：统一事件是否需要 reasoning/thinking、usage、finish reason；是否需要保留“失败前部分输出”。
- 错误模型：是否需要覆盖上下文溢出与内容策略；是否保留“未知错误默认可重试”的策略。
- 分块与预算：条目数与字符/token 双阈值如何组合；单条超长是拆分、跳过还是截断；是否落盘保留完整输入输出。
- 提示词：保留模板引擎并缩小，还是代码片段拼接；是否需要增量渲染；中英文资源是否继续分离。
- 上下文注入：优先注入键命名空间、相邻条目、其他语言文本、引用的 `$key$` 目标，还是富文本结构。
- 测试：离线层用本地 HTTP fake 还是录制夹具；是否需要 `compileRequest` 式的请求投影断言。
- 模块命名：`services`/`manipulation`/`providers` 如何按职责重命名；`AiService` 空接口是否删除。

## 附录：关键符号锚点

| 主题 | 锚点（`anomalyco/opencode`，提交 `1564bd56`） |
| --- | --- |
| 提供商契约 | `packages/schema/src/provider.ts:91-136` |
| 提供商 ID | `packages/schema/src/provider.ts:9-27` |
| 提供商设置拆分 | `packages/core/src/provider.ts:228-239` |
| 提供商加载 | `packages/core/src/provider.ts:31-226` |
| 默认超时 | `packages/core/src/provider.ts:244-265` |
| 模型目录契约 | `packages/core/src/models-dev.ts:102-139`、`:615-673` |
| 模型解析 | `packages/core/src/model-resolver.ts:121-140`、`:229-279` |
| 重试策略 | `packages/core/src/model-retry.ts:22-132` |
| DeepSeek 预设 | `packages/ai/src/providers/deepseek.ts:25-47` |
| OpenAI 兼容预设 | `packages/ai/src/providers/openai-compatible.ts:19-82` |
| 设置拆分 | `packages/ai/src/providers/settings.ts:12-54` |
| 鉴权解析 | `packages/ai/src/route/auth-options.ts:42-60`、`packages/ai/src/route/auth.ts:92-99` |
| 请求归一化 | `packages/ai/src/llm.ts:319-342` |
| 请求编译 | `packages/ai/src/route/client.ts:545-610` |
| OpenAI Chat 协议 | `packages/ai/src/protocols/openai-chat.ts:773-922`、`:114-152`、`:487-600` |
| 流式事件 | `packages/ai/src/schema/events.ts:64-95`、`:152-405`、`:699-744` |
| 错误分类 | `packages/ai/src/provider-error.ts:74-76`、`:220-293` |
| 错误类型 | `packages/ai/src/schema/errors.ts:107-243` |
| 取消信号 | `packages/ai/src/index.ts:89-118`、`packages/core/src/aisdk.ts:141-155` |
| HTTP 执行器 | `packages/ai/src/route/executor.ts:249-310` |
| 系统提示 | `packages/core/src/session/system-prompt.ts:1-28`、`packages/core/src/session/runner/prompt/system.txt` |
| 指令源 | `packages/core/src/instructions/index.ts:34-203` |
| 上下文解析 | `packages/core/src/session/context.ts:51-85`、`:160-250` |
| 工具输出截断 | `packages/core/src/tool-output.ts:13-16`、`:83-152`、`:228-241` |
| token 估算 | `packages/core/src/util/token.ts:3-5` |
| 压缩常量与顺序 | `packages/core/src/session/compaction.ts:128-173`、`:1209-1280` |
| 输出上限 | `packages/core/src/session/model-request.ts:95-104` |
| 提供商标注 | `packages/core/src/plugin/models-dev.ts:44-62` |
| 录制回放测试 | `packages/ai/test/recorded-test.ts`、`recorded-runner.ts` |
| 纯映射测试 | `packages/ai/test/provider-package.test.ts` |
