package icu.windea.pls.script.lexer

import com.intellij.lexer.LayeredLexer
import com.intellij.psi.tree.IElementType
import icu.windea.pls.script.psi.ParadoxScriptElementTypes.*
import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxScriptLexerFactory
 */
class ParadoxScriptLexerFactoryTest {
    @Test
    fun registerLiteralLexer_tokenizesPropertyKeyAndStringLiterals() {
        val tokens = collectTokens("foo = \"bar\"")
        Assert.assertTrue(tokens.any { it.first == PROPERTY_KEY_TOKEN && it.second == "foo" })
        Assert.assertTrue(tokens.any { it.first == STRING_TOKEN && it.second == "\"bar\"" })
    }

    private fun collectTokens(text: String): List<Pair<IElementType, String>> {
        val lexer = LayeredLexer(ParadoxScriptLexerFactory.createLexer())
        ParadoxScriptLexerFactory.registerLiteralLexer(lexer)
        lexer.start(text)
        val result = mutableListOf<Pair<IElementType, String>>()
        while (lexer.tokenType != null) {
            result += lexer.tokenType!! to lexer.tokenText
            lexer.advance()
        }
        return result
    }
}
