#!/usr/bin/env python3
"""Sync MCP server definitions from opencode.jsonc to agy and Codex configs."""

from __future__ import annotations

import argparse
import json
import os
import re
import sys
import tomllib
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any
from urllib.parse import urlsplit

ENV_PATTERN = re.compile(r"\{env:([A-Za-z_][A-Za-z0-9_]*)\}")
TOML_BARE_KEY_RE = re.compile(r"^[A-Za-z0-9_-]+$")
WINDOWS_CMD_SHIMS = {"npx", "npm", "pnpm", "yarn", "bunx"}
CODEX_MANAGED_BEGIN = "# >>> mcp-sync managed >>>"
CODEX_MANAGED_END = "# <<< mcp-sync managed <<<"


@dataclass
class SyncReport:
    warnings: list[str] = field(default_factory=list)
    notes: list[str] = field(default_factory=list)
    actions: list[str] = field(default_factory=list)


def strip_jsonc_comments(text: str) -> str:
    """Remove // and /* */ comments outside JSON string literals."""
    out: list[str] = []
    i = 0
    n = len(text)
    in_string = False
    escaped = False

    while i < n:
        ch = text[i]
        if in_string:
            out.append(ch)
            if escaped:
                escaped = False
            elif ch == "\\":
                escaped = True
            elif ch == '"':
                in_string = False
            i += 1
            continue

        if ch == '"':
            in_string = True
            out.append(ch)
            i += 1
        elif ch == "/" and i + 1 < n and text[i + 1] == "/":
            i += 2
            while i < n and text[i] not in ("\r", "\n"):
                i += 1
        elif ch == "/" and i + 1 < n and text[i + 1] == "*":
            i += 2
            while i + 1 < n and not (text[i] == "*" and text[i + 1] == "/"):
                if text[i] in ("\r", "\n"):
                    out.append(text[i])
                i += 1
            i += 2 if i + 1 < n else 1
        else:
            out.append(ch)
            i += 1

    return "".join(out)


def strip_trailing_commas(text: str) -> str:
    """Remove trailing commas before } or ] outside JSON string literals."""
    out: list[str] = []
    i = 0
    n = len(text)
    in_string = False
    escaped = False

    while i < n:
        ch = text[i]
        if in_string:
            out.append(ch)
            if escaped:
                escaped = False
            elif ch == "\\":
                escaped = True
            elif ch == '"':
                in_string = False
            i += 1
            continue

        if ch == '"':
            in_string = True
            out.append(ch)
            i += 1
        elif ch == ",":
            j = i + 1
            while j < n and text[j] in (" ", "\t", "\r", "\n"):
                j += 1
            if j < n and text[j] in ("}", "]"):
                i += 1
                continue
            out.append(ch)
            i += 1
        else:
            out.append(ch)
            i += 1

    return "".join(out)


def load_jsonc(path: Path) -> dict[str, Any]:
    raw = path.read_text(encoding="utf-8-sig")
    cleaned = strip_trailing_commas(strip_jsonc_comments(raw))
    data = json.loads(cleaned)
    if not isinstance(data, dict):
        raise ValueError(f"Expected top-level JSON object in {path}")
    return data


def detect_repo_root(explicit_root: str | None) -> Path:
    if explicit_root:
        return Path(explicit_root).resolve()

    script_candidate = Path(__file__).resolve().parents[4]
    if (script_candidate / "opencode.jsonc").is_file():
        return script_candidate

    cwd = Path.cwd().resolve()
    for parent in [cwd, *cwd.parents]:
        if (parent / "opencode.jsonc").is_file() or (parent / ".git").exists():
            return parent
    return cwd


def resolve_env_string(value: str) -> tuple[str | None, list[str]]:
    missing: list[str] = []

    def _replace(match: re.Match[str]) -> str:
        var = match.group(1)
        env_val = os.environ.get(var)
        if not env_val:
            missing.append(var)
            return ""
        return env_val

    resolved = ENV_PATTERN.sub(_replace, value)
    if missing:
        return None, missing
    return resolved, []


def normalize_command(command: str) -> str:
    if os.name != "nt":
        return command
    if Path(command).suffix:
        return command
    if command.lower() in WINDOWS_CMD_SHIMS:
        return f"{command}.cmd"
    return command


def is_legacy_sse_url(url: str) -> bool:
    path = urlsplit(url).path.rstrip("/")
    return path == "/sse" or path.endswith("/sse")


def load_merged_mcp_servers(
    repo_root: Path, include_local: bool, report: SyncReport
) -> dict[str, dict[str, Any]]:
    base_path = repo_root / "opencode.jsonc"
    if not base_path.is_file():
        raise FileNotFoundError(f"Base OpenCode config not found: {base_path}")

    base_data = load_jsonc(base_path)
    merged: dict[str, dict[str, Any]] = {}

    def _ingest(data: dict[str, Any], source_label: str) -> None:
        mcp_map = data.get("mcp")
        if mcp_map is None:
            return
        if not isinstance(mcp_map, dict):
            report.warnings.append(f"[{source_label}] 'mcp' is not an object; skipping.")
            return
        for name, cfg in mcp_map.items():
            if not isinstance(cfg, dict):
                report.warnings.append(f"[{source_label}] Server '{name}' config is not an object; skipping.")
                continue
            merged[name] = cfg

    _ingest(base_data, "opencode.jsonc")

    if include_local:
        local_path = repo_root / ".opencode" / "opencode.jsonc"
        if local_path.is_file():
            _ingest(load_jsonc(local_path), ".opencode/opencode.jsonc")
        else:
            report.warnings.append(
                f"Local overlay requested (--include-local) but not found: {local_path}"
            )

    active: dict[str, dict[str, Any]] = {}
    for name, cfg in merged.items():
        if cfg.get("enabled") is False:
            continue
        active[name] = cfg
    return active


def resolve_headers_for_agy(
    server_name: str, headers: dict[str, Any], report: SyncReport
) -> dict[str, str]:
    resolved_headers: dict[str, str] = {}
    for key, raw_val in headers.items():
        val_str = str(raw_val)
        resolved, missing = resolve_env_string(val_str)
        if resolved is None:
            missing_list = ", ".join(sorted(set(missing)))
            report.warnings.append(
                f"[agy] Server '{server_name}' header '{key}' omitted because env var(s) not set: {missing_list}"
            )
            continue
        resolved_headers[str(key)] = resolved
    return resolved_headers


def resolve_local_command(
    target: str, server_name: str, cfg: dict[str, Any], report: SyncReport
) -> list[str] | None:
    raw_cmd = cfg.get("command")
    if isinstance(raw_cmd, str):
        cmd_parts = [raw_cmd]
    elif isinstance(raw_cmd, list) and raw_cmd and all(isinstance(x, str) for x in raw_cmd):
        cmd_parts = list(raw_cmd)
    else:
        report.warnings.append(f"[{target}] Local server '{server_name}' has invalid 'command'; skipping.")
        return None

    resolved_parts: list[str] = []
    missing_cmd_vars: list[str] = []
    for part in cmd_parts:
        resolved, missing = resolve_env_string(part)
        if resolved is None:
            missing_cmd_vars.extend(missing)
        else:
            resolved_parts.append(resolved)
    if missing_cmd_vars:
        missing_list = ", ".join(sorted(set(missing_cmd_vars)))
        report.warnings.append(
            f"[{target}] Local server '{server_name}' skipped because command env var(s) not set: {missing_list}"
        )
        return None
    return resolved_parts


def build_agy_mcp_servers(
    servers: dict[str, dict[str, Any]], repo_root: Path, report: SyncReport
) -> dict[str, dict[str, Any]]:
    result: dict[str, dict[str, Any]] = {}

    for name, cfg in servers.items():
        srv_type = cfg.get("type")
        if srv_type == "remote":
            raw_url = cfg.get("url")
            if not isinstance(raw_url, str) or not raw_url:
                report.warnings.append(f"[agy] Remote server '{name}' has no valid 'url'; skipping.")
                continue
            url, missing = resolve_env_string(raw_url)
            if url is None:
                report.warnings.append(
                    f"[agy] Server '{name}' skipped because url env var(s) not set: {', '.join(missing)}"
                )
                continue

            raw_headers = cfg.get("headers") or {}
            headers = (
                resolve_headers_for_agy(name, raw_headers, report)
                if isinstance(raw_headers, dict)
                else {}
            )

            if is_legacy_sse_url(url):
                args = ["-y", "mcp-remote", url, "--transport", "sse-only"]
                for h_key, h_val in headers.items():
                    args.extend(["--header", f"{h_key}: {h_val}"])
                result[name] = {
                    "command": normalize_command("npx"),
                    "args": args,
                }
            else:
                entry: dict[str, Any] = {"url": url}
                if headers:
                    entry["headers"] = headers
                result[name] = entry

        elif srv_type == "local":
            resolved_parts = resolve_local_command("agy", name, cfg, report)
            if resolved_parts is None:
                continue

            cwd_val = cfg.get("cwd")
            exe = resolved_parts[0]
            if isinstance(cwd_val, str) and cwd_val:
                report.warnings.append(
                    f"[agy] Local server '{name}' specifies 'cwd' ({cwd_val}); agy mcp_config.json does not document 'cwd'."
                )
                if not Path(exe).is_absolute() and ("/" in exe or "\\" in exe):
                    exe_path = (repo_root / cwd_val / exe).resolve()
                    exe = str(exe_path)

            entry = {
                "command": normalize_command(exe),
                "args": resolved_parts[1:],
            }
            raw_env = cfg.get("environment") or {}
            if isinstance(raw_env, dict) and raw_env:
                resolved_env: dict[str, str] = {}
                for k, v in raw_env.items():
                    resolved, missing = resolve_env_string(str(v))
                    if resolved is None:
                        report.warnings.append(
                            f"[agy] Local server '{name}' env '{k}' omitted because env var(s) not set: {', '.join(sorted(set(missing)))}"
                        )
                        continue
                    resolved_env[str(k)] = resolved
                if resolved_env:
                    entry["env"] = resolved_env
            result[name] = entry
        else:
            report.warnings.append(f"[agy] Server '{name}' has unsupported type '{srv_type}'; skipping.")

    return result


def toml_key(key: str) -> str:
    if TOML_BARE_KEY_RE.match(key):
        return key
    return json.dumps(key, ensure_ascii=False)


def toml_str(val: str) -> str:
    escaped = (
        val.replace("\\", "\\\\")
        .replace('"', '\\"')
        .replace("\b", "\\b")
        .replace("\t", "\\t")
        .replace("\n", "\\n")
        .replace("\f", "\\f")
        .replace("\r", "\\r")
    )
    return f'"{escaped}"'


def toml_str_list(items: list[str]) -> str:
    return "[" + ", ".join(toml_str(item) for item in items) + "]"


def build_codex_toml_block(
    servers: dict[str, dict[str, Any]], report: SyncReport
) -> str:
    lines: list[str] = [CODEX_MANAGED_BEGIN]

    for name, cfg in servers.items():
        srv_type = cfg.get("type")
        table_header = f"[mcp_servers.{toml_key(name)}]"
        section_lines: list[str] = []
        subtables: list[tuple[str, dict[str, str]]] = []

        if srv_type == "remote":
            raw_url = cfg.get("url")
            if not isinstance(raw_url, str) or not raw_url:
                report.warnings.append(f"[codex] Remote server '{name}' has no valid 'url'; skipping.")
                continue
            url, missing = resolve_env_string(raw_url)
            if url is None:
                report.warnings.append(
                    f"[codex] Server '{name}' skipped because url env var(s) not set: {', '.join(missing)}"
                )
                continue

            raw_headers = cfg.get("headers") or {}
            http_headers: dict[str, str] = {}
            env_http_headers: dict[str, str] = {}
            bearer_env_var: str | None = None

            if isinstance(raw_headers, dict):
                for h_key, raw_h_val in raw_headers.items():
                    h_name = str(h_key)
                    h_val = str(raw_h_val)
                    exact_env = ENV_PATTERN.fullmatch(h_val.strip())
                    if exact_env:
                        var = exact_env.group(1)
                        env_http_headers[h_name] = var
                        if not os.environ.get(var):
                            report.warnings.append(
                                f"[codex] Server '{name}' header '{h_name}' references env var '{var}', which is not currently set."
                            )
                        continue

                    if h_name.lower() == "authorization" and h_val.startswith("Bearer "):
                        rest = h_val[len("Bearer ") :].strip()
                        bearer_match = ENV_PATTERN.fullmatch(rest)
                        if bearer_match:
                            bearer_env_var = bearer_match.group(1)
                            if not os.environ.get(bearer_env_var):
                                report.warnings.append(
                                    f"[codex] Server '{name}' bearer token references env var '{bearer_env_var}', which is not currently set."
                                )
                            continue

                    resolved, missing = resolve_env_string(h_val)
                    if resolved is None:
                        report.warnings.append(
                            f"[codex] Server '{name}' header '{h_name}' omitted because env var(s) not set: {', '.join(sorted(set(missing)))}"
                        )
                        continue
                    http_headers[h_name] = resolved

            if is_legacy_sse_url(url):
                args = ["-y", "mcp-remote", url, "--transport", "sse-only"]
                for h_key, h_val in http_headers.items():
                    args.extend(["--header", f"{h_key}: {h_val}"])
                forward_vars: list[str] = []
                for h_key, var in env_http_headers.items():
                    env_ref = os.environ.get(var)
                    if env_ref:
                        args.extend(["--header", f"{h_key}: {env_ref}"])
                    else:
                        report.warnings.append(
                            f"[codex] SSE bridge '{name}' header '{h_key}' omitted because env var '{var}' is not set."
                        )
                if bearer_env_var:
                    tok = os.environ.get(bearer_env_var)
                    if tok:
                        args.extend(["--header", f"Authorization: Bearer {tok}"])
                    else:
                        report.warnings.append(
                            f"[codex] SSE bridge '{name}' Authorization header omitted because env var '{bearer_env_var}' is not set."
                        )
                section_lines.append(f"command = {toml_str(normalize_command('npx'))}")
                section_lines.append(f"args = {toml_str_list(args)}")
                if forward_vars:
                    section_lines.append(f"env_vars = {toml_str_list(forward_vars)}")
            else:
                section_lines.append(f"url = {toml_str(url)}")
                if bearer_env_var:
                    section_lines.append(f"bearer_token_env_var = {toml_str(bearer_env_var)}")
                if http_headers:
                    subtables.append(("http_headers", http_headers))
                if env_http_headers:
                    subtables.append(("env_http_headers", env_http_headers))

        elif srv_type == "local":
            resolved_parts = resolve_local_command("codex", name, cfg, report)
            if resolved_parts is None:
                continue

            section_lines.append(f"command = {toml_str(normalize_command(resolved_parts[0]))}")
            if len(resolved_parts) > 1:
                section_lines.append(f"args = {toml_str_list(resolved_parts[1:])}")

            cwd_val = cfg.get("cwd")
            if isinstance(cwd_val, str) and cwd_val:
                section_lines.append(f"cwd = {toml_str(cwd_val)}")

            raw_env = cfg.get("environment") or {}
            if isinstance(raw_env, dict) and raw_env:
                static_env: dict[str, str] = {}
                env_vars: list[str] = []
                for k, v in raw_env.items():
                    env_key = str(k)
                    env_val = str(v)
                    exact_env = ENV_PATTERN.fullmatch(env_val.strip())
                    if exact_env and exact_env.group(1) == env_key:
                        env_vars.append(env_key)
                        if not os.environ.get(env_key):
                            report.warnings.append(
                                f"[codex] Local server '{name}' forwards env var '{env_key}', which is not currently set."
                            )
                        continue
                    resolved, missing = resolve_env_string(env_val)
                    if resolved is None:
                        report.warnings.append(
                            f"[codex] Local server '{name}' env '{env_key}' omitted because env var(s) not set: {', '.join(sorted(set(missing)))}"
                        )
                        continue
                    static_env[env_key] = resolved
                if env_vars:
                    section_lines.append(f"env_vars = {toml_str_list(env_vars)}")
                if static_env:
                    subtables.append(("env", static_env))
        else:
            report.warnings.append(f"[codex] Server '{name}' has unsupported type '{srv_type}'; skipping.")
            continue

        lines.append("")
        lines.append(table_header)
        lines.extend(section_lines)
        for sub_name, sub_map in subtables:
            lines.append("")
            lines.append(f"[mcp_servers.{toml_key(name)}.{sub_name}]")
            for k, v in sub_map.items():
                lines.append(f"{toml_key(k)} = {toml_str(v)}")

    lines.append("")
    lines.append(CODEX_MANAGED_END)
    return "\n".join(lines) + "\n"


def merge_codex_config(existing_text: str | None, managed_block: str) -> str:
    if not existing_text:
        combined = (
            "# Generated from opencode.jsonc by mcp-sync. Do not edit inside managed markers.\n"
            + managed_block
        )
    else:
        begin_idx = existing_text.find(CODEX_MANAGED_BEGIN)
        end_idx = existing_text.find(CODEX_MANAGED_END)
        if begin_idx != -1 and end_idx != -1 and end_idx >= begin_idx:
            after_end = end_idx + len(CODEX_MANAGED_END)
            if after_end < len(existing_text) and existing_text[after_end] == "\n":
                after_end += 1
            prefix = existing_text[:begin_idx]
            suffix = existing_text[after_end:]
            combined = prefix + managed_block + suffix
        else:
            sep = "" if existing_text.endswith("\n") else "\n"
            combined = existing_text + sep + "\n" + managed_block

    tomllib.loads(combined)
    return combined


def check_codex_project_trust(repo_root: Path, report: SyncReport) -> None:
    codex_home = Path(os.environ.get("CODEX_HOME") or (Path.home() / ".codex"))
    user_cfg = codex_home / "config.toml"
    repo_str = str(repo_root.resolve())

    if not user_cfg.is_file():
        report.notes.append(
            f"[codex] User config not found at {user_cfg}. Codex CLI only loads project .codex/config.toml when the workspace is trusted."
        )
        return

    try:
        parsed = tomllib.loads(user_cfg.read_text(encoding="utf-8-sig"))
    except Exception as exc:
        report.warnings.append(f"[codex] Failed to inspect {user_cfg}: {exc}")
        return

    projects = parsed.get("projects") or {}
    trusted = False
    if isinstance(projects, dict):
        norm_target = os.path.normcase(os.path.normpath(repo_str))
        for proj_path, proj_cfg in projects.items():
            if os.path.normcase(os.path.normpath(str(proj_path))) == norm_target:
                if isinstance(proj_cfg, dict) and proj_cfg.get("trust_level") == "trusted":
                    trusted = True
                    break

    if not trusted:
        report.notes.append(
            "[codex] This repository is not marked trusted in user Codex config; Codex CLI will ignore .codex/config.toml until trusted in the Codex prompt or user config.toml."
        )


def write_if_changed(
    path: Path, content: str, dry_run: bool, report: SyncReport
) -> None:
    if path.is_file():
        existing = path.read_text(encoding="utf-8")
        if existing == content:
            report.actions.append(f"unchanged: {path}")
            return
        state = "would update" if dry_run else "updated"
    else:
        state = "would create" if dry_run else "created"

    if not dry_run:
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8", newline="\n")
    report.actions.append(f"{state}: {path}")


def sync_agy(
    servers: dict[str, dict[str, Any]],
    repo_root: Path,
    plugin_name: str,
    dry_run: bool,
    report: SyncReport,
) -> None:
    plugin_dir = repo_root / ".agents" / "plugins" / plugin_name
    plugin_manifest = {
        "name": plugin_name,
        "version": "1.0.0",
        "description": "Project-local MCP servers synced from opencode.jsonc.",
    }
    mcp_servers = build_agy_mcp_servers(servers, repo_root, report)
    mcp_config = {"mcpServers": mcp_servers}

    manifest_text = json.dumps(plugin_manifest, indent=2, ensure_ascii=False) + "\n"
    mcp_text = json.dumps(mcp_config, indent=2, ensure_ascii=False) + "\n"

    write_if_changed(plugin_dir / "plugin.json", manifest_text, dry_run, report)
    write_if_changed(plugin_dir / "mcp_config.json", mcp_text, dry_run, report)


def sync_codex(
    servers: dict[str, dict[str, Any]],
    repo_root: Path,
    dry_run: bool,
    report: SyncReport,
) -> None:
    codex_cfg_path = repo_root / ".codex" / "config.toml"
    existing_text = codex_cfg_path.read_text(encoding="utf-8-sig") if codex_cfg_path.is_file() else None
    managed_block = build_codex_toml_block(servers, report)
    tomllib.loads(managed_block)
    new_text = merge_codex_config(existing_text, managed_block)

    write_if_changed(codex_cfg_path, new_text, dry_run, report)
    check_codex_project_trust(repo_root, report)


def parse_args(argv: list[str] | None = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Sync MCP server definitions from opencode.jsonc to agy and Codex CLI."
    )
    parser.add_argument(
        "--target",
        choices=("agy", "codex", "all"),
        default="all",
        help="Target CLI config to generate (default: all).",
    )
    parser.add_argument(
        "--include-local",
        action="store_true",
        help="Merge enabled MCP servers from .opencode/opencode.jsonc.",
    )
    parser.add_argument(
        "--dry-run",
        action="store_true",
        help="Preview changes without writing files.",
    )
    parser.add_argument(
        "--repo-root",
        default=None,
        help="Explicit repository root path (auto-detected by default).",
    )
    parser.add_argument(
        "--agy-plugin-name",
        default="paradox-chronicle-mcp",
        help="Workspace plugin directory/name under .agents/plugins/ (default: paradox-chronicle-mcp).",
    )
    return parser.parse_args(argv)


def main(argv: list[str] | None = None) -> int:
    args = parse_args(argv)
    repo_root = detect_repo_root(args.repo_root)
    report = SyncReport()

    servers = load_merged_mcp_servers(repo_root, args.include_local, report)
    if args.target in ("agy", "all"):
        sync_agy(servers, repo_root, args.agy_plugin_name, args.dry_run, report)
    if args.target in ("codex", "all"):
        sync_codex(servers, repo_root, args.dry_run, report)

    for action in report.actions:
        print(action)
    for note in report.notes:
        print(note)
    for warning in report.warnings:
        print(f"WARNING: {warning}", file=sys.stderr)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
