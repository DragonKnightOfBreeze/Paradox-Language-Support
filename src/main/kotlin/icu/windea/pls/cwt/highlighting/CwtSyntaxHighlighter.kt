package icu.windea.pls.cwt.highlighting

import com.intellij.lexer.Lexer
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.fileTypes.SyntaxHighlighter
import com.intellij.openapi.project.Project
import com.intellij.psi.StringEscapesTokenTypes.*
import com.intellij.psi.TokenType.*
import com.intellij.psi.tree.IElementType
import icu.windea.pls.core.highlighting.TokenHighlightsBuilder
import icu.windea.pls.cwt.lexer.CwtLexerFactory
import icu.windea.pls.cwt.psi.CwtElementTypes.*

// NOTE 3.1.1 直接实现 SyntaxHighlighter 并通过静态 optimized() 映射查表（避免 when 线性分支与 SyntaxHighlighterBase.pack 分配），参见 documents/notes/adr/syntax-highlighter-optimization-v3.1.1.md

/**
 * 提供基础的代码高亮。
 */
class CwtSyntaxHighlighter(
    private val project: Project?
) : SyntaxHighlighter {
    private object Constants {
        val ATTRIBUTES = TokenHighlightsBuilder()
            .put(CwtHighlighterColors.BRACES, LEFT_BRACE, RIGHT_BRACE)
            .put(CwtHighlighterColors.OPERATOR, EQUAL_SIGN, NOT_EQUAL_SIGN, DOUBLE_EQUAL_SIGN)
            .put(CwtHighlighterColors.DOC_COMMENT, DOC_COMMENT_TOKEN)
            .put(CwtHighlighterColors.OPTION_COMMENT, OPTION_COMMENT_START)
            .put(CwtHighlighterColors.COMMENT, COMMENT)
            .put(CwtHighlighterColors.PROPERTY_KEY, PROPERTY_KEY_TOKEN)
            .put(CwtHighlighterColors.OPTION_KEY, OPTION_KEY_TOKEN)
            .put(CwtHighlighterColors.KEYWORD, BOOLEAN_TOKEN)
            .put(CwtHighlighterColors.NUMBER, INT_TOKEN, FLOAT_TOKEN)
            .put(CwtHighlighterColors.STRING, STRING_TOKEN)
            .put(CwtHighlighterColors.VALID_ESCAPE, VALID_STRING_ESCAPE_TOKEN)
            .put(CwtHighlighterColors.INVALID_ESCAPE, INVALID_CHARACTER_ESCAPE_TOKEN, INVALID_UNICODE_ESCAPE_TOKEN)
            .put(CwtHighlighterColors.BAD_CHARACTER, BAD_CHARACTER)
            .build()
    }

    override fun getTokenHighlights(tokenType: IElementType): Array<out TextAttributesKey> {
        return Constants.ATTRIBUTES[tokenType] ?: TextAttributesKey.EMPTY_ARRAY
    }

    override fun getHighlightingLexer(): Lexer {
        return CwtLexerFactory.createHighlightingLexer(project)
    }
}
