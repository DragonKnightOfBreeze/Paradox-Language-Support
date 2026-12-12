package icu.windea.pls.lang.findUsages

import com.intellij.lang.cacheBuilder.WordOccurrence
import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxScriptWordScanner
 */
class ParadoxScriptWordScannerTest {
    private val scanner = ParadoxScriptWordScanner()

    @Test
    fun processWords_extractsScriptIdentifiersCommentsAndLiterals() {
        val text = """
            # note_token
            @my_sv = 1
            my_prop = "string_token"
            ref_prop = @my_sv
        """.trimIndent()
        val words = collectWords(text)

        Assert.assertTrue(words.any { it.first == "note_token" && it.second == WordOccurrence.Kind.COMMENTS })
        Assert.assertTrue(words.any { it.first == "my_sv" && it.second == WordOccurrence.Kind.CODE })
        Assert.assertTrue(words.any { it.first == "my_prop" && it.second == WordOccurrence.Kind.CODE })
        // 字符串 token 同时属于标识符与字面量 token 集合，`DefaultWordsScanner` 优先按标识符（CODE）处理
        Assert.assertTrue(words.any { it.first == "string_token" && it.second == WordOccurrence.Kind.CODE })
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
