# Copyright (c) 2026 DragonKnightOfBreeze Windea <dk_breeze@qq.com>

"""run_checks.py — Facade runner: execute repository consistency and hygiene checks.

Runs all configured check scripts sequentially and exits with a non-zero status
code if any check fails.

Usage:
  python scripts/run_checks.py
"""

from __future__ import annotations

import subprocess
import sys
from pathlib import Path

CHECKS: list[tuple[str, list[str]]] = [
    ("validate_markdown_links", ["scripts/check/validate_markdown_links.py"]),
    ("check_empty_dirs", ["scripts/check/check_empty_dirs.py"]),
    ("check_writing_guidelines", ["scripts/check/check_writing_guidelines.py"]),
    ("cleanup_changelog_en", ["scripts/util/cleanup_changelog.py", "--check", "--file", "CHANGELOG.md"]),
    ("cleanup_changelog_zh", ["scripts/util/cleanup_changelog.py", "--check", "--file", "CHANGELOG_zh.md"]),
    ("generate_inspection_short_names", ["scripts/util/generate_inspection_short_names.py", "--check"]),
]


def main() -> int:
    repo_root = Path(__file__).resolve().parents[1]
    results: list[tuple[str, bool]] = []

    for name, args in CHECKS:
        print(f"==> [{name}]", flush=True)
        cmd = [sys.executable, *args]
        result = subprocess.run(cmd, cwd=repo_root, check=False)
        ok = result.returncode == 0
        results.append((name, ok))
        if not ok:
            print(f"    FAILED (exit code {result.returncode})", flush=True)
        print(flush=True)

    n_ok = sum(1 for _, ok in results if ok)
    n_fail = len(results) - n_ok
    print(f"Done: {n_ok}/{len(results)} check(s) passed.")
    if n_fail:
        print("Failed:")
        for name, ok in results:
            if not ok:
                print(f"  - {name}")
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
