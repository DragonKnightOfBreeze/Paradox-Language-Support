# 跨 CLI 代理兼容性与 MCP 同步方案

> - 模块：工程治理与工作流 > AI 代理工作流
> - 版本：v3.1.1+（活蓝图）
> - 状态：演进中
> - 标签：`ai-agent` / `mcp` / `cross-cli` / `skills` / `compatibility`
> - 已孵化 ADR：[cross-cli-mcp-sync-v3.1.1.md](../adr/cross-cli-mcp-sync-v3.1.1.md)

## 概述

随着仓库协作同时涉及多种 AI 代理 CLI（如 OpenCode、Antigravity CLI `agy` 与 OpenAI Codex CLI `codex`），仅在根目录维护 `opencode.jsonc` 不足以让其他 CLI 直接挂载项目所需的 MCP 服务。
本提案沉淀跨 CLI 兼容架构、已验证的协议与发现边界、有状态 MCP 与 Skill 的职责划界，以及后续演进方向。

## 1. 以 `opencode.jsonc` 为主要声明源的 MCP 同步架构

### 宣言源与生成产物分层

- **公共基准配置**：仓库根目录 `opencode.jsonc` 作为公开的 MCP 主要声明源，保持最小可用服务集（当前为 `context7`、`intellij`、`intellij-index`）。
- **本地叠加层**：`.opencode/opencode.jsonc` 由 `.gitignore` 忽略，存放开发者本机专属 MCP 配置；同步脚本仅在显式传入 `--include-local` 时合并其中 `enabled != false` 的条目。
- **生成产物隔离**：通过 `.agents/skills/mcp-sync/scripts/mcp_sync.py` 按目标 CLI 生成各自配置，并将 `.agents/plugins/` 与 `.codex/` 纳入 `.gitignore`，避免个人环境变量或本机垫片差异污染版本控制。

### 实地验证的关键卡点与对策

1. **旧版 HTTP+SSE 端点桥接**：IntelliJ IDEA 内置 MCP 服务（默认 `64342` 端口的 `/sse`）仅提供旧版 HTTP+SSE 传输，不提供 Streamable HTTP（`/mcp` 与 `/streamable-http` 均返回 404）；`agy` 与 `codex` 仅支持 Streamable HTTP 与 Stdio，因此同步阶段须将路径以 `/sse` 结尾的远程配置自动改写为基于 `mcp-remote`（`--transport sse-only`）的 Stdio 桥接，而 `intellij-index` 等原生 Streamable HTTP 端点则直接保留 `url`。
2. **`agy` 的工作区插件发现与命名空间行为**：`agy plugin list` 与 `agy mcp list` 仅检查用户全局配置目录，但 `agy` 运行时会自动发现并挂载 `.agents/plugins/<name>/`（即使 `.agents/plugins/` 已被 `.gitignore` 忽略），同时为插件内暴露的 MCP 服务名自动附加 `<plugin_name>_` 前缀。
3. **`codex` 的项目信任门控**：`codex` 仅在用户全局配置已将该仓库路径标记为 `trust_level = "trusted"` 时才会加载项目级 `.codex/config.toml`，否则会静默忽略；同步脚本保留受管标记块外的用户自定义设置，并在检测到未信任状态时给出提示。
4. **Windows 命令垫片与 `{env:...}` 环境变量安全**：Windows 下将 `npx` 等脚本命令规范化为 `npx.cmd`；对于 `{env:VAR}` 占位符，`codex` 优先映射为 `env_http_headers`、`bearer_token_env_var` 或 `env_vars` 以避免明文写入配置文件，而 `agy` 因缺少同类引用语法而在生成忽略文件时按当前环境解析，并在变量未设置时省略对应请求头或环境变量且输出警告，绝不写入空字符串覆盖宿主环境。

## 2. 有状态 MCP 与 Skill 的工程边界

先前已在 `opencode.jsonc` 中移除 `git`、`github`、`sequential-thinking` 等可由内置终端命令与常规推理替代的轻量 MCP，但不将 `intellij` 与 `intellij-index` 迁移为纯 Skill，原因在于工程边界不同：

- **无状态命令可下沉为 Skill**：如构建测试、Grammar-Kit 代码生成、Issue 分诊、CWT 配置同步与跨 CLI MCP 同步，本质上是确定性的命令行步骤与领域约定，适合固化在 `.agents/skills/` 中通过渐进披露按需加载。
- **有状态 IDE 能力必须保留 MCP**：PSI 语法树解析、跨文件索引查询（StubIndex / FileBasedIndex）、引用与实现查找、类型层级、语义重构及实时工程诊断高度依赖常驻 IntelliJ 进程的内存模型与增量索引快照，无法由无头命令行脚本低成本复现，继续由 `intellij` 与 `intellij-index` MCP 承载。

## 3. `.agents/skills/` 与 `.agents/commands/` 的定位边界

- **`.agents/skills/`**：面向跨 CLI（OpenCode、Antigravity CLI、Codex CLI 等）的通用项目技能目录，采用标准 YAML frontmatter 与纯英文技术规范，供支持 Skill 发现的 AI 代理在匹配任务时按需自动激活。
- **`.agents/commands/`**：仅服务于 OpenCode 会话中由人类维护者或协作者显式触发的快捷命令（如 `test.md`、`cleanup-tests.md`），不承担跨 CLI 代理自动发现职责，也不向 `.agents/skills/` 同步或镜像。

## 4. 后续兼容性演进方向（暂不实施）

- **Claude Code 配置同步**：评估在 `mcp_sync.py` 中增加 Claude Code 目标（生成项目级 `.mcp.json` 或受管配置片段），并与现有 `{env:VAR}` 语法映射策略对齐。
- **插件与生命周期 Hooks 跨 CLI 映射**：评估 `opencode-vibeguard` 等安全护栏插件及不同 CLI 的 `hooks.json` 生命周期机制，梳理仅作本地提示与可跨端映射的护栏边界。
- **扩展端到端体检**：视需要为 `mcp_sync.py` 增补可选的 `--verify` 模式，在离线前提下组合校验生成的 JSON/TOML 语法、`agy plugin validate` 与本地端点可达性提示。
