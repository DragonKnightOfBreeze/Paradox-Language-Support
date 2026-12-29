@file:Suppress("unused")

package icu.windea.pls.gradle.markdown

/**
 * CHANGELOG 解析的构建期工具。
 */
object ChangelogSupport {
    /**
     * 从 [fullChangelog] 中提取并处理 [targetVersion] 对应的 h2 段落。
     *
     * @param keepTaskList 为 `true` 时保留 `- [x]` 与 `- [ ]` 任务列表格式（适用于 GitHub Release Notes）；
     * 为 `false` 时剔除未完成项并将 `- [x] ` 转为普通列表项 `- `（适用于插件详情页 HTML）。
     */
    fun extractSectionForVersion(
        fullChangelog: String,
        targetVersion: String,
        keepTaskList: Boolean = false,
    ): String {
        val targetContent = findSectionContent(fullChangelog, targetVersion)
        return processSection(targetContent, keepTaskList)
    }

    /**
     * 从英文更新日志 [englishChangelog] 与中文更新日志 [chineseChangelog] 中提取 [targetVersion] 对应的段落，
     * 并按“英文在前、中文在后”的顺序拼接，各段前分别附加加粗引导行 `**Update notes:**` 与 `**更新说明：**`。
     *
     * @param keepTaskList 为 `true` 时保留 `- [x]` 与 `- [ ]` 任务列表格式（适用于 GitHub Release Notes）；
     * 为 `false` 时剔除未完成项并将 `- [x] ` 转为普通列表项 `- `（适用于插件详情页 HTML）。
     */
    fun extractBilingualSectionForVersion(
        englishChangelog: String,
        chineseChangelog: String,
        targetVersion: String,
        keepTaskList: Boolean = false,
    ): String {
        val englishSection = extractSectionForVersion(englishChangelog, targetVersion, keepTaskList)
        val chineseSection = extractSectionForVersion(chineseChangelog, targetVersion, keepTaskList)
        return formatBilingualSections(englishSection, chineseSection)
    }

    /**
     * 构建用于 GitHub Release 的双语 Markdown 正文。
     *
     * 遵循项目惯例，依次包含 `## Release Notes`（保留任务列表格式，英文在前、中文在后）、`## Roadmap` 链接，以及可选的附加说明。
     * 当 [hasVersionRoadmap] 为 `true` 时优先链接对应版本的 `documents/notes/roadmap/v<version>.md`（并附总览 `roadmap.md` 链接），否则回退为总览 `roadmap.md` 链接。
     */
    fun buildGitHubReleaseNotes(
        englishChangelog: String,
        chineseChangelog: String,
        targetVersion: String,
        repositoryUrl: String,
        roadmapRef: String,
        extraNotes: String? = null,
        hasVersionRoadmap: Boolean = false,
    ): String {
        val releaseNotes = extractBilingualSectionForVersion(
            englishChangelog = englishChangelog,
            chineseChangelog = chineseChangelog,
            targetVersion = targetVersion,
            keepTaskList = true,
        )
        val normalizedRepoUrl = repositoryUrl.trimEnd('/')
        val roadmapVersion = targetVersion.removePrefix("v").substringBefore('-')
        return buildString {
            appendLine("## Release Notes")
            if (releaseNotes.isNotBlank()) {
                appendLine()
                appendLine(releaseNotes)
            }
            appendLine()
            appendLine("## Roadmap")
            appendLine()
            if (hasVersionRoadmap) {
                append("See [roadmap/v$roadmapVersion.md]($normalizedRepoUrl/blob/$roadmapRef/documents/notes/roadmap/v$roadmapVersion.md) (and [roadmap.md]($normalizedRepoUrl/blob/$roadmapRef/documents/notes/roadmap.md) for the overall roadmap).")
            } else {
                append("See [roadmap.md]($normalizedRepoUrl/blob/$roadmapRef/documents/notes/roadmap.md)")
            }
            val extra = extraNotes?.trim()
            if (!extra.isNullOrEmpty()) {
                appendLine()
                appendLine()
                append(extra)
            }
        }
    }

    private fun formatBilingualSections(englishSection: String, chineseSection: String): String {
        val blocks = buildList {
            if (englishSection.isNotBlank()) {
                add("**Update notes:**\n\n$englishSection")
            }
            if (chineseSection.isNotBlank()) {
                add("**更新说明：**\n\n$chineseSection")
            }
        }
        return blocks.joinToString("\n\n")
    }

    private fun findSectionContent(fullChangelog: String, targetVersion: String): String {
        // 匹配 h2 标题：`## <heading>`
        val headingRegex = """^##\s+(.+)$""".toRegex()
        // 匹配标题中的版本：`3.0.0`、`3.0.0-dev`、`3.0.0-dev-262`、`3.0.0 - 2026-01-01` 等
        val versionRegex = """^(\d+(?:\.\d+)+(?:-[A-Za-z0-9.-]+)?)(?:\s+-\s+.*)?$""".toRegex()

        data class Section(val heading: String, val content: String)

        val sections = mutableListOf<Section>()
        var currentHeading = ""
        var currentContent = StringBuilder()

        for (line in fullChangelog.lines()) {
            val match = headingRegex.matchEntire(line)
            if (match != null) {
                if (currentHeading.isNotEmpty()) {
                    sections.add(Section(currentHeading, currentContent.toString().trim()))
                }
                currentHeading = match.groupValues[1].trim()
                currentContent = StringBuilder()
            } else {
                if (currentContent.isNotEmpty()) currentContent.appendLine()
                currentContent.append(line)
            }
        }
        if (currentHeading.isNotEmpty()) {
            sections.add(Section(currentHeading, currentContent.toString().trim()))
        }

        // 1. 宽松匹配标题中的版本
        val expectVersion = targetVersion.substringBefore('-')
        for (section in sections) {
            val vMatch = versionRegex.matchEntire(section.heading)
            if (vMatch != null) {
                val actualVersion = vMatch.groupValues[1].substringBefore('-').trim()
                if (expectVersion == actualVersion) {
                    return section.content
                }
            }
        }

        // 2. 回退到非空的 Unreleased 段落
        val unreleased = sections.find { it.heading == "Unreleased" || it.heading == "未发布" }?.content
        if (!unreleased.isNullOrBlank()) {
            return unreleased
        }

        // 3. 最后回退到第一个版本段落
        return sections.firstOrNull { versionRegex.matches(it.heading) }?.content ?: ""
    }

    private fun processSection(content: String, keepTaskList: Boolean): String {
        val lines = content.lines()
        val processed = lines.mapNotNull { line ->
            val trimmed = line.trimStart()
            when {
                !keepTaskList && trimmed.startsWith("- [ ] ") -> null
                !keepTaskList && trimmed.startsWith("- [x] ", ignoreCase = true) -> line.replaceFirst(Regex("- \\[[xX]] "), "- ")
                else -> line
            }
        }
        return processed.joinToString("\n").trim()
    }
}
