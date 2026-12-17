package icu.windea.pls.csv.highlighting

import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.psi.StringEscapesTokenTypes.*
import com.intellij.psi.TokenType.*
import icu.windea.pls.csv.lexer.ParadoxCsvHighlightingLexer
import icu.windea.pls.csv.psi.ParadoxCsvElementTypes.*
import org.junit.Assert.*
import org.junit.Test

/**
 * @see ParadoxCsvSyntaxHighlighter
 */
class ParadoxCsvSyntaxHighlighterTest {
    private val highlighter = ParadoxCsvSyntaxHighlighter(null)

    @Test
    fun getHighlightingLexer_createsWorkingLexer() {
        val lexer = highlighter.highlightingLexer
        assertTrue(lexer is ParadoxCsvHighlightingLexer)

        lexer.start(
            """
            # comment
            col1;col2;"val\n"
            """.trimIndent()
        )
        var nonWhitespaceCount = 0
        while (lexer.tokenType != null) {
            val tokenType = lexer.tokenType!!
            val highlights = highlighter.getTokenHighlights(tokenType)
            if (tokenType != WHITE_SPACE && tokenType != EOL) {
                nonWhitespaceCount++
                assertTrue("Expected non-empty highlights for $tokenType", highlights.isNotEmpty())
            } else {
                assertSame(TextAttributesKey.EMPTY_ARRAY, highlights)
            }
            lexer.advance()
        }
        assertTrue(nonWhitespaceCount > 0)
    }

    @Test
    fun getTokenHighlights_representativeTokens_returnsExpectedAttributes() {
        assertArrayEquals(arrayOf(ParadoxCsvHighlighterColors.SEPARATOR), highlighter.getTokenHighlights(SEPARATOR))
        assertArrayEquals(arrayOf(ParadoxCsvHighlighterColors.STRING), highlighter.getTokenHighlights(COLUMN_TOKEN))
        assertArrayEquals(arrayOf(ParadoxCsvHighlighterColors.VALID_ESCAPE), highlighter.getTokenHighlights(VALID_STRING_ESCAPE_TOKEN))
        assertArrayEquals(arrayOf(ParadoxCsvHighlighterColors.BAD_CHARACTER), highlighter.getTokenHighlights(BAD_CHARACTER))
    }

    @Test
    fun getTokenHighlights_unmappedAndWhitespaceTokens_returnsEmptyArray() {
        assertSame(TextAttributesKey.EMPTY_ARRAY, highlighter.getTokenHighlights(WHITE_SPACE))
        assertSame(TextAttributesKey.EMPTY_ARRAY, highlighter.getTokenHighlights(EOL))
        assertSame(TextAttributesKey.EMPTY_ARRAY, highlighter.getTokenHighlights(ROW))
    }
}
