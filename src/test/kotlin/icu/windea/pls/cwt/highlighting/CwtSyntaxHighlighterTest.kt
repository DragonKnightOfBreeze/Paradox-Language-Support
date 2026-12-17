package icu.windea.pls.cwt.highlighting

import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.psi.StringEscapesTokenTypes.*
import com.intellij.psi.TokenType.*
import icu.windea.pls.cwt.lexer.CwtHighlightingLexer
import icu.windea.pls.cwt.psi.CwtElementTypes.*
import org.junit.Assert.*
import org.junit.Test

/**
 * @see CwtSyntaxHighlighter
 */
class CwtSyntaxHighlighterTest {
    private val highlighter = CwtSyntaxHighlighter(null)

    @Test
    fun getHighlightingLexer_createsWorkingLexer() {
        val lexer = highlighter.highlightingLexer
        assertTrue(lexer is CwtHighlightingLexer)

        lexer.start(
            """
            # comment
            ## option = yes
            ### doc
            key == "v\n"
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
        assertArrayEquals(arrayOf(CwtHighlighterColors.OPTION_COMMENT), highlighter.getTokenHighlights(OPTION_COMMENT_START))
        assertArrayEquals(arrayOf(CwtHighlighterColors.OPERATOR), highlighter.getTokenHighlights(DOUBLE_EQUAL_SIGN))
        assertArrayEquals(arrayOf(CwtHighlighterColors.PROPERTY_KEY), highlighter.getTokenHighlights(PROPERTY_KEY_TOKEN))
        assertArrayEquals(arrayOf(CwtHighlighterColors.VALID_ESCAPE), highlighter.getTokenHighlights(VALID_STRING_ESCAPE_TOKEN))
        assertArrayEquals(arrayOf(CwtHighlighterColors.BAD_CHARACTER), highlighter.getTokenHighlights(BAD_CHARACTER))
    }

    @Test
    fun getTokenHighlights_unmappedAndWhitespaceTokens_returnsEmptyArray() {
        assertSame(TextAttributesKey.EMPTY_ARRAY, highlighter.getTokenHighlights(WHITE_SPACE))
        assertSame(TextAttributesKey.EMPTY_ARRAY, highlighter.getTokenHighlights(EOL))
        assertSame(TextAttributesKey.EMPTY_ARRAY, highlighter.getTokenHighlights(PROPERTY))
    }
}
