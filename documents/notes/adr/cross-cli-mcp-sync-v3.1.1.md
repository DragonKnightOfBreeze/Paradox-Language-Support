# 跨 CLI 代理 MCP 配置同步工作流（`mcp-sync`，v3.1.1）

> - 模块：工程治理与工作流 > AI 代理工作流
> - 版本：v3.1.1
> - 日期：2026-12-02
> - 状态：已实施
> - 标签：`ai-agent` / `mcp` / `mcp-sync` / `agy` / `codex`
> - 关联提案：[cross-cli-compatibility.md](../proposals/cross-cli-compatibility.md)

## 背景与问题

在将 `opencode.jsonc` 精简为 `context7`、`intellij` 与 `intellij-index` 三个核心服务之后，使用 Antigravity CLI（`agy`）或 OpenAI Codex CLI（`codex`）的协作者仍需手工编写各自格式的 MCP 配置，且存在以下平台差异与同步陷阱：

1. IntelliJ 内置 MCP（`64342` 端口 `/sse`）仅提供旧版 HTTP+SSE 协议而不提供 Streamable HTTP（`/mcp` 返回 404），`agy` 与 `codex` 无法直接通过 `url` 挂载。
2. `agy` 的工作区插件（`.agents/plugins/<name>/`）与 `codex` 的项目配置（`.codex/config.toml`）虽均可在本地按 `.gitignore` 隔离，但各自具备不同的路径发现、命名空间前缀、命令垫片及环境变量语法。
3. 手工维护多份客户端配置容易漂移，且若直接把 `{env:...}` 解析为空字符串写入配置会覆盖宿主环境变量。

## 决策与实施

1. **新增 `mcp-sync` Skill 与纯标准库同步脚本**：
   - 在 `.agents/skills/mcp-sync/` 下新增 `SKILL.md` 与 Python 3.11+ 纯标准库脚本 `scripts/mcp_sync.py`。
   - 以 `opencode.jsonc` 作为主要声明源，支持正确剥离 JSONC 注释与尾随逗号而不误伤字符串中的 `//`（如 `https://`）；提供 `--target agy|codex|all`、`--include-local`（可选合并 `.opencode/opencode.jsonc` 中 `enabled != false` 的本地服务）、`--dry-run` 等参数。
2. **协议与平台适配策略**：
   - **SSE 自动桥接**：识别路径以 `/sse` 结尾的远程配置（如 `http://localhost:64342/sse`），自动转为基于 `mcp-remote`（`--transport sse-only`）的 Stdio 配置，并在 Windows 下将 `npx` 规范化为 `npx.cmd`。
   - **Streamable HTTP 直连**：保留 `intellij-index` 与 `context7` 的 `url` 直连方式。
   - **环境变量安全映射**：`codex` 目标将 `{env:VAR}` 请求头映射为 `env_http_headers`（或 `bearer_token_env_var`），将同名环境转发映射为 `env_vars`，避免密钥落盘；`agy` 目标按宿主环境解析并在变量未设置时省略对应项与输出警告，绝不写入空字符串。
3. **目标产物与 `.gitignore` 隔离**：
   - `agy` 目标写入 `.agents/plugins/paradox-chronicle-mcp/`（`plugin.json` 与 `mcp_config.json`）。实测确认即使 `.agents/plugins/` 已被 `.gitignore` 忽略，`agy` 运行时仍会自动发现并挂载该插件（为服务名附加 `paradox-chronicle-mcp_` 前缀），且 `agy plugin validate` 可直接校验通过。
   - `codex` 目标更新 `.codex/config.toml` 中由 `# >>> mcp-sync managed >>>` 与 `# <<< mcp-sync managed <<<` 界定的受管块，并通过 `tomllib` 校验语法，同时在用户未信任仓库时给出 `trust_level` 提示。
   - 在 `.gitignore` 中新增 `.agents/plugins/` 与 `.codex/`。
4. **保持 `.agents/commands/` 边界不变**：
   - 不迁移或镜像 `.agents/commands/`（`test.md`、`cleanup-tests.md`），继续将其定位为 OpenCode 环境下供人类显式调用的快捷命令。

## 关键文件位置

- `.agents/skills/mcp-sync/SKILL.md`
- `.agents/skills/mcp-sync/scripts/mcp_sync.py`
- `.gitignore`
- `opencode.jsonc`
- `AGENTS.md`

## 验证记录

- 通过 `mcp_sync.py --dry-run`、正式执行、连续二次执行幂等性校验及 `--include-local --dry-run` 验证。
- 通过 `agy plugin validate .agents/plugins/paradox-chronicle-mcp` 与 `agy` 无头会话实测确认三个服务（`paradox-chronicle-mcp_context7`、`paradox-chronicle-mcp_intellij`、`paradox-chronicle-mcp_intellij-index`）正常挂载。
- 通过 `codex app-server --strict-config` 与 `mcpServerStatus/list`（配合临时信任工作区）确认三个服务均能正常初始化并暴露工具列表。
