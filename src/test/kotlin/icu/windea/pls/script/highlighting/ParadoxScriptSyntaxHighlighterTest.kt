package icu.windea.pls.script.highlighting

import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.psi.StringEscapesTokenTypes.*
import com.intellij.psi.TokenType.*
import icu.windea.pls.script.lexer.ParadoxScriptHighlightingLexer
import icu.windea.pls.script.psi.ParadoxScriptElementTypes.*
import org.junit.Assert.*
import org.junit.Test

/**
 * @see ParadoxScriptSyntaxHighlighter
 */
class ParadoxScriptSyntaxHighlighterTest {
    private val highlighter = ParadoxScriptSyntaxHighlighter(null)

    @Test
    fun getHighlightingLexer_createsWorkingLexer() {
        val lexer = highlighter.highlightingLexer
        assertTrue(lexer is ParadoxScriptHighlightingLexer)

        lexer.start(
            """
            # comment
            @var = @[ 1 + 2 ]
            key ?= "v\n"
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
        assertArrayEquals(arrayOf(ParadoxScriptHighlighterColors.OPERATOR), highlighter.getTokenHighlights(SAFE_CALL_ASSIGN_SIGN))
        assertArrayEquals(arrayOf(ParadoxScriptHighlighterColors.INLINE_MATH_BRACKETS), highlighter.getTokenHighlights(INLINE_MATH_START))
        assertArrayEquals(arrayOf(ParadoxScriptHighlighterColors.INLINE_MATH_OPERATOR), highlighter.getTokenHighlights(PLUS_SIGN))
        assertArrayEquals(arrayOf(ParadoxScriptHighlighterColors.SCRIPTED_VARIABLE_NAME), highlighter.getTokenHighlights(SCRIPTED_VARIABLE_NAME_TOKEN))
        assertArrayEquals(arrayOf(ParadoxScriptHighlighterColors.COLOR), highlighter.getTokenHighlights(COLOR_TOKEN))
        assertArrayEquals(arrayOf(ParadoxScriptHighlighterColors.VALID_ESCAPE), highlighter.getTokenHighlights(VALID_STRING_ESCAPE_TOKEN))
        assertArrayEquals(arrayOf(ParadoxScriptHighlighterColors.BAD_CHARACTER), highlighter.getTokenHighlights(BAD_CHARACTER))
    }

    @Test
    fun getTokenHighlights_unmappedAndWhitespaceTokens_returnsEmptyArray() {
        assertSame(TextAttributesKey.EMPTY_ARRAY, highlighter.getTokenHighlights(WHITE_SPACE))
        assertSame(TextAttributesKey.EMPTY_ARRAY, highlighter.getTokenHighlights(PROPERTY))
    }
}
