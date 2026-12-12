package icu.windea.pls.lang.findUsages

import com.intellij.lang.cacheBuilder.WordOccurrence
import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxCsvWordScanner
 */
class ParadoxCsvWordScannerTest {
    private val scanner = ParadoxCsvWordScanner()

    @Test
    fun processWords_extractsCommentsAndColumnLiterals() {
        val text = """
            # csv_comment
            id;hp
            row_alpha;42
        """.trimIndent()
        val words = collectWords(text)

        Assert.assertTrue(words.any { it.first == "csv_comment" && it.second == WordOccurrence.Kind.COMMENTS })
        Assert.assertTrue(words.any { it.first == "row_alpha" && it.second == WordOccurrence.Kind.LITERALS })
        Assert.assertTrue(words.any { it.first == "42" && it.second == WordOccurrence.Kind.LITERALS })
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
