package icu.windea.pls.localisation.highlighting

import com.intellij.lexer.Lexer
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.fileTypes.SyntaxHighlighter
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.StringEscapesTokenTypes.*
import com.intellij.psi.TokenType.*
import com.intellij.psi.tree.IElementType
import icu.windea.pls.core.highlighting.TokenHighlightsBuilder
import icu.windea.pls.lang.selectGameType
import icu.windea.pls.localisation.lexer.ParadoxLocalisationLexerFactory
import icu.windea.pls.localisation.psi.ParadoxLocalisationElementTypes.*

// NOTE 3.1.1 改为通过从 `TokenHighlightsBuilder` 构建得到的不可变静态映射查表，避免 when 线性分支与 SyntaxHighlighterBase.pack 分配。
//  - 参见：`documents/notes/adr/syntax-highlighter-optimization-v3.1.1.md`

/**
 * 提供本地化文件的基础语法高亮。
 */
class ParadoxLocalisationSyntaxHighlighter(
    private val project: Project?,
    private val virtualFile: VirtualFile?,
) : SyntaxHighlighter {
    private object Constants {
        val ATTRIBUTES = TokenHighlightsBuilder()
            .put(ParadoxLocalisationHighlighterColors.OPERATOR, COLON)
            .put(ParadoxLocalisationHighlighterColors.MARKER, PIPE, COMMA)
            .put(ParadoxLocalisationHighlighterColors.MARKER, COLORFUL_TEXT_START, COLORFUL_TEXT_END)
            .put(ParadoxLocalisationHighlighterColors.MARKER, PARAMETER_START, PARAMETER_END)
            .put(ParadoxLocalisationHighlighterColors.MARKER, LEFT_BRACKET, RIGHT_BRACKET)
            .put(ParadoxLocalisationHighlighterColors.MARKER, ICON_START, ICON_END)
            .put(ParadoxLocalisationHighlighterColors.MARKER, TEXT_FORMAT_START, TEXT_FORMAT_END)
            .put(ParadoxLocalisationHighlighterColors.MARKER, TEXT_ICON_START, TEXT_ICON_END)
            .put(ParadoxLocalisationHighlighterColors.COMMENT, COMMENT)
            .put(ParadoxLocalisationHighlighterColors.NUMBER, PROPERTY_NUMBER_TOKEN)
            .put(ParadoxLocalisationHighlighterColors.LOCALE, LOCALE_TOKEN)
            .put(ParadoxLocalisationHighlighterColors.PROPERTY_KEY, PROPERTY_KEY_TOKEN)
            .put(ParadoxLocalisationHighlighterColors.ARGUMENT, ARGUMENT_TOKEN)
            .put(ParadoxLocalisationHighlighterColors.COLOR, COLOR_TOKEN)
            .put(ParadoxLocalisationHighlighterColors.PARAMETER, PARAMETER_TOKEN)
            .put(ParadoxLocalisationHighlighterColors.AT_SIGN, AT)
            .put(ParadoxLocalisationHighlighterColors.SCRIPTED_VARIABLE_REFERENCE, SCRIPTED_VARIABLE_REFERENCE_TOKEN)
            .put(ParadoxLocalisationHighlighterColors.ICON, ICON_TOKEN)
            .put(ParadoxLocalisationHighlighterColors.COMMAND, COMMAND_TEXT_TOKEN)
            .put(ParadoxLocalisationHighlighterColors.CONCEPT, CONCEPT_NAME_TOKEN)
            .put(ParadoxLocalisationHighlighterColors.TEXT_ICON, TEXT_ICON_TOKEN)
            .put(ParadoxLocalisationHighlighterColors.TEXT_FORMAT, TEXT_FORMAT_TOKEN)
            .put(ParadoxLocalisationHighlighterColors.MARKER, STRING_VARIANT_PREFIX, TAG_SENSITIVE_TEXT_PREFIX, TAG_PART_PREFIX, CONTEXT_TAG_PART_PREFIX)
            .put(ParadoxLocalisationHighlighterColors.MARKER, TAGGED_PARAMETER_START, TAGGED_PARAMETER_END)
            .put(ParadoxLocalisationHighlighterColors.TAG, TAG_TOKEN)
            .put(ParadoxLocalisationHighlighterColors.CONTEXT_TAG, CONTEXT_TAG_TOKEN)
            .put(ParadoxLocalisationHighlighterColors.TEXT, TEXT_TOKEN)
            .put(ParadoxLocalisationHighlighterColors.TEXT, LEFT_QUOTE, RIGHT_QUOTE, LEFT_SINGLE_QUOTE, RIGHT_SINGLE_QUOTE)
            .put(ParadoxLocalisationHighlighterColors.VALID_ESCAPE, VALID_STRING_ESCAPE_TOKEN)
            .put(ParadoxLocalisationHighlighterColors.INVALID_ESCAPE, INVALID_CHARACTER_ESCAPE_TOKEN, INVALID_UNICODE_ESCAPE_TOKEN)
            .put(ParadoxLocalisationHighlighterColors.BAD_CHARACTER, BAD_CHARACTER)
            .build()
    }

    override fun getTokenHighlights(tokenType: IElementType): Array<out TextAttributesKey> {
        return Constants.ATTRIBUTES[tokenType] ?: TextAttributesKey.EMPTY_ARRAY
    }

    override fun getHighlightingLexer(): Lexer {
        return ParadoxLocalisationLexerFactory.createHighlightingLexer(project, selectGameType(virtualFile))
    }
}
