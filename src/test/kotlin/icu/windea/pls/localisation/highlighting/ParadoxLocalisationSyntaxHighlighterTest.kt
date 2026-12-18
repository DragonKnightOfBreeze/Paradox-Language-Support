package icu.windea.pls.localisation.highlighting

import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.psi.StringEscapesTokenTypes.*
import com.intellij.psi.TokenType.*
import icu.windea.pls.localisation.lexer.ParadoxLocalisationHighlightingLexer
import icu.windea.pls.localisation.psi.ParadoxLocalisationElementTypes.*
import org.junit.Assert.*
import org.junit.Test

/**
 * @see ParadoxLocalisationSyntaxHighlighter
 */
class ParadoxLocalisationSyntaxHighlighterTest {
    private val highlighter = ParadoxLocalisationSyntaxHighlighter(null, null)

    @Test
    fun getHighlightingLexer_createsWorkingLexer() {
        val lexer = highlighter.highlightingLexer
        assertTrue(lexer is ParadoxLocalisationHighlightingLexer)

        lexer.start(
            """
            # comment
            l_english:
             KEY:0 "Hello ${'$'}PARAM|G${'$'} [Root.GetName]\n"
            """.trimIndent()
        )
        var nonWhitespaceCount = 0
        while (lexer.tokenType != null) {
            val tokenType = lexer.tokenType!!
            val highlights = highlighter.getTokenHighlights(tokenType)
            if (tokenType != WHITE_SPACE) {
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
        assertArrayEquals(arrayOf(ParadoxLocalisationHighlighterColors.LOCALE), highlighter.getTokenHighlights(LOCALE_TOKEN))
        assertArrayEquals(arrayOf(ParadoxLocalisationHighlighterColors.PROPERTY_KEY), highlighter.getTokenHighlights(PROPERTY_KEY_TOKEN))
        assertArrayEquals(arrayOf(ParadoxLocalisationHighlighterColors.MARKER), highlighter.getTokenHighlights(TAGGED_PARAMETER_START))
        assertArrayEquals(arrayOf(ParadoxLocalisationHighlighterColors.COMMAND), highlighter.getTokenHighlights(COMMAND_TEXT_TOKEN))
        assertArrayEquals(arrayOf(ParadoxLocalisationHighlighterColors.CONCEPT), highlighter.getTokenHighlights(CONCEPT_NAME_TOKEN))
        assertArrayEquals(arrayOf(ParadoxLocalisationHighlighterColors.TEXT), highlighter.getTokenHighlights(LEFT_QUOTE))
        assertArrayEquals(arrayOf(ParadoxLocalisationHighlighterColors.VALID_ESCAPE), highlighter.getTokenHighlights(VALID_STRING_ESCAPE_TOKEN))
        assertArrayEquals(arrayOf(ParadoxLocalisationHighlighterColors.BAD_CHARACTER), highlighter.getTokenHighlights(BAD_CHARACTER))
    }

    @Test
    fun getTokenHighlights_unmappedAndWhitespaceTokens_returnsEmptyArray() {
        assertSame(TextAttributesKey.EMPTY_ARRAY, highlighter.getTokenHighlights(WHITE_SPACE))
        assertSame(TextAttributesKey.EMPTY_ARRAY, highlighter.getTokenHighlights(PROPERTY))
    }
}
