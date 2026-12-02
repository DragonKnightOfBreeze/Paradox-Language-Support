---
name: mcp-sync
description: Synchronize project MCP server declarations from opencode.jsonc (and optionally .opencode/opencode.jsonc) into Antigravity CLI (~/.gemini/config/mcp_config.json) and Codex CLI (.codex/config.toml). Use when setting up or updating local MCP configs across agent CLIs.
---

# Cross-CLI MCP Sync Workflow

Use this skill to synchronize MCP server configurations for Antigravity CLI (`agy`) and OpenAI Codex CLI (`codex`) from the repository's `opencode.jsonc`.

## 1. Source and Target Layout

- **Primary declaration source**: `opencode.jsonc` (`mcp` section).
- **Optional local overlay**: `.opencode/opencode.jsonc` (when `--include-local` is passed, merges entries where `enabled != false`).
- **Generated targets**:
  - **Antigravity CLI (`agy`)**: `~/.gemini/config/mcp_config.json` (merges project entries into `mcpServers` while preserving unrelated global servers, and removes any legacy `.agents/plugins/paradox-chronicle-mcp/` directory). Writing to global config avoids workspace-plugin cold-start race conditions and plugin-prefix tool-name truncation (`^[a-zA-Z0-9_-]{1,64}$`).
  - **Codex CLI (`codex`)**: `.codex/config.toml` (gitignored managed `[mcp_servers.*]` block delimited by `# >>> mcp-sync managed >>>` and `# <<< mcp-sync managed <<<`, preserving other user settings in the file).

## 2. Transport and Environment Rules

- **Legacy SSE endpoints (`/sse`)**: Neither `agy` nor `codex` natively connects to legacy HTTP+SSE endpoints (such as IntelliJ IDEA's `http://localhost:64342/sse`) over `url`. `scripts/mcp_sync.py` bridges `/sse` URLs to stdio via `mcp-remote` (`--transport sse-only`). It prefers direct `node <global mcp-remote>/dist/proxy.js` invocation when `mcp-remote` is installed globally (`npm install -g mcp-remote`) to eliminate `npx` cold-start overhead, falling back to `npx` when absent.
- **Streamable HTTP endpoints**: Remote URLs not ending in `/sse` (such as `intellij-index` and `context7`) are emitted directly as `url` entries.
- **`{env:VAR}` placeholders**:
  - For `codex`, exact `{env:VAR}` header values map to `env_http_headers` (and `Authorization: Bearer {env:VAR}` maps to `bearer_token_env_var`) without writing secrets to disk.
  - For `agy`, `{env:VAR}` values are resolved from the current process environment into `~/.gemini/config/mcp_config.json`. If a variable is unset, the affected header or env entry is omitted with a warning instead of writing an empty string.

## 3. Running `mcp_sync.py`

Execute [mcp_sync.py](./scripts/mcp_sync.py) with Python 3.11+ (pure standard library):

```bash
# Preview changes for both targets without writing files
python .agents/skills/mcp-sync/scripts/mcp_sync.py --dry-run

# Sync both agy and codex targets
python .agents/skills/mcp-sync/scripts/mcp_sync.py

# Sync a single target and include enabled local servers from .opencode/opencode.jsonc
python .agents/skills/mcp-sync/scripts/mcp_sync.py --target agy --include-local
```

Supported flags:
- `--target {agy,codex,all}` (default: `all`)
- `--include-local`: merge enabled MCP servers (`enabled != false`) from `.opencode/opencode.jsonc`
- `--dry-run`: preview planned file updates without modifying disk
- `--repo-root <path>`: override automatic repository root detection
- `--agy-config <path>`: override the target `agy` `mcp_config.json` path (default: `~/.gemini/config/mcp_config.json`)

## 4. Verification

1. **Git hygiene**: verify `git status --short` shows neither `.agents/plugins/` nor `.codex/` as untracked or modified.
2. **Antigravity MCP check**:
   ```bash
   agy mcp list
   ```
   Verify `context7`, `intellij`, and `intellij-index` appear as configured servers, and ensure `.agents/plugins/paradox-chronicle-mcp/` is absent so `agy` does not mount duplicate prefixed servers.
3. **Codex config check**:
   ```bash
   codex mcp list
   ```
   Note: `codex` ignores project-level `.codex/config.toml` until the repository path is marked `trust_level = "trusted"` in the user's `~/.codex/config.toml` (accepting the Codex trust prompt on startup sets this).
