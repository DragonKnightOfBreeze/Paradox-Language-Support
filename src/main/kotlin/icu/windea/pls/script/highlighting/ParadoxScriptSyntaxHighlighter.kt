package icu.windea.pls.script.highlighting

import com.intellij.lexer.Lexer
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.fileTypes.SyntaxHighlighter
import com.intellij.openapi.project.Project
import com.intellij.psi.StringEscapesTokenTypes.*
import com.intellij.psi.TokenType.*
import com.intellij.psi.tree.IElementType
import icu.windea.pls.core.highlighting.TokenHighlightsBuilder
import icu.windea.pls.script.lexer.ParadoxScriptLexerFactory
import icu.windea.pls.script.psi.ParadoxScriptElementTypes.*

// NOTE 3.1.1 改为通过从 `TokenHighlightsBuilder` 构建得到的不可变静态映射查表，避免 when 线性分支与 SyntaxHighlighterBase.pack 分配。
//  - 参见：`documents/notes/adr/syntax-highlighter-optimization-v3.1.1.md`

/**
 * 提供脚本文件的基础语法高亮。
 */
class ParadoxScriptSyntaxHighlighter(
    private val project: Project?
) : SyntaxHighlighter {
    private object Constants {
        val ATTRIBUTES = TokenHighlightsBuilder()
            .put(ParadoxScriptHighlighterColors.BRACES, LEFT_BRACE, RIGHT_BRACE)
            .put(ParadoxScriptHighlighterColors.OPERATOR, EQUAL_SIGN, NOT_EQUAL_SIGN, LE_SIGN, LT_SIGN, GE_SIGN, GT_SIGN)
            .put(ParadoxScriptHighlighterColors.OPERATOR, SAFE_ASSIGN_SIGN, SAFE_CALL_ASSIGN_SIGN)
            .put(ParadoxScriptHighlighterColors.OPERATOR, NOT_SIGN)
            .put(ParadoxScriptHighlighterColors.MARKER, PIPE, PARAMETER_START, PARAMETER_END)
            .put(ParadoxScriptHighlighterColors.CONDITIONAL_BLOCK_BRACKETS, LEFT_BRACKET, RIGHT_BRACKET)
            .put(ParadoxScriptHighlighterColors.CONDITIONAL_EXPRESSION_BRACKETS, NESTED_LEFT_BRACKET, NESTED_RIGHT_BRACKET)
            .put(ParadoxScriptHighlighterColors.INLINE_MATH_BRACKETS, INLINE_MATH_START, INLINE_MATH_END)
            .put(ParadoxScriptHighlighterColors.INLINE_MATH_OPERATOR, PLUS_SIGN, MINUS_SIGN, TIMES_SIGN, DIV_SIGN, MOD_SIGN)
            .put(ParadoxScriptHighlighterColors.INLINE_MATH_OPERATOR, LABS_SIGN, RABS_SIGN, LP_SIGN, RP_SIGN)
            .put(ParadoxScriptHighlighterColors.COMMENT, COMMENT)
            .put(ParadoxScriptHighlighterColors.AT_SIGN, AT)
            .put(ParadoxScriptHighlighterColors.SCRIPTED_VARIABLE_NAME, SCRIPTED_VARIABLE_NAME_TOKEN)
            .put(ParadoxScriptHighlighterColors.SCRIPTED_VARIABLE_REFERENCE, SCRIPTED_VARIABLE_REFERENCE_TOKEN)
            .put(ParadoxScriptHighlighterColors.PARAMETER, PARAMETER_TOKEN)
            .put(ParadoxScriptHighlighterColors.CONDITION_PARAMETER, CONDITION_PARAMETER_TOKEN)
            .put(ParadoxScriptHighlighterColors.ARGUMENT, ARGUMENT_TOKEN)
            .put(ParadoxScriptHighlighterColors.PROPERTY_KEY, PROPERTY_KEY_TOKEN)
            .put(ParadoxScriptHighlighterColors.KEYWORD, BOOLEAN_TOKEN)
            .put(ParadoxScriptHighlighterColors.COLOR, COLOR_TOKEN)
            .put(ParadoxScriptHighlighterColors.NUMBER, INT_TOKEN, FLOAT_TOKEN, INT_NUMBER_TOKEN, FLOAT_NUMBER_TOKEN)
            .put(ParadoxScriptHighlighterColors.STRING, STRING_TOKEN)
            .put(ParadoxScriptHighlighterColors.VALID_ESCAPE, VALID_STRING_ESCAPE_TOKEN)
            .put(ParadoxScriptHighlighterColors.INVALID_ESCAPE, INVALID_CHARACTER_ESCAPE_TOKEN, INVALID_UNICODE_ESCAPE_TOKEN)
            .put(ParadoxScriptHighlighterColors.BAD_CHARACTER, BAD_CHARACTER)
            .build()
    }

    override fun getTokenHighlights(tokenType: IElementType): Array<out TextAttributesKey> {
        return Constants.ATTRIBUTES[tokenType] ?: TextAttributesKey.EMPTY_ARRAY
    }

    override fun getHighlightingLexer(): Lexer {
        return ParadoxScriptLexerFactory.createHighlightingLexer(project)
    }
}
