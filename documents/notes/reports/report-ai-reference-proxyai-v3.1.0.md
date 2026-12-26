# AI 参考项目调研：carlrobertoh/ProxyAI 对 Spike 1 的启示（3.1.0 快照）

> - 版本：`v3.1.0`
> - 日期：`2026-11-29`
> - 状态：`调研快照`
> - 参考对象：`carlrobertoh/ProxyAI`，参考快照 commit `1c7a856`（版本 `3.8.2`，`git rev-parse --short HEAD`）。
> - 调研范围：`carlrobertoh/ProxyAI` 公开仓库中的 AI 设置页面与凭据、提供商与模型选择、HTTP/Koog 客户端分层、提示词与上下文注入、Token 截断、测试基础设施，以及相关资源与用户文档；仅做只读调研，不修改参考仓库。

## 摘要

- `ProxyAI` 的规模与定位是“全功能 AI 编程助手”，其设置页面、提供商目录、Agent 框架、MCP/ACP 与工具调用体系远大于 Paradox Chronicle 的本地化 AI 工作流；本报告的价值主要在于平台实践、客户端契约与测试手法，而不是整体架构照搬。
- 设置页面采用“父页面导航 + 每个提供商一个 `Configurable`”的拆分方式，`ServiceConfigurable` 本身只负责跳转，不承载状态；非密钥字段通过 `PersistentStateComponent` 存储，API Key 通过 `PasswordSafe` 存储，二者边界清晰。
- 多提供商预设与自定义端点并存：`ServiceType` 负责“提供商/服务”维度，`CustomServiceTemplate` 负责预设模板，`CustomServicesSettings` 用带 UUID 的列表保存多组自定义 OpenAI 兼容端点；自定义端点支持 URL、Headers、Body 与占位符，但这也带来了明显的 UI 与维护复杂度。
- 凭据安全并非完全统一：API Key 走 `PasswordSafe`，但代理密码仍是 `AdvancedSettingsState` 中的普通字符串字段并写入设置 XML；这是一处不应照搬的边界。
- 网络层当前以 Koog + Ktor（Apache5 引擎）为主，`HttpClientProvider` 自己维护代理配置、超时与 IDE 证书上下文；它没有接入 IDEA 的 `HttpConfigurable` 代理设置，而是复用 `CertificateManager` 的 SSL 上下文。对于 Paradox Chronicle 而言，已有的 `ProxyService` + JDK `HttpClient` 更轻，直接替换为 Ktor 并不划算。
- 取消模型以协程 `Job` + `CancellableRequest` 为核心，设置页面的“测试连接”是异步、可取消、非阻塞的；但部分表单仍使用 `runBlocking` 读取凭据或拉取模型，存在 UI 线程阻塞风险，不宜直接照搬。
- 提示词管理是“资源文件 + 简单占位符替换 + 用户可编辑覆盖”，没有自研模板引擎；上下文注入以 `referencedFiles`、`psiStructure`、编辑器选区和 Git diff 为主，并通过设置开关控制。该方向与 Paradox Chronicle 当前的模板引擎形成鲜明对比，值得优先收敛。
- 截断以 jtokkit 的 cl100k token 计数为基础，补全前缀/后缀各 256 token、Git diff 8192 token、工具结果 16000 token 并采用“头 + 尾 + 间隔标记”策略；但没有看到统一的会话级预算器，仍以局部预算为主。
- 测试使用 `com.sun.net.httpserver.HttpServer` 搭建本地假服务，按服务类型注入 `*.baseUrl` 系统属性，覆盖 JSON、SSE 与 NDJSON 三种响应形态；外部服务完全离线、可断言请求体与流式分片，凭据仍通过平台 `PasswordSafe` 读写，这比 Paradox Chronicle 当前“真实端点 + assume 门控”的模式更适合作为传输层回归基线。
- 建议把 `ProxyAI` 当作“平台最佳实践与测试手法的参考”，而不是“产品架构蓝本”；Spike 1 应收敛到轻量传输契约、统一凭据与端点配置、资源化提示词、可测试的截断策略，并明确排除 Koog Agent、MCP/ACP、工具调用、全提供商目录与重型自定义请求编辑器。

## 调研方法与来源

本次调研仅针对公开仓库 `carlrobertoh/ProxyAI` 的当前快照进行只读阅读，不修改参考仓库，也不在报告中记录任何本地路径或主机私有信息。参考仓库未纳入当前 IDE 的 MCP 索引，因此本次以文件读取与文本检索为主，并对关键类型继承关系、设置注册和测试入口直接阅读源码核对；这不影响对当前快照的事实判断，但限制了对浅克隆之外历史提交的追溯。

- 快照锚点：`git rev-parse --short HEAD` 为 `1c7a856`，`git rev-list --count HEAD` 为 50，`git rev-parse --is-shallow-repository` 为 `true`。因此无法完整追溯 `llm-client` 到 Koog 的历史迁移过程；本报告只对当前快照中可验证的构建声明、代码与 `CHANGELOG.md` 作结论。
- 设置与凭据：`src/main/kotlin/ee/carlrobert/codegpt/settings/**`、`src/main/java/ee/carlrobert/codegpt/settings/**`、`src/main/kotlin/ee/carlrobert/codegpt/credentials/CredentialsStore.kt`、`src/main/resources/META-INF/plugin.xml`。
- 提供商与模型：`src/main/kotlin/ee/carlrobert/codegpt/settings/service/**`、`src/main/kotlin/ee/carlrobert/codegpt/settings/models/**`、`src/main/java/ee/carlrobert/codegpt/settings/service/ServiceType.java`、`src/main/java/ee/carlrobert/codegpt/settings/service/FeatureType.java`。
- 传输与客户端：`src/main/kotlin/ee/carlrobert/codegpt/agent/clients/**`、`src/main/kotlin/ee/carlrobert/codegpt/completions/**`、`src/main/kotlin/ee/carlrobert/codegpt/agent/AgentFactory.kt`、`build.gradle.kts`、`gradle/libs.versions.toml`。
- 提示词与上下文：`src/main/kotlin/ee/carlrobert/codegpt/settings/prompts/**`、`src/main/resources/prompts/**`、`src/main/kotlin/ee/carlrobert/codegpt/completions/CompletionRequestFactory.kt`、`src/main/kotlin/ee/carlrobert/codegpt/completions/CompletionRequestUtil.kt`、`src/main/kotlin/ee/carlrobert/codegpt/psistructure/**`。
- 截断与 Token：`src/main/java/ee/carlrobert/codegpt/EncodingManager.java`、`src/main/kotlin/ee/carlrobert/codegpt/tokens/**`、`src/main/kotlin/ee/carlrobert/codegpt/codecompletions/InfillRequest.kt`、`src/main/kotlin/ee/carlrobert/codegpt/settings/configuration/ConfigurationSettings.kt`。
- 测试：`src/test/kotlin/testsupport/**`、`src/test/kotlin/ee/carlrobert/codegpt/{completions,codecompletions,agent,settings}/**`。
- 用户文档：`docs/pages/providers/cloud/custom.mdx`、`docs/pages/providers/models.mdx`、`docs/pages/configuration/permissions.mdx`、`CHANGELOG.md`。

需要说明的是，参考仓库的可用 Git 历史为浅克隆，无法从提交历史中还原完整的框架迁移路径；以下涉及“迁移”的判断都限定为当前代码与构建脚本中可直接观察到的结果，不把推测写成事实。

## 1. IntelliJ IDEA 设置页面设计与凭据安全

### 1.1 Configurable 的拆分方式

`ProxyAI` 没有把所有提供商塞进一个巨大的设置页面，而是把“导航”和“具体提供商表单”拆开：

- `ServiceConfigurable` 只返回一个由 `ServiceConfigurableComponent` 生成的导航面板，`isModified()` 恒为 `false`，`apply()` 与 `reset()` 为空操作（`src/main/kotlin/ee/carlrobert/codegpt/settings/service/ServiceConfigurable.kt:6-29`）。
- `ServiceConfigurableComponent` 用一组 `ActionLink` 把用户带到 `CodeGPTServiceConfigurable`、`OpenAIServiceConfigurable`、`CustomServiceConfigurable`、`AnthropicServiceConfigurable`、`GoogleSettingsConfigurable`、`MistralServiceConfigurable`、`LlamaServiceConfigurable`、`OllamaSettingsConfigurable` 与 `InceptionServiceConfigurable`（`src/main/kotlin/ee/carlrobert/codegpt/settings/service/ServiceConfigurableComponent.kt:17-50`）。
- 每个具体页面都实现独立的 `Configurable`，例如 `OpenAIServiceConfigurable` 负责创建 `OpenAISettingsForm`、比较当前表单与 `OpenAISettings` 状态、保存 API Key 并在需要时弹出模型替换对话框（`src/main/kotlin/ee/carlrobert/codegpt/settings/service/OpenAIServiceConfigurable.kt:12-40`）。

这种拆分降低了单页复杂度，也让“提供商页面”可以按需延迟创建；代价是页面数量增多，父级页面本身不承担任何配置职责。对于 Paradox Chronicle 这类只有 OpenAI 兼容、Anthropic 兼容与 Ollama 三类协议的插件，可以借鉴“父页面导航 + 协议页面”这一层，但不必复制 9 个提供商页面。

### 1.2 PersistentStateComponent 的使用

非密钥字段使用平台持久化组件：

- `OpenAISettings` 通过 `@State(name = "CodeGPT_OpenAISettings_210", storages = @Storage("CodeGPT_OpenAISettings_210.xml"))` 实现 `PersistentStateComponent<OpenAISettingsState>`（`src/main/java/ee/carlrobert/codegpt/settings/service/openai/OpenAISettings.java:9-31`）。
- `OpenAISettingsState` 只保存 `organization`、`model` 与 `codeCompletionsEnabled`，不包含 API Key（`src/main/java/ee/carlrobert/codegpt/settings/service/openai/OpenAISettingsState.java:5-53`）。
- 设置服务通过 `plugin.xml` 的 `applicationService` 注册（`src/main/resources/META-INF/plugin.xml:112-137`），生命周期由平台管理。
- `AdvancedSettings` 同样使用 `PersistentStateComponent` 保存代理主机、端口、代理密码与连接/读取超时；调试开关则由 `ConfigurationSettings` 保存（`src/main/java/ee/carlrobert/codegpt/settings/advanced/AdvancedSettings.java:9-34`、`src/main/java/ee/carlrobert/codegpt/settings/advanced/AdvancedSettingsState.java:6-15`、`src/main/java/ee/carlrobert/codegpt/settings/advanced/AdvancedSettingsConfigurable.java:34-38`）。
- 代理设置页面由 `AdvancedSettingsConfigurable` 与 `AdvancedSettingsComponent` 组成，使用 `JBPasswordField` 显示密码，但密码最终仍作为普通字符串进入 `AdvancedSettingsState`（`src/main/java/ee/carlrobert/codegpt/settings/advanced/AdvancedSettingsComponent.java:35-78`、`:144-155`）。

这里有一个值得注意的分裂：API Key 走 `PasswordSafe`，代理密码却不走 `PasswordSafe`。从安全边界看，代理密码也是敏感信息，理论上应进入平台凭据存储；`ProxyAI` 当前把代理密码写入设置 XML 的做法不应照搬。

另外，`ProxyAISettingsService` 展示了另一种持久化路径：项目级 `.proxyai/settings.json`，用 `kotlinx.serialization` 读写 `ProxyAISettings`，内容包括 ignore 规则、权限、子代理与 hooks（`src/main/kotlin/ee/carlrobert/codegpt/settings/ProxyAISettingsService.kt:32-47`、`:160-197`）。这是一种“项目内可共享配置文件”的取舍，但与平台设置页面和 `PersistentStateComponent` 是两套体系；Paradox Chronicle 若没有“项目级可提交配置”的需求，不建议引入第二套持久化。

### 1.3 多提供商预设与自定义端点

`ProxyAI` 用两层概念表达“提供商”和“端点预设”：

- `ServiceType` 是一个固定枚举，包含 `PROXYAI`、`OPENAI`、`CUSTOM_OPENAI`、`ANTHROPIC`、`GOOGLE`、`MISTRAL`、`LLAMA_CPP`、`OLLAMA`、`INCEPTION`（`src/main/java/ee/carlrobert/codegpt/settings/service/ServiceType.java:7-16`）。
- `CustomServiceTemplate` 是自定义 OpenAI 兼容端点的预设模板枚举，包含 Azure、DeepInfra、Fireworks、Groq、OpenAI Chat Completions、OpenAI Responses、Together、Ollama、llama.cpp、Mistral、OpenRouter（`src/main/kotlin/ee/carlrobert/codegpt/settings/service/custom/template/CustomServiceTemplate.kt:3-75`）。
- 每个自定义服务通过 `CustomServiceSettingsState` 保存 `id`、`name`、`template`、`contextWindowSize`、`chatCompletionSettings` 与 `codeCompletionSettings`；其中 `id` 使用 UUID，`chatCompletionSettings`/`codeCompletionSettings` 各自保存 `url`、`headers` 与 `body`（`src/main/kotlin/ee/carlrobert/codegpt/settings/service/custom/CustomServiceSettings.kt:157-206`）。
- 多组自定义服务以列表形式保存，`CustomServicesSettings` 在初始化时补齐 UUID，并把旧的按名称存储的 API Key 迁移到按 ID 存储的凭据键（`src/main/kotlin/ee/carlrobert/codegpt/settings/service/custom/CustomServiceSettings.kt:55-139`）。
- 自定义服务的 UI 是一个带列表、工具栏、导入/导出与模板下拉的复杂表单（`src/main/kotlin/ee/carlrobert/codegpt/settings/service/custom/form/CustomServiceForm.kt:53-109`、`:468-621`）；Headers 与 Body 支持结构化编辑和原始 JSON 编辑，Body 还支持 `$OPENAI_MESSAGES`、`$PROMPT` 与 `$CUSTOM_SERVICE_API_KEY` 占位符（`src/main/kotlin/ee/carlrobert/codegpt/settings/service/custom/CustomServicePlaceholders.kt:11-42`、`docs/pages/providers/cloud/custom.mdx:35-86`）。

从建模角度看，`ServiceType` 仍然混合了“厂商”和“协议/服务形态”，例如 `CUSTOM_OPENAI` 是一种兼容协议入口，而 `OPENAI`、`ANTHROPIC` 是具体厂商。对 Paradox Chronicle 更有参考价值的不是这个枚举本身，而是“预设模板 + 可命名端点实例”的思路：预设只提供默认 URL、默认 Headers、默认 Body 与默认模型，用户可以在此基础上保存多个命名端点。

### 1.4 密钥存储与 PasswordSafe

`CredentialsStore` 是 `ProxyAI` 的密钥入口：

- 它用 `ConcurrentHashMap<String, String>` 做进程内缓存，`getCredential` 通过 `PasswordSafe.instance.getPassword(CredentialAttributes(generateServiceName("CodeGPT", keyModel.value)))` 读取，并用 `runBlocking(Dispatchers.IO)` 包裹（`src/main/kotlin/ee/carlrobert/codegpt/credentials/CredentialsStore.kt:10-25`）。
- `setCredential` 先比较缓存中的旧值，只有值发生变化时才调用 `PasswordSafe.instance.setPassword(...)`（`src/main/kotlin/ee/carlrobert/codegpt/credentials/CredentialsStore.kt:27-36`）。
- 凭据键包括 `CODEGPT_API_KEY`、`OPENAI_API_KEY`、`ANTHROPIC_API_KEY`、`GOOGLE_API_KEY`、`OLLAMA_API_KEY`、`MISTRAL_API_KEY`、`INCEPTION_API_KEY`，以及按自定义服务 ID 生成的 `CUSTOM_SERVICE_API_KEY_ID:<id>`（`src/main/kotlin/ee/carlrobert/codegpt/credentials/CredentialsStore.kt:40-84`）。
- `OpenAISettingsForm` 在构造时通过 `ApplicationManager.getApplication().executeOnPooledThread(...)` 异步读取 API Key，再用 `SwingUtilities.invokeLater` 回填输入框；保存发生在 `OpenAIServiceConfigurable.apply()`（`src/main/java/ee/carlrobert/codegpt/settings/service/openai/OpenAISettingsForm.java:22-33`、`src/main/kotlin/ee/carlrobert/codegpt/settings/service/OpenAIServiceConfigurable.kt:25-35`）。
- 自定义服务导出时会把 `apiKey` 置空再序列化，避免把密钥写进导出文件（`src/main/kotlin/ee/carlrobert/codegpt/settings/service/custom/form/CustomSettingsFileProvider.kt:23-32`）。

这套做法的优点是 API Key 不进入 XML、导出文件不泄露密钥、缓存避免重复读钥匙串；不足是 `CredentialsStore` 自身带有 `TODO Refactoring`，部分表单仍用 `runBlocking` 读取凭据，且没有把“凭据读取”抽象成可注入端口。对 Paradox Chronicle 而言，继续使用现有的 `PasswordSafe` 属性委托即可，但应避免在 EDT 上同步读取，并为测试提供一个内存实现或平台测试替身。

### 1.5 环境变量

`ProxyAI` 没有把环境变量作为 API Key 的通用来源：在 `src/main` 中检索 `System.getenv` 只命中命令执行环境、截图目录与 Windows 系统目录，没有命中 AI 密钥；也没有类似 `fromEnv` 或“环境变量名”的设置项。测试中通过 `System.setProperty("<service>.baseUrl", ...)` 覆盖端点，而不是通过环境变量注入密钥（`src/test/kotlin/testsupport/mixin/ExternalServiceTestMixin.kt:100-228`）。

这与 Paradox Chronicle 当前 `OptionProvider` 支持“设置值、默认值、环境变量、默认环境变量”四层来源的设计不同。两者没有绝对优劣：`ProxyAI` 更偏向“显式设置 + 钥匙串”，Paradox Chronicle 更偏向“CI/本地开发可通过环境变量快速切换”。Spike 1 应保留环境变量能力，但要明确优先级、空值语义与“密钥不得回写 XML”的约束。

### 1.6 模型列表拉取

`ProxyAI` 的模型列表策略是“静态目录为主，动态拉取为辅”：

- `ModelCatalog` 用固定映射为每个 `FeatureType` 指定默认模型，例如 `AGENT`/`CHAT` 默认 `PROXYAI_AUTO`，`AUTO_APPLY`/`CODE_COMPLETION`/`NEXT_EDIT` 默认 `MERCURY_EDIT2`（`src/main/kotlin/ee/carlrobert/codegpt/settings/models/ModelCatalog.kt:36-62`）。
- 各提供商的模型列表由 `ModelProvider` 实现提供；Ollama 则读取 `OllamaSettingsState.availableModels`（`src/main/kotlin/ee/carlrobert/codegpt/settings/models/ModelProvider.kt:668-695`）。
- Ollama 设置页在刷新模型时使用 `ReadAction.nonBlocking<List<String>> { fetchOllamaModels(...) }`，再通过 `finishOnUiThread(ModalityState.defaultModalityState())` 回填下拉框，并提交到 `AppExecutorUtil.getAppExecutorService()`（`src/main/kotlin/ee/carlrobert/codegpt/settings/service/ollama/OllamaSettingsForm.kt:157-192`）。
- 拉取实现是 `GET {host}/api/tags`，通过 `HttpClientProvider.createHttpClient()` 发起请求，解析 `models[].name` 并按名称排序（`src/main/kotlin/ee/carlrobert/codegpt/settings/service/ollama/OllamaSettingsForm.kt:173-192`）。
- 自定义 OpenAI 没有“拉取模型列表”的固定入口，模型名来自 Body 中的 `model` 字段；设置测试连接时也从 Body 读取 `model`（`src/main/kotlin/ee/carlrobert/codegpt/settings/service/custom/form/CustomServiceChatCompletionForm.kt:78-92`）。

对 Paradox Chronicle 的启示是：模型列表应是“可刷新的可选增强”，而不是设置页打开时的强制网络请求；对 OpenAI 兼容端点可以显式提供“刷新模型”按钮，对 Ollama 使用 `/api/tags`，对当前未实现动态拉取的提供商则维持静态候选。

### 1.7 异步非阻塞的“测试连接”

在 AI 提供商设置中，`ProxyAI` 的显式“测试连接”只出现在自定义 OpenAI 页面（MCP 设置另有自己的连接测试，不属于本节范围）：

- `CustomServiceChatCompletionForm.testConnection()` 先禁用按钮并改文案为 `Testing...`，然后用当前未保存的 URL/Headers/Body 构造一个临时 `CustomServiceChatCompletionSettingsState`，调用 `CompletionRequestService.testCustomServiceConnectionAsync(...)`，并把返回的 `CancellableRequest` 交给监听器（`src/main/kotlin/ee/carlrobert/codegpt/settings/service/custom/form/CustomServiceChatCompletionForm.kt:74-94`）。
- `testCustomServiceConnectionAsync` 创建 `CoroutineScope(SupervisorJob() + Dispatchers.IO)`，在协程中构造 `CustomOpenAILLMClient`、发送一条 `Test connection` 用户消息、把首个非空文本作为成功信号，并在 `finally` 关闭客户端与协程作用域；返回值是 `CancellableRequest`（`src/main/kotlin/ee/carlrobert/codegpt/completions/CompletionRequestService.kt:89-144`）。
- 监听器在 `onMessage` 收到首个非空消息时显示 `Connection successful!` 并主动取消请求，避免继续等待完整响应；`onError` 显示 `Connection failed: ...`；`onComplete` 在未收到消息但正常结束时也视为成功；`onCancelled` 只恢复按钮状态（`src/main/kotlin/ee/carlrobert/codegpt/settings/service/custom/form/CustomServiceChatCompletionForm.kt:96-148`）。
- 内置提供商没有同样的显式测试按钮；CodeGPT/ProxyAI 的密钥校验通过 `CodeGPTService.syncUserDetailsAsync` 调用 `getUserDetails` 完成，失败只记录日志，成功时更新用户信息并发布消息（`src/main/kotlin/ee/carlrobert/codegpt/settings/service/codegpt/CodeGPTService.kt:27-55`）。

这套设计的核心不是“某个按钮”，而是三个约束：测试使用未保存的临时表单值、网络请求不阻塞 EDT、请求可以被用户取消。Paradox Chronicle 当前的 `checkStatus` 在非单元测试模式下使用 `runWithModalProgressBlocking`，与上述约束相反；Spike 1 可以借鉴 `CancellableRequest` 与协程作用域的做法，把连接测试改为后台任务 + 可取消 + 结果回填。

### 1.8 观察与可借鉴点

- 可借鉴：父页面导航、每提供商独立 `Configurable`、`PersistentStateComponent` 与 `PasswordSafe` 分层、异步测试连接、导出时剥离密钥。
- 可借鉴：按 ID 保存自定义端点及其密钥，避免用“显示名称”作为密钥键；这对多组端点或重命名场景更稳健。
- 需谨慎：`ServiceType` 同时表达厂商与协议，容易在扩展时产生歧义；Paradox Chronicle 若采用“协议 + 预设”模型，应把两者拆开。
- 不适用：9 个提供商页面、662 行的自定义服务表单、任意 Headers/Body 编辑器、导入/导出与原始 JSON 编辑，对 Paradox Chronicle 的本地化 AI 工作流属于过度设计。
- 不适用：代理密码写入普通设置 XML；Paradox Chronicle 应统一走 `PasswordSafe`，或至少不要把代理密码与 API Key 分成两种安全等级。

## 2. IDEA 平台网络适配、客户端分层与自研 vs 框架演进

### 2.1 HttpClientProvider 的实际行为

`ProxyAI` 的网络入口是 `HttpClientProvider`：

- 它创建 `HttpClient(Apache5)`，在引擎配置中调用 `configureProxy(advancedSettings)`（`src/main/kotlin/ee/carlrobert/codegpt/agent/clients/HttpClientProvider.kt:31-43`）。
- 代理来自 `AdvancedSettings` 的 `proxyHost`、`proxyPort`、`proxyType`、`proxyUsername`、`proxyPassword`，支持 HTTP 与 SOCKS；无代理时只设置 `sslContext`（`src/main/kotlin/ee/carlrobert/codegpt/agent/clients/HttpClientProvider.kt:64-103`）。
- SSL 上下文来自 `CertificateManager.getInstance().sslContext`，也就是复用 IDE 的证书管理，而不是自己维护信任库（`src/main/kotlin/ee/carlrobert/codegpt/agent/clients/HttpClientProvider.kt:71`、`:81`、`:87`）。
- 超时通过 Ktor 的 `HttpTimeout` 设置，连接超时使用 `connectTimeout` 秒，请求与 socket 超时使用 `readTimeout` 秒（`src/main/kotlin/ee/carlrobert/codegpt/agent/clients/HttpClientProvider.kt:39-43`）。
- 调试模式下安装 Ktor `Logging`，并对 `Authorization`、`Proxy-Authorization`、`X-Api-Key`、`Api-Key` 做 `sanitizeHeader`，避免把密钥写入日志（`src/main/kotlin/ee/carlrobert/codegpt/agent/clients/HttpClientProvider.kt:45-60`）。
- 注释声称该客户端“for Agent mode”，但 `LLMClientFactory` 在 OpenAI、Anthropic、Google、Mistral、Inception、Llama、Ollama 与 Custom OpenAI 分支中也使用它（`src/main/kotlin/ee/carlrobert/codegpt/settings/models/LLMClientFactory.kt:38-159`）；注释与使用范围存在轻微不一致。

关键事实是：`ProxyAI` **没有**接入 IDEA 的 `HttpConfigurable` 代理设置。它在整个仓库中没有 `HttpConfigurable` 引用，只有 `CertificateManager` 的 SSL 复用；代理配置由插件自己的 Advanced Settings 维护。用户如果只在 IDE 设置里配置了代理，而没在 ProxyAI 的 Advanced Settings 里重复配置，请求未必会走预期代理。这是评估“平台网络适配”时最容易误判的一点。

### 2.2 客户端分层与命名

`ProxyAI` 的 AI 客户端分层大致如下：

- `ServiceType`：提供商/服务枚举（`src/main/java/ee/carlrobert/codegpt/settings/service/ServiceType.java:7-16`）。
- `FeatureType`：功能枚举，区分 `AGENT`、`CHAT`、`CODE_COMPLETION`、`AUTO_APPLY`、`COMMIT_MESSAGE`、`INLINE_EDIT`、`NEXT_EDIT`、`LOOKUP`（`src/main/java/ee/carlrobert/codegpt/settings/service/FeatureType.java:3-11`）。
- `ModelCatalog`：按功能查询可用模型、默认模型与提供商（`src/main/kotlin/ee/carlrobert/codegpt/settings/models/ModelCatalog.kt:36-111`）。
- `ModelProvider`/`ModelProviderRegistry`：把每个 `ServiceType` 的模型目录封装成实现类，并提供 `modelsForFeature`、`providersForFeature`、`findModel` 等查询（`src/main/kotlin/ee/carlrobert/codegpt/settings/models/ModelProvider.kt:32-108`）。
- `ModelSettings`/`ModelSettingsState`：按 `FeatureType` 保存 `model` + `provider`，并负责迁移与变更通知（`src/main/kotlin/ee/carlrobert/codegpt/settings/models/ModelSettings.kt:128-150`、`src/main/kotlin/ee/carlrobert/codegpt/settings/models/ModelSettingsState.kt:8-33`）。
- `LLMClientFactory`：根据 `ServiceType` 与 `FeatureType` 构造 Koog 的 `LLMClient`，并从 `CredentialsStore` 取密钥（`src/main/kotlin/ee/carlrobert/codegpt/settings/models/LLMClientFactory.kt:38-159`）。
- `AgentFactory`：把 `LLMClient` 包装成 `PromptExecutor`，叠加 `RetryingPromptExecutor`，并按模型提供商注入 reasoning/thinking 参数（`src/main/kotlin/ee/carlrobert/codegpt/agent/AgentFactory.kt:188-202`、`:232-300`）。
- `CompletionRequestFactory`/`CompletionRequestUtil`：把业务参数组装成 Koog 的 `Prompt`，并负责提示词与上下文拼接（`src/main/kotlin/ee/carlrobert/codegpt/completions/CompletionRequestFactory.kt:27-60`、`src/main/kotlin/ee/carlrobert/codegpt/completions/CompletionRequestUtil.kt:43-81`）。
- `CompletionService`/`CompletionRequestService`：面向 UI 的编排与异步执行，返回 `CancellableRequest`（`src/main/kotlin/ee/carlrobert/codegpt/completions/CompletionRequestService.kt:26-87`）。

这套分层比 Paradox Chronicle 当前的 `providers/`、`services/`、`manipulation/` 更细，但也存在命名泛化：`CompletionService`、`CodeCompletionService`、`FilteredPromptsService` 等并非平台 `@Service`，`CompletionRequestService` 又是 `object`。Paradox Chronicle 不应照搬这种“到处 Service”的命名，而应继续遵循 `documents/notes/guidelines.md` 的 `Service`/`Manager`/`Util` 约定。

### 2.3 超时、协程与取消

- AI 请求的取消模型是协程 `Job`：`AsyncRequestContext` 持有 `SupervisorJob() + Dispatchers.IO` 作用域、`AtomicBoolean` 取消标记与 `AtomicReference<Job>`；`CancellableRequest.cancel()` 会设置标记、调用 `onCancel` 并 `job.cancel(CancellationException(...))`（`src/main/kotlin/ee/carlrobert/codegpt/completions/AsyncRequestContext.kt:11-30`）。
- `CancellableRequest` 是一个 `fun interface`，只暴露 `cancel()`（`src/main/kotlin/ee/carlrobert/codegpt/completions/ChatTypes.kt:20-22`）。
- 流式执行在 `StreamingCompletionRunner` 中通过 `scope.launch` 收集 `Flow<StreamFrame>`，`CancellationException` 会转为 `onCancelled`，`finally` 中关闭 executor 并取消作用域（`src/main/kotlin/ee/carlrobert/codegpt/completions/StreamingCompletionRunner.kt:16-72`）。
- 内联补全在 `DebouncedCodeCompletionProvider` 中用 `channelFlow` + `awaitClose { currentCallRef.getAndSet(null)?.cancel() }` 绑定平台取消信号，新的请求会先取消旧请求（`src/main/kotlin/ee/carlrobert/codegpt/codecompletions/DebouncedCodeCompletionProvider.kt:48-83`）。
- 设置页的异步操作使用 `ReadAction.nonBlocking(...).finishOnUiThread(...).submit(AppExecutorUtil.getAppExecutorService())`，例如 Ollama 模型刷新与自定义服务设置读取（`src/main/kotlin/ee/carlrobert/codegpt/settings/service/ollama/OllamaSettingsForm.kt:157-171`、`src/main/kotlin/ee/carlrobert/codegpt/settings/service/custom/form/CustomServiceForm.kt:524-532`）。
- AI 请求链路本身没有使用 `ProgressIndicator` 或 `runWithModalProgressBlocking`；`ProgressIndicator` 主要出现在插件更新、Git diff 提取、本地 llama.cpp 构建等场景（例如 `src/main/kotlin/ee/carlrobert/codegpt/ui/textarea/TagProcessorFactory.kt:151-166`）。

这对 Paradox Chronicle 的启示是：把“取消”建模成协程 `Job` 或 `CancellableRequest`，不要让业务层依赖 `ProgressIndicator`；设置页面的“测试连接”与模型刷新应走 `ReadAction.nonBlocking`/协程，而不是在 EDT 上同步等待。

### 2.4 框架演进：Koog 与 Ktor 的可验证事实

当前快照中可直接验证的框架事实如下：

- 构建声明依赖 `ai.koog:koog-agents` 与 `ai.koog:serialization-jackson`，版本由 `gradle/libs.versions.toml` 的 `koog = "0.8.0"` 提供（`build.gradle.kts:92-101`、`gradle/libs.versions.toml:18`、`:45-46`）。
- `koog-agents` 的依赖声明排除了 Kotlin stdlib、`kotlin-reflect`、`kotlinx-coroutines-core` 与 `kotlinx-coroutines-jdk8`（`build.gradle.kts:92-100`）；这通常意味着插件在与平台/其他依赖的 Kotlin 与协程版本对齐上遇到过冲突，需要在打包层显式收敛。
- `ProxyAILLMClient` 继承 Koog 的 `AbstractOpenAILLMClient`，只实现请求序列化、响应解析与流式帧转换（`src/main/kotlin/ee/carlrobert/codegpt/agent/clients/ProxyAILLMClient.kt:62-81`、`:111-141`、`:169-194`）。
- `CustomOpenAILLMClient` 继承 Koog 的 `OpenAILLMClient`，但为了支持任意 Headers/Body 与占位符，重写了 `serializeProviderChatRequest` 与代码补全请求体构造（`src/main/kotlin/ee/carlrobert/codegpt/agent/clients/CustomOpenAILLMClient.kt:51-130`、`:225-272`）。
- `LLMClientFactory` 为 Anthropic/Google 使用 Koog 内置客户端，为 OpenAI/ProxyAI/Custom OpenAI/Mistral/Inception/Llama/Ollama 使用自定义或 Koog 基类（`src/main/kotlin/ee/carlrobert/codegpt/settings/models/LLMClientFactory.kt:38-159`）。
- `RetryingPromptExecutor` 识别 `KoogHttpClientException` 的 `statusCode`，并把 408、409、425、429、500、502、503、504 视为可重试；同时把 `TimeoutCancellationException`、`SocketTimeoutException` 与带 timeout 文案的 `IOException` 视为可重试（`src/main/kotlin/ee/carlrobert/codegpt/agent/clients/RetryingPromptExecutor.kt:38-82`）。
- `CHANGELOG.md` 在 `3.8.1-261` 中记录“Upgraded Koog and the IntelliJ Platform baseline to 2026.1 / build 261”，在 `3.8.2-261` 中记录“Custom OpenAI test connection now works when the API key is optional”（`CHANGELOG.md:9-29`）。

由于参考仓库是浅克隆，无法验证此前是否存在名为 `llm-client` 的自研模块，也无法还原完整的迁移提交序列。因此本报告不把“从自研 `llm-client` 迁移到 Koog”写成确定事实，只把它视为一种可能的历史背景；当前可确认的是：`ProxyAI` 把通用请求、流式帧与提供商适配主要交给 Koog，并自己叠加了一层重试执行器，同时保留少量厂商适配类与自定义请求序列化。

### 2.5 框架适配的“踩坑”信号

从代码可以观察到几类适配成本：

- 依赖排除：Koog 引入的 Kotlin 与协程需要与 IntelliJ 平台对齐，构建脚本显式排除 `kotlin-stdlib`、`kotlin-reflect` 与 `kotlinx-coroutines-*`（`build.gradle.kts:92-100`）。
- 错误模型桥接：Koog 的 `KoogHttpClientException` 需要被转换为可重试判断，且 429/5xx 与超时需要单独识别（`src/main/kotlin/ee/carlrobert/codegpt/agent/clients/RetryingPromptExecutor.kt:54-82`）。
- 提供商参数差异：`AgentFactory` 需要针对 OpenAI 注入 `ReasoningConfig`，针对 Anthropic 注入 `AnthropicThinking`，并把通用 `LLMParams` 转换为提供商特定的 `OpenAIResponsesParams`/`AnthropicParams`（`src/main/kotlin/ee/carlrobert/codegpt/agent/AgentFactory.kt:232-300`）。
- 自定义请求体：Koog 的强类型请求不足以覆盖任意 OpenAI 兼容端点，`CustomOpenAILLMClient` 仍要自己拼 Body、处理 `additionalProperties` 与占位符（`src/main/kotlin/ee/carlrobert/codegpt/agent/clients/CustomOpenAILLMClient.kt:225-272`）。
- 测试接缝：为了在测试中替换端点，`LLMClientFactory` 读取 `System.getProperty("openai.baseUrl")`、`System.getProperty("anthropic.baseUrl")` 等系统属性（`src/main/kotlin/ee/carlrobert/codegpt/settings/models/LLMClientFactory.kt:42-155`）；从测试用法看，它主要作为测试接缝使用，而不是面向用户的配置机制。

这些信号说明：引入一个通用 Agent/LLM 框架并不等于“零适配”。如果 Paradox Chronicle 的目标只是 OpenAI 兼容、Anthropic Messages 与 Ollama 三类文本/流式请求，自研一个小的 Kotlin-First 传输层在依赖面与可控性上可能更合适。

### 2.6 观察与不适用边界

- 可借鉴：把“端点配置”“模型目录”“每功能模型选择”“传输客户端”“请求组装”“UI 编排”分开；不要让业务层直接构造厂商类型。
- 可借鉴：用 `CancellableRequest` 或协程 `Job` 统一取消语义；用 `ReadAction.nonBlocking` 处理需要读 PSI 的设置操作。
- 需谨慎：`ChatStreamingCompletionRunner.streamOrFallback` 用 `runCatching` 包裹流式调用，失败后回退到非流式；`runCatching` 会捕获 `CancellationException`，理论上可能在用户取消后继续发起非流式请求（`src/main/kotlin/ee/carlrobert/codegpt/completions/ChatStreamingCompletionRunner.kt:48-66`）。这是实现风险，不应照搬。
- 不适用：Ktor + Apache5 引擎。Paradox Chronicle 已有基于 JDK `HttpClient` 的 `DownloadService` 与 `ProxyService`，再引入 Ktor/Apache5 会增加依赖、类加载与代理行为的不确定性。
- 不适用：Koog Agent、工具调用、MCP、ACP、子代理、hooks、skills、reasoning/thinking 参数注入；这些是“全功能编程助手”的能力，不是本地化翻译/润色 Spike 1 的目标。
- 不适用：为了支持任意 OpenAI 兼容端点而复制 `CustomOpenAILLMClient` 的 Body/Headers 占位符体系；Paradox Chronicle 只需要少量已知协议与可选 baseUrl，不需要通用请求模板引擎。

## 3. 提示词管理与编辑器/PSI 上下文注入

### 3.1 资源文件 + 简单占位符，而不是模板引擎

`ProxyAI` 的提示词主要存放在 `src/main/resources/prompts/**` 下，以 `.txt` 资源形式存在，例如 `prompts/core/auto-apply.txt`、`prompts/core/inline-edit.txt`、`prompts/persona/default-persona.txt`、`prompts/chat/*.txt`、`prompts/agent/*.txt`。加载方式是 `FileUtil.getResourceContent(...)`，没有自研模板解析器。

- `CoreActionsState` 在 `companion object` 中从 `/prompts/core/` 加载 `auto-apply.txt`、`inline-edit.txt`、`generate-commit-message.txt`、`generate-name-lookups.txt`、`fix-compile-errors.txt`、`review-changes.txt` 作为默认值（`src/main/kotlin/ee/carlrobert/codegpt/settings/prompts/PromptsSettings.kt:42-56`）。
- `PersonasState` 从 `/prompts/persona/default-persona.txt` 与 `/prompts/persona/rubber-duck.txt` 加载默认 persona（`src/main/kotlin/ee/carlrobert/codegpt/settings/prompts/PromptsSettings.kt:104-142`）。
- 用户编辑后的 `instructions` 保存进 `PromptsSettings` 的 XML 状态；默认值只是资源文件中的初始值（`src/main/kotlin/ee/carlrobert/codegpt/settings/prompts/PromptsSettings.kt:225-246`）。
- 占位符替换是直接的 `String.replace`：例如 `addProjectPath()` 替换 `{{project_path}}`（`src/main/kotlin/ee/carlrobert/codegpt/settings/prompts/PromptsSettings.kt:251-262`），`createAutoApplyPrompt` 替换 `{{changes_to_merge}}` 与 `{{destination_file}}`（`src/main/kotlin/ee/carlrobert/codegpt/completions/CompletionRequestFactory.kt:412-418`），`getPromptWithContext` 替换 `{REPEATABLE_CONTEXT}` 与 `{QUESTION}`（`src/main/kotlin/ee/carlrobert/codegpt/completions/CompletionRequestUtil.kt:75-80`）。
- `IncludedFilesSettingsState` 给出默认模板 `{REPEATABLE_CONTEXT}`/`{QUESTION}` 与重复上下文 `{FILE_PATH}`/`{FILE_CONTENT}`（`src/main/java/ee/carlrobert/codegpt/settings/IncludedFilesSettingsState.java:5-17`）。

这与 Paradox Chronicle 当前 455 行 `PromptTemplateImpl` + 8 个 Markdown 模板的体系形成对比。`ProxyAI` 的占位符是弱契约（拼写错误只会在运行时留下原样），但它的维护成本极低，且用户可以覆盖默认提示词；Paradox Chronicle 的模板引擎在仅使用 `@include` 与 `@if` 的情况下，确实存在“引擎复杂度高于使用面”的问题。

### 3.2 按 ChatMode 过滤提示词

`FilteredPromptsService` 展示了另一种提示词管理手法：不维护多套完全独立的模板，而是在同一份提示词上做模式替换。

- `getFilteredAutoApplyPrompt` 与 `getFilteredPersonaPrompt` 根据 `ChatMode.EDIT`/`ASK`/`AGENT` 选择不同提示词（`src/main/kotlin/ee/carlrobert/codegpt/settings/prompts/FilteredPromptsService.kt:21-47`）。
- `filterOutSearchReplaceInstructions` 用正则把 `SEARCH/REPLACE` 指令替换为“输出完整修改代码”的指令，例如替换 `SEARCH_REPLACE_INSTRUCTION`、`SEARCH_REPLACE_STRUCTURE_REGEX` 与示例代码块（`src/main/kotlin/ee/carlrobert/codegpt/settings/prompts/FilteredPromptsService.kt:81-156`）。
- 该逻辑有专门的 `FilteredPromptsServiceTest` 覆盖 ASK/EDIT 模式下的提示词差异、空 persona 与自定义提示词（`src/test/kotlin/ee/carlrobert/codegpt/settings/prompts/FilteredPromptsServiceTest.kt:27-148`）。

对 Paradox Chronicle 的启示是：如果翻译与润色共享大量提示词，可以考虑“基础模板 + 模式变量/模式片段”的方式，而不是维护多份几乎相同的模板；但不必照搬 `ProxyAI` 的正则替换，因为本地化场景的模式差异更适合用小段资源模板表达。

### 3.3 上下文对象的组织方式

`ProxyAI` 用多个 `CompletionParameters` 子类型承载不同功能的输入：

- `ChatCompletionParameters` 包含 `conversation`、`conversationType`、`message`、`sessionId`、`retry`、`imageDetails`、`history`、`referencedFiles`、`personaDetails`、`psiStructure`、`mcpAttachedServerIds`、`mcpTools`、`toolApprovalMode`、`toolResults`、`chatMode`、`featureType`、`requestType`（`src/main/kotlin/ee/carlrobert/codegpt/completions/CompletionParameters.kt:20-58`）。
- `InlineEditCompletionParameters` 包含 `selectedText`、`filePath`、`fileExtension`、`projectBasePath`、`referencedFiles`、`gitDiff`、`conversation`、`conversationHistory`、`diagnosticsInfo`、`cursorOffset`（`src/main/kotlin/ee/carlrobert/codegpt/completions/CompletionParameters.kt:179-200`）。
- `CompletionRequestFactory.getPromptWithFilesContext` 在存在 `referencedFiles` 时调用 `CompletionRequestUtil.getPromptWithContext`，否则直接使用用户消息（`src/main/kotlin/ee/carlrobert/codegpt/completions/CompletionRequestFactory.kt:442-454`）。
- `CompletionRequestUtil` 把每个文件包成带路径的 fenced code block，把 PSI 结构按 `ClassStructureSerializer` 序列化后追加到上下文，并用 `IncludedFilesSettings` 的模板拼接（`src/main/kotlin/ee/carlrobert/codegpt/completions/CompletionRequestUtil.kt:23-81`）。

这是一种“参数对象 + 组装函数”的方式，优点是类型明确、测试可断言；缺点是参数对象会随着功能增长而膨胀，且上下文来源与开关散落在多个设置中。Paradox Chronicle 可以借鉴其“文件上下文与 PSI 上下文分开”的思路，但应把上下文贡献者做成更小的接口，而不是继续扩大单个 request 对象。

### 3.4 PSI 上下文的低成本抽取

`ProxyAI` 的 PSI 结构提取集中在 `psistructure/`：

- `PsiStructureProvider.get(psiFiles, analyzeDepth)` 先过滤有效的物理文件，然后重试最多 5 次，每次用 `ReadAction.nonBlocking { ... }` 在 `inSmartMode(project)` 下读取 PSI，并通过 `coalesceBy(this@PsiStructureProvider)` 合并重复请求，最后提交到 `Dispatchers.Default.asExecutor()`（`src/main/kotlin/ee/carlrobert/codegpt/psistructure/PsiStructureProvider.kt:14-90`）。
- 它只对 `KtFile` 使用 `KotlinFileAnalyzer`，其他语言的文件不会产生结构（`src/main/kotlin/ee/carlrobert/codegpt/psistructure/PsiStructureProvider.kt:31-67`）。
- `CompletionContextService` 则按语言 ID 查 `CONTEXT_FINDERS`，目前只注册了 `JAVA` 的 `JavaContextFinder`；找不到语言或服务时返回 `null`（`src/main/kotlin/ee/carlrobert/codegpt/codecompletions/psi/CompletionContextService.kt:12-47`）。
- 该服务还会用 `EncodingManager` 为 `enclosingElement` 与 `contextElements` 计算 token 数，便于后续预算（`src/main/kotlin/ee/carlrobert/codegpt/codecompletions/psi/CompletionContextService.kt:37-42`）。

对 Paradox Chronicle 而言，不需要移植 Kotlin/Java 类结构分析器；更有价值的是两个原则：一是 PSI 读取必须在 `ReadAction`/`ReadAction.nonBlocking` 中完成，二是上下文项应携带 token 估算，以便截断策略按预算取舍。Paradox 的本地化 PSI 已经能提供键名、富文本结构、相邻条目与引用目标，这些信息的信噪比通常高于整文件或类结构。

### 3.5 编辑器选区与邻近上下文

- 内联补全的 `InfillRequest.Builder(editor)` 直接从 `editor.document` 取光标前文本与光标后文本，分别截断到 `MAX_PROMPT_TOKENS = 256`，并保存 `fileDetails`（文件全文与路径）（`src/main/kotlin/ee/carlrobert/codegpt/codecompletions/InfillRequest.kt:13`、`:53-66`）。
- `InfillRequest.Builder.build()` 在存在 `gitDiff` 时把 diff 放进注释块并拼到 prefix 前，然后再次按 256 token 截断（`src/main/kotlin/ee/carlrobert/codegpt/codecompletions/InfillRequest.kt:96-115`）。
- `InfillRequest.getStopTokens()` 根据 suffix 的当前行前缀生成 stop token，并始终包含 `\n\n`（`src/main/kotlin/ee/carlrobert/codegpt/codecompletions/InfillRequest.kt:79-94`）。
- `InlineEditCompletionParameters` 把 `selectedText`、`filePath`、`fileExtension`、`projectBasePath`、`diagnosticsInfo`、`cursorOffset` 等作为显式字段传入请求工厂（`src/main/kotlin/ee/carlrobert/codegpt/completions/CompletionParameters.kt:179-200`）。

这套做法对 Paradox Chronicle 的直接启示是：对于“选区翻译/润色”，应优先传入选区文本、文件路径、语言/游戏类型与相邻少量行，而不是整文件；对于“内联补全”，应只传光标前后窗口并显式设置 stop token，避免模型输出越界。

### 3.6 设置开关与上下文预算

`ConfigurationSettingsState` 暴露了多个与上下文相关的开关：

- `ChatCompletionSettingsState` 包含 `editorContextTagEnabled`、`psiStructureEnabled`、`psiStructureAnalyzeDepth`、`clickableLinksEnabled` 等（`src/main/kotlin/ee/carlrobert/codegpt/settings/configuration/ConfigurationSettings.kt:51-60`）。
- `CodeCompletionSettingsState` 包含 `treeSitterProcessingEnabled`、`gitDiffEnabled`、`collectDependencyStructure`、`contextAwareEnabled`、`psiStructureAnalyzeDepth`（`src/main/kotlin/ee/carlrobert/codegpt/settings/configuration/ConfigurationSettings.kt:115-121`）。

这些开关把“是否注入上下文”“分析深度”“是否收集依赖结构”交给用户控制，避免默认情况下做过重的 PSI 分析。Paradox Chronicle 当前的 `withContext` 只有一个布尔开关，且默认关闭；Spike 1 可以把它拆成更细的开关（游戏类型、文件路径、相邻条目、富文本结构、其他语言文本），但不要引入“依赖结构分析深度”这类与本地化无关的配置。

### 3.7 观察与不适用边界

- 可借鉴：资源文件 + 简单占位符 + 用户可编辑覆盖；把默认提示词放在资源中，把用户覆盖放在平台设置中。
- 可借鉴：把上下文来源做成可开关的贡献者，并在贡献时估算 token；不要让请求对象无限膨胀。
- 可借鉴：PSI 读取必须在读锁/非阻塞读 action 中完成，且把结果缓存或合并。
- 不适用：`ChatMode` 的正则提示词重写，这是代码编辑场景的特化逻辑。
- 不适用：Kotlin/Java 类结构分析、tree-sitter、依赖结构图、MCP/Web/Git tag 上下文；Paradox 的本地化上下文更靠近 PSI 文本与键引用。
- 不适用：为所有提示词提供完整的可视化管理器；Spike 1 只需保证默认模板可维护、变量可校验，用户自定义提示词可以延后。

## 4. 截断策略、Token 预算与未来扩展留白

### 4.1 Token 计数与截断实现

`ProxyAI` 的 Token 计数集中在 `EncodingManager`：

- 它是应用级 `@Service`，使用 jtokkit 的 `Encodings.newDefaultEncodingRegistry()` 与 `EncodingType.CL100K_BASE`（`src/main/java/ee/carlrobert/codegpt/EncodingManager.java:18-27`）。
- `countTokens(text)` 会先去掉 `<|` 与 `|>`，再调用 `encoding.countTokens(...)`；异常时记录警告并返回 0（`src/main/java/ee/carlrobert/codegpt/EncodingManager.java:107-119`）。
- `truncateText(text, maxTokens, fromStart)` 先编码为 token 列表，再按 `fromStart` 选择头部或尾部子列表并解码（`src/main/java/ee/carlrobert/codegpt/EncodingManager.java:121-137`）。
- `TokenComputationService` 只是对 `EncodingManager` 的轻包装，并提供 `length / 4` 的粗略估算（`src/main/kotlin/ee/carlrobert/codegpt/tokens/TokenComputationService.kt:7-21`）。
- `String.countTokens()`、`truncateTokens()` 与 `truncateTokensWithGap()` 是 Kotlin 扩展，后者使用 16000 token 上限、0.85 头部比例与 `\n...\n` 间隔标记（`src/main/kotlin/ee/carlrobert/codegpt/tokens/TokenTruncation.kt:10-45`）。

这套实现的关键点是“统一 token 计数器 + 可配置截断方向 + 头尾保留策略”。Paradox Chronicle 当前没有 token 估算，只有按条目数分块；可以先实现一个简单的 `TokenCounter` 接口（可选 jtokkit 或字符近似），再在请求组装层应用预算。

### 4.2 局部预算的实际使用

`ProxyAI` 的预算主要是局部预算，而不是全局会话预算：

- 内联补全的 prefix 与 suffix 各限制为 256 token；如果拼入 Git diff，build 时会再次截断 prefix（`src/main/kotlin/ee/carlrobert/codegpt/codecompletions/InfillRequest.kt:13`、`:96-115`），并有单测断言 Git diff 不会撑爆预算（`src/test/kotlin/ee/carlrobert/codegpt/codecompletions/CodeCompletionPromptFactoryTest.kt:32-45`）。
- Git 提交 diff 在 tag processor 中通过 `EncodingManager.truncateText(diff, 8192, true)` 截断（`src/main/kotlin/ee/carlrobert/codegpt/ui/textarea/TagProcessorFactory.kt:151-166`）。
- 工具结果通过 `truncateTokensWithGap()` 默认截断到 16000 token，并保留头尾（`src/main/kotlin/ee/carlrobert/codegpt/tokens/TokenTruncation.kt:10-45`）。
- `ConfigurationSettingsState.maxTokens` 默认 8192，`temperature` 默认 0.1，并按 0..1 约束（`src/main/kotlin/ee/carlrobert/codegpt/settings/configuration/ConfigurationSettings.kt:25-30`）。这里的 `maxTokens` 更接近输出 token 上限的兜底值，而不是上下文预算。
- `ModelCatalog`/`ModelProvider` 为每个 `LLModel` 提供 `contextLength` 与 `maxOutputTokens`（`src/main/kotlin/ee/carlrobert/codegpt/settings/models/ModelProvider.kt:124-138`）；自定义服务另有 `contextWindowSize` 默认 200000（`src/main/kotlin/ee/carlrobert/codegpt/settings/service/custom/CustomServiceSettings.kt:19-21`、`:158-164`）。

在 `CompletionRequestFactory` 中没有看到统一的“会话级裁剪器”：它按消息逐条追加，依赖模型上下文长度与上游错误来处理超限；这适合“编程助手”场景下的短对话，但不适合 Paradox Chronicle 中可能出现的长本地化列表。Spike 1 需要补上的是“按 token 预算选择/截断条目”的能力，而不仅是按条目数分块。

### 4.3 未来扩展的最小留白

如果 Paradox Chronicle 未来扩展更多 AI 动作或内联补全，核心客户端契约至少应保留以下留白，但不必现在全部实现：

| 契约 | 最小字段/能力 | 目的 |
| --- | --- | --- |
| `AiEndpoint` | `id`、`protocol`、`baseUrl`、`authRef`、`defaultModel` | 把“协议”与“预设/实例”分开 |
| `AiRequest` | `endpointId`、`model`、`messages`、`params`、`budget` | 统一请求形状，避免厂商类型泄漏 |
| `AiEvent` | `Delta`、`Thinking?`、`Usage?`、`Done`、`Error` | 可扩展的流式事件，不预置工具/RAG 事件 |
| `TokenCounter` | `count(text)`、`truncate(text, budget, strategy)` | 统一预算与截断 |
| `AiClient` | `suspend fun stream(request): Flow<AiEvent>`、`close()` | 可取消、可替换、可 Mock |
| `PromptRenderer` | `render(templateId, variables)` | 资源模板与代码组装可切换 |
| `ContextContributor` | `collect(context): List<ContextItem>`，每项带 `enabled` 与 `tokens` | 低成本上下文的开关与预算 |

这张表不是要求 Spike 1 立即实现全部接口，而是提醒：核心契约不要绑定 lc4j/Koog 类型，不要把 `ChatResponse`、`TokenStream`、`ToolExecutionRequest` 等厂商/框架类型放进业务签名；流式事件只保留文本增量、可选思考增量、用量、结束与错误，未来要加工具调用时再扩展 sealed interface，而不是现在预置 9 种事件。

对于未来的内联补全，建议复用同一个 `AiClient`，由平台 `InlineCompletionProvider` 负责触发、展示与插入，核心契约只暴露 `Flow<AiEvent>` 与取消句柄；`ProxyAI` 的 `DebouncedCodeCompletionProvider` 用 `channelFlow` + `awaitClose` 把平台取消信号转换为客户端取消，这是一个可直接借鉴的边界处理方式（`src/main/kotlin/ee/carlrobert/codegpt/codecompletions/DebouncedCodeCompletionProvider.kt:48-83`）。对于更多 AI 动作，建议用轻量的 `AiAction`/`AiRequest` 类型区分翻译、润色、解释等场景，而不是复制 `ProxyAI` 的 `FeatureType` 矩阵与按功能模型选择 UI。

### 4.4 观察与风险

- `EncodingManager.countTokens` 在异常时返回 0，这会让预算判断偏向“未超限”；对于必须严格限制上下文的场景，应区分“计数失败”和“计数为零”。
- `truncateTokensWithGap` 先 `countTokens` 再分别截头尾，若文本本身很小但 token 计数失败，可能不会截断；需要在上层增加字符级兜底。
- `ChatStreamingCompletionRunner` 的流式失败回退会捕获所有异常并尝试非流式请求，存在取消语义风险（`src/main/kotlin/ee/carlrobert/codegpt/completions/ChatStreamingCompletionRunner.kt:48-66`）。
- 没有统一的“单条超长文本拆分”策略；Paradox Chronicle 若继续按条目数分块，仍会遇到单条本地化文本撑爆上下文的问题。

## 5. 测试策略

### 5.1 测试基座与组织方式

`ProxyAI` 的测试以 IntelliJ 平台测试框架为基础：

- `IntegrationTest` 继承 `BasePlatformTestCase`，并混入 `ExternalServiceTestMixin` 与 `ShortcutsTestMixin`；`tearDown` 中清理外部服务期望与测试 key（`src/test/kotlin/testsupport/IntegrationTest.kt:9-30`）。
- 测试类按功能分布：`completions/` 覆盖请求执行，`codecompletions/` 覆盖内联补全，`agent/` 覆盖 Agent 与提供商，`settings/` 覆盖模型、提示词与自定义服务（`src/test/kotlin/ee/carlrobert/codegpt/**`）。
- 测试主要沿用平台 `BasePlatformTestCase`/`TestCase` 风格的方法，部分 Kotlin 测试使用反引号命名；构建同时配置了 JUnit4 与 JUnit5 测试框架，断言主要使用 AssertJ（`org.assertj.core.api.Assertions.assertThat`）。

### 5.2 本地假 HTTP 服务

`ExternalServiceTestMixin` 提供了一个完整的假服务框架：

- 为每个 `Service` 枚举项创建 `com.sun.net.httpserver.HttpServer`，绑定随机端口，并设置系统属性 `<service>.baseUrl`（`src/test/kotlin/testsupport/mixin/ExternalServiceTestMixin.kt:100-123`）。
- 支持三种期望：`BasicHttpExchange` 返回 `ResponseEntity`，`StreamHttpExchange` 返回 `List<String>` 并以 SSE 写出，`NdJsonStreamHttpExchange` 返回 `List<String>` 并以 NDJSON 写出（`src/test/kotlin/testsupport/http/exchange/Exchanges.kt:6-16`、`src/test/kotlin/testsupport/mixin/ExternalServiceTestMixin.kt:134-164`）。
- SSE 响应写入 `Content-Type: text/event-stream`、`Cache-Control: no-cache`，每个 chunk 写成 `data: {chunk}\n\n` 并 flush；NDJSON 响应写入 `Content-Type: application/x-ndjson`，每个 chunk 写一行并 flush（`src/test/kotlin/testsupport/mixin/ExternalServiceTestMixin.kt:189-213`）。
- 请求体会被解析为 `Map<String, Any?>`，测试可以直接断言 `request.uri.path`、`request.method` 与 `request.body` 字段（`src/test/kotlin/testsupport/mixin/ExternalServiceTestMixin.kt:166-180`）。

这套框架的最大价值是“离线、可断言、覆盖流式”。Paradox Chronicle 在去掉 lc4j 后，可以复用同样的思路：用 `HttpServer` 返回固定 SSE/JSON，断言请求路径、鉴权头、模型字段、消息内容与流式分片。

### 5.3 测试中的配置与凭据注入

- `ShortcutsTestMixin` 提供 `useOpenAIService`、`useCodeGPTService`、`useOllamaService` 等辅助方法，直接调用 `CredentialsStore.setCredential(...)` 写入固定测试 key，并通过 `ModelSettings.setModel(...)` 指定功能与提供商（`src/test/kotlin/testsupport/mixin/ShortcutsTestMixin.kt:22-211`）。
- 端点通过 `System.setProperty("<service>.baseUrl", ...)` 覆盖，测试结束时由假服务或测试类清理（`src/test/kotlin/testsupport/mixin/ExternalServiceTestMixin.kt:121`）。
- 等待流式结果使用 `PlatformTestUtil.waitWithEventsDispatching(...)`，超时 5 秒（`src/test/kotlin/testsupport/mixin/ShortcutsTestMixin.kt:213-219`）。
- 测试没有依赖 `OPENAI_API_KEY`、`ANTHROPIC_API_KEY` 等真实环境变量，也没有 `assume` 门控；这是与 Paradox Chronicle 当前测试策略最大的差异。

### 5.4 请求与流式断言示例

- `CompletionServiceKoogIntegrationTest` 覆盖 lookup、commit message、inline edit、auto apply 与自定义 OpenAI 测试连接；每个用例都通过 `expectOpenAI(...)` 或 `expectCustomOpenAI(...)` 断言请求路径、方法、提示词内容，并返回固定的 Responses API JSON 或 SSE 分片（`src/test/kotlin/ee/carlrobert/codegpt/completions/CompletionRequestServiceKoogIntegrationTest.kt:23-142`）。
- 流式断言使用 `openAiResponsesChunks(text)` 把文本按 3 字符切分，构造 `response.output_text.delta`、`response.output_item.done` 与 `response.completed` 事件（`src/test/kotlin/ee/carlrobert/codegpt/completions/CompletionRequestServiceKoogIntegrationTest.kt:295-362`）。
- 内联补全测试通过 `myFixture.configureByText(...)`、`myFixture.type('p')` 与 `assertInlineSuggestion(...)` 走完整的平台内联补全链路，并断言请求体中的 `model`、`prompt`、`suffix`、`max_tokens`、`stream`（`src/test/kotlin/ee/carlrobert/codegpt/codecompletions/CodeCompletionServiceTest.kt:50-90`）。
- `ModelSettingsTest` 覆盖按功能设置模型、提供商迁移、模型通知与自定义 OpenAI 的 token 限制（`src/test/kotlin/ee/carlrobert/codegpt/settings/models/ModelSettingsTest.kt:299-407`）。
- `CodeCompletionPromptFactoryTest` 覆盖 256 token 的 prefix/suffix 预算与 Git diff 截断（`src/test/kotlin/ee/carlrobert/codegpt/codecompletions/CodeCompletionPromptFactoryTest.kt:10-45`）。

### 5.5 测试缺口与风险

- 假服务一次性写入完整 SSE 事件，没有覆盖 TCP 分片、半包、空行边界与 `[DONE]` 缺失等场景；如果 Paradox Chronicle 自研 SSE 解析器，需要额外补这些边界测试。
- 系统属性是全局状态，测试之间需要清理；`LLMClientFactory` 直接读取 `System.getProperty`，意味着测试必须保证属性生命周期正确。
- 测试直接调用 `CredentialsStore.setCredential`，没有独立的凭据端口或内存实现；在平台测试环境中通常可用，但这不是最干净的依赖注入方式。
- `src/test/kotlin/ee/carlrobert/codegpt/settings/service/custom/form/CustomServiceListFormTest.kt` 当前为空文件（0 行），说明自定义服务列表表单的测试覆盖并不完整。
- 没有看到专门测试 `PasswordSafe` 读写、设置 XML 序列化/反序列化或环境变量优先级的用例；这些是 Paradox Chronicle 在保留环境变量与 `PasswordSafe` 时应补的离线测试。

### 5.6 对 Paradox Chronicle 的建议

- 建立“离线假 HTTP/SSE + 可选真实端点”的双层基线；离线层覆盖请求组装、鉴权头、SSE 解析、错误映射、取消与超时。
- 保留 `assume` 门控的真实端点测试，但不要让 CI 依赖网络与密钥；真实端点层只作为发布前的手动/夜间验证。
- 为 `TokenCounter`、`PromptRenderer`、`ContextContributor`、`AiError` 映射等纯函数补单测；特别是截断边界、单条超长文本、缺引号/多余行/代码块包裹等本地化解析边界。
- 用 `com.sun.net.httpserver.HttpServer` 或内存 fake 替代 lc4j 的传输层，避免为了测试再引入一套网络框架。

## 6. 对 Paradox Chronicle Spike 1 的收敛建议与不适用边界

### 6.1 总体判断

`ProxyAI` 是面向“全功能 AI 编程助手”的产品，其设置页面、提供商目录、Agent 框架、MCP/ACP、工具调用、权限系统与多模型目录都远超 Paradox Chronicle 的本地化 AI 工作流。Spike 1 的目标是“轻量化瘦身”，因此应把 `ProxyAI` 当作以下三类参考，而不是架构蓝本：

- 平台实践参考：`Configurable` 拆分、`PersistentStateComponent`、`PasswordSafe`、`ReadAction.nonBlocking`、协程取消。
- 契约参考：传输/模型/提示词/预算/错误的分层边界。
- 测试参考：本地假 HTTP/SSE 服务与请求断言。

### 6.2 痛点映射

| Paradox 当前痛点 | ProxyAI 的可观察做法 | Spike 1 收敛方向 |
| --- | --- | --- |
| 固定枚举 + 三套重复 `Options` | `ServiceType` + `ModelProvider` + 按功能模型选择 | 拆分协议与预设，合并重复配置 |
| API Key 与端点缺少一等预设模型 | `PasswordSafe` + 自定义服务列表 + 模板 | 端点、密钥、环境变量统一建模 |
| `checkStatus` 同步阻塞 | 异步 `CancellableRequest` 测试连接 | 后台执行、可取消、结果回填 |
| lc4j 类型泄漏到业务层 | Koog 类型仍进入模型目录、Agent 与 client 层 | 自有 `AiClient`/`AiEvent` 契约 |
| 455 行模板引擎 | 资源文件 + 简单占位符替换 | 资源模板 + 类型安全变量 |
| 按条目数分块 | jtokkit + 局部 token 预算 | `TokenCounter` + `ContextBudget` |
| 真实端点 + `assume` 测试 | 本地假 HTTP/SSE 服务 | 离线双层测试基线 |

### 6.3 建议采纳的做法

- 设置页面按“协议/提供商”拆成小型 `Configurable`，父页面只做导航；非密钥字段用 `PersistentStateComponent`，API Key 用 `PasswordSafe`，并保留环境变量作为可选来源。
- 把“协议”与“预设/端点实例”分开：协议决定请求/响应格式，预设只提供默认 baseUrl、默认模型、默认 headers 与显示名称；用户可以在预设基础上保存自定义端点。
- 把“测试连接”改为异步、可取消、非阻塞；使用当前未保存的表单值，成功/失败通过 balloon 或状态文本反馈，不阻塞设置页关闭。
- 模型列表作为可选刷新能力：OpenAI 兼容端点可显式刷新 `/models`，Ollama 使用 `/api/tags`，Anthropic 维持静态候选；不要在页面打开时自动发起网络请求。
- 在业务层与传输层之间定义仓库自有的 `AiRequest`/`AiEvent`/`AiClient`，不把 lc4j 或 Koog 类型放进业务签名；流式事件只保留文本增量、可选思考增量、用量、结束与错误。
- 增加 `TokenCounter` 与 `ContextBudget`：按 token/字符预算选择条目，必要时对单条超长文本做拆分或截断，并采用“头 + 尾 + 间隔标记”保留语义。
- 提示词继续以资源文件维护，但把变量收敛为类型安全的 `PromptVariables`；如果模板只需要 `@include` 与 `@if`，可以保留轻量引擎，但要删除未使用的 `@elseif`/`@else` 与嵌套分支，或者改为简单的分段拼接。
- 上下文注入按“低成本高信噪比”排序：键命名空间、同文件相邻条目、其他语言文本、富文本结构、引用目标；把这些做成可开关的 `ContextContributor`，每项携带 token 估算。
- 用假 HTTP/SSE 服务建立离线测试基线，断言请求体、鉴权头、错误映射、取消与流式分片；保留真实端点的 `assume` 门控测试作为补充。
- 统一错误模型：至少包含 HTTP 状态、厂商错误码/类型、是否可重试、用户可读消息与原始响应；不要在业务层依赖异常消息字符串解析。

### 6.4 不建议照搬的做法

- 不建议引入 Koog Agent、工具调用、MCP/ACP、子代理、hooks、skills、reasoning/thinking 参数注入；这些能力会让 Spike 1 从“轻量本地化 AI”膨胀为“通用编程助手”。
- 不建议引入 Ktor + Apache5 作为传输层；Paradox Chronicle 已有 `ProxyService` 与 JDK `HttpClient` 的基础设施，直接复用更轻，也更容易控制代理、超时与取消。
- 不建议复制 9 个提供商页面与 662 行的自定义服务表单；Paradox Chronicle 只需要少量协议与一个可选自定义端点页面。
- 不建议引入项目级 `.proxyai/settings.json` 作为第二套持久化；除非未来确实需要“项目内可提交的 AI 配置”，否则平台设置足够。
- 不建议引入 Kotlin/Java 类结构分析、tree-sitter、依赖结构图；本地化场景的上下文应优先来自本地化 PSI、键引用与富文本结构。
- 不建议使用 `ChatMode` 式的正则提示词重写；本地化翻译/润色的模式差异更适合用资源模板或明确的请求类型表达。
- 不建议在设置表单或 UI 线程上使用 `runBlocking` 读取凭据或拉取模型；应使用协程 + `ReadAction.nonBlocking`/后台执行器，并保证可取消。
- 不建议把代理密码写入普通设置 XML；如果 Paradox Chronicle 需要代理认证，应统一走 `PasswordSafe` 或平台凭据存储。

### 6.5 建议的最小收敛路径

1. 先收敛设置与凭据：把三个提供商的重复 `Options` 合并为统一的“协议 + 端点 + 模型 + 密钥 + 环境变量”模型，API Key 统一走 `PasswordSafe`，连接测试改为异步可取消。
2. 再收敛传输契约：定义仓库自有的 `AiClient`/`AiEvent`/`AiError`，移除业务层对 lc4j 的 `ChatResponse`、`TokenStream`、`ChatMemory` 等类型的直接依赖；优先复用 `ProxyService` 与 JDK `HttpClient`。
3. 再收敛提示词与上下文：保留资源模板，删除未使用的模板能力；把上下文注入拆成可开关的贡献者，并为每项估算 token。
4. 最后补预算与测试：增加 `TokenCounter`/`ContextBudget`，用假 HTTP/SSE 服务覆盖请求、流式、错误与取消；真实端点测试继续用 `assume` 门控。
5. 命名按 `documents/notes/guidelines.md` 的 `Service`/`Manager`/`Util` 约定收敛，避免复制 `ProxyAI` 中“到处 Service”的命名习惯。

### 6.6 待裁决问题

- 是否保留 LangChain4J 作为可选实现，还是彻底移除并只保留自研 Kotlin-First 客户端；如果保留，至少要把业务层契约改为仓库自有类型。
- “协议”与“预设/端点实例”是否拆分；如果拆分，设置页面是“协议页 + 端点列表页”，还是“端点列表页 + 协议下拉”。
- 是否支持用户保存多组端点与多组密钥；如果支持，密钥键是否使用稳定 ID 而不是显示名称。
- 是否继续支持环境变量；如果支持，优先级、空值语义与“设置值覆盖环境变量”的规则需要明确。
- 模型列表是静态候选、按需刷新，还是页面打开时自动刷新；自动刷新会带来网络与等待成本。
- 提示词是保留轻量模板引擎，还是改为“资源片段 + 代码组装”；如果保留，是否删除未使用的 `@elseif`/`@else` 与嵌套分支。
- 上下文注入的默认开关与默认深度；`withContext` 是否应默认开启，以及哪些上下文项属于“始终注入”。
- 分块是按 token/字符预算，还是保留按条目数分块并增加单条超长保护；是否需要在 memory 中加入模型回复。
- 输出解析是否改为 JSON，还是保留行文本但增加严格校验与容错；如何处理代码块、解释性文本、内部引号与真实换行。
- 测试是否建立“离线假 HTTP/SSE + 真实端点 assume”双层基线；是否需要为 SSE 分片、超时、取消、非 2xx、空响应分别建用例。

## 附录：关键符号锚点

| 主题 | 锚点 |
| --- | --- |
| 参考快照 | `1c7a856`（`3.8.2`） |
| 父级服务页面 | `src/main/kotlin/ee/carlrobert/codegpt/settings/service/ServiceConfigurable.kt:6-29` |
| 服务导航组件 | `src/main/kotlin/ee/carlrobert/codegpt/settings/service/ServiceConfigurableComponent.kt:17-50` |
| OpenAI 设置页面 | `src/main/kotlin/ee/carlrobert/codegpt/settings/service/OpenAIServiceConfigurable.kt:12-40` |
| OpenAI 状态 | `src/main/java/ee/carlrobert/codegpt/settings/service/openai/OpenAISettings.java:9-31` |
| OpenAI 表单 | `src/main/java/ee/carlrobert/codegpt/settings/service/openai/OpenAISettingsForm.java:22-70` |
| 凭据存储 | `src/main/kotlin/ee/carlrobert/codegpt/credentials/CredentialsStore.kt:10-84` |
| 自定义服务状态 | `src/main/kotlin/ee/carlrobert/codegpt/settings/service/custom/CustomServiceSettings.kt:145-206` |
| 自定义服务表单 | `src/main/kotlin/ee/carlrobert/codegpt/settings/service/custom/form/CustomServiceForm.kt:53-109`、`:468-621` |
| 自定义模板 | `src/main/kotlin/ee/carlrobert/codegpt/settings/service/custom/template/CustomServiceTemplate.kt:3-75` |
| 测试连接 | `src/main/kotlin/ee/carlrobert/codegpt/completions/CompletionRequestService.kt:89-144` |
| HTTP 客户端 | `src/main/kotlin/ee/carlrobert/codegpt/agent/clients/HttpClientProvider.kt:31-125` |
| 代理设置 | `src/main/java/ee/carlrobert/codegpt/settings/advanced/AdvancedSettingsState.java:6-15` |
| 取消上下文 | `src/main/kotlin/ee/carlrobert/codegpt/completions/AsyncRequestContext.kt:11-30` |
| 客户端工厂 | `src/main/kotlin/ee/carlrobert/codegpt/settings/models/LLMClientFactory.kt:38-159` |
| 重试执行器 | `src/main/kotlin/ee/carlrobert/codegpt/agent/clients/RetryingPromptExecutor.kt:38-171` |
| Agent 工厂 | `src/main/kotlin/ee/carlrobert/codegpt/agent/AgentFactory.kt:188-202`、`:232-300` |
| 模型目录 | `src/main/kotlin/ee/carlrobert/codegpt/settings/models/ModelCatalog.kt:36-111` |
| 提示词设置 | `src/main/kotlin/ee/carlrobert/codegpt/settings/prompts/PromptsSettings.kt:42-158` |
| 提示词过滤 | `src/main/kotlin/ee/carlrobert/codegpt/settings/prompts/FilteredPromptsService.kt:19-157` |
| 请求组装 | `src/main/kotlin/ee/carlrobert/codegpt/completions/CompletionRequestFactory.kt:64-114`、`:401-454` |
| 上下文拼接 | `src/main/kotlin/ee/carlrobert/codegpt/completions/CompletionRequestUtil.kt:43-81` |
| PSI 结构 | `src/main/kotlin/ee/carlrobert/codegpt/psistructure/PsiStructureProvider.kt:14-90` |
| 补全上下文 | `src/main/kotlin/ee/carlrobert/codegpt/codecompletions/psi/CompletionContextService.kt:12-47` |
| 补全预算 | `src/main/kotlin/ee/carlrobert/codegpt/codecompletions/InfillRequest.kt:13`、`:53-115` |
| Token 计数 | `src/main/java/ee/carlrobert/codegpt/EncodingManager.java:18-144` |
| 头尾截断 | `src/main/kotlin/ee/carlrobert/codegpt/tokens/TokenTruncation.kt:10-45` |
| 假 HTTP 服务 | `src/test/kotlin/testsupport/mixin/ExternalServiceTestMixin.kt:100-228` |
| 请求/流式测试 | `src/test/kotlin/ee/carlrobert/codegpt/completions/CompletionRequestServiceKoogIntegrationTest.kt:23-142` |
| 内联补全测试 | `src/test/kotlin/ee/carlrobert/codegpt/codecompletions/CodeCompletionServiceTest.kt:50-90` |
| 模型设置测试 | `src/test/kotlin/ee/carlrobert/codegpt/settings/models/ModelSettingsTest.kt:299-407` |
| 提示词测试 | `src/test/kotlin/ee/carlrobert/codegpt/settings/prompts/FilteredPromptsServiceTest.kt:27-148` |
| 构建依赖 | `build.gradle.kts:92-101`、`gradle/libs.versions.toml:18`、`:45-46` |
| 插件注册 | `src/main/resources/META-INF/plugin.xml:30-137` |
| 变更记录 | `CHANGELOG.md:9-29` |
