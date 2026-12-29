package icu.windea.pls.gradle.markdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [ChangelogSupport] 的单元测试。
 */
class ChangelogSupportTest {
    private val englishChangelog = """
        # Changelog

        ## Unreleased

        - [ ] Upcoming English improvement

        ## 3.1.2

        ## 3.1.1 - 2026-12-18

        - [x] Fix `hidden` subtype handling
        - [x] Keep HIDDEN keyword in description
        - [ ] Unfinished English item
    """.trimIndent()

    private val chineseChangelog = """
        # 更新日志

        ## Unreleased

        - [ ] 待完成的中文优化

        ## 3.1.2

        ## 3.1.1 - 2026-12-18

        - [x] 修复 `hidden` 子类型处理
        - [x] 在描述中保留 HIDDEN 关键字
        - [ ] 未完成的中文条目
    """.trimIndent()

    @Test
    fun extractBilingualSectionForVersion_changeNotesMode() {
        val result = ChangelogSupport.extractBilingualSectionForVersion(
            englishChangelog = englishChangelog,
            chineseChangelog = chineseChangelog,
            targetVersion = "3.1.1",
            keepTaskList = false,
        )

        val expected = """
            **Update notes:**

            - Fix `hidden` subtype handling
            - Keep HIDDEN keyword in description

            **更新说明：**

            - 修复 `hidden` 子类型处理
            - 在描述中保留 HIDDEN 关键字
        """.trimIndent()

        assertEquals(expected, result)
        assertFalse(result.contains("###"))

        val html = MarkdownSupport.toHtml(result)
        assertTrue(html.contains("<p><strong>Update notes:</strong></p>"))
        assertTrue(html.contains("<p><strong>更新说明：</strong></p>"))
        assertTrue(html.contains("<li>Fix <code>hidden</code> subtype handling</li>"))
    }

    @Test
    fun extractBilingualSectionForVersion_releaseNotesModePreservesTaskLists() {
        val result = ChangelogSupport.extractBilingualSectionForVersion(
            englishChangelog = englishChangelog,
            chineseChangelog = chineseChangelog,
            targetVersion = "3.1.1-dev",
            keepTaskList = true,
        )

        val expected = """
            **Update notes:**

            - [x] Fix `hidden` subtype handling
            - [x] Keep HIDDEN keyword in description
            - [ ] Unfinished English item

            **更新说明：**

            - [x] 修复 `hidden` 子类型处理
            - [x] 在描述中保留 HIDDEN 关键字
            - [ ] 未完成的中文条目
        """.trimIndent()

        assertEquals(expected, result)
    }

    @Test
    fun extractBilingualSectionForVersion_emptyMatchedVersionReturnsBlank() {
        val result = ChangelogSupport.extractBilingualSectionForVersion(
            englishChangelog = englishChangelog,
            chineseChangelog = chineseChangelog,
            targetVersion = "3.1.2-dev",
            keepTaskList = true,
        )

        assertEquals("", result)
    }

    @Test
    fun extractBilingualSectionForVersion_missingVersionFallsBackToUnreleased() {
        val result = ChangelogSupport.extractBilingualSectionForVersion(
            englishChangelog = englishChangelog,
            chineseChangelog = chineseChangelog,
            targetVersion = "3.1.9-dev",
            keepTaskList = true,
        )

        val expected = """
            **Update notes:**

            - [ ] Upcoming English improvement

            **更新说明：**

            - [ ] 待完成的中文优化
        """.trimIndent()

        assertEquals(expected, result)
    }

    @Test
    fun extractBilingualSectionForVersion_onlyOneNonBlankLanguage() {
        val result = ChangelogSupport.extractBilingualSectionForVersion(
            englishChangelog = englishChangelog,
            chineseChangelog = "# 更新日志\n\n## 3.1.1\n\n- [ ] 仅未完成项",
            targetVersion = "3.1.1",
            keepTaskList = false,
        )

        val expected = """
            **Update notes:**

            - Fix `hidden` subtype handling
            - Keep HIDDEN keyword in description
        """.trimIndent()

        assertEquals(expected, result)
    }

    @Test
    fun buildGitHubReleaseNotes_formatsBilingualBodyAndVersionedRoadmap() {
        val notes = ChangelogSupport.buildGitHubReleaseNotes(
            englishChangelog = englishChangelog,
            chineseChangelog = chineseChangelog,
            targetVersion = "3.1.1-dev",
            repositoryUrl = "https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/",
            roadmapRef = "dev/3.1.1-dev",
            extraNotes = "Extra section",
            hasVersionRoadmap = true,
        )

        val expected = """
            ## Release Notes

            **Update notes:**

            - [x] Fix `hidden` subtype handling
            - [x] Keep HIDDEN keyword in description
            - [ ] Unfinished English item

            **更新说明：**

            - [x] 修复 `hidden` 子类型处理
            - [x] 在描述中保留 HIDDEN 关键字
            - [ ] 未完成的中文条目

            ## Roadmap

            See [roadmap/v3.1.1.md](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/blob/dev/3.1.1-dev/documents/notes/roadmap/v3.1.1.md) (and [roadmap.md](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/blob/dev/3.1.1-dev/documents/notes/roadmap.md) for the overall roadmap).

            Extra section
        """.trimIndent()

        assertEquals(expected, notes)
    }

    @Test
    fun buildGitHubReleaseNotes_fallsBackToOverallRoadmapWhenVersionFileMissing() {
        val notes = ChangelogSupport.buildGitHubReleaseNotes(
            englishChangelog = englishChangelog,
            chineseChangelog = chineseChangelog,
            targetVersion = "3.1.1",
            repositoryUrl = "https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/",
            roadmapRef = "v3.1.1",
            extraNotes = "Extra section",
            hasVersionRoadmap = false,
        )

        val expected = """
            ## Release Notes

            **Update notes:**

            - [x] Fix `hidden` subtype handling
            - [x] Keep HIDDEN keyword in description
            - [ ] Unfinished English item

            **更新说明：**

            - [x] 修复 `hidden` 子类型处理
            - [x] 在描述中保留 HIDDEN 关键字
            - [ ] 未完成的中文条目

            ## Roadmap

            See [roadmap.md](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/blob/v3.1.1/documents/notes/roadmap.md)

            Extra section
        """.trimIndent()

        assertEquals(expected, notes)
    }
}
