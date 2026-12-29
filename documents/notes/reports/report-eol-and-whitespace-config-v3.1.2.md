# 报告：行尾、尾随空格与仓库配置现状（v3.1.2）

> - 版本：`v3.1.2`
> - 日期：`2026-12-29`
> - 状态：调研快照
> - 目标定位：核查仓库行尾（EOL）、尾随空格与 `.editorconfig` / `.gitattributes` / Git 配置的一致性现状
> - 调研范围：受管文件（`git ls-files`）的索引与工作区行尾、Markdown/YAML/Python/Kotlin/资源文件分布及配置规则

## 结论摘要

- **混存发生在工作区而非索引**：除 `gradlew.bat`（`i/crlf`）外，受管文本文件在 Git 索引中均为 `i/lf`。
- **`.gitattributes` 原有规则存在拼写与路径缺陷**：原 `.opencode eof=lf` 与 `src/*/resources/** text eof=lf` 使用了无效属性 `eof=lf`，且 `.opencode` 未匹配目录内容，导致 `src/main/resources/` 与 `src/test/resources/` 下 `811` 个受管文本文件在工作区仍检出为 `CRLF`。
- **修复范围严格收敛**：`.gitattributes` 已修正为 `.opencode/** text eol=lf` 与 `src/*/resources/** text eol=lf`（提交 `868e006b5c`），未扩展至 `*.md` 或 `*.kt`，亦未对工作区执行批量行尾转换或尾随空格清理。
- **尾随空格集中于 Markdown**：`.editorconfig` 中 `[*.md]` 豁免了 `trim_trailing_whitespace` 与 `insert_final_newline`，`*.kt` 与 `*.py` 受管文件均无尾随空格。

## 配置层现状

### `.editorconfig`

- `[*]`：`end_of_line = lf`、`charset = utf-8`、`trim_trailing_whitespace = true`、`insert_final_newline = true`。
- `[*.md]`：`trim_trailing_whitespace = false`、`insert_final_newline = false`。
- `[*.template]`：`insert_final_newline = false`。
- `[*.kts]`：`ij_any_line_comment_add_space = true`、`ij_any_line_comment_add_space_on_reformat = true`。

### `.gitattributes`

- 修复前仅包含 `.opencode eof=lf` 与 `src/*/resources/** text eof=lf`。`eof=lf` 并非有效的 Git 属性，执行 `git check-attr` 时仅体现 `text: set` 而无 `eol: lf`，且 `.opencode` 不能匹配子目录文件。
- 修复后（提交 `868e006b5c`）已改为 `.opencode/** text eol=lf` 与 `src/*/resources/** text eol=lf`，`git check-attr` 已确认 `.opencode/**` 与 `src/{main,test}/resources/**` 均生效 `text: set` 与 `eol: lf`。

### Git 配置

- 系统级配置 `core.autocrlf = true`（来自 Git 安装目录 `etc/gitconfig`），索引侧保留 `LF`，在 Windows 工作区未命中 `eol=lf` 的文本文件默认检出为 `CRLF`。

## 工作区分布统计

以下数据仅统计 `git ls-files` 受管文件（`尾随空格` 列格式为 `文件数（行数）`）：

| 范围 | 文件类型 | 总计 | `CRLF` | `LF` | 尾随空格 |
| :--- | :--- | ---: | ---: | ---: | :--- |
| 根目录 | `*.md` | 8 | 7 | 1 | 1（1） |
| `documents/` | `*.md` | 300 | 296 | 4 | 17（61） |
| `docs/` | `*.md` | 26 | 26 | 0 | 8（53） |
| `.agents/` | `*.md` | 11 | 8 | 3 | 0 |
| `.github/` | `*.yml` | 12 | 11 | 1 | 1（5） |
| `scripts/` | `*.py` | 15 | 13 | 2 | 0 |
| `src/main/kotlin/` | `*.kt` | 2370 | 2368 | 2 | 0 |
| `src/test/kotlin/` | `*.kt` | 825 | 787 | 38 | 0 |
| `src/{main,test}/resources/` | 文本文件 | 811 | 811 | 0 | 1（1） |

`src/{main,test}/resources/` 中 `811` 个 `CRLF` 文本文件分布为 `src/main/resources/` `798` 个与 `src/test/resources/` `13` 个；另有 `6` 个 `-text` 二进制文件与 `17` 个 `i/none` 文件不计入上表文本行数统计。

## 关键分布明细

### `LF` 文件分布（非 Kotlin）

- 根目录 `*.md`：`AGENTS.md`。
- `documents/` `*.md`（4 份）：`documents/changelogs/CHANGELOG_2.x.x.md`、`documents/notes/adr/workflow-and-maintenance-tools-v3.1.2.md`、`documents/notes/guidelines/ordering.md`、`documents/notes/proposals/text-validator-refactor.md`。
- `.agents/` `*.md`（3 份）：`.agents/skills/grammar-kit-codegen/references/tasks.md`、`.agents/skills/mcp-sync/references/sync-details.md`、`.agents/skills/release/references/workflows.md`。
- `.github/` `*.yml`（1 份）：`.github/FUNDING.yml`。
- `scripts/` `*.py`（2 份）：`scripts/check/check_empty_dirs.py`、`scripts/run_checks.py`。

### 尾随空格分布要点

- 根目录 `*.md`：`README_zh.md`（1 行）。
- `.github/` `*.yml`：`.github/workflows/auto-assign.yml`（5 行）。
- `documents/notes/`（13 份、30 行；其余 4 份、31 行位于 `documents/reports/statistics/*/game_file_hotspots.md`）：
  - `analysis/performance-profiling.md`（11 行）与 `roadmap/v3.0.2.md`（4 行）。
  - `guidelines/benchmarking.md`（2 行）、`guidelines/testing.md`（2 行）、`ideas.md`（2 行）、`solutions/inlay-hint-psi-single-reference-colors.md`（2 行）。
  - `adr/add-benchmarks.md`（1 行）、`adr/command-line-and-image-processing-optimization.md`（1 行）、`cheatsheet.md`（1 行）、`evaluations/eval-base-rules-memory-design-v2.1.7.md`（1 行）、`issues.md`（1 行）、`solutions/gradle-proxy-setup.md`（1 行）、`solutions/multi-psi-reference-highlighting.md`（1 行）。

## 成因总结

- **三层配置互不对齐**：`.editorconfig` 全局要求 `LF` 并清理尾随空格，但 Git 系统级 `core.autocrlf = true` 将未受 `eol=lf` 约束的文件检出为 `CRLF`，且原 `.gitattributes` 的 `eof=lf` 拼写错误导致目标规则未生效。
- **新建 `LF` 与检出 `CRLF` 混存**：由遵循 `.editorconfig` 或直接按 `LF` 写入的工具新增的文件在工作区保持 `LF`，而历史检出文件多为 `CRLF`，形成同一目录内行尾并存。
- **`[*.md]` 豁免导致尾随空格集中**：由于 `.editorconfig` 对 `*.md` 关闭了 `trim_trailing_whitespace` 与 `insert_final_newline`，现存尾随空格几乎全部集中在 Markdown 文档中（含手工笔记与自动生成统计报告）。

## 修订记录

- `2026-12-29`：记录仓库行尾、尾随空格及配置层核查结果。
