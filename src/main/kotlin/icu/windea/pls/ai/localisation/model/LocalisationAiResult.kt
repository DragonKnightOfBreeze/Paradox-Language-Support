package icu.windea.pls.ai.localisation.model

import icu.windea.pls.ai.model.AiResult

/**
 * 本地化条目 AI 处理结果。
 *
 * @property key 本地化键名。
 * @property text 处理后的本地化文本（不含外层双引号）。
 */
data class LocalisationAiResult(
    val key: String,
    val text: String,
) : AiResult {
    companion object {
        @JvmField val EMPTY = LocalisationAiResult("", "")

        private val LIST_PREFIX_REGEX = Regex("""^(?:[-*+]|\d+[.)])\s+""")

        /**
         * 从单行模型输出中容错解析 [LocalisationAiResult]。
         *
         * 支持：
         * - 忽略空行、Markdown 代码围栏行（```` ``` ````）、`#` 注释行与非条目解释性前缀行；
         * - 剥离行首可选列表编号/项目符号（如 `1. `、`- `）与包裹整行的单反引号；
         * - 兼容缺失左引号、缺失右引号、全无引号或重复外层双引号，避免 `StringIndexOutOfBoundsException`；
         * - 保留文本内部合法冒号、转义引号（`\"`）与内部双引号。
         */
        @JvmStatic
        fun fromLine(line: String): LocalisationAiResult {
            var candidate = line.trim()
            if (candidate.isEmpty()) return EMPTY
            if (candidate.startsWith("```") || candidate.startsWith("#")) return EMPTY

            // 剥离模型偶发添加的列表前缀（如 `- key: "..."` 或 `1. key: "..."`）
            candidate = LIST_PREFIX_REGEX.replaceFirst(candidate, "").trimStart()
            // 剥离整行被单个反引号包裹的情况（如 `` `key: "text"` ``）
            if (candidate.length >= 2 && candidate.startsWith('`') && candidate.endsWith('`') && candidate.indexOf('`', 1) == candidate.lastIndex) {
                candidate = candidate.substring(1, candidate.length - 1).trim()
            }
            if (candidate.isEmpty()) return EMPTY

            val colonIndex = candidate.indexOf(':')
            if (colonIndex <= 0) return EMPTY

            val key = candidate.substring(0, colonIndex).trim()
            if (!isValidKey(key)) return EMPTY

            val afterColon = candidate.substring(colonIndex + 1).trimStart()
            if (afterColon.isEmpty()) return EMPTY

            val valuePart = stripOptionalPropertyNumber(afterColon)
            if (valuePart.isEmpty()) return EMPTY
            if (!valuePart.startsWith('"') && valuePart.endsWith(':')) return EMPTY

            val text = extractValueText(stripTrailingComment(valuePart))
            return LocalisationAiResult(key, text)
        }

        private fun isValidKey(key: String): Boolean {
            if (key.isEmpty()) return false
            return key.all { ch ->
                ch in 'A'..'Z' ||
                    ch in 'a'..'z' ||
                    ch in '0'..'9' ||
                    ch == '_' ||
                    ch == '.' ||
                    ch == '-' ||
                    ch == '\''
            }
        }

        private fun stripOptionalPropertyNumber(rest: String): String {
            var digitEnd = 0
            while (digitEnd < rest.length && rest[digitEnd] in '0'..'9') {
                digitEnd++
            }
            if (digitEnd > 0 && digitEnd < rest.length && rest[digitEnd].isWhitespace()) {
                return rest.substring(digitEnd).trimStart()
            }
            return rest
        }

        private fun extractValueText(valuePart: String): String {
            if (valuePart.startsWith('"')) {
                if (valuePart.length == 1) return ""
                var inner = valuePart.substring(1)
                if (inner.isNotEmpty() && inner.endsWith('"') && isUnescapedQuoteAt(inner, inner.lastIndex)) {
                    inner = inner.dropLast(1)
                }
                // 兼容重复外层引号（如 `key: ""Hello""`），但不误伤 `\"Hello\"`
                while (inner.length >= 2 && inner.startsWith('"') && isUnescapedQuoteAt(inner, inner.lastIndex)) {
                    inner = inner.substring(1, inner.length - 1)
                }
                return inner
            }

            // 兼容缺失左引号但保留右引号的情况（如 `key: Hello"`），仅在尾部引号之前无其他引号时剥离
            if (valuePart.endsWith('"') && isUnescapedQuoteAt(valuePart, valuePart.lastIndex)) {
                val earlierQuote = valuePart.indexOf('"')
                if (earlierQuote == valuePart.lastIndex) {
                    return valuePart.dropLast(1)
                }
            }
            return valuePart
        }

        private fun stripTrailingComment(valuePart: String): String {
            if (!valuePart.startsWith('"')) return valuePart
            var i = 1
            while (i < valuePart.length) {
                if (valuePart[i] == '"' && isUnescapedQuoteAt(valuePart, i)) {
                    val rest = valuePart.substring(i + 1)
                    if (rest.isEmpty()) return valuePart
                    val trimmedRest = rest.trimStart()
                    if (trimmedRest.startsWith('#') && rest.length > trimmedRest.length) {
                        return valuePart.substring(0, i + 1)
                    }
                }
                i++
            }
            return valuePart
        }

        private fun isUnescapedQuoteAt(text: String, index: Int): Boolean {
            if (index < 0 || index >= text.length || text[index] != '"') return false
            var backslashes = 0
            var i = index - 1
            while (i >= 0 && text[i] == '\\') {
                backslashes++
                i--
            }
            return backslashes % 2 == 0
        }
    }
}
