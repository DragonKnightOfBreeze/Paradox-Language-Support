package icu.windea.pls.lang.findUsages

import com.intellij.lang.cacheBuilder.WordOccurrence
import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxLocalisationWordScanner
 */
class ParadoxLocalisationWordScannerTest {
    private val scanner = ParadoxLocalisationWordScanner()

    @Test
    fun processWords_extractsLocalisationIdentifiersCommentsAndText() {
        val text = """
            # loc_comment
            l_english:
             loc_key: "Hello ${'$'}PARAM_KEY${'$'} world"
        """.trimIndent()
        val words = collectWords(text)

        Assert.assertTrue(words.any { it.first == "loc_comment" && it.second == WordOccurrence.Kind.COMMENTS })
        Assert.assertTrue(words.any { it.first == "loc_key" && it.second == WordOccurrence.Kind.CODE })
        Assert.assertTrue(words.any { it.first == "PARAM_KEY" && it.second == WordOccurrence.Kind.CODE })
        Assert.assertTrue(words.any { it.first == "Hello" && it.second == WordOccurrence.Kind.LITERALS })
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
