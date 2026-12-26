# `icu.windea.pls.ai` 模块轻量化重构与自研客户端架构（v3.1.1）

> - 模块：AI 集成（`icu.windea.pls.ai`）
> - 版本：`v3.1.1`
> - 日期：`2026-12-03` ~ `2026-12-04`
> - 状态：已完成（Phase 1~12 已落地并随 `v3.1.1` 发布收尾；后续演进项留待后续版本按需跟进）
> - 标签：`ai` / `lightweight` / `transport` / `providers` / `settings` / `architecture`
> - 关联提案：[lightweight-ai-module.md](../proposals/lightweight-ai-module.md)、[plugin-settings-refactor-and-redesign.md](../proposals/plugin-settings-refactor-and-redesign.md)、[options-vs-settings.md](../proposals/options-vs-settings.md)
> - 参考调研：[report-ai-module-v3.1.0.md](../reports/report-ai-module-v3.1.0.md)、[report-ai-reference-rikkahub-v3.1.0.md](../reports/report-ai-reference-rikkahub-v3.1.0.md)、[report-ai-reference-proxyai-v3.1.0.md](../reports/report-ai-reference-proxyai-v3.1.0.md)、[report-ai-reference-opencode-v3.1.0.md](../reports/report-ai-reference-opencode-v3.1.0.md)

## 背景与设计目标

`icu.windea.pls.ai` 在 `v3.1.0` 中以约 3300 行 Kotlin 源码承接本地化翻译与润色工作流，却通过 `LangChain4J` 1.22.0 引入了 8 个依赖 JAR、第二套 JSON 栈（Jackson 2.22）与 `Mutiny Zero` 响应式桥接，带来约 4.27 MB 运行期依赖开销，且造成多处设计痛点：
- 业务与流式签名直接暴露第三方库类型，请求体序列化、流解析、代理注入与重试策略均无法受控定制。
- `services/`、`manipulation/`、`providers/` 混用平台 `@Service`、普通单例 `*Service` 与空标记接口 `AiService`，职责边界模糊。
- `OPEN_AI`/`ANTHROPIC`/`LOCAL` 枚举将协议与厂商耦合，重复维护三套 `Options`/`Properties`/`AtomicProperties`，并按系统语言硬编码默认模型与端点。
- 未显式复用仓库既有的 `ProxyService`；`PasswordSafe` 属性委托存在 EDT 同步读写风险；连接测试采用阻塞式模态进度条。
- 自研 455 行模板引擎与 655 行单测仅用到极少指令；`MessageWindowChatMemory` 未写入模型回复且 `memorySize=0` 时抛异常；行解析缺少围栏与越界防护。

本架构决策旨在**遵守 GNU GPL-3.0 洁净重写原则**（仅借鉴行业公开架构思路，不照抄外部参考仓库代码）的前提下，完成以下核心目标：
- **彻底剥离重型外部框架**：移除 `LangChain4J` 及其传递依赖，完全基于 JDK `java.net.http.HttpClient`、仓库基础设施（`ProxyService`、`JsonService`、`ChronicleFacade`）与 Kotlin 协程实现纯自研轻量底座。
- **保持克制的 MVP 边界**：聚焦游戏本地化翻译与润色，不引入通用 Agent 工具循环、RAG 向量检索、MCP 客户端或复杂多模态流水线。
- **可测、可演进的分层**：构建离线 `HttpServer` + `.jsonl` 轨迹回放测试矩阵与真实端点冒烟基线，确保协议、传输、上下文、提示词与设置持久化彼此正交解耦。

---

## 关键决策与架构取舍

### 1. 模块包分层与 `util/` 中间编排层

```text
actions/ & intentions/          ← IDE 入口层（动作、意向；开启总开关与功能开关后始终可见）
        ↓
util/                           ← 领域编排层（如 ParadoxLocalisationAiManager，后续可按需增设组件子包）
   ├── context/                 ← 上下文注入（AiContextManager + 可开关 AiContextContributor）
   ├── prompts/                 ← 提示词组装（英文静态资源 loadText + 受控 {{var}}）
   └── providers/               ← 三层契约（AiProtocol → AiProviderPresets/自定义实例 → AiModelDescriptor）
        ↓
transport/                      ← JDK HttpClient + ProxyService + SSE/NDJSON 读取与流解码
model/                          ← 协议中立请求/流事件/错误契约 + 领域请求/结果模型
settings/ (路线 A 垂直自包含)    ← SerializablePersistentStateComponent + 异步 PasswordSafe + UI
```

- **采用 `util/` 对齐 `lang.util`**：废除空接口 `AiService`、带状态基类 `ManipulateLocalisationAiService` 以及语义混杂的 `services/` 与 `manipulation/`。高层领域编排器（如 `ParadoxLocalisationAiManager`）收归 `icu.windea.pls.ai.util`，与全仓 `lang.util` 存放 `*Manager` 的习惯保持一致；后续随功能增加，可在 `util/` 下按需新增面向特定组件的子包。

### 2. 路线 A 设置归属与命名契约

- **垂直模块自包含**：依据 [plugin-settings-refactor-and-redesign.md](../proposals/plugin-settings-refactor-and-redesign.md) 确立的路线 A，`AiSettings`、`AiSettingsConfigurable`、异步凭据辅助类与嵌套不可变状态模型统一归入 `icu.windea.pls.ai.settings`，并在 `chronicle-ai.xml` 中注册 `<applicationConfigurable id="chronicle.ai" ...>`。
- **`Ai*` vs `Chronicle*Bundle` 命名契约**：`ai.settings` 包内设置相关类统一使用 `Ai*` 前缀（如 `AiSettings`、`AiSettingsConfigurable`、`AiProviderSettings`、`AiModelSettings`），仅保留位于模块根包下的资源束类 `ChronicleAiBundle` 沿用插件级 `Chronicle*` 前缀。
- **跨设置页路由解耦**：`base.settings.ChronicleIntegrationSettingsConfigurable` 跳转至 AI 设置页时，改为调用 `OptionsService.select("chronicle.ai")`，解除 `base` 模块对 `ai` 模块 UI 类的反向依赖。

### 3. 三层 `Protocol -> Provider -> Model` 契约

- **固定 4 种协议（`AiProtocol`）**：`OPENAI`（Chat Completions）、`ANTHROPIC`（Messages）、`GOOGLE`（Gemini `generateContent` / `streamGenerateContent`）、`OLLAMA`（本地原生 `/api/chat` 与 `/api/tags`）。无状态 `AiProvider` 按协议分派请求构建、鉴权头组装、模型列表拉取与响应解析，所有配置均作为不可变入参传入，避免实现侧持有可变缓存状态。
- **预设集中于单文件（`AiProviderPresets.kt`）**：内置预设集中声明在单一文件，涵盖国外主力官方（OpenAI、Anthropic、Google）、国内主力官方（DeepSeek、Kimi、GLM 等）、主流聚合中转（OpenRouter、AIHubMix）以及本地 Ollama，携带 `defaultBaseUrl`、候选环境变量名列表（如 `OPENAI_API_KEY`、`DEEPSEEK_KEY` / `DEEPSEEK_API_KEY`）与可选 `consoleUrl` / `billingUrl` 元数据；用户可基于 4 种协议自由衍生自定义渠道。
- **不硬编码默认模型 + 启发式快速模型选择（`AiModelSelector`）**：彻底废除按 IDE 界面语言猜写特定厂商与过时模型名的做法。支持从远端 `/models` 或 `/api/tags` 异步拉取并筛选模型，保留手动填写兜底；同时内置轻量启发式选择器 `AiModelSelector`，按 `flash` / `mini` / `nano` / `haiku` / `lite` 轻量标记优先、版本号最新的规则辅助快速推荐与测试自动选型。

### 4. 扁平 `@Serializable` 配置与状态模型

- **扁平 `data class` + `AiProtocol` 枚举**：状态持久化采用 `SerializablePersistentStateComponent` + 扁平 `@Serializable data class` 与 `AiProtocol` 枚举，不引入 `sealed class` 多态序列化，避免类型鉴别器字段与默认字段演进在 IntelliJ XML 序列化层引发脆弱性。
- **干净切换策略**：全新 `@State` 采取干净切换策略，不编写针对旧 `PlsAiSettings` 的 XML 迁移器；API Key 统一按稳定端点 ID 通过异步 `PasswordSafe` 读写，并显式支持环境变量覆盖。

### 5. 独立 `context/` 与缓存友好的 `prompts/`

- **独立上下文注入（`icu.windea.pls.ai.context`）**：由 `AiContextManager` 在 `readAction` / `smartReadAction` 内调度可独立开关的 `AiContextContributor`（游戏类型/Mod 元信息、命名空间线索、邻近条目窗口、其他语言参考文本、按需扫描的富文本语法提示、以及替代旧版记忆窗口的“上一批次末对锚点”），执行去重、排序与总字符预算控制，**严禁跨网络 IO 持读锁**。
- **废除模板引擎并服务 Prompt Caching**：删除自研模板引擎及重复 `_zh.md` 资源，仅保留规范英文静态片段，通过轻量 `loadText` 与受控 `{{var}}` 替换及 Kotlin 侧结构化拼装完成。将静态角色定位、输出规范与禁令置于 System Prompt 最前部以命中各厂商前缀缓存，变化频度渐增的上下文、语法说明与待处理条目置于后部并用 XML 标签隔离。

### 6. JDK `HttpClient` 传输层、流解码与重试边界

- **纯协程非阻塞传输（`icu.windea.pls.ai.transport`）**：基于 JDK `HttpClient.sendAsync` 结合 `ProxyService.resolve(uri)` 与 `kotlinx.coroutines.future.await()` 发起请求；流式请求使用 `callbackFlow`，协程取消或异常退出时立即 `future.cancel(true)` 并关闭响应体输入流，防止读取线程与连接泄漏。
- **三段式流解码与 WHATWG SSE 规范边界**：传输读取（按行分帧输出 `SseEvent` 或 Ollama NDJSON 原始 JSON 行）→ 协议级有状态 `AiStreamDecoder`（4 种协议各自实现）→ 统一 `AiStreamChunk` 密封事件（收敛为 `TextDelta`、`ThinkingDelta`、`Usage`、`Finish`、`Error`）。其中 `SseParser` 遵循 WHATWG HTML Living Standard（Server-Sent Events）以下细则：首行可选剥离 UTF-8 BOM（`\uFEFF`）、`trimEnd('\r')` 兼容 `CRLF`、`:` 开头行作注释忽略、冒号后至多剥离 1 个前导空格、无冒号行视作值为空的字段名、多行 `data:` 按 `\n` 拼接、`id:` 含 `\u0000` 时按规范忽略（否则跨帧持久保留）、`retry:` 仅接受非负十进制整数（非法或负值保留先前有效值）。同时有两处明确的工程取舍：`dispatch()` 每次派发事件后主动重置 `currentRetry = null`，使 `SseEvent.retry` 仅反映当前事件帧是否显式下发重连间隔；`flush()` 在流 EOF 时主动冲刷尚未以空行结束的尾部事件（区别于 WHATWG 标准对无尾空行尾帧的丢弃策略），用以兼容部分省略末尾空行的 LLM 聚合网关。
- **错误体递归提取与默认 3 次退避重试**：定义 `AiHttpException` 与 `AiError` 密封分类，利用 `JsonService` 从非 2xx JSON 错误体递归提取 `error` / `detail` / `message` / `description`；流式与单次调用默认启用 3 次可重试退避（仅针对网络错误、超时、408/429 与 5xx 等 `isRetryable` 故障），并严格放行 `CancellationException`（禁止使用普通 `runCatching` 吞掉取消信号）。

### 7. Phase 5 架构收敛：垂直 `ai.localisation` 分包与组件去单例

- **垂直领域分包（方案 A）并撤掉 `ai.util` 与 `ai.model.results`**：
  - 将 `AiResult` 上提打平至 `icu.windea.pls.ai.model`，将 `LocalisationAiResult` 迁入 `icu.windea.pls.ai.localisation.model`，移除空的 `ai.model.results` 与 `ai.util`。
  - 入口路径收敛：`ai.actions.localisation` → `ai.localisation.actions`、`ai.intentions.localisation` → `ai.localisation.intentions`（保留短类名不变，维持 `intentionDescriptions/` 与资源束键兼容），并同步更新 `chronicle-ai.xml`。
  - 本地化编排与辅助全面迁入 `ai.localisation`：`ParadoxLocalisationAiManager` → `LocalisationAiManager`、`ParadoxLocalisationAiModels` → `LocalisationAiOptions` / `LocalisationAiRequest` / `LocalisationAiSummary`、`ParadoxLocalisationAiUiSupport` → `LocalisationAiUiSupport`、`ParadoxLocalisationRichTextValidator` → `LocalisationRichTextValidator`，提示词与本地化上下文分别收归 `ai.localisation.prompts`（`LocalisationAiPromptManager`）与 `ai.localisation.context`。
  - 通用层纯化：`ai.context` 移除 `ParadoxLocalisationManipulationContext` 硬编码依赖，`AiContextSection` 改为开放标识模型（`data class(id, order)`），`AiContextRequest` 与 `AiContextOptions` 抽象为通用契约；`ai.prompts` 仅保留通用 `AiPromptLoader` 与 `AiPromptMessages`。
- **组件去单例与 Manager 边界**：
  - Manager（`AiContextManager`、`LocalisationAiManager`、`LocalisationAiPromptManager`、`AiAuditManager`）与静态门面/注册表（`ChronicleAiBundle`、`AiProviders`、`AiProviderPresets`、`AiErrorParser`、`AiCredentialManager`、`AiSettingsOperations`、`LocalisationAiUiSupport`）保持 `object` 单例，并在核心方法支持可选参数注入自定义组件实例/列表。
  - 组件与策略实现（6 个本地化 `AiContextContributor`、4 个 `AiProvider`、各 `AiAuditSink`、`LocalisationRichTextValidator`、`AiModelSelector`、`AiTokenEstimator`）统一改为可构造注入的 `class`，并在各自 `companion object` 提供 `DEFAULT`（`AiProvider` 支持注入 `AiHttpTransport`）。
- **既有通用多类型单文件处理边界**：本轮优先保障新建 `ai.audit` 与重组后的 `ai.localisation` 保持主类型单文件清晰组织；既有通用文件（如 `AiSettings.kt`、`AiErrors.kt`）的多类型拆分留待后续迭代按需推进。

### 8. `ai.audit` 审计基础设施与 Debug 日志细化

- **扩展存储根目录**：在 `ChronicleDataPathService` 与 `ChronicleDataPathServiceImpl` 新增 `aiAuditPath`（`~/.windea/chronicle/ai-audit`）。
- **独立审计包（`icu.windea.pls.ai.audit`）**：包含不可变 `AiAuditOptions`、`AiAuditSink`（`FileAiAuditSink`、`ConsoleAiAuditSink`、`CompositeAiAuditSink`）、`AiAuditSession` 与 `AiAuditManager`。默认按 `{taskName}@{uuid}` 划分会话目录，输出 `session.json`、`session.log` 与 `chunks/<001>/`（`metadata.json`、`context.json`、`system-prompt.md`、`user-prompt.md`、`thinking.txt`、`output.txt`）；强制对 URL/headers/error 脱敏，写盘失败仅记录 `warn` 不阻断主流程。
- **设置项与日志边界**：`AiSettings` 新增默认关闭的 `enableAudit: Boolean = false`（仅暴露开关，不暴露会话目录格式定制）；全程不引入 `trace` 级别，`info` 补全 `provider`/`model`/汇总 `AiUsage`/告警计数，`debug` 补全传输细节、激活上下文贡献者、模型拉取/选型及长度/token/脱敏预览（全量 Prompt 与原始输出交由按需审计落盘）。

### 9. Phase 6：引用解析上下文注入与多游戏测试数据集

- **参数与封装变量解析贡献者（`LocalisationParameterResolutionContextContributor`）**：在读锁作用域内扫描当前批次的 `ParadoxLocalisationParameter`（兼容 `$PARAM|G$` 等格式修饰符）与封装变量引用（`$@sv$`，`resolveScriptedVariable()`）。对普通参数按键名解析目标本地化条目，支持有界递归级联展开（配合访问键/名称防环栈与默认深度上限 `maxResolutionDepth = 2`），未解析参数静默跳过不阻断执行。
- **概念引用双路径解析贡献者（`LocalisationConceptResolutionContextContributor`）**：
  - **Stellaris 概念命令路径**：识别 `ParadoxLocalisationConceptCommand`（`['concept']` / `['concept', text]`），结合 `ParadoxGameConceptManager.get(...)`（支持主名与 `alias`）、`tooltip_override` 与 `ParadoxDefinitionManager.getRelatedLocalisations(...)` 提取关联本地化文本。
  - **通用命令路径（Vic3 / EU5 等）**：识别 `ParadoxLocalisationCommandText` 上的 `localisation_links` 引用（如 `[Concept('...', '...')]` 解析得到的 `game_concept` 定义），按 `ParadoxDefinitionManager.getRelatedLocalisations(...)` 提取对应 `$` / `game_concept_$` 等本地化文本。
- **精简进阶配置与语言优先级策略**：在 `AiContextSettings` / `LocalisationAiContextOptions` 新增 5 项默认开启的精简配置：`includeParameterResolutions = true`、`includeConceptResolutions = true`、`maxResolutionDepth = 2`、`maxResolvedReferences = 8`、`preferPreferredLocaleForReferences = true`；语言回退策略支持在“优先 `ParadoxLocaleManager.getPreferredLocaleConfig()`”与“优先当前上下文语言再回退”之间切换（底层显式枚举候选语言并跳过全无匹配时回退至任意可用语言）。
- **多游戏测试数据集与非实现边界**：扩展 `stellaris_localisation/`（补充 `event`、`game_concept`、`building`、`job`、`ascension_perk` 与 `.config/stellaris/` 规则）并新建 `hoi4_localisation/`、`vic3_localisation/`（使用美式拼写 `localization/` 与 `localisation_links.cwt`），暂不实施基于 `ParadoxLocalisationService.resolveRelatedDefinitions` 的反向关联策略。

### 10. Phase 7：跨语言泄露防护、Locale 格式对齐、审计 `input.txt`、润色矩阵与中转站选型

- **跨语言参考泄露防护与自引用复核**：
  - `LocalisationOtherLocaleContextContributor` 同时排除 `sourceLocaleId` 与 `request.targetLocale?.name`（`localeId == sourceLocaleId || localeId == targetLocaleId`），确保翻译场景绝不将目标语言同键译文泄入 `<context>`；排除 source 与 target 后，尊重 `preferPreferredLocaleForReferences` 对剩余候选语言排序，并补充第三语言对照翻译正向测试。
  - `LocalisationParameterResolutionContextContributor` 复核自引用及闭环边界（校验 `resolvedProp == property` 与 `resolvedProp.name in guardStack`），防止自引用或互引用条目泄出自身的目标语言文本。
- **Prompt 与 Context 元信息 Locale 格式对齐**：
  - 复用 `CwtLocaleConfig.presentableText`（`id (text)`）抽取出共享格式化 helper，供 `LocalisationAiPromptManager` 与 `LocalisationMetadataContextContributor` 共用；保持 `ChronicleDocBundle.properties` 既有文案不动以免影响非 AI 快照测试。
  - `translate-task.md` 在 `<task>` 中同步支持 `Source locale`（当上下文提供了 `sourceLocale` 时输出 `id (text)`，缺省时整行省略）与 `Target locale`；`polish-task.md` 同步支持按需 `Locale: id (text)` 标注，`LocalisationAiManager` 从当前文件解析 `sourceLocale` 并传入提示词构建链路。
- **审计增补 `chunks/<001>/input.txt`**：
  - `AiAuditChunkRecord` 新增 `inputText: String = ""`，`LocalisationAiManager` 在流式写入 `newText` 之前捕获原始待处理条目文本（与 `user-prompt.md` `<entries>` 块一致），经 `AiAuditSession` 脱敏后由 `FileAiAuditSink` 落盘为 `chunks/<001>/input.txt`，便于与 `output.txt` 直接对照。
- **矩阵覆盖 `POLISH` 与中转站选型策略**：
  - 在 `LocalisationAiOfflineMatrixTest` 与 `LocalisationAiMatrixTest` 中将 `LocalisationAiOperation.POLISH` 纳入多游戏/多提供商矩阵（核验 `localisation-polishing@<uuid>` 审计目录与 `input.txt`/`output.txt`）。
  - `AiProviderPreset` 与 `AiProviderOptions` / `AiProviderSettings` 新增并透传 `isAggregator: Boolean = false`（`openrouter`、`aihubmix` 设为 `true`）。`AiModelSelector` 将 `"luna"` 纳入 `fastKeywords`，并支持 `isAggregator` 排序：`isChatCapable` → `isNonReasoning` → 厂商家族优先级（`deepseek` → `gpt` → `claude` → `gemini` → 其他）→ `isFast` → 版本号降序 → `isStable` → 日期降序 → `id` 字典序。

### 11. Phase 8（后续修订 1）：配置持久化修复、交互反馈优化、分块上限上调与模型思考/能力元数据

- **根因诊断与修复：`AiSettings` 设置持久化丢失**：
  - **问题根因**：`AiSettingsConfigurable.apply()` 原先直接调用 `AiSettings.getInstance().loadState(newState)`；对于 `SerializablePersistentStateComponent`，`loadState` 用于平台反序列化注入状态而不递增 `stateModificationCount`，导致 IntelliJ 配置存储认为状态未脏而不落盘 `paradox-language-support.xml`。
  - **修复方案**：改为调用 `AiSettings.getInstance().update { newState }`（内部委托 `updateState` 递增修改计数），并在 `AiSettingsPersistenceTest` 补充 `stateModificationCount` 递增回归断言。
- **修复 Add Provider 弹窗定位与关键选项 `contextHelp`**：
  - `ToolbarDecorator.setAddAction` 改用 `button.preferredPopupPoint`（回退至 `JBPopupFactory.getInstance().guessBestPopupLocation(providerList)`）并调用 `popup.show(targetPoint)`，修复在设置对话框顶部左上角弹出的问题。
  - 在 `AiSettingsConfigurable` 中仅对核心功能与开关项（主开关、功能开关、上下文总开关、引用解析开关）补充简洁 `contextHelp` 说明，避免在数值参数上堆砌冗长帮助。
- **后台进度 `Thinking...` 与分块索引提示**：
  - 在 `icu.windea.pls.ai.localisation.model` 新增 `LocalisationAiProgressStage`（`STARTING`、`THINKING`、`STREAMING`）与 `LocalisationAiProgressEvent(chunkIndex, totalChunks, stage)`。
  - `LocalisationAiManager.execute` / `streamInternal` 新增可选 `onProgress: suspend (LocalisationAiProgressEvent) -> Unit = {}` 回调，按分块与阶段切换（`STARTING` → 首个 `ThinkingDelta` 触发 `THINKING` → 首个 `TextDelta` 触发 `STREAMING`）做去重上报，避免逐 token 刷新拖慢 UI；同步接入全部 3 个 `actions/` 与 6 个 `intentions/` 的 `reportRawProgress`。
- **上调默认分块阈值与配置默认值去重**：
  - 将 `LocalisationAiOptions` 默认阈值上调至 `DEFAULT_CHUNK_MAX_ENTRIES = 100`、`DEFAULT_CHUNK_MAX_CHARS = 24_000`、`DEFAULT_CHUNK_MAX_ESTIMATED_TOKENS = 6_000`；消除 `AiSettingsConfigurable.DraftModel` 中的重复常量定义，统一复用各领域 `Options` 默认常量，并同步放宽设置面板分块上限（`1..2_000` / `100..1_000_000` / `50..500_000`）。
- **`AiThinkingLevel`、`AiModality`、模型元数据流转与保守最低思考参数下发**：
  - 在 `icu.windea.pls.ai.providers` 新增 `AiThinkingLevel`（`AUTO`、`NONE`、`MINIMAL`、`LOW`、`MEDIUM`、`HIGH`）与 `AiModality`（`TEXT`、`IMAGE`、`AUDIO`、`VIDEO`，默认 `setOf(AiModality.TEXT)`）。
  - 在 `AiModelDescriptor`、`AiModelSettings` 与 `AiModelOptions` 统一补全 `supportsThinking`、`supportedThinkingLevels`、`thinkingLevel`、`contextLength`、`inputModalities`、`outputModalities`；新增共享工厂 `AiModelSettings.fromDescriptor(...)` 修复 `AiSettingsConfigurable` 与 `AiSettingsDialogs` 添加/拉取模型时丢弃能力元数据的缺陷，并在提供商模型列表与 `AiModelDialog` 展示并允许编辑 `thinkingLevel`。
  - 升级 4 协议 `AiProvider.parseListModelsResponse` 与 `OllamaProvider.listModels`（增量探测 `/api/show` 获取 `capabilities` 与 `context_length`，异常或非 JSON 回退列表元数据且始终放行 `CancellationException`），叠加保守的模型家族能力推断，并在 `buildChatRequest` 中对默认 `thinkingLevel == AiThinkingLevel.AUTO` 下发各厂商/版本允许的安全最低思考参数（避免对仅支持最低 `low` 的 `Gemini 3.7+/4.x` 误传 `minimal` 或对不支持 `reasoning_effort` 的中转站/DeepSeek 端点误传参数导致 HTTP 400）。

### 12. Phase 9（后续修订 2）：进度显示精简对齐、DeepSeek 思考控制修复与设置持久化根治

- **近 7 笔人工修订复核与进度状态优化**：
  - 清理 6 个本地化 Intention 中 `val processed =  processedRef.incrementAndGet()` 的多余空格，并补充针对 `LocalisationAiSummary.hasWarnings()`、`CwtLocaleConfig.presentableText` 与进度格式化逻辑的单元测试；统一 `settings.ai.general.comment.*` 文案前缀层次。
  - 精简与实时化后台进度展示：主文本 `rawReporter.text` 仅在 `totalChunks > 1` 时追加分块序号（如 `(1/2)`），单块（`totalChunks <= 1`）时省略 `(1/1)`；在 `actions/` 开始处理文件时即更新 `rawReporter.details`（单文件时按条目实时刷新，多文件时仅按文件计数避免与分块维度混淆），在 `intentions/` 中于开始与逐条完成时实时刷新当前键与进度。
- **DeepSeek 思考能力探测与控制字段修复**：
  - **问题排查**：DeepSeek 官方新一代模型（`deepseek-flash`、`deepseek-chat`、`deepseek-v4*`、`deepseek-reasoner`）默认启用思考（`high` effort）；此前 `AiModelCapabilities` 未将混合思考模型识别为 `supportsThinking = true`，且当 `/models` 的 `supported_parameters` 未包含 `"reasoning"` 时可能将其压回 `false`，同时 `OpenAiProvider` 对 DeepSeek 一律跳过思考控制字段导致实测大量产出 `reasoningTokens`。
  - **修复方案**：区分 DeepSeek 混合思考模型（`[NONE, LOW, HIGH]`，默认 `AUTO` 取 `NONE`）与纯推理模型（`[LOW, HIGH]`，默认 `AUTO` 取 `LOW`）；`inferDescriptor` 优先保留已知家族的思考支持判定；`OpenAiProvider.buildChatRequest` 对 DeepSeek 混合模型在 `AUTO`/`NONE` 时发送 `"thinking": {"type": "disabled"}`，在 `MINIMAL`/`LOW` 发送 `"thinking": {"type": "enabled"}` + `"reasoning_effort": "low"`，在 `MEDIUM`/`HIGH` 发送 `"thinking": {"type": "enabled"}` + `"reasoning_effort": "high"`（纯推理模型安全回退 `LOW`，不发非法 `disabled`；OpenRouter 渠道按兼容 `reasoning_effort` 下发）。
- **彻底根治设置重启重置（`ChronicleAiSettings` 未写入 `paradox-language-support.xml`）**：
  - **排查发现**：对比沙箱 `config_runIde/options/paradox-language-support.xml` 与 `idea.log` 发现，在两次连续 `runIde` 会话中，同文件的 `PlsSettings`/`PlsConfigSettings`/`PlsProfilesSettings` 均正常落盘，而开启并成功使用 DeepSeek 后正常退出的会话仍完全未向 `paradox-language-support.xml`（或 `app-internal-state.db`）写入 `<component name="ChronicleAiSettings">`。反编译 IDEA `263` `StateStorageBaseKt.serializeState`、`KotlinxSerializationBinding` 与 `ComponentInfoKt` 显示，`SerializablePersistentStateComponent` 在真实 IDE 插件运行期会经平台 `KotlinxSerializationBinding`（平台侧 `Json` + `SerializersKt.serializer(Type)` 与插件随附 `kotlinx-serialization` JAR 跨类加载器边界）及 `SettingsController.doSetItem` 路由；而测试环境 `BasePlatformTestCase` 无插件类加载器隔离且无 `SettingsSync` 控制器，因而单靠 `serialize(service.state)` 或内存测试未能暴露。
  - **Phase 9 临时止血方案**：暂将 `AiSettings` 从 `SerializablePersistentStateComponent<State>` 退回为 `PersistentStateComponentWithModificationTracker<Element>` + 内部 `JsonService`（`<state><![CDATA[...]]></state>`），并用真实 `AiSettingsConfigurable` + `saveSettings` 写盘测试锁定。

### 13. Phase 10（后续修订 3）：类加载器冲突根治、`DraftModel` 移除、`AiModelCapabilities` 拆解与进度统一

- **依赖类加载器冲突根治与恢复 `SerializablePersistentStateComponent<AiSettings.State>`**：
  - **最终根因确认**：通过平台源码进一步确认先前 `runIde` 丢盘的直接原因：`build.gradle.kts` 中以 `implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")` 声明依赖，导致 `1.13.0` 的 JAR 被打入插件分发包 `lib/`；由于 `PluginClassLoader` 对 `kotlinx.*` 采用 self-first 加载策略，而 IDEA `263` 平台内置 `kotlinx-serialization 1.11.0`，平台侧 `createRootBinding` 使用平台类加载器加载的 `@Serializable` 注解检查插件 `AiSettings.State` 时无法匹配插件自携带版本，判定返回 `false` 后静默降级为 `BeanBinding`（因不可变 `State` 无 setter 而在落盘时被忽略；扁平类加载器的 Gradle 单测未隔离出两份注解类而未暴露）。
  - **重构方案**：在 `build.gradle.kts` 将 `kotlinx-serialization-json` 改为 `compileOnly("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")` 与平台运行时 `1.11.0` ABI 对齐，彻底杜绝分发包 `lib/` 夹带 `kotlinx-serialization-*.jar`；将 `AiSettings` 迁回原生 `SerializablePersistentStateComponent<AiSettings.State>(State())`（移除 `Element`/手工 CDATA 退回代码，统一经 `updateState` 更新），并在 `buildPlugin` 显式校验产出 ZIP 不含 `kotlinx-serialization-*` JAR，配合真实 `saveSettings(forceSavingAllSettings = false)` 写盘与 `deserializeAndLoadState` 端到端重加载验证。
- **彻底移除 `DraftModel`，直接复用 `AiSettings.State`**：
  - 删除 `AiSettingsConfigurable` 中的 `DraftModel` 镜像类、`loadFrom` 与 `toState`，改用单个不可变工作副本 `private var state: AiSettings.State` 及精简 `updateFeatures`/`updateContext`/`updateBehavior` 辅助函数，通过 Kotlin UI DSL getter/setter 直接双向绑定字段与 `referenceLocales` 逗号文本；`isModified()`、`apply()` 与 `reset()` 直接基于 `state` 与 `AiSettings.getInstance().state` 比较和提交。
- **消除“实现泄露”，彻底拆解 `AiModelCapabilities.kt`**：
  - 移除 `AiModelCapabilities.kt`（450+ 行中心化分支单体）；引入轻量策略接口 `AiModelDialect`（`providers/dialects/` 下拆分为 `DeepSeekModelDialect`、`OpenAiModelDialect`、`ClaudeModelDialect`、`GeminiModelDialect`、`QwenModelDialect`，采用 `class` + `companion object { val DEFAULT }`）；各协议适配器（`OpenAiProvider`、`GoogleProvider`、`AnthropicProvider`、`OllamaProvider`）各自内聚其协议载荷解析与思考控制逻辑并支持注入方言链，`AiProvider` 提供通用 `inferModelDescriptor`、`requiresApiKeyByDefault` 与 `withTransport(transport)` 契约。
  - 清理外溢硬编码：`AiProviders.get(protocol, transport)` 去除 `when (protocol)` 改走注册表 + `withTransport`；`AiSettingsOperations` 与 `LocalisationAiUiSupport` 去除 `protocol != AiProtocol.OLLAMA` 特判改用 `preset?.requiresApiKey ?: adapter.requiresApiKeyByDefault`；`AiSettingsDialogs` 改调 `AiProviders.get(protocol).inferModelDescriptor(...)`；`AiModelSelector` 抽离不可变 `AiModelSelectionOptions`（含 `DEFAULT`）仅保留纯通用选型算法。
- **统一 AI 与非 AI 本地化 Action / Intention 的状态指示与资源束边界**：
  - 将共享进度格式化方法（`formatProgressText`、`formatProgressDetails`、`formatEntryProgressDetails`）及共享状态通知构造逻辑沉淀至 `ParadoxLocalisationManipulationService`，并将批处理/逐条进度骨架与 `Revert`/`Reapply` 通知收归 `ManipulateLocalisationActionBase` 与 `ManipulateLocalisationIntentionBase`。
  - 全部 3 个非 AI Action 与 3 个 AI Action 统一初始化 `fraction(0.0)`、文件开始即更新 `details`、单文件模式按条目刷新，以及多文件仅按文件计数；全部异步非 AI Intention 从单行 `itemStep` 升级为与 AI Intention 对齐的 `text` + `details(key (idx/total))` + `fraction`；理顺 `ChronicleBundle`（共享 `manipulation.localisation.*` 步骤/命令与非 AI Action）、`ChronicleIntentionBundle`（非 AI Intention）与 `ChronicleAiBundle`（AI 功能及 AI Action/Intention 状态文案）职责边界，消除 AI Intention 混用 `ChronicleIntentionBundle` 状态文案的问题并补充测试。

### 14. Phase 11（后续修订 4）：数据夹具去模组根、JSON 通用下沉、语义化设置状态与官方参考文档

- **本地化测试夹具修复与保持 `ParadoxLocalisation.Text.flex` 克制不动**：
  - 修复 `src/test/testData/ai/hoi4_localisation/` 下中/英文第 8 行 `£command_power$emp_imperial_decree_term$` 缺失结束标记 `£` 的笔误，使其符合当前通用词法规则并消除诊断告警。
  - **审慎边界（不回改核心词法）**：`ParadoxLocalisation.Text.flex` 目前在全游戏类型间共享同一 `£...£` 图标结束规则，且 `construct_icons.test.yml` 等负向词法测试明确依赖“缺结束 `£` 报错”；按游戏类型差异化引入 `ParadoxSyntaxConstraint` 或放宽 `ICON_END` 影响全语言解析快照与语义解析，因此本轮保持 `ParadoxLocalisation.Text.flex` 不动，并将该演进纳入后续事项清单（关联 [localisation-syntax-advanced-rich-text.md](../proposals/localisation-syntax-advanced-rich-text.md) 与 [ideas.md](../ideas.md)）。
- **清理 `testData/ai/` 模组描述符并统一矩阵夹具至 `ParadoxRootInfo.Injected`**：
  - 移除 `testData/ai/` 下用于测试数据集的 `descriptor.mod` 与 `.metadata/metadata.json`（保留各自 `.config/<gameType>/` 规则目录），避免使用 IDE 打开本仓库时将测试数据目录误识别为实际模组根目录（与仓库内其余仅含 `.config/` 的测试目录保持一致）。
  - 简化 `AiTestMatrixSupport`：移除 `expectedModName` 字段与磁盘描述符检测 `resolveDatasetRootInfo`，统一使用 `createRootInfo(dataset.gameType)`（`ParadoxRootInfo.Injected`）装载测试数据集；同步调整 `LocalisationAiDatasetContextTest`（改验 `ParadoxRootInfo.Injected` 与各游戏上下文提取），并在 `LocalisationAiContextTest` 增加纯粹的内存态 `ParadoxRootInfo.Mod` 单测（不写磁盘 `descriptor.mod`）锁住 `- Mod:` 元信息注入逻辑。
  - **审慎边界（暂不全局改造生产 `Injected` 兼容）**：`ParadoxRootInfo.Injected` 在生产路径上与 `resolveFileInfo`、`SearchScope`、`isEquivalent` 等机制的全面梳理涉及核心分析底座，不适合在本轮重构中顺手强改，已记录为后续专门评估项。
- **`AiProviderPreset.docsUrl` 与协议/提供商/方言官方文档 KDoc 补全**：
  - 为 `AiProviderPreset` 新增可选字段 `docsUrl: String? = null` 并在 `AiProviderPresets` 中为 10 个内置预设补齐官方门户或 API/思考文档链接；为 `AiProtocol`、`AiProvider` 及其 4 个协议实现、`AiModelDialect` 及其 5 个厂商方言类、以及 `AiProviderPreset`/`AiProviderPresets` 补全 KDoc，明确附上各厂商 API 与思考控制参数官方文档链接，便于维护协议与参数演进。
- **下沉通用 `JsonObject` 扩展与深合并至 `icu.windea.pls.core.data`**：
  - 将 `AiProviderSupport` 中的 `JsonObject` 类型安全取值与递归深合并逻辑下沉为 `src/main/kotlin/icu/windea/pls/core/data/JsonExtensions.kt`（采用 `getStringOrNull`、`getIntOrNull`、`getBooleanOrNull`、`getObjectOrNull`、`getArrayOrNull`、`getStringListOrNull` 与 `deepMerge`，契合 `core` 包扩展命名风格并避免窄短命名与未来标准成员冲突）。
  - 在 `JsonService` 新增安全空值入口 `readObjectOrNull(text: String?, options: JsonOptions = JsonOptions.DEFAULT)`，统一接管原 `AiSettings.parseExtraBodyOrNull` 与 `AiProviderSupport.decodeJsonObjectOrNull` 并消除重复解析逻辑；`AiProviderSupport` 仅保留 AI 协议相关的端点拼接、请求头合并、请求体拼装与系统提示词汇总逻辑。
- **收敛 `AiSettings` 写状态 API 并去除持久化测试 `@ApiStatus.Internal` 调用**：
  - **写状态接口权衡**：`SerializablePersistentStateComponent.updateState` 为 `protected`；与仅含少量平铺字段的 `ParadoxDeclarativeHintsSettings` 不同，`AiSettings`（原 `AiSettings.State`）为带多处领域投影的嵌套不可变 `@Serializable` 结构（由设置面板整体应用保存，及在快速弹窗切换默认渠道/模型），开放泛化 `update(transform)` 等于对外透传 `updateState` 且不利于约束变更边界。本轮将其收敛为明确语义方法 `save(newState)` 与 `updateDefaultSelection(providerId, modelId)`。
  - 在 `AiSettingsPersistenceTest` 中移除 `@ApiStatus.Internal` 的 `com.intellij.configurationStore.deserializeAndLoadState`（以及检查其他内部 serialization API），改用 `com.intellij.configurationStore.deserialize` 结合 `loadState` / `serialize` / `saveSettings` 验证 XML 往返，保持持久化测试无内部 API 依赖告警。

### 15. Phase 12（后续架构收敛与组件隔离，`9132a20954` ~ `0a70aa480a`）

维护者在 Phase 11 之后继续完成了包结构单数化、组件实现隔离、注册表与支撑工具拆解，以及设置服务与设置数据模型的彻底分离：

- **通用模型拆分与支撑工具外提**：
  - 从既有模型/流契约文件中独立拆出单主类型文件：`AiRole`（自 `AiMessage.kt`）、`AiFinishReason`（自 `AiStreamChunk.kt`）、`AiStreamFraming`（自 `AiStreamDecoder.kt`）、`LocalisationAiProgressStage`（自 `LocalisationAiProgressEvent.kt`）以及 `LocalisationAiPromptModels`（汇总 `LocalisationAiOperation` 与 `LocalisationPromptEntry`）；同时将 `AiPromptLoader` 重命名为 `AiPromptManager`。
  - 从 `AiProvider` 与 `AiModelDialect` 抽出辅助工具与中间模型：`AiProviderSupport`、`AiModelDialectModels` 与 `AiModelDialectSupport`。
- **组件实现目录隔离与注册表收敛**：
  - 将各领域组件的具体实现移入独立实现子包：协议适配器迁入 `ai.provider.providers/`、内置预设迁入 `ai.provider.presets/`、模型方言迁入 `ai.provider.dialects/`、SSE/NDJSON 流解码器从提供商文件剥离并迁入 `ai.transport.decoders/`、本地化上下文贡献者迁入 `ai.localisation.context.contributors/`。
  - 新增并统一 `*Registry` 组合与分派入口：`AiProviderRegistry`（取代 `AiProviders`）、`AiProviderPresetRegistry`（从预设定义集中分离）、`LocalisationAiContextContributorRegistry`（替代原 `LocalisationAiContextContributors`，接口基类收敛为 `LocalisationAiContextContributor`）。
- **子包单数化收敛**：
  - `ai.providers` → `ai.provider`、`ai.prompts` → `ai.prompt`、`ai.localisation.prompts` → `ai.localisation.prompt`，与既有 `ai.audit`/`ai.context`/`ai.model`/`ai.settings`/`ai.transport` 的单数命名风格保持一致。
- **`AiSettings` 与 `AiSettingsService` 彻底分离**：
  - 将 IDE 持久化服务类拆分为独立的 `AiSettingsService`（`SerializablePersistentStateComponent<AiSettings>`，`@Service` / `@State(name = "ChronicleAiSettings")`），保留纯 `@Serializable` 不可变状态模型命名为 `AiSettings`（DTO），彻底消解服务组件与持久化状态结构同名嵌套的耦合；同步微调 `LocalisationAiUiSupport.createPopup` 默认尺寸常量（`600×300`）。

### 16. 当前现状包结构与关键组件总览

```text
icu.windea.pls.ai/
├── ChronicleAiBundle.kt
├── model/                              ← 协议中立模型（AiChatRequest, AiMessage, AiRole, AiStreamChunk, AiFinishReason, AiUsage, AiResult, AiError, AiException, AiTokenEstimator）
├── context/                            ← 通用上下文契约与编排（AiContextContributor, AiContextManager, AiContextModels, AiContextOptions）
├── prompt/                             ← 通用提示词加载与消息结构（AiPromptManager, AiPromptMessages）
├── audit/                              ← 按需脱敏审计基础设施（AiAuditManager, AiAuditSession, AiAuditOptions, AiAuditModels, AiAuditSink 及 File/Console/Composite 实现）
├── transport/                          ← HTTP/代理/重试/流分帧与解码器契约
│   ├── AiHttpTransport.kt / AiHttpTelemetry.kt / AiErrorParser.kt / AiStreamDecoder.kt / AiStreamFraming.kt / SseEvent.kt
│   └── decoders/                       ← OpenAiStreamDecoder, AnthropicStreamDecoder, GoogleStreamDecoder, OllamaStreamDecoder
├── provider/                           ← 三层架构契约、方言契约、支撑工具与注册表
│   ├── AiProtocol.kt / AiProvider.kt / AiProviderRegistry.kt / AiProviderSupport.kt / AiProviderOptions.kt
│   ├── AiProviderPreset.kt / AiProviderPresetRegistry.kt
│   ├── AiModelDialect.kt / AiModelDialectModels.kt / AiModelDialectSupport.kt / AiModelDescriptor.kt / AiModelOptions.kt / AiModelSelector.kt / AiModelSelectionOptions.kt / AiThinkingLevel.kt / AiModality.kt
│   ├── providers/                      ← OpenAiProvider, AnthropicProvider, GoogleProvider, OllamaProvider
│   ├── presets/                        ← AiProviderPresets
│   └── dialects/                       ← OpenAiModelDialect, DeepSeekModelDialect, ClaudeModelDialect, GeminiModelDialect, QwenModelDialect
├── settings/                           ← 路线 A 垂直自包含设置与凭据层
│   ├── AiSettings.kt                   ← 纯 @Serializable 持久化状态模型（含 AiProviderSettings, AiModelSettings, AiFeatureSettings, AiContextSettings, AiBehaviorSettings）
│   ├── AiSettingsService.kt            ← SerializablePersistentStateComponent<AiSettings>（@Service / @State("ChronicleAiSettings")）
│   ├── AiCredentialManager.kt / AiSettingsOperations.kt / AiSettingsConfigurable.kt / AiSettingsDialogs.kt
└── localisation/                       ← 本地化领域垂直自包含包
    ├── LocalisationAiManager.kt / LocalisationAiUiSupport.kt
    ├── actions/                        ← 3 个批量动作
    ├── intentions/                     ← 6 个单条/选区意向
    ├── context/                        ← LocalisationAiContextContributor, LocalisationAiContextContributorRegistry, Models, ResolutionSupport + contributors/（8 个贡献者实现）
    ├── model/                          ← LocalisationAiRequest, LocalisationAiOptions, LocalisationAiResult, LocalisationAiSummary, LocalisationAiProgressEvent, LocalisationAiProgressStage
    ├── prompt/                         ← LocalisationAiPromptManager, LocalisationAiPromptModels
    └── validation/                     ← LocalisationRichTextValidator
```

---

## 执行蓝图与分阶段任务列表

### Phase 1：核心底座落地与离线测试矩阵（当前阶段，旧代码暂并存）

- [x] `icu.windea.pls.ai.model`：落地协议中立核心请求、消息、流事件（`AiStreamChunk`）、Token 用量（`AiUsage`）与错误密封分类（`AiHttpException`、`AiError` 及 `isRetryable` 判定）。
- [x] `icu.windea.pls.ai.providers`：落地 `AiProtocol`、`AiProviderPresets`（单文件集中 presets）、`AiModelDescriptor`、`AiModelSelector`、无状态 `AiProvider` 契约及 4 种协议实现。
- [x] `icu.windea.pls.ai.transport`：落地 `AiHttpTransport`（JDK `HttpClient` + `ProxyService` + 协程取消清理 + 重试退避 + 错误解析）、`SseEvent` 分帧器、NDJSON 读取与 4 套有状态 `AiStreamDecoder`。
- [x] `src/test/kotlin/icu/windea/pls/ai/`：基于 `com.sun.net.httpserver.HttpServer` 与 `.jsonl` 轨迹夹具建立全离线测试套件，覆盖 4 协议请求组装、模型拉取、SSE/NDJSON 分片解码、401/403/429/5xx 错误分类与重试边界、协程取消传播、`AiModelSelector` 与“配置 × 数据集”可复用测试矩阵雏形。

### Phase 2：`context/`、`prompts/` 与 `util/` 领域编排

- [x] 落地 `icu.windea.pls.ai.context`（`AiContextManager` 与首批 `AiContextContributor`，含富文本按需扫描与合成锚点记忆）。
- [x] 落地新 `prompts/` 英文静态资源与类型安全拼装器（`AiPromptManager`），补齐 `{{var}}` 变量一致性校验单测，服务 Prompt Caching 前缀结构。
- [x] 落地 `icu.windea.pls.ai.util.ParadoxLocalisationAiManager`：实现条目数 + 估算字符/token 双阈值分块、单条超长独立成块、以及加固后的 `LocalisationAiResult.fromLine`（围栏剥离、缺失引号容错、越界防护、富文本定界符校验）。

### Phase 3：剥离 `LangChain4J`、`ai.settings` 垂直自包含与入口迁移

- [x] 在 `build.gradle.kts` 中移除 `dev.langchain4j:*` 依赖声明。
- [x] 落地 `icu.windea.pls.ai.settings`（`AiSettings` 基于 `SerializablePersistentStateComponent` + 扁平 `@Serializable` 模型、异步 `PasswordSafe`、默认折叠分组的 `AiSettingsConfigurable`、首轮稳妥方案的 Provider 列表 + `DialogWrapper`、异步“测试连接”与“拉取模型”）。
- [x] 在 `chronicle-ai.xml` 注册 `<applicationConfigurable id="chronicle.ai" ...>`，并将 `ChronicleIntegrationSettingsConfigurable` 跳转改为 `OptionsService.select("chronicle.ai")`。
- [x] 迁移 `actions/` 与 `intentions/` 至新 `ParadoxLocalisationAiManager`（启用即显示入口，配置缺失或调用失败时通过右下角通知提供设置与计费/控制台快捷动作）。
- [x] 清理旧 `services/`、`manipulation/`、`providers/`（旧 `ChatModel*`）、旧模板引擎及 `base.settings` 中的旧 `ChronicleAiSettings*`。

### Phase 4：全链路验证、文档清理与阶段收尾

- [x] 补全并运行“离线矩阵 + `ChronicleAssume.includeAi()` 真实端点冒烟”测试及平台 `AiSettings` XML 持久化往返集成测试。
- [x] 清理 `documents/design/prompt-template-engine.md`，更新 `docs/zh/ai.md`、`docs/en/ai.md`、`CHANGELOG.md`、`documents/notes/roadmap/v3.1.1.md` 及相关提案/索引，并完成全仓 Markdown 内链检查。
- [x] 完成本 ADR 的关键代码位置、实测与打包对比整理（Phase 4 阶段性收尾，待继续验收与后续修订）。

### Phase 5：架构收敛重构、`ai.audit` 审计与日志细化

- [x] 沉淀 Phase 5 蓝图至本 ADR。
- [x] 打平 `ai.model.results` 至 `ai.model`，纯化 `ai.context` / `ai.prompts`，落地垂直领域包 `ai.localisation`（含 `actions`/`intentions`/`context`/`prompts`/`validation`/`model`），同步 `chronicle-ai.xml` 并撤掉 `ai.util`。
- [x] 将组件与策略实现类（贡献者、4 协议提供商、校验器、选型器、估算器、`AiAuditSink`）改为 `class` 并提供 `DEFAULT` 实例，Manager/门面保留 `object` 且支持可选依赖注入。
- [x] 在 `ChronicleDataPathService` 扩展 `aiAuditPath`，落地 `icu.windea.pls.ai.audit`、`AiSettings.enableAudit` 与 `info`/`debug` 日志细化（不引入 `trace`）。
- [x] 迁移测试至新包结构，新增 `AiAuditTest` 与 `ChronicleDataPathServiceTest` 覆盖，在矩阵测试中接入审计输出并验证通过。
- [x] 同步用户文档、`CHANGELOG.md`、`roadmap/v3.1.1.md` 与本 ADR，完成全量测试与 `buildPlugin` 验证。

### Phase 6：引用解析类 `AiContextContributor` 与多游戏测试数据集

- [x] 更新本 ADR 沉淀 Phase 6 设计方案、配置边界与非实现扩展记录。
- [x] 新增 `LocalisationParameterResolutionContextContributor` 与 `LocalisationConceptResolutionContextContributor` 并接入默认贡献者链。
- [x] 在 `LocalisationAiContextOptions`、`AiSettings`、`AiSettingsConfigurable` 与 `ChronicleAiBundle*.properties` 收敛接入 5 项引用解析配置并验证持久化。
- [x] 扩充 `stellaris_localisation/` 并新建 `hoi4_localisation/` 与 `vic3_localisation/` 多游戏测试数据集，补充单测、上下文集成测试与矩阵测试。
- [x] 同步用户文档、`CHANGELOG.md`、`roadmap/v3.1.1.md` 与本 ADR，完成离线测试、可选真实端点验证与 `buildPlugin` 打包检查。

### Phase 7：跨语言泄露防护、格式对齐、`input.txt` 审计、润色矩阵与中转站选型

- [x] 更新本 ADR 沉淀 Phase 7 问题分析、修复方案与任务列表。
- [x] 在 `AiAuditChunkRecord`、`AiAuditSession`、`FileAiAuditSink` 与 `LocalisationAiManager` 增补 `chunks/<001>/input.txt` 审计产物，并在 `AiAuditTest` 验证一致性与脱敏。
- [x] 抽取共享 `CwtLocaleConfig.presentableText` 格式化 helper，统一 `LocalisationMetadataContextContributor`、`LocalisationAiPromptManager` 与 `translate-task.md`/`polish-task.md` 的 Locale 格式。
- [x] 修复 `LocalisationOtherLocaleContextContributor` 泄露目标语言同键文本并复核 `LocalisationParameterResolutionContextContributor` 自引用防环边界，翻转错误断言并补充第三语言对照测试。
- [x] 在 `LocalisationAiOfflineMatrixTest` 与 `LocalisationAiMatrixTest` 补齐 `POLISH` 维度覆盖。
- [x] 为 `AiProviderPreset`/`AiProviderOptions`/`AiProviderSettings` 透传 `isAggregator`，调整 `AiModelSelector`（含 `luna` 与中转站家族优先级）并补全单测。
- [x] 同步用户文档、`CHANGELOG.md`、`roadmap/v3.1.1.md` 与本 ADR，完成离线全量测试、真实端点矩阵及 `buildPlugin` 验证后本地提交。

### Phase 8：后续修订 1（配置持久化、进度提示、分块阈值与模型思考/元数据）

- [x] 更新本 ADR 回修状态措辞并沉淀 Phase 8 问题根因、设计与任务清单。
- [x] 修复 `AiSettingsConfigurable.apply()` 使用 `AiSettings.update` 确保持久化递增 `stateModificationCount`，并补充 `AiSettingsPersistenceTest` 回归验证。
- [x] 修复 `AiSettingsConfigurable` Add Provider 弹窗锚点定位，并为核心设置开关补充简洁 `contextHelp`。
- [x] 新增 `LocalisationAiProgressEvent`/`LocalisationAiProgressStage`，在 `LocalisationAiManager` 发射去重阶段事件并接入全部 3 个 action 与 6 个 intention 的后台进度显示。
- [x] 上调 `LocalisationAiOptions` 默认分块阈值（`100` / `24_000` / `6_000`）并消除 `DraftModel` 重复默认值定义。
- [x] 新增 `AiThinkingLevel`/`AiModality` 与模型元数据全链路流转、4 协议元数据解析与 `Ollama` `/api/show` 探测、保守思考参数下发及设置对话框思考等级编辑，并更新单测与离线/真实端点矩阵及 `buildPlugin` 验证。
- [x] 优化进度指示，统一使用 `text` + `details` + `fraction`。

### Phase 9：后续修订 2（进度优化、DeepSeek 思考控制与持久化根治）

- [x] 更新本 ADR 记录 Phase 9 排查发现、根因分析、改造设计与任务清单。
- [x] 复核近期修订：清理 6 个 Intention 中 `processedRef.incrementAndGet()` 的双空格，统一 `settings.ai.general.comment.*` 呈现层次，并补充 `hasWarnings()`、`CwtLocaleConfig.presentableText` 与进度格式化单测。
- [x] 优化后台进度文本与实时 `details`：单块任务省略 `(1/1)`，在 `actions/` 与 `intentions/` 开始及逐项阶段精确刷新 `details`。
- [x] 修复 DeepSeek 思考能力探测（混合思考与纯推理区分及已知家族不被压回 `false`）及 `OpenAiProvider.buildChatRequest` `thinking` / `reasoning_effort` 参数下发，并验证单测与 `LocalisationAiMatrixTest`。
- [x] 彻底迁移 `AiSettings` 为 `PersistentStateComponentWithModificationTracker<Element>` + `JsonService`（`<state><![CDATA[...]]></state>`），并用 `AiSettingsConfigurable` + `saveSettings(forceSavingAllSettings = false)` 真实写盘重加载集成测试锁定。

### Phase 10：后续修订 3（类加载器冲突根治、去镜像、去泄露与统一进度）

- [x] 更新本 ADR 记录 Phase 10 4 项架构纠偏的根因定位（含 `kotlinx-serialization` 版本与 `PluginClassLoader` 隔离冲突）、重构方案与任务清单。
- [x] 在 `build.gradle.kts` 将 `kotlinx-serialization-json` 调整为 `compileOnly("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")`（确认 ZIP `lib/` 零夹带），将 `AiSettings` 迁回 `SerializablePersistentStateComponent<AiSettings.State>` 并保留/验证 `AiSettingsPersistenceTest` 真实写盘与 `JsonServiceTest`。
- [x] 删除 `AiSettingsConfigurable.DraftModel`，改为直接绑定单个 `var state: AiSettings.State` 不可变工作副本与 `update*` 辅助函数。
- [x] 彻底拆解并移除 `AiModelCapabilities.kt`，落地 `AiModelDialect` 与 5 个轻量厂商方言组件、协议内聚重构、`AiProvider` 通用能力/注册表 `withTransport`/`requiresApiKeyByDefault` 及 `AiModelSelectionOptions`。
- [x] 收敛 AI 与非 AI 本地化 Action/Intention 的进度报告与通知辅助至 `ParadoxLocalisationManipulationService`、`ManipulateLocalisationActionBase` 与 `ManipulateLocalisationIntentionBase`，升级非 AI 入口进度并理顺三份 Bundle 边界，补充单测后完成全量检验、真实端点验证、`buildPlugin` 包检验及本地提交。

### Phase 11：后续修订 4（夹具去模组根、`core.data` JSON 下沉、设置 API 收敛与文档补全）

- [x] 更新本 ADR 记录 Phase 11 各项技术权衡与审慎边界（含保持 `ParadoxLocalisation.Text.flex` 与生产 `Injected` 核心分析底座不强改的决策）。
- [x] 修复 `hoi4_localisation` 中/英文测试夹具第 8 行缺失的结束 `£`（不动 `ParadoxLocalisation.Text.flex`），清理 `testData/ai/` 下 `descriptor.mod` 与 `.metadata/metadata.json` 并简化 `AiTestMatrixSupport` 为 `ParadoxRootInfo.Injected`，更新数据集测试并在 `LocalisationAiContextTest` 补充纯内存 `ParadoxRootInfo.Mod` 单测。
- [x] 在 `icu.windea.pls.core.data` 新增 `JsonExtensions.kt` 与 `JsonService.readObjectOrNull` 下沉通用 JSON 取值、深合并与安全对象解析，`AiProviderSupport`、`AiSettings` 与 `AiSettingsDialogs` 统一复用，并补充 `JsonServiceTest`。
- [x] 为 `AiProviderPreset` 新增可选 `docsUrl` 并在 `AiProviderPresets` 补全官方链接，为 `AiProtocol`、`AiProvider`、4 个协议实现与 `AiModelDialect`/5 个方言类补充带官方 API/思考参数文档链接的 KDoc。
- [x] 将 `AiSettings.update` 收敛为语义方法 `save` 与 `updateDefaultSelection`，移除 `AiSettingsPersistenceTest` 对 `@ApiStatus.Internal` `deserializeAndLoadState` 的调用，完成全量回归与真实端点矩阵、`buildPlugin` 检验并同步文档后分批提交。

### Phase 12：包结构单数化收敛、实现目录隔离与设置服务拆分

- [x] 独立拆出 `AiRole`、`AiFinishReason`、`AiStreamFraming`、`LocalisationAiProgressStage`、`LocalisationAiPromptModels`、`AiProviderSupport`、`AiModelDialectModels`、`AiModelDialectSupport`，并将 `AiPromptLoader` 重命名为 `AiPromptManager`。
- [x] 将协议适配器、内置预设、模型方言、流解码器与本地化上下文贡献者实现分别隔离至 `provider/providers/`、`provider/presets/`、`provider/dialects/`、`transport/decoders/` 与 `localisation/context/contributors/`，并落地 `AiProviderRegistry`、`AiProviderPresetRegistry` 与 `LocalisationAiContextContributorRegistry`。
- [x] 将 `ai.providers`、`ai.prompts`、`ai.localisation.prompts` 收敛为单数包名 `ai.provider`、`ai.prompt`、`ai.localisation.prompt`。
- [x] 将 `AiSettingsService`（持久化服务）与 `AiSettings`（纯 `@Serializable` 状态模型）彻底分离，并调整 `LocalisationAiUiSupport.createPopup` 默认尺寸常量后通过全部单测与 `runIde` 调试。

---

## 关键代码位置

### Phase 1：协议中立底座、三层提供商与传输层

- 模型层：`src/main/kotlin/icu/windea/pls/ai/model/AiMessage.kt`、`AiChatRequest.kt`、`AiUsage.kt`、`AiStreamChunk.kt`、`AiErrors.kt`
- 提供商层：`src/main/kotlin/icu/windea/pls/ai/providers/AiProtocol.kt`、`AiModelDescriptor.kt`、`AiProviderOptions.kt`、`AiProviderPresets.kt`、`AiModelSelector.kt`、`AiProvider.kt`、`OpenAiProvider.kt`、`AnthropicProvider.kt`、`GoogleProvider.kt`、`OllamaProvider.kt`、`AiProviders.kt`
- 传输与解码层：`src/main/kotlin/icu/windea/pls/ai/transport/SseEvent.kt`、`AiStreamDecoder.kt`、`AiErrorParser.kt`、`AiHttpTransport.kt`
- 离线测试与夹具：`src/test/kotlin/icu/windea/pls/ai/providers/AiProviderRequestsAndModelsTest.kt`、`src/test/kotlin/icu/windea/pls/ai/transport/AiStreamDecoderTest.kt`、`src/test/kotlin/icu/windea/pls/ai/transport/AiHttpTransportOfflineMatrixTest.kt`、`src/test/resources/ai/stream_traces/*.jsonl`

### Phase 2：`context/`、`prompts/`、`util/` 与结果解析加固

- 估算与结果解析：`src/main/kotlin/icu/windea/pls/ai/model/AiTokenEstimator.kt`、`src/main/kotlin/icu/windea/pls/ai/model/results/LocalisationAiResult.kt`
- 上下文注入层：`src/main/kotlin/icu/windea/pls/ai/context/AiContextOptions.kt`、`AiContextModels.kt`、`AiContextContributor.kt`、`LocalisationMetadataContextContributor.kt`、`LocalisationKeyNamespaceContextContributor.kt`、`LocalisationNeighborContextContributor.kt`、`LocalisationOtherLocaleContextContributor.kt`、`LocalisationRichTextSyntaxContextContributor.kt`、`LocalisationMemoryContextContributor.kt`、`AiContextManager.kt`
- 提示词组装与静态资源：`src/main/kotlin/icu/windea/pls/ai/prompts/AiPromptLoader.kt`、`AiPromptManager.kt`、`src/main/resources/prompts/localisation/*.md`、`src/main/resources/prompts/localisation/syntax/*.md`
- 领域编排层：`src/main/kotlin/icu/windea/pls/ai/util/ParadoxLocalisationRichTextValidator.kt`、`ParadoxLocalisationAiModels.kt`、`ParadoxLocalisationAiManager.kt`
- Phase 2 测试：`src/test/kotlin/icu/windea/pls/ai/context/AiContextManagerTest.kt`、`src/test/kotlin/icu/windea/pls/ai/prompts/AiPromptManagerTest.kt`、`src/test/kotlin/icu/windea/pls/ai/model/results/LocalisationAiResultTest.kt`、`src/test/kotlin/icu/windea/pls/ai/util/ParadoxLocalisationAiManagerTest.kt`

### Phase 3：`ai.settings` 垂直自包含、入口迁移与依赖剥离

- 设置与凭据层：`src/main/kotlin/icu/windea/pls/ai/settings/AiSettings.kt`、`AiCredentialManager.kt`、`AiSettingsOperations.kt`、`AiSettingsDialogs.kt`、`AiSettingsConfigurable.kt`
- 动作、意向与共享弹窗/通知辅助：`src/main/kotlin/icu/windea/pls/ai/util/ParadoxLocalisationAiUiSupport.kt`、`src/main/kotlin/icu/windea/pls/ai/actions/localisation/*.kt`、`src/main/kotlin/icu/windea/pls/ai/intentions/localisation/*.kt`
- 描述符、资源束与跨页路由：`src/main/resources/META-INF/chronicle-ai.xml`、`src/main/resources/META-INF/chronicle-base.xml`、`src/main/resources/messages/ChronicleAiBundle*.properties`、`src/main/resources/messages/ChronicleBaseBundle*.properties`、`src/main/kotlin/icu/windea/pls/base/settings/ChronicleIntegrationSettingsConfigurable.kt`
- Phase 3 测试：`src/test/kotlin/icu/windea/pls/ai/settings/AiSettingsTest.kt`

### Phase 4：全链路集成验证、打包对比与文档同步

- 集成与矩阵测试：`src/test/kotlin/icu/windea/pls/ai/settings/AiSettingsPersistenceTest.kt`、`src/test/kotlin/icu/windea/pls/ai/matrix/AiTestMatrixSupport.kt`、`src/test/kotlin/icu/windea/pls/ai/matrix/LocalisationAiDatasetContextTest.kt`、`src/test/kotlin/icu/windea/pls/ai/matrix/LocalisationAiOfflineMatrixTest.kt`、`src/test/kotlin/icu/windea/pls/ai/matrix/LocalisationAiMatrixTest.kt`
- 群星多文件测试数据集：`src/test/testData/ai/stellaris_localisation/`（含 `descriptor.mod`、`.config/stellaris/ai_test_types.cwt`、`common/traits/`、`common/edicts/` 与 `localisation/{english,simp_chinese}/`）
- 用户文档与变更记录：`docs/zh/ai.md`、`docs/en/ai.md`、`CHANGELOG.md`、`documents/notes/roadmap/v3.1.1.md`、`documents/notes/proposals/lightweight-ai-module.md`

### Phase 5：架构收敛重构、`ai.audit` 审计与日志细化

- 通用核心与传输遥测：`src/main/kotlin/icu/windea/pls/ai/model/AiResult.kt`、`AiTokenEstimator.kt`、`src/main/kotlin/icu/windea/pls/ai/context/AiContextOptions.kt`、`AiContextModels.kt`、`src/main/kotlin/icu/windea/pls/ai/prompts/AiPromptMessages.kt`、`src/main/kotlin/icu/windea/pls/ai/transport/AiHttpTelemetry.kt`、`AiHttpTransport.kt`、`AiErrorParser.kt`、`src/main/kotlin/icu/windea/pls/ai/providers/AiModelSelector.kt`、`AiProvider.kt`、`OpenAiProvider.kt`、`AnthropicProvider.kt`、`GoogleProvider.kt`、`OllamaProvider.kt`、`AiProviders.kt`
- 本地化垂直域包：`src/main/kotlin/icu/windea/pls/ai/localisation/LocalisationAiManager.kt`、`LocalisationAiUiSupport.kt`、`model/*.kt`、`context/*.kt`、`prompts/*.kt`、`validation/LocalisationRichTextValidator.kt`、`actions/*.kt`、`intentions/*.kt`
- 审计基础设施与路径扩展：`src/main/kotlin/icu/windea/pls/base/io/ChronicleDataPathService.kt`、`ChronicleDataPathServiceImpl.kt`、`src/main/kotlin/icu/windea/pls/ai/audit/AiAuditOptions.kt`、`AiAuditModels.kt`、`AiAuditSink.kt`、`FileAiAuditSink.kt`、`ConsoleAiAuditSink.kt`、`CompositeAiAuditSink.kt`、`AiAuditSession.kt`、`AiAuditManager.kt`
- Phase 5 测试迁移与审计测试：`src/test/kotlin/icu/windea/pls/base/io/ChronicleDataPathServiceTest.kt`、`src/test/kotlin/icu/windea/pls/ai/audit/AiAuditTest.kt`、`src/test/kotlin/icu/windea/pls/ai/context/AiContextManagerTest.kt`、`src/test/kotlin/icu/windea/pls/ai/localisation/LocalisationAiManagerTest.kt`、`src/test/kotlin/icu/windea/pls/ai/localisation/context/LocalisationAiContextTest.kt`、`src/test/kotlin/icu/windea/pls/ai/localisation/model/LocalisationAiResultTest.kt`、`src/test/kotlin/icu/windea/pls/ai/localisation/prompts/LocalisationAiPromptManagerTest.kt`、`src/test/kotlin/icu/windea/pls/ai/matrix/*`

### Phase 6：引用解析上下文贡献者、精简设置与多游戏测试集

- 引用解析上下文与共享回退辅助：`src/main/kotlin/icu/windea/pls/ai/localisation/context/LocalisationAiContextResolutionSupport.kt`、`LocalisationParameterResolutionContextContributor.kt`、`LocalisationConceptResolutionContextContributor.kt`、`LocalisationAiContextModels.kt`
- 设置与多语言资源：`src/main/kotlin/icu/windea/pls/ai/settings/AiSettings.kt`、`AiSettingsConfigurable.kt`、`src/main/resources/messages/ChronicleAiBundle.properties`、`ChronicleAiBundle_zh.properties`
- 多游戏测试数据集与矩阵测试：`src/test/testData/ai/stellaris_localisation/`、`src/test/testData/ai/hoi4_localisation/`、`src/test/testData/ai/vic3_localisation/`、`src/test/kotlin/icu/windea/pls/ai/localisation/context/LocalisationAiContextTest.kt`、`src/test/kotlin/icu/windea/pls/ai/matrix/AiTestMatrixSupport.kt`、`LocalisationAiDatasetContextTest.kt`、`LocalisationAiMatrixTest.kt`、`src/test/kotlin/icu/windea/pls/ai/settings/AiSettingsTest.kt`、`AiSettingsPersistenceTest.kt`

### Phase 7：防目标语泄露、Locale 对齐、`input.txt` 审计与中转站选型

- 审计与格式化：`src/main/kotlin/icu/windea/pls/ai/audit/AiAuditModels.kt`、`AiAuditSession.kt`、`FileAiAuditSink.kt`、`LocalisationAiManager.kt`、`prompts/LocalisationAiPromptManager.kt`、`src/main/resources/prompts/localisation/{translate-task.md,polish-task.md}`、`context/LocalisationMetadataContextContributor.kt`
- 防目标语泄露与自引用复核：`src/main/kotlin/icu/windea/pls/ai/localisation/context/LocalisationOtherLocaleContextContributor.kt`、`LocalisationParameterResolutionContextContributor.kt`
- 中转站标识与选型策略：`src/main/kotlin/icu/windea/pls/ai/providers/AiProviderPresets.kt`、`AiProviderOptions.kt`、`AiModelSelector.kt`、`src/main/kotlin/icu/windea/pls/ai/settings/AiSettings.kt`、`AiSettingsDialogs.kt`、`AiSettingsOperations.kt`
- 覆盖测试：`src/test/kotlin/icu/windea/pls/ai/audit/AiAuditTest.kt`、`localisation/prompts/LocalisationAiPromptManagerTest.kt`、`localisation/context/LocalisationAiContextTest.kt`、`providers/AiProviderRequestsAndModelsTest.kt`、`matrix/{AiTestMatrixSupport.kt,LocalisationAiDatasetContextTest.kt,LocalisationAiOfflineMatrixTest.kt,LocalisationAiMatrixTest.kt}`

### Phase 8：后续修订 1（配置持久化、进度反馈、分块上限与思考元数据）

- 模型能力与 4 协议适配器：`src/main/kotlin/icu/windea/pls/ai/providers/AiThinkingLevel.kt`、`AiModality.kt`、`AiModelCapabilities.kt`、`AiModelDescriptor.kt`、`AiModelOptions.kt`、`AiProvider.kt`、`OpenAiProvider.kt`、`GoogleProvider.kt`、`AnthropicProvider.kt`、`OllamaProvider.kt`
- 设置持久化、弹窗定位与 UI 编辑：`src/main/kotlin/icu/windea/pls/ai/settings/AiSettings.kt`、`AiSettingsConfigurable.kt`、`AiSettingsDialogs.kt`、`src/main/resources/messages/ChronicleAiBundle*.properties`
- 分块阈值与进度事件：`src/main/kotlin/icu/windea/pls/ai/localisation/model/LocalisationAiOptions.kt`、`LocalisationAiProgressEvent.kt`、`LocalisationAiManager.kt`、`LocalisationAiUiSupport.kt`、`actions/*.kt`、`intentions/*.kt`
- 覆盖测试：`src/test/kotlin/icu/windea/pls/ai/settings/{AiSettingsPersistenceTest.kt,AiSettingsTest.kt}`、`localisation/LocalisationAiManagerTest.kt`、`providers/AiProviderRequestsAndModelsTest.kt`、`transport/AiHttpTransportOfflineMatrixTest.kt`、`matrix/{LocalisationAiOfflineMatrixTest.kt,LocalisationAiMatrixTest.kt}`

### Phase 9：后续修订 2（进度优化、DeepSeek 思考控制与持久化根治）

- 设置持久化：`src/main/kotlin/icu/windea/pls/ai/settings/AiSettings.kt`（迁移为 `PersistentStateComponentWithModificationTracker<Element>` + `JsonService`）
- 思考探测与参数下发：`src/main/kotlin/icu/windea/pls/ai/providers/AiModelCapabilities.kt`、`OpenAiProvider.kt`
- 后台进度与本地化入口：`src/main/kotlin/icu/windea/pls/ai/localisation/LocalisationAiUiSupport.kt`、`actions/*.kt`、`intentions/*.kt`、`src/main/resources/messages/ChronicleAiBundle*.properties`
- 覆盖测试：`src/test/kotlin/icu/windea/pls/ai/settings/AiSettingsPersistenceTest.kt`、`providers/AiProviderRequestsAndModelsTest.kt`、`localisation/LocalisationAiManagerTest.kt`、`localisation/prompts/LocalisationAiPromptManagerTest.kt`、`matrix/LocalisationAiMatrixTest.kt`

### Phase 10：后续修订 3（类加载器冲突根治、去镜像、去泄露与统一进度）

- 构建与持久化：`build.gradle.kts`（`compileOnly("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")`）、`src/main/kotlin/icu/windea/pls/ai/settings/AiSettings.kt`、`AiSettingsConfigurable.kt`
- 协议、方言与通用策略：`src/main/kotlin/icu/windea/pls/ai/providers/AiProvider.kt`、`AiProviders.kt`、`OpenAiProvider.kt`、`GoogleProvider.kt`、`AnthropicProvider.kt`、`OllamaProvider.kt`、`AiModelSelectionOptions.kt`、`AiModelSelector.kt`、`src/main/kotlin/icu/windea/pls/ai/providers/dialects/*.kt`、`src/main/kotlin/icu/windea/pls/ai/settings/{AiSettingsOperations.kt,AiSettingsDialogs.kt}`
- 共享本地化进度与三份资源束：`src/main/kotlin/icu/windea/pls/lang/manipulation/ParadoxLocalisationManipulationService.kt`、`src/main/kotlin/icu/windea/pls/lang/actions/localisation/*.kt`、`src/main/kotlin/icu/windea/pls/lang/intentions/localisation/*.kt`、`src/main/kotlin/icu/windea/pls/ai/localisation/{LocalisationAiUiSupport.kt,actions/*.kt,intentions/*.kt}`、`src/main/resources/messages/{ChronicleBundle*.properties,ChronicleAiBundle*.properties}`
- 覆盖测试：`src/test/kotlin/icu/windea/pls/core/data/JsonServiceTest.kt`、`src/test/kotlin/icu/windea/pls/ai/settings/AiSettingsPersistenceTest.kt`、`src/test/kotlin/icu/windea/pls/ai/providers/AiProviderRequestsAndModelsTest.kt`、`src/test/kotlin/icu/windea/pls/ai/localisation/LocalisationAiManagerTest.kt`、`src/test/kotlin/icu/windea/pls/lang/manipulation/ParadoxLocalisationManipulationServiceTest.kt`

### Phase 11：后续修订 4（夹具去模组根、`core.data` JSON 下沉、设置 API 收敛与文档补全）

- 通用 JSON 底座：`src/main/kotlin/icu/windea/pls/core/data/JsonExtensions.kt`、`JsonService.kt`
- 提供商文档与预设元数据：`src/main/kotlin/icu/windea/pls/ai/providers/{AiProtocol.kt,AiProviderPreset.kt,AiProviderPresets.kt,AiProvider.kt,OpenAiProvider.kt,GoogleProvider.kt,AnthropicProvider.kt,OllamaProvider.kt}`、`src/main/kotlin/icu/windea/pls/ai/providers/dialects/*.kt`
- 设置与本地化 UI 状态收敛：`src/main/kotlin/icu/windea/pls/ai/settings/{AiSettings.kt,AiSettingsConfigurable.kt,AiSettingsDialogs.kt}`、`src/main/kotlin/icu/windea/pls/ai/localisation/LocalisationAiUiSupport.kt`
- 夹具与测试覆盖：`src/test/testData/ai/hoi4_localisation/localisation/*/old_world_l_*.yml`、`src/test/kotlin/icu/windea/pls/core/data/JsonServiceTest.kt`、`src/test/kotlin/icu/windea/pls/ai/matrix/{AiTestMatrixSupport.kt,LocalisationAiDatasetContextTest.kt}`、`src/test/kotlin/icu/windea/pls/ai/localisation/context/LocalisationAiContextTest.kt`、`src/test/kotlin/icu/windea/pls/ai/settings/AiSettingsPersistenceTest.kt`

### Phase 12：架构收敛与设置服务分离（当前目录结构）

- 通用与传输：`src/main/kotlin/icu/windea/pls/ai/model/{AiRole.kt,AiFinishReason.kt}`、`src/main/kotlin/icu/windea/pls/ai/prompt/{AiPromptManager.kt,AiPromptMessages.kt}`、`src/main/kotlin/icu/windea/pls/ai/transport/{AiStreamFraming.kt,decoders/*.kt}`
- 提供商契约、注册表与实现：`src/main/kotlin/icu/windea/pls/ai/provider/{AiProviderRegistry.kt,AiProviderPresetRegistry.kt,AiProviderSupport.kt,AiModelDialectModels.kt,AiModelDialectSupport.kt}`、`src/main/kotlin/icu/windea/pls/ai/provider/{providers/*.kt,presets/AiProviderPresets.kt,dialects/*.kt}`
- 设置模型与服务分离：`src/main/kotlin/icu/windea/pls/ai/settings/{AiSettings.kt,AiSettingsService.kt,AiSettingsConfigurable.kt,AiSettingsDialogs.kt,AiSettingsOperations.kt,AiCredentialManager.kt}`
- 本地化垂直分包：`src/main/kotlin/icu/windea/pls/ai/localisation/{LocalisationAiManager.kt,LocalisationAiUiSupport.kt,actions/*.kt,intentions/*.kt,validation/*.kt}`、`context/{LocalisationAiContextContributor.kt,LocalisationAiContextContributorRegistry.kt,contributors/*.kt}`、`model/LocalisationAiProgressStage.kt`、`prompt/{LocalisationAiPromptManager.kt,LocalisationAiPromptModels.kt}`

### 阶段实测验证记录

- Phase 1（`2026-12-03`）：`./gradlew compileKotlin compileTestKotlin test --tests "icu.windea.pls.ai.*"` 构建通过。共执行 61 个测试，其中 54 个通过（含 19 个 Phase 1 新增离线测试与 35 个既有的 `PromptTemplateEngineTest`）、7 个受 `ChronicleAssume.includeAi()` 门控的既有测试按预期跳过、0 个失败。
- Phase 2（`2026-12-03`）：`./gradlew compileKotlin compileTestKotlin test --tests "icu.windea.pls.ai.*" --no-daemon --console=plain` 构建通过。共执行 79 个测试，其中 72 个通过（含 18 个 Phase 2 新增测试、19 个 Phase 1 离线测试与 35 个既有的 `PromptTemplateEngineTest`）、7 个受 `ChronicleAssume.includeAi()` 门控的既有测试按预期跳过、0 个失败。
- Phase 3（`2026-12-03`）：
  - 移除 `build.gradle.kts` 中 4 个 `dev.langchain4j:*` 依赖并清理全部旧版 `LangChain4J` 链路、旧模板引擎与旧设置实现后，`./gradlew dependencies --configuration runtimeClasspath --no-daemon --console=plain` 输出中已无 `langchain4j`、`jackson` 与 `mutiny-zero` 依赖。
  - `./gradlew compileKotlin compileTestKotlin test --tests "icu.windea.pls.ai.*" --no-daemon --console=plain` 全量编译与测试通过：共执行 41 个测试（涵盖 `AiSettingsTest`、`AiContextManagerTest`、`AiPromptManagerTest`、`LocalisationAiResultTest`、`ParadoxLocalisationAiManagerTest`、`AiProviderRequestsAndModelsTest`、`AiStreamDecoderTest`、`AiHttpTransportOfflineMatrixTest`），41 个全部通过、0 个跳过、0 个失败。
- Phase 4（`2026-12-03`）：
  - 离线 AI 全量测试（`./gradlew compileKotlin compileTestKotlin test --tests "icu.windea.pls.ai.*" --no-daemon --console=plain`）通过：共执行 44 个测试，其中 42 个通过（含新增的 `AiSettingsPersistenceTest`）、2 个受 `ChronicleAssume.includeAi()` 门控的 `LocalisationAiSmokeTest` 按预期跳过、0 个失败。
  - `AiSettingsPersistenceTest` 验证确认：在 IDEA `263` 下，使用 `@Serializable` 的 `SerializablePersistentStateComponent` 由 `KotlinxSerializationBinding` 以 `<component ...><![CDATA[{ ... }]]></component>` 形式序列化，通过 `com.intellij.configurationStore.serialize` 与 `deserializeAndLoadState` 完成嵌套扁平模型、`AiProtocol` 枚举、多行文本、`ignoreUnknownKeys` 与默认字段回退的往返验证（注意不可调用内部 `serializeStateInto`，其会强制转换为 `KotlinAwareBeanBinding` 并抛出 `ClassCastException`）。
  - 真实端点冒烟测试（`./gradlew test "-Dchronicle.test.include.ai=true" --tests "icu.windea.pls.ai.util.LocalisationAiSmokeTest" --no-daemon --console=plain`）：`2` 个用例（`smoke_openAiCompatibleTranslation`、`smoke_anthropicPolishing`）均实际向远端 HTTPS 端点发出请求并经 `AiErrorParser.toHttpException` 结构化捕获鉴权错误（当前构建环境中配置了无效/过期的 API Key，分别返回 `Incorrect API key provided` 与 `invalid x-api-key`）；有效配额密钥下的端到端翻译/润色与模型拉取仍需后续按需人工复验。
  - 插件打包验证（`./gradlew buildPlugin --no-daemon --console=plain`）通过（含 `buildSearchableOptions` 扫描 `399` configurables）。对比分发产物，`Paradox-Chronicle-3.1.0-dev.zip` 为 `37,208,411` 字节（`35.48 MB`），包含 `30` 个 JAR（含 `12` 个 `langchain4j` / `jackson` / `mutiny-zero` JAR）；`Paradox-Chronicle-3.1.1-dev.zip` 为 `28,884,297` 字节（`27.55 MB`），包含 `16` 个 JAR 且 `langchain4j` / `jackson` / `mutiny-zero` JAR 数量降为 `0`，分发包净瘦身约 `7.94 MB`（减少 `14` 个 JAR）。
- Phase 4 扩展加固与“数据集 × 提供商”测试矩阵（`2026-12-03`）：
  - 新建群星多文件测试数据集 `src/test/testData/ai/stellaris_localisation/` 与解耦矩阵基础设施 `AiTestMatrixSupport`，将旧 `LocalisationAiSmokeTest` 升级重构为 `LocalisationAiDatasetContextTest`、`LocalisationAiOfflineMatrixTest` 与按提供商拆分独立用例的 `LocalisationAiMatrixTest`。
  - 结合真实端点矩阵暴露并同步修复两处核心细节：在 `AiErrorParser` 与 `AiHttpTransport` 中补全 HTTP 400 `api_key_invalid` 类响应的 `AiError.Authentication` 归类及异常体自动密钥脱敏；在 `AiModelSelector` 中排除 `32k` / `7b` 规模词元及 `YYYY-MM-DD` 日期戳被误判为版本号，并加入 `image` / `live` / `robotics` 与 `o1` / `o3` / `o4` 过滤规则。
  - 默认离线测试套件（`./gradlew compileKotlin compileTestKotlin test --tests "icu.windea.pls.ai.*" --no-daemon --console=plain`）通过：共执行 `62` 个测试，其中 `45` 个通过（含全部 10 预设 × 2 数据集的离线成功与非法密钥 401/403/400 脱敏矩阵，以及群星数据集 `descriptor.mod`/CWT/上下文联动测试）、`17` 个 `LocalisationAiMatrixTest` 按预期跳过、`0` 个失败。
  - 开启 `-Dchronicle.test.include.ai=true`（同步系统/用户级环境变量）实测：
    - **有效端点端到端翻译**：`DeepSeek`（`deepseek-flash`，1333 tokens）、`Google Gemini`（`gemini-3.8-flash`，1721 tokens）、`AIHubMix`（`claude-haiku-5-5`，1943 tokens）均通过且 `4/4` 条目零告警；`OpenAI` 与 `Anthropic` 因旧测试进程历史残留无效 Key 返回 HTTP 401 鉴权错误；`Ollama`（预设默认 `http://localhost:11434`）因本地未启动守护进程且未配置 `OLLAMA_BASE_URL` / `OLLAMA_HOST` 返回 `AiError.Transport`（`ConnectException`）；`OpenRouter`、`Kimi`、`GLM`、`Qwen` 因未配置密钥跳过。
    - **非法密钥真实端点探测**：`DeepSeek`（401）、`Google Gemini`（400）、`AIHubMix`（401）、`OpenAI`（401）、`Anthropic`（401）、`OpenRouter`（401）全部按预期抛出 `AiError.Authentication`（`isRetryable == false`）且零密钥泄露；`Ollama` 默认无鉴权场景的 401 代理失败已由 `LocalisationAiOfflineMatrixTest` 确定性覆盖。
- Phase 5（`2026-12-03`）：
  - 完成 `ai.localisation` 垂直分包、通用 `ai.context`/`ai.prompts`/`ai.model` 纯化、组件与策略 `class + companion object { DEFAULT }` 去单例化，以及 `ai.audit` + `AiSettings.enableAudit` + `info`/`debug` 日志细化。
  - 默认离线测试套件（`./gradlew test --tests "icu.windea.pls.ai.*" --tests "icu.windea.pls.base.io.ChronicleDataPathServiceTest" --no-daemon --console=plain`）通过：共执行 `69` 个测试，其中 `52` 个通过（含 `AiAuditTest`、`AiContextManagerTest`、`LocalisationAiContextTest`、`LocalisationAiManagerTest`、`LocalisationAiResultTest`、`LocalisationAiPromptManagerTest`、`AiProviderRequestsAndModelsTest`、`AiSettingsTest`、`AiSettingsPersistenceTest`、`AiStreamDecoderTest`、`AiHttpTransportOfflineMatrixTest`、离线矩阵测试与 `ChronicleDataPathServiceTest`）、`17` 个 `LocalisationAiMatrixTest` 按预期跳过、`0` 个失败，并在 `build/test-results/ai-audit/offline/` 完整落盘逐分块审计产物。
  - 真实端点矩阵复验（`./gradlew test "-Dchronicle.test.include.ai=true" --tests "icu.windea.pls.ai.matrix.LocalisationAiMatrixTest" --no-daemon --console=plain`）：`17` 个测试中 `9` 个通过（`DeepSeek` `1487` tokens / cached `1024` / reasoning `169`、`Google Gemini` `1669` tokens / reasoning `388`、`AIHubMix` `1943` tokens，以及全部 `6` 个非法密钥鉴权探针，对应审计目录落盘于 `build/test-results/ai-audit/live/`）、`7` 个按环境缺失/配置条件跳过、`1` 个失败（`ollama_validTranslation` 因本地 `localhost:11434` 未运行 Ollama 守护进程返回 `ConnectException`）。
  - 插件打包验证（`./gradlew buildPlugin --no-daemon --console=plain`）通过（`buildSearchableOptions` 扫描 `399` configurables），输出 `Paradox-Chronicle-3.1.1-dev.zip` 大小为 `29,031,855` 字节（`27.69 MB`）。
- Phase 6（`2026-12-03`）：
  - 完成 `LocalisationParameterResolutionContextContributor` 与 `LocalisationConceptResolutionContextContributor` 落地及默认贡献者链接入，收敛 5 项默认开启的进阶引用解析配置，并扩充 Stellaris、HOI4、Vic3 多游戏测试数据集。
  - 默认离线测试套件（`./gradlew compileKotlin compileTestKotlin test --tests "icu.windea.pls.ai.*" --no-daemon --console=plain`）通过：共执行 `75` 个测试，其中 `56` 个通过（含全部 `4` 套数据集 × `10` 预设的离线矩阵、新增参数/封装变量与双路径概念解析集成测试、`AiSettingsPersistenceTest` 等）、`19` 个受 `ChronicleAssume.includeAi()` 门控的 `LocalisationAiMatrixTest` 按预期跳过、`0` 个失败，且审计产物正确记录 `localisation.parameter_resolutions` 与 `localisation.concept_resolutions` 统计。
  - 真实端点 DeepSeek 子集验证（`./gradlew test "-Dchronicle.test.include.ai=true" --tests "icu.windea.pls.ai.matrix.LocalisationAiMatrixTest.deepSeek_*" --no-daemon --console=plain`）通过：`4` 个用例全部通过（Stellaris `1557` tokens / cached `384` / reasoning `164`、HOI4 `1219` tokens / cached `128` / reasoning `199`、Vic3 `902` tokens / cached `128` / reasoning `26` 及非法密钥 `401` 探针），各数据集均处理 `4/4` 条目且 `warningCount == 0`。
  - 插件打包验证（`./gradlew buildPlugin --no-daemon --console=plain`）通过（`buildSearchableOptions` 扫描 `399` configurables），输出 `Paradox-Chronicle-3.1.1-dev.zip` 大小为 `29,060,770` 字节（`27.71 MB`）。
- Phase 7（`2026-12-03` ~ `2026-12-04`）：
  - 完成 `chunks/<001>/input.txt` 审计落盘、`presentableText` 共享格式化与 `<task>` Locale 对齐、`LocalisationOtherLocaleContextContributor` 排除 `sourceLocale` + `targetLocale` 防泄露修复、`POLISH` 矩阵维度扩充，以及 `isAggregator` / `luna` 中转站选型收敛。
  - 默认离线测试套件（`./gradlew compileKotlin compileTestKotlin test --tests "icu.windea.pls.ai.*" --no-daemon --console=plain`）通过：共执行 `81` 个测试，其中 `59` 个通过（含 `input.txt` 脱敏/一致性校验、`translate`/`polish` `Source locale`/`Locale` `id (text)` 对齐、第三语言正例与自引用防泄露、`4` 数据集 × `10` 预设翻译与 `3` 数据集 × `10` 预设润色离线矩阵、`luna` 与中转站选型单测）、`22` 个受 `ChronicleAssume.includeAi()` 门控的 `LocalisationAiMatrixTest` 按预期跳过、`0` 个失败。
  - 真实端点全量矩阵验证（`./gradlew test "-Dchronicle.test.include.ai=true" --tests "icu.windea.pls.ai.matrix.LocalisationAiMatrixTest" --no-daemon --console=plain`）：`22` 个用例中初始通过 `13` 个、`7` 个按环境缺失/条件跳过、`1` 个因本地未运行 `localhost:11434` Ollama 守护进程失败（`ollama_validTranslation` `ConnectException`）、`deepSeek_invalidApiKeyFailsWithAuthError` 遇偶发 TLS 握手重置失败并经单独复跑通过（有效通过共计 `14` 个真实端点用例，含 `DeepSeek` 翻译/润色/HOI4/Vic3、`Google Gemini` 翻译/润色、`AIHubMix` 翻译/润色自动选用 `deepseek-v4.1-flash` 且翻译阶段 `other_locale_references` 计数为 `0`，以及 `6` 项非法密钥探针）。
  - 插件打包验证（`./gradlew buildPlugin --no-daemon --console=plain`）通过（`buildSearchableOptions` 扫描 `399` configurables），输出 `Paradox-Chronicle-3.1.1-dev.zip` 大小为 `29,068,199` 字节（`27.72 MB`）。
- Phase 8（`2026-12-04`）：
  - 完成 `AiSettingsConfigurable.apply()` `AiSettings.update` 持久化修复、Add Provider 弹窗 `RelativePoint` 锚点修复、核心开关简洁 `contextHelp`、去重分块与 `Thinking...` 阶段后台进度回调接入全部 3 个 action 与 6 个 intention、默认分块阈值上调（`100` / `24_000` / `6_000`）及 `DraftModel` 默认值去重，以及 `AiThinkingLevel`/`AiModality` 元数据全链路解析（含 `Ollama` `/api/show` 探测）与 4 协议保守思考参数下发。
  - 默认离线测试套件（`./gradlew compileKotlin compileTestKotlin test --tests "icu.windea.pls.ai.*" --no-daemon --console=plain`）通过：共执行 `86` 个测试，其中 `64` 个通过（含 `stateModificationCount` 持久化递增、进度去重事件、`AiModelSettings.fromDescriptor` 序列化往返、4 协议元数据解析与 `Ollama` `/api/show` 探测、保守最低思考参数与边界裁剪单测，以及全部离线矩阵），`22` 个受 `ChronicleAssume.includeAi()` 门控的 `LocalisationAiMatrixTest` 按预期跳过、`0` 个失败、`0` 个错误。
  - 真实端点全量矩阵验证（`./gradlew test "-Dchronicle.test.include.ai=true" --tests "icu.windea.pls.ai.matrix.LocalisationAiMatrixTest" --no-daemon --console=plain`）通过：`22` 个用例中 `15` 个通过（含 `DeepSeek` `deepseek-flash` 翻译/润色/HOI4/Vic3、`Google Gemini` `gemini-3.8-flash` 翻译 `1251` tokens / 润色 `1384` tokens 且 `0` 次 HTTP 400、`AIHubMix` `deepseek-v4.1-flash` 翻译 `1839` tokens / 润色 `4505` tokens、`Ollama` `gemma4:e4b` `1958` tokens 及全部 `6` 项非法密钥探针）、`7` 个按未配置外部密钥跳过、`0` 个失败、`0` 个错误。
  - 插件打包验证（`./gradlew buildPlugin --no-daemon --console=plain`）通过（`buildSearchableOptions` 扫描 `399` configurables），输出 `Paradox-Chronicle-3.1.1-dev.zip` 大小为 `29,135,697` 字节（`27.79 MB`）。
- Phase 9（`2026-12-04`）：
  - 完成 `AiSettings` 持久化机制向 `PersistentStateComponentWithModificationTracker<Element>` 迁移（摆脱 `KotlinxSerializationBinding` 跨类加载器绑定风险并兼容 `<state><![CDATA[...]]></state>` 与旧格式直接 CDATA）、DeepSeek 混合思考与纯推理探测及 `OpenAiProvider` `"thinking": {"type": "disabled"}` / `enabled` 参数控制修复、6 个 Intention 双空格清理、单块进度省略 `(1/1)` 与文件/条目实时 `details` 刷新，以及 `settings.ai.general.comment.*`、`hasWarnings()` 与 `CwtLocaleConfig.presentableText` 单测补充。
  - 默认离线测试套件（`./gradlew test --tests "icu.windea.pls.ai.*" --no-daemon --console=plain`）通过：共 `91` 个测试，其中 `69` 个实跑全部通过（含 `AiSettingsPersistenceTest` 完整 `AiSettingsConfigurable.createComponent()` → `apply()` → `saveSettings(forceSavingAllSettings = false)` 真实写盘重加载验证、`AiProviderRequestsAndModelsTest` DeepSeek 混合/纯推理与 `supported_parameters` 单测、`LocalisationAiManagerTest` 进度格式化与 `hasWarnings()`/`presentableText` 验证），`22` 个受 `ChronicleAssume.includeAi()` 门控的 `LocalisationAiMatrixTest` 按预期跳过、`0` 个失败、`0` 个错误。
  - 真实端点全量矩阵验证（`./gradlew test "-Dchronicle.test.include.ai=true" --tests "icu.windea.pls.ai.matrix.LocalisationAiMatrixTest" --no-daemon --console=plain`）通过：`22` 个用例中 `15` 个通过、`7` 个按未配置外部密钥跳过、`0` 个失败、`0` 个错误；核查本次 `build/test-results/ai-audit/live/*/session.json` 实测数据，`aihubmix` (`deepseek-v4.1-flash`, 2 轮)、`deepseek` (`deepseek-flash`, 4 轮)、`google` (`gemini-3.8-flash`, 2 轮) 与 `ollama` (`gemma4:e4b`, 1 轮) 均全部成功且 `reasoningTokens` 均为 `0`，零 HTTP 400 报错。
  - 插件打包验证（`./gradlew buildPlugin --no-daemon --console=plain`）通过，输出 `Paradox-Chronicle-3.1.1-dev.zip` 大小为 `29,142,721` 字节（`27.79 MB`）。
- Phase 10（`2026-12-04`）：
  - 完成 4 项架构纠偏：在 `build.gradle.kts` 将 `kotlinx-serialization-json` 调整为 `compileOnly("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")`（从根源消除 `PluginClassLoader` 自优先冲突并精简分发包），将 `AiSettings` 迁回原生 `SerializablePersistentStateComponent<AiSettings.State>`；移除 `AiSettingsConfigurable.DraftModel` 镜像类改为直接绑定不可变 `AiSettings.State`；彻底拆除 `AiModelCapabilities.kt` 并落地 `AiModelDialect` 与 5 个轻量厂商方言组件、协议内聚实现、`AiProvider` 通用能力及 `AiModelSelectionOptions`；将进度与状态通知收敛至 `ParadoxLocalisationManipulationService`、`ManipulateLocalisationActionBase` 与 `ManipulateLocalisationIntentionBase`，升级 3 个非 AI Action 与 6 个异步非 AI Intention 进度显示并理顺三份 Bundle 边界。
  - 全量离线回归套件（`./gradlew test --tests "icu.windea.pls.core.data.JsonServiceTest" --tests "icu.windea.pls.ai.*" --tests "icu.windea.pls.lang.actions.*" --tests "icu.windea.pls.lang.intentions.*" --tests "icu.windea.pls.lang.manipulation.*" --tests "icu.windea.pls.lang.codeInsight.hints.*" --no-daemon --console=plain`）通过：共 `300` 个测试，其中 `278` 个实跑全部通过（含 `JsonServiceTest` 14 项、`AiSettingsPersistenceTest` 2 项真实写盘与重加载、`AiProviderRequestsAndModelsTest` 14 项及 `ParadoxLocalisationManipulationServiceTest` 2 项）、`22` 个受 `ChronicleAssume.includeAi()` 门控的 `LocalisationAiMatrixTest` 按预期跳过、`0` 个失败、`0` 个错误。
  - 真实端点全量矩阵验证（`./gradlew test "-Dchronicle.test.include.ai=true" --tests "icu.windea.pls.ai.matrix.LocalisationAiMatrixTest" --no-daemon --console=plain`）通过：`22` 个用例中 `15` 个通过、`7` 个因未配置外部密钥按约定跳过、`0` 失败、`0` 错误；核查 `build/test-results/ai-audit/live/*/session.json`，`aihubmix` (`deepseek-v4.1-flash`, 2 轮)、`deepseek` (`deepseek-flash`, 4 轮)、`google` (`gemini-3.8-flash`, 2 轮) 与 `ollama` (`gemma4:e4b`, 1 轮) 全部成功且 `reasoningTokens` 均为 `0`。
  - 插件打包验证（`./gradlew buildPlugin --no-daemon --console=plain`）通过，输出 `Paradox-Chronicle-3.1.1-dev.zip` 大小为 `28,439,195` 字节（约 `27.12 MB`，包含 `14` 个 JAR），经 ZIP 条目检查确认 `lib/` 下存在 `0` 个 `kotlinx-serialization-*.jar`。
- Phase 11（`2026-12-04`）：
  - 完成夹具修复与去模组根清理（补齐中/英文第 8 行图标结束标记 `£` 并保持 `ParadoxLocalisation.Text.flex` 不动、移除 `testData/ai/` 下 `descriptor.mod`/`.metadata/`、简化 `AiTestMatrixSupport` 为 `ParadoxRootInfo.Injected` 并保留纯内存 `ParadoxRootInfo.Mod` 单测）、`core.data.JsonExtensions` 与 `JsonService.readObjectOrNull` 下沉、协议/提供商/预设 `docsUrl`/方言 KDoc 补全、`AiSettings` 语义化写接口 `save`/`updateDefaultSelection` 收敛，以及 `AiSettingsPersistenceTest` 改用非内部 `com.intellij.configurationStore.deserialize` + `loadState`（确认编译零内部 API 告警）。
  - 全量离线回归套件（`./gradlew test --tests "icu.windea.pls.core.data.*" --tests "icu.windea.pls.ai.*" --tests "icu.windea.pls.lang.actions.*" --tests "icu.windea.pls.lang.intentions.*" --tests "icu.windea.pls.lang.manipulation.*" --tests "icu.windea.pls.lang.codeInsight.hints.*" --no-daemon --console=plain`）通过：共 `308` 个测试，其中 `286` 个实跑全部通过（含 `JsonServiceTest`、`AiSettingsPersistenceTest`、`LocalisationAiContextTest` 与 `LocalisationAiDatasetContextTest` 等）、`22` 个受 `ChronicleAssume.includeAi()` 门控的 `LocalisationAiMatrixTest` 按预期跳过、`0` 个失败、`0` 个错误。
  - 真实端点全量矩阵验证（`./gradlew test "-Dchronicle.test.include.ai=true" --tests "icu.windea.pls.ai.matrix.LocalisationAiMatrixTest" --no-daemon --console=plain`）通过：`22` 个用例中 `15` 个实跑全部通过、`7` 个因未配置外部密钥跳过、`0` 个失败、`0` 个错误；核查 `build/test-results/ai-audit/live/*/session.json`，`aihubmix` (`deepseek-v4.1-flash`)、`deepseek` (`deepseek-flash`)、`google` (`gemini-3.8-flash`) 与 `ollama` (`gemma4:e4b`) 均 `SUCCEEDED` 且 `reasoningTokens` 均为 `0`。
  - 插件打包验证（`./gradlew buildPlugin --no-daemon --console=plain`）通过（扫描 `399` configurables），输出 `Paradox-Chronicle-3.1.1-dev.zip` 大小为 `28,441,955` 字节（约 `27.12 MB`，包含 `14` 个 JAR），`lib/` 下 `kotlinx-serialization-*.jar` 数量仍为 `0`。
- Phase 12（`2026-12-04`）：
  - 维护者完成 `9132a20954` ~ `0a70aa480a` 共 6 笔架构收敛与代码清理提交，独立拆出 `AiSettingsService`、`AiProviderRegistry`、`AiProviderPresetRegistry`、`LocalisationAiContextContributorRegistry`、`AiProviderSupport`、`AiModelDialectSupport`、`AiPromptManager` 等组件与支撑文件，并将具体实现隔离至 `provider/{providers,presets,dialects}`、`transport/decoders` 与 `localisation/context/contributors`；已完成维护者本地测试与 `runIde` 调试验证。
  - 文档同步后离线回归套件（`./gradlew test --tests "icu.windea.pls.core.data.*" --tests "icu.windea.pls.ai.*" --tests "icu.windea.pls.lang.actions.*" --tests "icu.windea.pls.lang.intentions.*" --tests "icu.windea.pls.lang.manipulation.*" --no-daemon --console=plain`）通过：共 `284` 个测试，其中 `262` 个实跑全部通过、`22` 个受 `ChronicleAssume.includeAi()` 门控的 `LocalisationAiMatrixTest` 按预期跳过、`0` 个失败、`0` 个错误，编译零内部 API 告警。

---

## 仍需持续关注与评估的后续事项

（说明：原评估项 `#1`（IDEA `263` 下 `SerializablePersistentStateComponent` XML 持久化兼容性）与 `#10` 中的平台持久化验证部分已由 Phase 4 的 `AiSettingsPersistenceTest` 实测关闭；`#4` 中的 `JsonService` 非美化配置缺陷已于 `2026-12-17` 依据 [report-deferred-evaluations-v3.1.1.md](../reports/report-deferred-evaluations-v3.1.1.md) 修复关闭，且 `#2`/`#5`/`#6` 已正式裁定维持现行策略归档；其余事项留待后续迭代按需跟进。）

1. **Provider 列表 UI 交互演进**：首轮以 `JBList` + `DialogWrapper` 保证稳定性与无障碍操作；后续可评估是否演进为类插件列表风格的自定义卡片列表。
2. **Prompt Caching 实际命中率与局部语法校验（已裁定常规运行期观察）**：已在 `session.json` 实测验证 `cached_tokens` 命中且 `LocalisationRichTextValidatorTest` 已独立覆盖 6 类定界符校验；后续仅在真实使用与审计日志中常规观察命中收益及复杂嵌套富文本误报/漏报率，无需额外改动代码。
3. **错误提示脱敏巡检与 `HttpClient` 闲置回收**：持续审计 `idea.log` 与通知文案防止凭据或敏感头泄露，并评估是否需要在配置切换或插件卸载时显式释放闲置 JDK `HttpClient` 实例。
4. **流式/非流式超时边界与 `JsonService` 非美化配置（`JsonService` 已修复关闭）**：持续跟踪模型拉取、连接测试的短超时与首个有效响应短路取消稳定性；其中 `JsonService.resolveFormat` 已于 `2026-12-17` 修复为仅在 `options.prettyPrint` 为 `true` 时设置 `prettyPrintIndent`（避免 `kotlinx-serialization-json 1.11.0` 下 `JsonOptions(prettyPrint = false)` 必抛 `IllegalArgumentException`），附 `NOTE 3.1.1` 注释并在 `JsonServiceTest` 补充紧凑模式往返回归测试。
5. **`ParadoxGameType.getDefault()` 的平台耦合与扩展端点复验（已裁定维持现行契约）**：纯组装/单测接口继续保持以 `ParadoxGameType.Core` 作为默认参数（避免无 `Application` 单测 NPE），`LocalisationAiMatrixTest` 继续沿用 `C1-5` 在线分层抽样与环境缺失跳过契约，并在配置有效密钥及本地/远端 Ollama 服务时按需复验。
6. **存量通用多类型单文件后续按需评估（已裁定维持成组维护）**：`AiSettingsService`、`AiRole`、`AiFinishReason`、`AiStreamFraming`、`LocalisationAiProgressStage` 与 `LocalisationAiPromptModels` 等已于 Phase 12 完成独立拆分；剩余 `AiSettings.kt`（主设置模型及其 5 个嵌套子配置段）与 `AiErrors.kt`（`AiError` 密封层次与对应异常类）属于紧耦合的同源模型家族，正式裁定保持按关联关系成组单文件维护。
7. **反向关联定义上下文扩展（未实施）**：基于 `ParadoxLocalisationService.resolveRelatedDefinitions` 与 `relatedLocalisationPatterns` 从本地化键名反向查找所属事件或定义的上下文化策略，Phase 6 暂不实现，留待后续结合成本与噪点评估按需引入。
8. **基于 `contextLength` 的自适应上下文压缩策略（未来演进）**：当前仅在模型元数据层提取并持久化 `contextLength`，暂未根据模型上下文窗口动态裁剪或压缩 `<context>` 内容，留待后续迭代按需引入。
9. **多模态输入/输出格式支持（未来演进）**：当前已预留 `AiModality` 与 `inputModalities`/`outputModalities` 元数据字段且默认仅使用 `TEXT`，非文本多模态请求载荷与流事件留待后续扩展。
10. **本地化文本图标 `£...£` 结束标记的跨游戏词法兼容性**：`ParadoxLocalisation.Text.flex` 当前全局要求图标以 `£` 结尾且 `construct_icons.test.yml` 依赖该负向检查；后续可在评估各游戏实际引擎行为后结合 `ParadoxSyntaxConstraint` 或语法放宽策略统一演进（参见 [localisation-syntax-advanced-rich-text.md](../proposals/localisation-syntax-advanced-rich-text.md) 与 [ideas.md](../ideas.md)）。
11. **`ParadoxRootInfo.Injected` 在生产核心分析链路中的系统性兼容**：测试夹具已统一收敛为 `ParadoxRootInfo.Injected`，生产代码中 `resolveFileInfo`、`SearchScope`、`isEquivalent` 等底层分析机制对 `Injected` 的全面兼容留待独立专题梳理与验证。

---

## 修订记录

- `2026-12-03`：创建初始自包含 ADR，确立核心架构决策、执行蓝图与评估问题清单，开始 Phase 1 底座实现。
- `2026-12-03`：完成 Phase 1 核心底座落地与全离线测试矩阵验证，更新勾选状态、关键代码路径、实测结果及新发现评估问题（#6、#7）。
- `2026-12-03`：完成 Phase 2 `context/`、`prompts/`、`util/` 领域编排与 `LocalisationAiResult.fromLine` 加固落地及对应测试验证，更新勾选状态、关键代码路径、实测结果及新发现评估问题（#8、#9）。
- `2026-12-03`：完成 Phase 3 `ai.settings` 垂直自包含、UI/入口迁移、`LangChain4J` 依赖剥离及旧代码/资源清理，更新勾选状态、关键代码路径、依赖核查与实测记录及新评估问题（#10）。
- `2026-12-03`：完成 Phase 4 平台持久化集成测试（`AiSettingsPersistenceTest`）、真实端点冒烟验证（`LocalisationAiSmokeTest`）、文档与索引清理更新、`buildPlugin` 分发包体积对比，Phase 4 阶段性告一段落。
- `2026-12-03`：构建 `ai/stellaris_localisation/` 群星多文件测试数据集与解耦的「数据集 × 提供商」测试矩阵（替换旧 `LocalisationAiSmokeTest`），同步加固 `AiErrorParser`、`AiHttpTransport` 与 `AiModelSelector`，完成离线与真实端点逐项验证并更新 ADR 实测记录。
- `2026-12-03`：补充 Phase 5 架构收敛重构（`ai.localisation` 垂直分包、组件去单例）、`ai.audit` 审计基础设施与 `debug` 日志细化蓝图，进入 Phase 5 实施。
- `2026-12-03`：完成 Phase 5 架构收敛重构（打平 `AiResult`、纯化 `ai.context`/`ai.prompts`、建立 `ai.localisation` 垂直包并撤除 `ai.util`、组件去单例）、`ChronicleDataPathService.aiAuditPath` 与 `ai.audit` 审计基础设施、`AiSettings.enableAudit` 与 `debug` 日志细化，完成测试迁移/扩充、文档更新及 `buildPlugin` 验证，Phase 5 实现已收尾（待继续验收与后续修订）。
- `2026-12-03`：补充 Phase 6 引用解析类 `AiContextContributor`（参数/封装变量级联防环与双路径概念解析）、精简配置收敛及多游戏测试数据集方案，进入 Phase 6 实施。
- `2026-12-03`：完成 Phase 6 引用解析类上下文贡献者、5 项默认配置收敛、Stellaris/HOI4/Vic3 多游戏测试数据集与矩阵扩展、文档与路线图更新、全量离线测试与 DeepSeek 多游戏真实端点验证及 `buildPlugin` 打包检查，Phase 6 实现已收尾（待继续验收与后续修订）。
- `2026-12-03`：补充 Phase 7 设计蓝图（跨语言目标语泄露防护、Prompt/Context Locale 格式对齐、审计 `input.txt`、`POLISH` 矩阵维度与中转站模型选型优先级），进入 Phase 7 实施。
- `2026-12-04`：完成 Phase 7 全项修复、多游戏翻译/润色测试矩阵、真实端点与 `buildPlugin` 验证及文档同步，Phase 7 实现已收尾（待继续验收与后续修订）。
- `2026-12-04`：统一全文状态与验收口径为“阶段性告一段落”，补充 Phase 8（后续修订 1）问题根因、设计蓝图与未来演进条目，进入 Phase 8 实施。
- `2026-12-04`：完成 Phase 8（后续修订 1）全部修复、交互优化与模型能力/思考等级链路改造，同步更新用户文档、`CHANGELOG.md`、`roadmap/v3.1.1.md` 与本 ADR，完成全量离线测试、真实端点矩阵及 `buildPlugin` 验证，本阶段实现已收尾（待继续验收与后续修订）。
- `2026-12-04`：补充 Phase 9（后续修订 2）排查发现、DeepSeek 思考探测/控制设计、`PersistentStateComponentWithModificationTracker<Element>` 持久化根治方案与进度优化清单，进入 Phase 9 实施。
- `2026-12-04`：完成 Phase 9（后续修订 2）全部修复、测试加固、真实端点与 `buildPlugin` 验证，并同步更新用户文档、`roadmap/v3.1.1.md` 与本 ADR，Phase 9 阶段性告一段落（待继续验收与后续修订）。
- `2026-12-04`：补充 Phase 10（后续修订 3）4 项架构纠偏的根因定位（含 `kotlinx-serialization` `1.13.0` 与平台 `1.11.0` `PluginClassLoader` 自优先冲突）、重构方案与任务清单，进入 Phase 10 实施。
- `2026-12-04`：完成 Phase 10（后续修订 3）全部重构、单测与回归测试、真实端点矩阵及 `buildPlugin` 包检验，并同步更新 `CHANGELOG.md`、`roadmap/v3.1.1.md` 与本 ADR，Phase 10 阶段性告一段落（待继续验收与后续修订）。
- `2026-12-04`：补充 Phase 11（后续修订 4）设计决策、权衡边界与任务清单（明确保持 `ParadoxLocalisation.Text.flex` 与生产 `Injected` 核心底座不强改并记入后续事项），进入 Phase 11 实施。
- `2026-12-04`：完成 Phase 11（后续修订 4）全部重构、夹具清理、文档注释补全、离线与真实端点全量验证及 `buildPlugin` 检验，并同步更新 `roadmap/v3.1.1.md` 与本 ADR，Phase 11 阶段性告一段落（待继续验收与后续修订）。
- `2026-12-04`：补充 Phase 12（`9132a20954` ~ `0a70aa480a`）包结构单数化、实现目录隔离、`*Registry` 收敛与 `AiSettings`/`AiSettingsService` 分离记录，更新现状包结构与关键组件清单，本阶段暂且告一段落（未来仍会在 `v3.1.1` 中继续推进后续评估与改进）。
- `2026-12-17`：依据 [report-review-items-v3.1.1.md](../reports/report-review-items-v3.1.1.md) 第 6 节定案，在第 6 节及 `SseEvent.kt` 补充 WHATWG SSE 规范细则与两处工程取舍（`dispatch()` 重置 `currentRetry`、`flush()` 冲刷 EOF 尾帧），并确认 `LocalisationAiMatrixTest` 在线分层抽样与去除默认 `dataset` 参数边界。
- `2026-12-17`：依据 [report-deferred-evaluations-v3.1.1.md](../reports/report-deferred-evaluations-v3.1.1.md) 第 4 节定案落地 AI ADR `#4` 修复并归档确认 `#2`/`#5`/`#6` 裁定——在 `JsonService.resolveFormat` 中仅于 `options.prettyPrint` 为 `true` 时赋值 `prettyPrintIndent`（消除 `kotlinx-serialization-json 1.11.0` 下 `JsonOptions(prettyPrint = false)` 必抛 `IllegalArgumentException` 的隐患，附 `NOTE 3.1.1` 注释并在 `JsonServiceTest` 补充紧凑序列化往返回归测试），并同步更新后续事项 `#2`/`#4`/`#5`/`#6` 的归档状态。
