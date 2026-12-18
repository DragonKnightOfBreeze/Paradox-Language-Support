package icu.windea.pls.lang.findUsages

import com.intellij.lang.cacheBuilder.WordOccurrence
import org.junit.Assert
import org.junit.Test

/**
 * @see CwtWordScanner
 */
class CwtWordScannerTest {
    private val scanner = CwtWordScanner()

    @Test
    fun processWords_extractsIdentifiersCommentsAndLiterals() {
        val text = """
            # comment_word
            my_key = "quoted_value"
        """.trimIndent()
        val words = collectWords(text)

        Assert.assertTrue(words.any { it.first == "comment_word" && it.second == WordOccurrence.Kind.COMMENTS })
        Assert.assertTrue(words.any { it.first == "my_key" && it.second == WordOccurrence.Kind.CODE })
        // 字符串 token 同时属于标识符与字面量 token 集合，`DefaultWordsScanner` 优先按标识符（CODE）处理
        Assert.assertTrue(words.any { it.first == "quoted_value" && it.second == WordOccurrence.Kind.CODE })
    }

    private fun collectWords(text: String): List<Pair<String, WordOccurrence.Kind?>> {
        val result = mutableListOf<Pair<String, WordOccurrence.Kind?>>()
        scanner.processWords(text) { occurrence ->
            result += occurrence.baseText.subSequence(occurrence.start, occurrence.end).toString() to occurrence.kind
            true
        }
        return result
    }
}
