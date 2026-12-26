# `icu.windea.pls.ai` 模块轻量化瘦身与架构重设计（Spike 1）

> - 模块：AI 集成（`icu.windea.pls.ai`）
> - 版本：v3.1.0+
> - 日期：2026-11-30
> - 状态：已实施（已晋升 ADR：[lightweight-ai-module-v3.1.1.md](../adr/lightweight-ai-module-v3.1.1.md)；本阶段暂且告一段落，未来仍会在 `v3.1.1` 中持续评估与改进）
> - 标签：`ai` / `lightweight` / `providers` / `architecture`
> - 参考调研：[report-ai-module-v3.1.0.md](../reports/report-ai-module-v3.1.0.md)、[report-ai-reference-opencode-v3.1.0.md](../reports/report-ai-reference-opencode-v3.1.0.md)、[report-ai-reference-rikkahub-v3.1.0.md](../reports/report-ai-reference-rikkahub-v3.1.0.md)、[report-ai-reference-proxyai-v3.1.0.md](../reports/report-ai-reference-proxyai-v3.1.0.md)

## 概述

对插件内置的 `icu.windea.pls.ai` 模块进行彻底的轻量化瘦身与架构收敛：完全剥离重型外部框架依赖（`LangChain4J` 及其传递依赖的 Jackson 与 Mutiny Zero），基于插件自身已有的平台与语言底座（JDK `HttpClient`、`ProxyService`、`JsonService`、`kotlinx-serialization`、Kotlin 协程）构建洁净（GPL-3.0 兼容）、可控、可测的 AI 能力基础设施，并同步解决现有模块分层歧义、设置僵化、伪记忆窗口、脆弱输出解析与上下文注入匮乏等痛点。

本提案坚持**克制的 MVP 边界**：仅做面向特定领域工作流（当前为本地化翻译与润色）的轻量基础设施，不引入通用 Agent 框架、工具调用循环、MCP 客户端或复杂多模态流水线。

## 现存核心痛点摘要

根据 [report-ai-module-v3.1.0.md](../reports/report-ai-module-v3.1.0.md) 盘点：
1. **依赖包袱过重**：`icu.windea.pls.ai` 仅约 3300 行 Kotlin 代码，却因 `LangChain4J` 1.22.0 引入 8 个 lc4j JAR 与第二套 JSON 栈（Jackson 2.22），合计约 4.27 MB 运行期 JAR 开销，且在业务与流式模型中多处直接泄漏 lc4j 类型。
2. **命名与职责歧义**：`services/`、`manipulation/`、`providers/` 混杂了平台 `@Service`、普通单例 `*Service`、空接口 `AiService` 与模型缓存逻辑，与 `guidelines.md` 的 `Service`/`Manager`/`Util` 规范冲突。
3. **提供商模型僵化**：`OPEN_AI`/`ANTHROPIC`/`LOCAL` 枚举将协议与厂商绑死，三套提供商复制了重复的 `Options`/`Properties`/`AtomicProperties`，且中文环境通过系统语言硬编码默认指向 DeepSeek 与过时模型名。
4. **网络与设置缺陷**：未复用仓库现成的 `ProxyService`；`CredentialAttributes` 属性委托存在 EDT 同步读写 `PasswordSafe` 风险；`checkStatus` 使用 `runWithModalProgressBlocking` 阻塞 UI。
5. **提示词、记忆与解析脆弱**：455 行自研模板引擎与 655 行测试仅用到极少指令且存在 4 个未消费变量；`MessageWindowChatMemory` 只写入用户输入不写入模型输出（且 `memorySize=0` 时直接抛异常）；`LocalisationAiResult.fromLine` 对缺引号、代码围栏与多余行缺少防护。
6. **测试断层**：除模板引擎单测外，传输与解析完全缺乏离线 Mock 测试，真实端点测试仅靠 `OPENAI_API_KEY` 等单一假定覆盖。

## 总体架构与模块划分

参考 `rikkahub/rikkahub` 的无状态提供商契约与三段式流解码分层，同时严格遵守本仓库 GPL-3.0 洁净重写与命名准则，`icu.windea.pls.ai` 拟重构为以下层次：

```text
icu.windea.pls.ai/
├── model/                              ← 协议中立请求/流事件/错误契约与通用估算器
├── context/                            ← 通用上下文注入契约与编排器（AiContextManager / AiContextContributor）
├── prompt/                             ← 通用提示词加载与消息组装（AiPromptManager）
├── audit/                              ← 按需脱敏审计基础设施（~/.windea/chronicle/ai-audit）
├── provider/                           ← 三层契约（AiProtocol → AiProviderRegistry / AiProviderPresetRegistry → AiModelDescriptor）
│   ├── providers/                      ← 4 协议适配器实现（OpenAI / Anthropic / Google / Ollama）
│   ├── presets/                        ← 内置预设集中声明（AiProviderPresets）
│   └── dialects/                       ← 厂商模型方言组件（OpenAI / DeepSeek / Claude / Gemini / Qwen）
├── transport/                          ← JDK HttpClient + ProxyService + SSE/NDJSON 分帧与 decoders/ 流解码器
├── settings/ (路线 A 垂直自包含)        ← AiSettings（纯状态 DTO）+ AiSettingsService（持久化服务）+ 异步 PasswordSafe + UI
└── localisation/                       ← 本地化领域垂直自包含包（actions / intentions / context(+contributors) / model / prompt / validation / LocalisationAiManager / LocalisationAiUiSupport）
```

### 1. 入口层与垂直领域编排层（去 `Service` 歧义）

- **`localisation/actions/` & `localisation/intentions/`**：收归本地化垂直包 `icu.windea.pls.ai.localisation`。只要启用了 AI 总开关且启用了对应功能开关，入口即保持可用（不再隐藏未配好模型时的入口）。调用时若因未配置、未选模型、密钥失效或余额不足失败，在右下角弹出警告通知，并附带快捷 `NotificationAction`（例如直达 AI 设置页面、打开预设渠道的管理/计费控制台网页）。
- **领域编排层（`localisation/` 与 `audit/`）**：
  - 废除空标记接口 `AiService`、带状态基类 `ManipulateLocalisationAiService` 以及语义偏窄的 `manipulation/` 与 `services/` 目录；具体领域的编排器（`LocalisationAiManager`）、UI/通知辅助（`LocalisationAiUiSupport`）及富文本校验（`LocalisationRichTextValidator`）垂直内聚于 `icu.windea.pls.ai.localisation`，与通用的 `context/`、`prompt/`、`provider/`、`audit/`、`transport/`、`model/` 清晰分层。
  - 引入可选脱敏审计基础设施 `icu.windea.pls.ai.audit`（配合 `ChronicleDataPathService.aiAuditPath` 与设置开关），按会话落盘脱敏后的结构化日志与分块对照产物（`input.txt` / `output.txt` 等）。

### 2. 三层 `provider` 架构（`Protocol` → `Provider` → `Model`）

完全抛弃“按厂商写死枚举与独立 Provider 类”的做法，拆分为正交的三层显式组件与注册表模型（`AiProviderRegistry`、`AiProviderPresetRegistry` 及独立隔离在 `provider/{providers,presets,dialects}/` 下的实现组件，参见 [ep-vs-component.md](ep-vs-component.md)）：

1. **第一层：`Protocol`（原型 / 模板，固定 4 种）**
   - `OpenAI`（Chat Completions 协议，覆盖官方及绝大部分兼容端点）。
   - `Anthropic`（Messages 协议）。
   - `Google`（Gemini 原生接口）。
   - `Ollama`（本地模型原生接口 `/api/chat` 与 `/api/tags`）。
   - 每个 `Protocol` 由 `provider/providers/` 下的无状态 `AiProvider` 实现决定请求体组装、鉴权头格式、模型列表拉取接口与响应解析规则，并与 `provider/dialects/` 下轻量厂商方言组件配合处理特定模型能力推断与思考控制参数。
2. **第二层：`Provider`（渠道 / 实例）**
   - **内置预设**：集中声明于 `provider/presets/AiProviderPresets.kt` 并经由 `AiProviderPresetRegistry` 统一注册检索，涵盖国外主力官方（OpenAI、Anthropic、Google）、国内主力官方（DeepSeek、Kimi、GLM、Qwen）、主流聚合中转（OpenRouter、AIHubMix）以及本地默认预设（Ollama）。预设可携带默认 `baseUrl`、`isAggregator`、候选环境变量名列表（如 `DEEPSEEK_KEY` / `DEEPSEEK_API_KEY`、`OPENAI_API_KEY`）及可选 `consoleUrl` / `billingUrl` / `docsUrl` 元数据，用于错误通知直达管理页与文档追溯。
   - **自定义渠道**：支持用户基于 4 种 `Protocol` 任意衍生或新建自定义 `Provider` 实例。
   - **设置分层**：每个 `Provider` 拥有基础设置（名称、启用状态、协议、Base URL、API Key 凭据引用或环境变量配置）与高级设置（自定义请求头、额外请求体参数、超时覆盖等），使用稳定 `id` 关联持久化与 `PasswordSafe`。
3. **第三层：`Model`（在线拉取，不硬编码默认模型）**
   - **不写死默认提供商和默认模型**：彻底取消随界面语言猜写 `deepseek-v4-flash` / `gpt-5.6-lunar` 的做法。
   - **在线拉取与手动兜底**：各 `Provider` 维护一组模型，主力通过远端 `/models` 或 `/api/tags` 异步按需拉取（支持搜索筛选后添加到启用列表，避免中转站一次返回数百模型导致下拉框失控），并保留手动填写模型 ID 作为兼容兜底。
   - **模型级设置**：参照 RikkaHub，每个 `Model` 具备基础设置（模型 ID、展示名称、能力标记如是否支持推理等）与高级设置（`temperature`、`maxTokens`、模型级额外参数或自定义请求头）。
   - **运行时选择与快速模型启发式**：用户未配置或未选择可用 `(Provider, Model)` 时在运行期报错阻断并引导设置；除在设置页提供统一默认选择入口外，也可在功能弹窗处快捷切换。同时在生产代码中内置一个轻量的启发式选择器（`AiModelSelector`），用于在在线拉取的模型列表中优先定位**最轻量（如名称含 `flash` / `mini` / `nano` / `haiku` / `lite`）且版本最新**的“快速模型”，兼顾 UI 快速推荐与测试夹具自动选型。

### 3. 独立 `context` 模块（可控的组件化上下文注入）

将上下文收集从请求模型与提示词中独立出来，设立 `icu.windea.pls.ai.context`（避免与 `lang.injection` 冲突，也避免误用 `rag` 命名）：
- **编排器（`AiContextManager`）**：在 `readAction` / `smartReadAction` 内调度已启用的贡献者，执行去重、排序与总字符/粗略 token 预算控制（**绝不跨网络 IO 持读锁**）。
- **贡献者组件（`AiContextContributor`）**：每个贡献者对应一项可独立开关（或带简单参数）的显式组件，首批覆盖：
  - 游戏类型、Mod 名称与文件路径元信息；
  - 本地化键命名空间与后缀线索；
  - 同文件上下文邻近条目窗口；
  - 同一键在其他语言环境中的已有参考文本（复用 `ParadoxLocalisationManipulationService.searchTextFromLocale`）；
  - **富文本语法提示（扫描并按需提供）**：先扫描当前待处理批次内实际出现的 `ParadoxLocalisationRichText` PSI 节点，仅针对确实存在的结构（如 `§...§!`、`$...$`、`[...]`、`£...£`、概念命令、文本格式）按需注入对应的保留规则与最小示例；
  - **合成记忆（作为 `ContextContributor` 接入）**：淘汰旧版 `MessageWindowChatMemory`，将“上一批次末尾若干对 `(key: 原文 -> 译文)` 锚点”统一抽取为一个受开关与预算控制的 `ContextContributor`，消除单腿记忆缺陷与 `memorySize=0` 崩溃。

### 4. `prompt` 模块瘦身、缓存友好与可自定义附加说明

- **废除自定义模板引擎**：删除 455 行 `PromptTemplateEngine` / `PromptTemplateImpl`、指令注册表及 655 行引擎测试，并将 `documents/design/prompt-template-engine.md` 与用户参考文档（`docs/zh/ai.md`、`docs/en/ai.md`）明确纳入同步清理与更新范围。
- **仅使用规范英文提示词**：移除 `src/main/resources/prompts/` 中重复的 4 份 `_zh.md` 文件，只保留规范精炼的英文 `.md` 片段资源（顺手修正旧版 `localisation-text-syntax.md` 中参数示例缺 `$` 与文本图标格式笔误）。
- **简单加载与类型安全组装**：通用提示词资源加载与消息辅助收归 `ai.prompt.AiPromptManager` / `AiPromptMessages`（本地化组装由 `ai.localisation.prompt.LocalisationAiPromptManager` 承担），内部**不再解析任何 `@if`/`@include` 指令**，仅支持受控的 `{{var}}` 占位符替换；所有条件逻辑、段落拼装与由 `context` 产出的片段注入均由 Kotlin 侧类型安全组装，并补充单测校验变量键与占位符严格一致。
- **Prompt Caching 友好的前缀结构与 XML 分隔**：将**完全静态不变的角色定义、输出格式规范与禁止项置于 System Prompt 最前部**，确保跨游戏、跨文件、跨批次共享稳定前缀以兼容各家提示词缓存；将随任务或批次变化的内容（游戏类型、目标语言、上下文贡献、按需扫描的语法提示、附加说明、待处理条目）按稳定度由高到低依次置于后部或用户消息中，并使用清晰的 XML 标签（如 `<rules>`、`<extra_instructions>`、`<context>`、`<syntax_notes>`、`<entries>`）隔离指令边界与含特殊符号的本地化文本。
- **多行附加说明自定义**：暂不开放用户修改核心系统提示词，但支持在**设置页面**（持久化全局默认附加说明）及**功能弹窗**（单次追加/微调）中通过多行文本域（`JBTextArea`）输入自定义附加说明，彻底移除原 `AiManipulationService.getOptimizedDescription` 截断首行的限制。
- **角色定位优化**：将当前略显泛化且与本地化场景不够贴切的 `"experienced mod author"` 调整为更聚焦游戏本地化翻译与润色的专业角色表述，保持指令清晰克制，避免分散模型对格式与语义约束的注意力。

### 5. `transport` 与 `model` 契约（现代协程 + 容错解析）

- **纯协程 HTTP 与代理**：基于 JDK `java.net.http.HttpClient.sendAsync(...)` + `kotlinx.coroutines.future.await()` 与仓库现有的 `ProxyService` 发起请求，流式读取使用 `callbackFlow` / `Flow`，协程取消时立即取消 `CompletableFuture` 并关闭响应体流。
- **三段式流解码**：`AiHttpTransport`（原始字节流/行流）→ `SseEvent`（传输无关分帧，与 Ollama NDJSON 行流并列，配合 `AiStreamFraming`）→ 有状态 `AiStreamDecoder`（独立置于 `transport/decoders/` 下的 4 套协议解码器实现）→ 统一 `AiStreamChunk`（收敛为 `TextDelta`、`ThinkingDelta`、`Usage`、`Finish`、`Error`，删除当前未使用的 5 个 RAG/Tool 事件）。
- **错误模型与默认重试**：定义插件自有的 `AiHttpException` / `AiError` 密封分类，基于 `JsonService` 递归抽取非 2xx JSON 响应体中的 `error`/`detail`/`message`/`description`，附 `isRetryable` 判定；流式调用默认启用 **3 次退避重试**（仅针对网络/超时/429/5xx 等可重试错误，不提供繁琐的重试次数设置项；严格放行 `CancellationException`，禁止用普通 `runCatching` 吞掉取消信号）。
- **双阈值分块与行解析加固**：
  - 将“行为细节”中的分块改为**条目数上限 + 估算字符/token 上限**双阈值控制，单条超长文本独立成块，避免撑爆上下文。
  - 加固 `LocalisationAiResult.fromLine` 与收集器：显式剥离 Markdown 代码块围栏、忽略空行与解释性前缀、兼容缺失或多余引号、防止输出行多于输入条目时索引越界，并对关键占位符/富文本定界符做轻量一致性校验或告警。

### 6. 设置持久化与设置页面重设计（路线 A 垂直自包含）

- **所在位置与命名契约（路线 A）**：依据 [plugin-settings-refactor-and-redesign.md](plugin-settings-refactor-and-redesign.md) 确立的路线 A，将纯 `@Serializable` 持久化状态模型 `AiSettings` 与平台持久化服务组件 `AiSettingsService` 清晰分离，连同 `AiSettingsConfigurable`、异步凭据辅助类与嵌套不可变模型统一归入 `icu.windea.pls.ai.settings`，并在 `chronicle-ai.xml` 中注册 `<applicationConfigurable id="chronicle.ai" ...>`；`ChronicleIntegrationSettingsConfigurable` 改用 `OptionsService.select("chronicle.ai")` 完成跨设置页跳转；资源束 `ChronicleAiBundle` 继续保留在 `icu.windea.pls.ai` 根包下。
- **率先试用现代持久化与扁平状态模型**：基于 `AiSettingsService`（`SerializablePersistentStateComponent<AiSettings>`，编译期通过 `compileOnly` 对齐平台 `kotlinx-serialization 1.11.0`）+ 扁平 `@Serializable data class` 状态模型与 `AiProtocol` 枚举（不引入 `sealed class` 多态序列化，参见 [options-vs-settings.md](options-vs-settings.md)），替换掉旧的 `@State(name = "PlsAiSettings")` 与 `BaseState` 属性委托，采取干净切换不编写专门的旧 XML 迁移器（在 `CHANGELOG.md`、路线图与用户文档 `docs/{zh,en}/ai.md` 中同步更新说明）。API Key 按稳定端点 ID 通过异步 `PasswordSafe` 读写，全面支持环境变量覆盖。
- **设置页布局（默认折叠分组）**：
  - 顶部放置总开关、默认 Provider/Model 快捷选择（或提示可在弹窗选择），并**显式声明当前模块的“MVP 定位（不提供且未来也不计划内置进阶通用代理/代码补全功能）”与“常见故障排除指引（确认配置并选择了可用模型）”**。
  - 下方采用**默认折叠**的清晰分组：**功能**（默认全部启用）、**上下文注入**（各 `ContextContributor` 默认全部启用，含少数附加数量配置）、**提供商**、**行为细节**（原“截断策略”正名，含分块双阈值、超时等参数）。
  - 提供商列表 UI 首轮采用折中稳妥方案（`TableView` + `ToolbarDecorator` 或紧凑双行 `JBList` + `DialogWrapper` 编辑基础/高级设置与在线拉取的 Model 列表），更复杂的卡片式 UI 留待测试完备后再评估演进。
  - 表单内置**内联异步非阻塞“测试连接”与“拉取模型”**（直接基于未保存草稿发起，携带 `Dispatchers.EDT + ModalityState` 恢复 UI 状态，收到首个有效响应即短路取消以节省消耗；显式点击配合禁用态或取消前次请求，无需定时器防抖）。

## 可复用测试基线

构建“离线模拟 + 真实端点冒烟”的双层可复用测试矩阵：
- **配置 × 数据集可复用组合**：允许将不同的 `Provider`/`Protocol` 配置夹具与不同本地化测试数据集按需组合运行同一套断言逻辑。
- **离线全覆盖层**：使用 JDK 内置 `com.sun.net.httpserver.HttpServer` 搭建本地假端点，并引入类似 RikkaHub 的 `.jsonl` 流轨迹回放测试（`AiStreamDecoder` 专项），全离线验证请求头/请求体组装、SSE/NDJSON 分片边界、非法 API Key（401/403）、限流（429）、超时、协程取消与 `LocalisationAiResult.fromLine` 容错边界。
- **真实端点冒烟层**：继续保留 `ChronicleAssume.includeAi()` 门控，若对应环境变量（如 `DEEPSEEK_KEY` / `DEEPSEEK_API_KEY`、`OPENAI_API_KEY`、`ANTHROPIC_API_KEY` 等）缺失则自动跳过，存在时结合 `AiModelSelector` 快速模型启发式（或显式 `*_MODEL` 覆盖）跑通端到端冒烟验证。

## 实施分支与执行策略

- **独立探索分支**：进入实际代码落地阶段时，从主开发分支签出专门的探索分支（如 `explore/lightweight-ai-module`），允许子代理在本文档与关联提案的架构边界约束下自主做出局部工程决策，并顺带清理连带暴露的局部痛点，避免干扰主线版本发版节奏。

## 明确排除与延后范围

- **暂不引入**：通用 Agent 工具循环、RAG 向量检索、MCP 客户端、外部模型目录（`models.dev`）后台同步、`jtokkit` 等重型分词器依赖、OkHttp/Ktor 等额外网络框架、全量开放主系统提示词编辑器。
- **后续独立探索边界**：基于平台 `InlineCompletionProvider` 的实验性脚本内联代码补全等进阶能力，不绑定在本次轻量化瘦身中实施；新设计的无状态 `AiProvider` 与 `Flow<AiStreamEvent>` 契约已天然保留最小接口余地，未来如需拓展仅新增入口与能力模块即可，无需推翻传输层。
