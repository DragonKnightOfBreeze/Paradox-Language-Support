# Transport, Environment, and CLI Details

## Source and Target Behavior

- **Primary source**: `opencode.jsonc` (`mcp` section).
- **Local overlay**: `.opencode/opencode.jsonc` (when `--include-local` is set, merges entries where `enabled != false`).
- **Antigravity CLI (`agy`)**: writes project entries into `~/.gemini/config/mcp_config.json` (`mcpServers`), preserving unrelated global servers and removing any legacy `.agents/plugins/paradox-chronicle-mcp/` directory to avoid cold-start races and plugin-prefix tool-name truncation (`^[a-zA-Z0-9_-]{1,64}$`).
- **Codex CLI (`codex`)**: writes a gitignored managed `[mcp_servers.*]` block in `.codex/config.toml` delimited by `# >>> mcp-sync managed >>>` and `# <<< mcp-sync managed <<<`, preserving other settings.

## Transport and `{env:VAR}` Rules

- **Legacy SSE endpoints (`/sse`)**: bridged to stdio via `mcp-remote` (`--transport sse-only`). Uses direct `node <global mcp-remote>/dist/proxy.js` when installed globally (`npm install -g mcp-remote`) to avoid `npx` cold-start overhead, falling back to `npx`.
- **Streamable HTTP endpoints**: remote URLs not ending in `/sse` (e.g., `intellij-index`, `context7`) are emitted directly as `url` entries.
- **`{env:VAR}` placeholders**:
  - For `codex`, exact `{env:VAR}` headers map to `env_http_headers`, and `Authorization: Bearer {env:VAR}` maps to `bearer_token_env_var`.
  - For `agy`, values are resolved from the current process environment. Unset variables are omitted with a warning instead of emitting empty strings.

## CLI Flags (`mcp_sync.py`)

- `--target {agy,codex,all}` (default: `all`)
- `--include-local`: merge enabled MCP servers (`enabled != false`) from `.opencode/opencode.jsonc`
- `--dry-run`: preview planned updates without modifying disk
- `--repo-root <path>`: override repository root detection
- `--agy-config <path>`: override the target `agy` `mcp_config.json` path (default: `~/.gemini/config/mcp_config.json`)

## Codex Trust Prerequisite

`codex` ignores project-level `.codex/config.toml` until the repository path is marked `trust_level = "trusted"` in `~/.codex/config.toml` (accepting the Codex trust prompt sets this).
