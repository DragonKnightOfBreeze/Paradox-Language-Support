# Copyright (c) 2026 DragonKnightOfBreeze Windea <dk_breeze@qq.com>

"""check_writing_guidelines.py — Check deterministic writing guideline rules.

Scans Markdown files under ``documents/notes/`` and ``AGENTS.md`` (skipping fenced
code blocks) and enforces only strict, deterministic rules:

1. Consistent ending punctuation across items in the same contiguous Markdown list
   (do not mix items ending with/without terminal punctuation, or mix semicolons
   with periods; semicolons inside a list item are allowed).
2. Disallowed phrases: ``Single Source of Truth`` (case-insensitive) and ``唯一事实来源``.
3. Leftover ``TODO [review]`` review markers.

Usage:
  python scripts/check/check_writing_guidelines.py
  python scripts/check/check_writing_guidelines.py --dir documents/notes --file AGENTS.md
"""

from __future__ import annotations

import argparse
import re
from dataclasses import dataclass
from pathlib import Path

DEFAULT_SCAN_DIRS: list[str] = ["documents/notes"]
DEFAULT_SCAN_FILES: list[str] = ["AGENTS.md"]

FENCE_PATTERN = re.compile(r"^\s*(```|~~~)")
LIST_ITEM_PATTERN = re.compile(r"^(\s*)([-*+]|\d+\.)\s+(.*)$")
# Skip trailing closing brackets/quotes/emphasis when inspecting ending punctuation.
TRAILING_WRAPPERS_PATTERN = re.compile(r"[`*_~\"'”’）)\]]+$")
# Disallowed phrases.
DISALLOWED_PHRASES: list[re.Pattern[str]] = [
    re.compile(r"single\s+source\s+of\s+truth", re.IGNORECASE),
    re.compile(r"唯一事实来源"),
]
REVIEW_TODO_PATTERN = re.compile(r"TODO\s*\[review\]")


@dataclass
class Issue:
    path: str
    line: int
    rule: str
    message: str


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Check deterministic writing guideline rules.")
    parser.add_argument(
        "--dir",
        dest="scan_dirs",
        action="append",
        metavar="DIR",
        help="Directory to scan recursively (repeatable). Defaults to documents/notes.",
    )
    parser.add_argument(
        "--file",
        dest="scan_files",
        action="append",
        metavar="FILE",
        help="File to scan (repeatable). Defaults to AGENTS.md.",
    )
    return parser.parse_args()


def collect_files(repo_root: Path, scan_dirs: list[str], scan_files: list[str]) -> list[Path]:
    files: list[Path] = []
    for name in scan_files:
        path = repo_root / name
        if path.is_file():
            files.append(path)
    for dir_name in scan_dirs:
        directory = repo_root / dir_name
        if not directory.is_dir():
            continue
        for path in sorted(directory.rglob("*.md")):
            parents = path.relative_to(directory).parts[:-1]
            if any(part.startswith(".") for part in parents):
                continue
            files.append(path)
    return files


def classify_ending(text: str) -> str:
    stripped = text.strip()
    if not stripped:
        return "none"
    # Skip items ending in a colon (introductory items for nested lists/code blocks).
    if stripped.endswith((":", "：")):
        return "colon"
    # Unwrap trailing Markdown link URLs so `[text](url).` still sees `.`, while `[text](url)` sees `none`.
    cleaned = stripped
    if cleaned.endswith(")") and "](" in cleaned:
        last_char_before_check = cleaned[-1]
        if last_char_before_check == ")":
            return "none"
    cleaned = TRAILING_WRAPPERS_PATTERN.sub("", cleaned)
    if not cleaned:
        return "none"
    last = cleaned[-1]
    if last in (".", "。"):
        return "period"
    if last in (";", "；"):
        return "semicolon"
    if last in (":", "："):
        return "colon"
    return "none"


def flush_list(
    rel_path: str,
    items: list[tuple[int, str]],
    issues: list[Issue],
) -> None:
    effective = [(line_no, kind) for line_no, kind in items if kind != "colon"]
    if len(effective) < 2:
        return
    kinds = {kind for _, kind in effective}
    if len(kinds) <= 1:
        return
    first_line = effective[0][0]
    summary = ", ".join(f"L{ln}:{k}" for ln, k in effective)
    issues.append(
        Issue(
            path=rel_path,
            line=first_line,
            rule="list-ending-punctuation",
            message=f"Inconsistent list ending punctuation ({summary})",
        )
    )


def check_file(path: Path, repo_root: Path) -> list[Issue]:
    rel_path = path.relative_to(repo_root).as_posix()
    lines = path.read_text(encoding="utf-8").splitlines()
    issues: list[Issue] = []

    in_fence = False
    fence_marker = ""
    # Stack of active lists keyed by indentation width: indent -> [(line_no, kind)]
    list_stacks: dict[int, list[tuple[int, str]]] = {}

    def flush_from_indent(min_indent: int) -> None:
        for indent in sorted(list(list_stacks.keys()), reverse=True):
            if indent >= min_indent:
                flush_list(rel_path, list_stacks.pop(indent), issues)

    for idx, line in enumerate(lines, start=1):
        fence_match = FENCE_PATTERN.match(line)
        if fence_match:
            marker = fence_match.group(1)
            if not in_fence:
                in_fence = True
                fence_marker = marker
            elif marker == fence_marker:
                in_fence = False
                fence_marker = ""
            continue

        if in_fence:
            continue

        for pattern in DISALLOWED_PHRASES:
            if pattern.search(line):
                issues.append(
                    Issue(
                        path=rel_path,
                        line=idx,
                        rule="disallowed-phrase",
                        message=f"Found disallowed phrase matching /{pattern.pattern}/",
                    )
                )

        if REVIEW_TODO_PATTERN.search(line):
            issues.append(
                Issue(
                    path=rel_path,
                    line=idx,
                    rule="review-todo",
                    message="Found leftover `TODO [review]` marker",
                )
            )

        stripped = line.strip()
        if not stripped:
            continue

        # Headings, blockquotes, horizontal rules, and tables terminate active lists.
        if stripped.startswith(("#", ">", "|", "---", "***")):
            flush_from_indent(0)
            continue

        item_match = LIST_ITEM_PATTERN.match(line)
        if item_match:
            indent = len(item_match.group(1).expandtabs(4))
            content = item_match.group(3)
            # Strip task list checkbox marker when present.
            content = re.sub(r"^\[[ xX]\]\s+", "", content)
            # Close deeper lists when returning to an outer indent.
            flush_from_indent(indent + 1)
            kind = classify_ending(content)
            list_stacks.setdefault(indent, []).append((idx, kind))
        else:
            leading = len(line) - len(line.lstrip())
            if leading == 0:
                flush_from_indent(0)

    flush_from_indent(0)
    return issues


def main() -> int:
    args = parse_args()
    repo_root = Path(__file__).resolve().parents[2]
    scan_dirs = args.scan_dirs or DEFAULT_SCAN_DIRS
    scan_files = args.scan_files or DEFAULT_SCAN_FILES

    files = collect_files(repo_root, scan_dirs, scan_files)
    all_issues: list[Issue] = []
    for path in files:
        all_issues.extend(check_file(path, repo_root))

    print(f"Checked {len(files)} Markdown file(s) for writing guideline rules.")
    if not all_issues:
        print("All writing guideline checks passed! 0 issue(s) found.")
        return 0

    print(f"Found {len(all_issues)} issue(s):")
    for issue in all_issues:
        print(f"  {issue.path}:{issue.line} [{issue.rule}] {issue.message}")
    return 1


if __name__ == "__main__":
    raise SystemExit(main())
