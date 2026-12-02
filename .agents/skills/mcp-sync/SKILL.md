---
name: mcp-sync
description: Synchronize project MCP server declarations from opencode.jsonc (and optionally .opencode/opencode.jsonc) into local gitignored targets for Antigravity CLI (agy) and Codex CLI (.codex/config.toml). Use when setting up or updating local MCP configs across agent CLIs.
---

# Cross-CLI MCP Sync Workflow

Use this skill to generate and refresh local, gitignored MCP configurations for Antigravity CLI (`agy`) and OpenAI Codex CLI (`codex`) from the repository's `opencode.jsonc`.

## 1. Source and Target Layout

- **Primary declaration source**: `opencode.jsonc` (`mcp` section).
- **Optional local overlay**: `.opencode/opencode.jsonc` (when `--include-local` is passed, merges entries where `enabled != false`).
- **Generated targets (gitignored)**:
  - **Antigravity CLI (`agy`)**: `.agents/plugins/paradox-chronicle-mcp/` (`plugin.json` and `mcp_config.json`). Runtime sessions discover and mount workspace plugins even when `.agents/plugins/` is listed in `.gitignore`, exposing servers under `<plugin_name>_<server_name>`.
  - **Codex CLI (`codex`)**: `.codex/config.toml` (managed `[mcp_servers.*]` block delimited by `# >>> mcp-sync managed >>>` and `# <<< mcp-sync managed <<<`, preserving other user settings in the file).

## 2. Transport and Environment Rules

- **Legacy SSE endpoints (`/sse`)**: Neither `agy` nor `codex` natively connects to legacy HTTP+SSE endpoints (such as IntelliJ IDEA's `http://localhost:64342/sse`) over `url`. `scripts/mcp_sync.py` automatically bridges `/sse` URLs to stdio via `mcp-remote` (`--transport sse-only`), using `npx.cmd` on Windows and `npx` on POSIX.
- **Streamable HTTP endpoints**: Remote URLs not ending in `/sse` (such as `intellij-index` and `context7`) are emitted directly as `url` entries.
- **`{env:VAR}` placeholders**:
  - For `codex`, exact `{env:VAR}` header values map to `env_http_headers` (and `Authorization: Bearer {env:VAR}` maps to `bearer_token_env_var`) without writing secrets to disk.
  - For `agy`, `{env:VAR}` values are resolved from the current process environment into the gitignored `mcp_config.json`. If a variable is unset, the affected header or env entry is omitted with a warning instead of writing an empty string.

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
- `--agy-plugin-name <name>`: override the generated workspace plugin name (default: `paradox-chronicle-mcp`)

## 4. Verification

1. **Git hygiene**: verify `git status --short` shows neither `.agents/plugins/` nor `.codex/` as untracked or modified.
2. **Antigravity plugin check**:
   ```bash
   agy plugin validate .agents/plugins/paradox-chronicle-mcp
   ```
   Note: `agy plugin list` and `agy mcp list` inspect only global configuration (`~/.gemini/config/`); workspace plugins are validated with `agy plugin validate` and mounted automatically by `agy` sessions.
3. **Codex config check**:
   ```bash
   codex mcp list
   ```
   Note: `codex` ignores project-level `.codex/config.toml` until the repository path is marked `trust_level = "trusted"` in the user's `~/.codex/config.toml` (accepting the Codex trust prompt on startup sets this).
