---
name: mcp-sync
description: Synchronize project MCP server declarations from opencode.jsonc (and optionally .opencode/opencode.jsonc) into Antigravity CLI (~/.gemini/config/mcp_config.json) and Codex CLI (.codex/config.toml). Use when setting up or updating local MCP configs across agent CLIs.
---

# Cross-CLI MCP Sync Workflow

Synchronize MCP server configurations for Antigravity CLI (`agy`) and OpenAI Codex CLI (`codex`) from `opencode.jsonc` (and optionally `.opencode/opencode.jsonc`).

- [Transport, environment, and CLI details](references/sync-details.md)

## 1. Run `mcp_sync.py`

Execute [mcp_sync.py](./scripts/mcp_sync.py) with Python 3.11+:

```bash
# Preview changes without writing files
python .agents/skills/mcp-sync/scripts/mcp_sync.py --dry-run

# Sync both agy and codex targets
python .agents/skills/mcp-sync/scripts/mcp_sync.py

# Sync a single target and include enabled local servers
python .agents/skills/mcp-sync/scripts/mcp_sync.py --target agy --include-local
```

## 2. Verify

1. Confirm `git status --short` shows neither `.agents/plugins/` nor `.codex/` as untracked or modified.
2. Run `agy mcp list` and verify expected servers appear without duplicate prefixed entries.
3. Run `codex mcp list` to verify the managed project configuration.
