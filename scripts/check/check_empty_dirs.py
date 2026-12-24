# Copyright (c) 2026 DragonKnightOfBreeze Windea <dk_breeze@qq.com>

"""check_empty_dirs.py — Detect unexpected empty directories in source and doc trees.

Scans configured repository directories (default: ``src``, ``buildSrc``, ``documents``,
``docs``, ``scripts``, ``.agents``, ``.github``) and reports directories that contain
no files or subdirectories, skipping directories excluded by ``.gitignore`` or known
build/tool exclusions.

Usage:
  python scripts/check/check_empty_dirs.py
  python scripts/check/check_empty_dirs.py --dir documents --dir scripts
"""

from __future__ import annotations

import argparse
import os
import subprocess
from pathlib import Path

DEFAULT_SCAN_DIRS: list[str] = [
    "src",
    "buildSrc",
    "documents",
    "docs",
    "scripts",
    ".agents",
    ".github",
]

EXCLUDED_DIR_NAMES: set[str] = {
    ".git",
    "build",
    ".gradle",
    ".venv",
    "__pycache__",
    "node_modules",
    ".intellijPlatform",
    ".kotlin",
}


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Detect unexpected empty directories.")
    parser.add_argument(
        "--dir",
        dest="scan_dirs",
        action="append",
        metavar="DIR",
        help="Directory to scan recursively (repeatable). Defaults to source and doc trees.",
    )
    return parser.parse_args()


def is_git_ignored(repo_root: Path, rel_path: str) -> bool:
    result = subprocess.run(
        ["git", "check-ignore", "-q", "--no-index", rel_path],
        cwd=repo_root,
        check=False,
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
    )
    return result.returncode == 0


def find_empty_dirs(repo_root: Path, scan_dirs: list[str]) -> list[str]:
    empty_dirs: list[str] = []
    for dir_name in scan_dirs:
        base_dir = repo_root / dir_name
        if not base_dir.is_dir():
            continue
        for root, dirnames, filenames in os.walk(base_dir):
            dirnames[:] = sorted(d for d in dirnames if d not in EXCLUDED_DIR_NAMES)
            if dirnames or filenames:
                continue
            rel = Path(root).relative_to(repo_root).as_posix()
            if is_git_ignored(repo_root, rel):
                continue
            empty_dirs.append(rel)
    return sorted(empty_dirs)


def main() -> int:
    args = parse_args()
    repo_root = Path(__file__).resolve().parents[2]
    scan_dirs = args.scan_dirs or DEFAULT_SCAN_DIRS

    empty_dirs = find_empty_dirs(repo_root, scan_dirs)
    if not empty_dirs:
        print(f"No unexpected empty directories found across {len(scan_dirs)} root(s).")
        return 0

    print(f"Found {len(empty_dirs)} unexpected empty directorie(s):")
    for rel in empty_dirs:
        print(f"  - {rel}")
    return 1


if __name__ == "__main__":
    raise SystemExit(main())
