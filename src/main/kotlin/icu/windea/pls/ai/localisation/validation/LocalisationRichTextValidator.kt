package icu.windea.pls.ai.localisation.validation

// TODO 3.1.1+ 需要考虑更加严谨和严格的实现方式，需要考虑兼容本就不合法的输入，需要 i18n
// TODO 3.1.1+ 可以考虑提升为 guardrail 子包的其中一种组件 validator 的实现

/**
 * 轻量级本地化富文本定界符一致性校验器。
 *
 * 对比原文与模型输出中的关键富文本定界符及不可翻译标记（`§` / `§!`、`$...$`、`[...]`、`£...£`、`#!`、`@...!`），
 * 在不依赖额外 PSI 解析的前提下及时发出告警，辅助定位模型破坏格式的情况。
 */
class LocalisationRichTextValidator {
    /**
     * 校验 [resultText] 是否保留了 [sourceText] 中的关键富文本定界符结构。
     */
    fun validate(key: String, sourceText: String, resultText: String): LocalisationRichTextValidationResult {
        if (sourceText == resultText) {
            return LocalisationRichTextValidationResult(key, emptyList())
        }
        val issues = mutableListOf<String>()

        checkColorMarkers(sourceText, resultText, issues)
        checkTokenMultiset(
            label = "parameter `$...$`",
            regex = parameterRegex,
            sourceText = sourceText,
            resultText = resultText,
            issues = issues,
        )
        checkBrackets(sourceText, resultText, issues)
        checkTokenMultiset(
            label = "icon `£...£`",
            regex = iconRegex,
            sourceText = sourceText,
            resultText = resultText,
            issues = issues,
        )
        checkCount(
            label = "text format end `#!`",
            sourceCount = countSubstring(sourceText, "#!"),
            resultCount = countSubstring(resultText, "#!"),
            issues = issues,
        )
        checkTokenMultiset(
            label = "text icon `@...!`",
            regex = textIconRegex,
            sourceText = sourceText,
            resultText = resultText,
            issues = issues,
        )

        return LocalisationRichTextValidationResult(key, issues)
    }

    private fun checkColorMarkers(sourceText: String, resultText: String, issues: MutableList<String>) {
        val sourceEndCount = countSubstring(sourceText, "§!")
        val resultEndCount = countSubstring(resultText, "§!")
        val sourceStartCount = countChar(sourceText, '§') - sourceEndCount
        val resultStartCount = countChar(resultText, '§') - resultEndCount

        if (sourceStartCount != resultStartCount) {
            issues += "color start `§` count changed ($sourceStartCount -> $resultStartCount)"
        }
        if (sourceEndCount != resultEndCount) {
            issues += "color end `§!` count changed ($sourceEndCount -> $resultEndCount)"
        }
    }

    private fun checkBrackets(sourceText: String, resultText: String, issues: MutableList<String>) {
        val sourceOpen = countChar(sourceText, '[')
        val sourceClose = countChar(sourceText, ']')
        val resultOpen = countChar(resultText, '[')
        val resultClose = countChar(resultText, ']')
        if (sourceOpen != resultOpen || sourceClose != resultClose) {
            issues += "bracket `[`/`]` count changed ($sourceOpen/$sourceClose -> $resultOpen/$resultClose)"
        }
    }

    private fun checkTokenMultiset(
        label: String,
        regex: Regex,
        sourceText: String,
        resultText: String,
        issues: MutableList<String>,
    ) {
        val sourceTokens = regex.findAll(sourceText).map { it.value }.sorted().toList()
        val resultTokens = regex.findAll(resultText).map { it.value }.sorted().toList()
        if (sourceTokens != resultTokens) {
            issues += "$label mismatch (expected ${sourceTokens.size}, actual ${resultTokens.size})"
        }
    }

    @Suppress("SameParameterValue")
    private fun checkCount(label: String, sourceCount: Int, resultCount: Int, issues: MutableList<String>) {
        if (sourceCount != resultCount) {
            issues += "$label count changed ($sourceCount -> $resultCount)"
        }
    }

    private fun countChar(text: String, target: Char): Int {
        var count = 0
        for (ch in text) {
            if (ch == target) count++
        }
        return count
    }

    private fun countSubstring(text: String, token: String): Int {
        var count = 0
        var index = 0
        while (true) {
            val found = text.indexOf(token, index)
            if (found < 0) break
            count++
            index = found + token.length
        }
        return count
    }

    companion object {
        private val parameterRegex = Regex("""(?<!\\)\$([^$\r\n]+?)\$""")
        private val iconRegex = Regex("""£([^£\r\n]+?)£""")
        private val textIconRegex = Regex("""(?<![$\w])@([A-Za-z0-9_.\-]+)!""")

        @JvmField
        val DEFAULT: LocalisationRichTextValidator = LocalisationRichTextValidator()
    }
}

/**
 * 本地化富文本定界符一致性的轻量校验结果。
 *
 * @property key 对应的本地化键名。
 * @property issues 检测到的定界符或占位符差异说明列表；为空表示校验通过。
 */
data class LocalisationRichTextValidationResult(
    val key: String,
    val issues: List<String>,
) {
    val hasIssues: Boolean get() = issues.isNotEmpty()
}
