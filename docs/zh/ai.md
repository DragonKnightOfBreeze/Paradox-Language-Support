# AI 集成

作为基础设施，本插件在语言支持与通用工具链之外，也内置了聚焦于本地化文本处理的 AI 功能（MVP 定位），旨在为模组开发中的文本翻译与润色提供辅助。

> [!note]
> 插件的 AI 集成目前处于 MVP 状态，不提供也未计划提供通用代理循环等进阶功能。

## 设置页面 {#settings-page}

<!-- @see icu.windea.pls.ai.settings.AiSettingsConfigurable -->
<!-- @see icu.windea.pls.ai.settings.AiSettingsService -->
<!-- @see icu.windea.pls.ai.settings.AiSettings -->

在 IDE 的设置页面中，点击 `语言与框架 > Paradox Chronicle > AI`，可以打开 AI 的设置页面。

顶部提供 **启用 AI 集成** 总开关、**默认提供商 / 默认模型** 快捷选择，以及功能边界与排障指引。
插件**不硬编码默认提供商与默认模型**，首次使用前需手动添加或启用提供商并选择默认模型。
下方各详情分组默认处于折叠状态：

- **常规（General）**：控制 AI 集成总开关与默认 `(Provider, Model)` 组合。
- **功能（Features）**：控制 **本地化翻译** 与 **本地化润色** 子开关（默认均启用），并可配置全局持久化的多行 **全局附加说明**（追加至系统提示词中）。
- **上下文注入（Context Injection）**：默认全部启用，支持独立开关与字符/Token 预算控制（默认总预算为 `4,000` 字符 / `1,200` 估算 Token）：
  - **游戏类型、模组名称与文件路径元信息**
  - **本地化键命名空间与常见前缀/后缀线索**
  - **同文件邻近条目窗口上下文**（默认前后各 `3` 条）
  - **跨语言参考文本**（按逗号分隔的参考语言环境 ID 列表查询同一键的已有文本，自动排除当前源语言与目标语言以防止目标译文泄露，默认最多 `5` 条并可按 IDE 偏好语言优先排序剩余候选项）
  - **引用参数与封装变量解析**（自动扫描当前批次中的 `$PARAM$` 参数与 `$@sv$` 封装变量引用，支持带环路保护的级联展开，默认最大级联深度 `2`）
  - **游戏概念引用解析**（兼容 `['concept']` 与 `[Concept('...', '...')]` 命令形式，提取关联本地化与 `tooltip_override` 术语参考；与参数解析共享最大引用条目上限默认 `8` 条及引用解析优先使用 IDE 偏好语言环境策略）
  - **按需富文本语法提示**（先扫描当前批次实际出现的富文本 PSI 节点，再按需注入对应的语法保留规则）
  - **合成锚点记忆**（注入上一批次末尾若干对 `key: 原文 -> 结果` 锚点，默认最多 `3` 对）
- **提供商（Providers）**：采用 `Protocol（协议） -> Provider（提供商） -> Model（模型）` 三层结构管理渠道。
  - **支持协议（`AiProtocol`）**：OpenAI Compatible（`OPENAI`）、Anthropic（`ANTHROPIC`）、Google Gemini（`GOOGLE`）与 Ollama（`OLLAMA`）。
  - **内置预设**：提供 `OpenAI`、`Anthropic`、`Google Gemini`、`DeepSeek`、`Kimi (Moonshot)`、`GLM (Zhipu)`、`Qwen (DashScope)`、`OpenRouter`、`AIHubMix` 与 `Ollama` 预设模板，也支持基于任意协议新建自定义提供商。
  - **在线测试与模型管理**：编辑提供商时支持非阻塞 **测试连接** 与 **拉取模型**（支持关键词筛选勾选，并自动解析思考能力、上下文长度与模态元数据），并保留手动输入模型 ID 的兜底方式；内置聚合中转预设（`OpenRouter`、`AIHubMix`）会自动按非推理对话与主流模型家族优先级推荐快速测试模型；可配置模型启用状态、温度、最大输出 Token、思考能力开关与 **思考等级**（默认 `Auto`，按安全保守策略关闭思考或降至最低允许等级）、自定义 HTTP 请求头、额外 JSON 请求体与超时/重试覆盖。
  - **凭据与环境变量（`AiCredentialManager`）**：API 密钥按稳定的提供商 ID 异步保存至 IDE 的 `PasswordSafe`（不以明文存入 XML），并完整支持通过环境变量读取与覆盖（如 `OPENAI_API_KEY`、`ANTHROPIC_API_KEY`、`GEMINI_API_KEY` / `GOOGLE_API_KEY`、`DEEPSEEK_API_KEY` / `DEEPSEEK_KEY` 等，可在提供商设置中自定义候选变量名并选择是否优先使用环境变量）。
- **行为细节（Behavior Details）**：配置分块双阈值（默认单块最多 `100` 条、估算 `24,000` 字符、`6,000` Token）、富文本定界符不一致告警、输出键名不一致时中止当前分块、默认关闭的 **保存 AI 会话审计日志到磁盘** 开关，以及默认连接超时（`15,000` ms）、请求超时（`120,000` ms）与最大重试次数（`3`）。

> [!important]
> **从旧版本升级说明**：自 `v3.1.1` 起，AI 模块完成了轻量重构，设置持久化已切换为 `ChronicleAiSettings`（`AiSettingsService` / `AiSettings`），采用干净切换而不保留旧版 `PlsAiSettings` / `ChronicleAiSettings` 旧格式自动迁移器。
> 升级后如此前配置过 AI，请前往 `语言与框架 > Paradox Chronicle > AI` 重新添加/启用提供商与模型，并重新填入 API 密钥（或配置对应环境变量）。

![](../assets/settings/settings_ai.png)

## 相关功能 {#features}

目前，插件提供的 AI 功能主要分为两类：**翻译本地化文本** 与 **润色本地化文本**。

启用 AI 集成后，这两类入口会保持可见，可以通过以下方式触发：

- **意向（Intentions）**：在编辑器中将光标停留在本地化文本上，使用 `Alt + Enter`（或点击出现的灯泡图标）触发，适用于单条文本或选中范围内的快速处理。
- **动作（Actions）**：通过工具菜单、编辑器右键菜单或项目视图的右键菜单触发，支持在文件级别或目录级别进行批量处理。

<!-- @see icu.windea.pls.ai.localisation.intentions -->
<!-- @see icu.windea.pls.ai.localisation.actions -->

在触发翻译或润色时，弹出的快捷弹窗支持输入**多行单次附加要求**（按 `Ctrl + Enter` 提交，按 `Esc` 取消），并可临时切换本次使用的 `(Provider, Model)`（留空时沿用设置中的默认选择）。
若尚未配置可用的 `(Provider, Model)` 或请求失败，IDE 右下角通知会给出脱敏后的错误原因，并提供 **打开 AI 设置**（及预设渠道对应的 **打开控制台** / **打开计费页面**）快捷动作。

### 翻译本地化文本

利用 AI 对本地化文本进行翻译，能够结合上下文并将本批次内实际出现的富文本语法提示注入提示词，从而更准确地保留变量引用、图标、命令与颜色格式等结构。

支持以下变体：

- **复制翻译结果**：将翻译后的文本复制到剪贴板，不修改原文件。
- **替换为翻译结果**：直接用翻译后的文本替换原文本。
- **基于特定语言进行翻译**：如果存在其他语言的本地化文件（例如，正在编写中文本地化，但参考了英文本地化文件），AI 可以参考该语言的文本进行更准确的翻译。

<!-- @see icu.windea.pls.ai.localisation.intentions.AiCopyLocalisationWithTranslationIntention -->
<!-- @see icu.windea.pls.ai.localisation.intentions.AiReplaceLocalisationWithTranslationIntention -->
<!-- @see icu.windea.pls.ai.localisation.intentions.AiCopyLocalisationWithTranslationFromLocaleIntention -->
<!-- @see icu.windea.pls.ai.localisation.intentions.AiReplaceLocalisationWithTranslationFromLocaleIntention -->
<!-- @see icu.windea.pls.ai.localisation.actions.AiReplaceLocalisationWithTranslationAction -->
<!-- @see icu.windea.pls.ai.localisation.actions.AiReplaceLocalisationWithTranslationFromLocaleAction -->

<!-- 占位符：演示翻译本地化文本的意向 -->
<!-- ![](../assets/ai/ai_translate_intention_1.png) -->
<!-- 占位符：演示批量翻译本地化文本的动作 -->
<!-- ![](../assets/ai/ai_translate_action_1.png) -->

### 润色本地化文本

利用 AI 对已有的本地化文本进行润色，使其更加自然、符合语境或特定风格。同样支持输入多行附加要求与临时切换模型。

支持以下变体：

- **复制润色结果**：将润色后的文本复制到剪贴板。
- **替换为润色结果**：直接用润色后的文本替换原文本。

<!-- @see icu.windea.pls.ai.localisation.intentions.AiCopyLocalisationWithPolishingIntention -->
<!-- @see icu.windea.pls.ai.localisation.intentions.AiReplaceLocalisationWithPolishingIntention -->
<!-- @see icu.windea.pls.ai.localisation.actions.AiReplaceLocalisationWithPolishingAction -->

<!-- 占位符：演示润色本地化文本的意向 -->
<!-- ![](../assets/ai/ai_polish_intention_1.png) -->
<!-- 占位符：演示批量润色本地化文本的动作 -->
<!-- ![](../assets/ai/ai_polish_action_1.png) -->

## 执行流程与行为细节

当触发 AI 功能时，插件会按以下流程执行：

1. **收集上下文**：在非阻塞读锁作用域（`smartReadAction`）内调度启用的上下文贡献者（`AiContextContributor`），提取元信息、键命名空间、邻近条目、跨语言参考、参数/封装变量与游戏概念引用解析结果、按需富文本语法规则以及上一批次的合成锚点记忆，并在发起网络请求前释放读锁。
2. **构建提示词**：由 `LocalisationAiPromptManager` 加载静态英文 Markdown 提示词片段并组装分层消息；系统提示词前部放置完全静态不变的角色定位与输出规则以利于 Prompt Caching，后部放置任务指令（`<task>` 与 `<context>` 元信息统一采用 `id (text)` 语言标注）与全局附加说明，用户消息内放置动态上下文、按需语法提示与经过标记隔离的待处理条目。
3. **分块、流式请求与记忆衔接**：
   - 根据行为细节中的最大条目数与估算字符/Token 双阈值切分批次，避免超出模型上下文或输出长度限制。
   - 每个批次完成后提取末尾若干对有效输出作为下一批次的合成记忆锚点。
   - 对于批量动作，插件会在文件级别并发执行，并通过自研轻量客户端以 SSE 流式接收响应，后台进度条也会按阶段实时显示准备、思考（`Thinking...`）与生成状态（多批任务额外标注分块进度，单文件与意向动作同步展示当前条目的实时进度）。
4. **校验、审计与结果应用**：解析并校验返回的键名（支持容错清洗常见 Markdown/思考包裹），按需检查富文本定界符完整性，随后复制到剪贴板或直接在编辑器中替换原文本。若在 **行为细节** 中开启了审计输出，插件还会异步静默（已脱敏）记录每个会话的摘要与分块产物至 `~/.windea/chronicle/ai-audit/{taskName}@{uuid}/`（包含 `session.json`、`session.log` 与按块划分的 `chunks/<001>/` `metadata.json`、`context.json`、`system-prompt.md`、`user-prompt.md`、`input.txt`、`thinking.txt` 及 `output.txt`）；常规 IDE Debug 日志仅输出耗时、状态码、贡献者摘要、长度与短预览，不直接打印大段正文或密钥。

> [!info]
> - 批量处理任务支持随时在后台任务面板中取消。
> - 任务完成后，IDE 会弹出通知提示执行状态（成功、部分成功或失败原因），在支持修改文档的场景下提供回退（Revert）与重新应用（Reapply）入口，并在缺失配置或请求出错时提供直达 AI 设置页、控制台或计费页面的快捷动作。
> - 若遇到连接超时或鉴权失败，请先在 AI 设置页点击 **测试连接**，并核对 API 密钥、端点地址以及 IDE 的 HTTP 代理设置。
