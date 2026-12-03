# `icu.windea.pls.ai` 模块轻量化重构与自研客户端架构（v3.1.1）

> - 模块：AI 集成（`icu.windea.pls.ai`）
> - 版本：`v3.1.1`
> - 日期：`2026-12-03`
> - 状态：进行中（探索分支 `explore/lightweight-ai` 推进中）
> - 标签：`ai` / `lightweight` / `transport` / `providers` / `settings` / `architecture`
> - 关联提案：[lightweight-ai-module.md](../proposals/lightweight-ai-module.md)、[plugin-settings-refactor-and-redesign.md](../proposals/plugin-settings-refactor-and-redesign.md)、[options-vs-settings.md](../proposals/options-vs-settings.md)
> - 参考调研：[report-ai-module-3.1.0.md](../reports/report-ai-module-3.1.0.md)、[report-ai-reference-rikkahub-3.1.0.md](../reports/report-ai-reference-rikkahub-3.1.0.md)、[report-ai-reference-proxyai-3.1.0.md](../reports/report-ai-reference-proxyai-3.1.0.md)、[report-ai-reference-opencode-3.1.0.md](../reports/report-ai-reference-opencode-3.1.0.md)

## 背景与设计目标

`icu.windea.pls.ai` 在 `v3.1.0` 中以约 3300 行 Kotlin 源码承接本地化翻译与润色工作流，却通过 `LangChain4J` 1.22.0 引入了 8 个依赖 JAR、第二套 JSON 栈（Jackson 2.22）与 `Mutiny Zero` 响应式桥接，带来约 4.27 MB 运行期依赖开销，且造成多处设计痛点：
- 业务与流式签名直接暴露第三方库类型，请求体序列化、流解析、代理注入与重试策略均无法受控定制。
- `services/`、`manipulation/`、`providers/` 混用平台 `@Service`、普通单例 `*Service` 与空标记接口 `AiService`，职责边界模糊。
- `OPEN_AI`/`ANTHROPIC`/`LOCAL` 枚举将协议与厂商耦合，重复维护三套 `Options`/`Properties`/`AtomicProperties`，并按系统语言硬编码默认模型与端点。
- 未显式复用仓库既有的 `ProxyService`；`PasswordSafe` 属性委托存在 EDT 同步读写风险；连接测试采用阻塞式模态进度条。
- 自研 455 行模板引擎与 655 行单测仅用到极少指令；`MessageWindowChatMemory` 未写入模型回复且 `memorySize=0` 时抛异常；行解析缺少围栏与越界防护。

本架构决策旨在**严守 GNU GPL-3.0 洁净重写原则**（仅借鉴行业公开架构思路，不照抄外部参考仓库代码）的前提下，完成以下核心目标：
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
- **三段式流解码**：传输读取（按行分帧输出 `SseEvent` 或 Ollama NDJSON 原始 JSON 行）→ 协议级有状态 `AiStreamDecoder`（4 种协议各自实现）→ 统一 `AiStreamChunk` 密封事件（收敛为 `TextDelta`、`ThinkingDelta`、`Usage`、`Finish`、`Error`）。
- **错误体递归提取与默认 3 次退避重试**：定义 `AiHttpException` 与 `AiError` 密封分类，利用 `JsonService` 从非 2xx JSON 错误体递归提取 `error` / `detail` / `message` / `description`；流式与单次调用默认启用 3 次可重试退避（仅针对网络错误、超时、408/429 与 5xx 等 `isRetryable` 故障），并严格放行 `CancellationException`（禁止使用普通 `runCatching` 吞掉取消信号）。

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

### Phase 4：全链路验证、文档清理与定案封存

- [ ] 补全并运行“离线矩阵 + `ChronicleAssume.includeAi()` 真实端点冒烟”测试。
- [ ] 同步清理或归档 `documents/design/prompt-template-engine.md`，更新 `docs/zh/ai.md`、`docs/en/ai.md`、`CHANGELOG.md` 与 `documents/notes/roadmap/v3.1.1.md`。
- [ ] 完成本 ADR 的关键代码位置、最终结论整理与状态封存，再合入 `dev/3.1.1-dev`。

---

## 关键代码位置

### Phase 1：协议中立底座、三层提供商与传输层

- 模型层：`src/main/kotlin/icu/windea/pls/ai/model/AiMessage.kt`、`AiChatRequest.kt`、`AiUsage.kt`、`AiStreamChunk.kt`、`AiErrors.kt`
- 提供商层：`src/main/kotlin/icu/windea/pls/ai/providers/AiProtocol.kt`、`AiModelDescriptor.kt`、`AiProviderOptions.kt`、`AiProviderPresets.kt`、`AiModelSelector.kt`、`AiProvider.kt`、`OpenAiProvider.kt`、`AnthropicProvider.kt`、`GoogleProvider.kt`、`OllamaProvider.kt`、`AiProviders.kt`
- 传输与解码层：`src/main/kotlin/icu/windea/pls/ai/transport/SseEvent.kt`、`AiStreamDecoder.kt`、`AiErrorParser.kt`、`AiHttpTransport.kt`
- 离线测试与夹具：`src/test/kotlin/icu/windea/pls/ai/providers/AiProviderRequestsAndModelsTest.kt`、`src/test/kotlin/icu/windea/pls/ai/transport/AiStreamDecoderTest.kt`、`src/test/kotlin/icu/windea/pls/ai/transport/AiHttpTransportOfflineMatrixTest.kt`、`src/test/resources/ai/stream_traces/*.jsonl`

### Phase 2：`context/`、`prompts/`、`util/` 与结果解析加固

- 估算与结果解析：`src/main/kotlin/icu/windea/pls/ai/model/AiTokenEstimator.kt`、`src/main/kotlin/icu/windea/pls/ai/model/results/LocalisationAiResult.kt`
- 上下文注入层：`src/main/kotlin/icu/windea/pls/ai/context/AiContextOptions.kt`、`AiContextModels.kt`、`AiContextContributor.kt`、`LocalisationMetadataContextContributor.kt`、`LocalisationKeyNamespaceContextContributor.kt`、`LocalisationNeighborContextContributor.kt`、`LocalisationOtherLocaleContextContributor.kt`、`LocalisationRichTextSyntaxContextContributor.kt`、`SyntheticMemoryContextContributor.kt`、`AiContextManager.kt`
- 提示词组装与静态资源：`src/main/kotlin/icu/windea/pls/ai/prompts/AiPromptLoader.kt`、`AiPromptManager.kt`、`src/main/resources/prompts/localisation/*.md`、`src/main/resources/prompts/localisation/syntax/*.md`
- 领域编排层：`src/main/kotlin/icu/windea/pls/ai/util/ParadoxLocalisationRichTextValidator.kt`、`ParadoxLocalisationAiModels.kt`、`ParadoxLocalisationAiManager.kt`
- Phase 2 测试：`src/test/kotlin/icu/windea/pls/ai/context/AiContextManagerTest.kt`、`src/test/kotlin/icu/windea/pls/ai/prompts/AiPromptManagerTest.kt`、`src/test/kotlin/icu/windea/pls/ai/model/results/LocalisationAiResultTest.kt`、`src/test/kotlin/icu/windea/pls/ai/util/ParadoxLocalisationAiManagerTest.kt`

### Phase 3：`ai.settings` 垂直自包含、入口迁移与依赖剥离

- 设置与凭据层：`src/main/kotlin/icu/windea/pls/ai/settings/AiSettings.kt`、`AiCredentialManager.kt`、`AiSettingsOperations.kt`、`AiSettingsDialogs.kt`、`AiSettingsConfigurable.kt`
- 动作、意向与共享弹窗/通知辅助：`src/main/kotlin/icu/windea/pls/ai/util/ParadoxLocalisationAiUiSupport.kt`、`src/main/kotlin/icu/windea/pls/ai/actions/localisation/*.kt`、`src/main/kotlin/icu/windea/pls/ai/intentions/localisation/*.kt`
- 描述符、资源束与跨页路由：`src/main/resources/META-INF/chronicle-ai.xml`、`src/main/resources/META-INF/chronicle-base.xml`、`src/main/resources/messages/ChronicleAiBundle*.properties`、`src/main/resources/messages/ChronicleBaseBundle*.properties`、`src/main/kotlin/icu/windea/pls/base/settings/ChronicleIntegrationSettingsConfigurable.kt`
- Phase 3 测试：`src/test/kotlin/icu/windea/pls/ai/settings/AiSettingsTest.kt`

### 阶段实测验证记录

- Phase 1（`2026-12-03`）：`./gradlew compileKotlin compileTestKotlin test --tests "icu.windea.pls.ai.*"` 构建通过。共执行 61 个测试，其中 54 个通过（含 19 个 Phase 1 新增离线测试与 35 个既有的 `PromptTemplateEngineTest`）、7 个受 `ChronicleAssume.includeAi()` 门控的既有测试按预期跳过、0 个失败。
- Phase 2（`2026-12-03`）：`./gradlew compileKotlin compileTestKotlin test --tests "icu.windea.pls.ai.*" --no-daemon --console=plain` 构建通过。共执行 79 个测试，其中 72 个通过（含 18 个 Phase 2 新增测试、19 个 Phase 1 离线测试与 35 个既有的 `PromptTemplateEngineTest`）、7 个受 `ChronicleAssume.includeAi()` 门控的既有测试按预期跳过、0 个失败。
- Phase 3（`2026-12-03`）：
  - 移除 `build.gradle.kts` 中 4 个 `dev.langchain4j:*` 依赖并清理全部旧版 `LangChain4J` 链路、旧模板引擎与旧设置实现后，`./gradlew dependencies --configuration runtimeClasspath --no-daemon --console=plain` 输出中已无 `langchain4j`、`jackson` 与 `mutiny-zero` 依赖。
  - `./gradlew compileKotlin compileTestKotlin test --tests "icu.windea.pls.ai.*" --no-daemon --console=plain` 全量编译与测试通过：共执行 41 个测试（涵盖 `AiSettingsTest`、`AiContextManagerTest`、`AiPromptManagerTest`、`LocalisationAiResultTest`、`ParadoxLocalisationAiManagerTest`、`AiProviderRequestsAndModelsTest`、`AiStreamDecoderTest`、`AiHttpTransportOfflineMatrixTest`），41 个全部通过、0 个跳过、0 个失败。

---

## 需要持续分析与评估的问题清单

1. **`SerializablePersistentStateComponent` 在 IDEA 263 下的 XML 序列化行为**：需在引入 `AiSettings` 时实测扁平 `@Serializable data class`、默认值缺省省略（`encodeDefaults`）以及嵌套列表在 IDEA 263 `XmlSerializer` / `kotlinx-serialization` 下的持久化与反序列化兼容性。
2. **Provider 列表 UI 交互演进**：首轮以 `TableView` + `ToolbarDecorator` 或紧凑双行 `JBList` + `DialogWrapper` 保证稳定性；待完整功能与测试稳固后，再评估是否有必要演进为类插件列表风格的自定义卡片列表。
3. **Prompt Caching 实际命中与本地化指令效果**：需在 Phase 2 / Phase 4 结合真实端点响应 `usage` 字段（如 `cached_tokens`、`cache_read_input_tokens`）评估静态前缀拆分与 XML 隔离标签对实际翻译质量及缓存命中的影响。
4. **错误提示脱敏与日志观测性**：需核查流式失败日志与请求调试输出，确保永不将 API Key 或敏感凭据请求头写入 `idea.log`。
5. **非流式与流式共用路径边界**：模型拉取与连接测试在当前阶段需要关注超时配置（短连接/读取超时）与首个有效包短路取消的行为一致性。
6. **`JsonService` 非美化模式与 `prettyPrintIndent` 约束**：Phase 1 实测发现 `JsonOptions` 默认 `prettyPrintIndent = "  "`；当以 `prettyPrint = false` 调用 `JsonService.write` 时，若未将 `prettyPrintIndent` 保持为 `"    "`，`kotlinx.serialization` 会抛出 `IllegalArgumentException`。当前已在 `AiProviderSupport` 中显式指定 `prettyPrintIndent = "    "`，后续可评估是否在 `JsonService.resolveFormat` 中仅在 `prettyPrint == true` 时设置 `prettyPrintIndent`。
7. **`AiHttpTransport` 客户端生命周期与关闭时机**：当前按 `(Proxy?, connectTimeoutMs)` 缓存 JDK `HttpClient` 实例以复用连接池与线程；在 Phase 3 迁移设置与插件卸载收口时，需评估是否需要按端点变化或生命周期清理闲置客户端实例。
8. **`ParadoxGameType.getDefault()` 对平台应用服务的隐式依赖**：Phase 2 单测发现 `ParadoxGameType.getDefault()` 会读取 `ChronicleSettings.getInstance()`，在无 `Application` 环境的纯 JUnit4 单测中作为默认参数求值会触发 `NullPointerException`；纯函数/无头组装接口应以 `ParadoxGameType.Core` 作为默认参数，将默认游戏类型解析留在平台调度边界内部。
9. **本地化文本内部非转义引号与跨语言参考语言选型策略**：`ParadoxLocalisationRichTextValidator` 目前对定界符做轻量静态核验并输出告警，而 `LocalisationOtherLocaleContextContributor` 默认仅查询 `l_english` 作为参考；Phase 3 已在 `AiContextSettings` 与设置页提供 `referenceLocales` 配置项，后续可结合实际反馈进一步细化嵌套富文本的局部校验开关。
10. **Phase 4 真实端点冒烟与 `SerializablePersistentStateComponent` 集成实测**：Phase 3 清理了绑定旧 `ChatModelProvider` 的 3 个 `ChronicleAssume.includeAi()` 门控旧测试，Phase 4 需基于 `AiProviders`、`AiSettings` 与 `ParadoxLocalisationAiManager` 重建真实端点冒烟测试，并补充平台容器下的 `AiSettings` XML 持久化往返集成验证。

---

## 修订记录

- `2026-12-03`：创建初始自包含 ADR，确立核心架构决策、执行蓝图与评估问题清单，开始 Phase 1 底座实现。
- `2026-12-03`：完成 Phase 1 核心底座落地与全离线测试矩阵验证，更新勾选状态、关键代码路径、实测结果及新发现评估问题（#6、#7）。
- `2026-12-03`：完成 Phase 2 `context/`、`prompts/`、`util/` 领域编排与 `LocalisationAiResult.fromLine` 加固落地及对应测试验证，更新勾选状态、关键代码路径、实测结果及新发现评估问题（#8、#9）。
- `2026-12-03`：完成 Phase 3 `ai.settings` 垂直自包含、UI/入口迁移、`LangChain4J` 依赖剥离及旧代码/资源清理，更新勾选状态、关键代码路径、依赖核查与实测记录及新评估问题（#10）。
