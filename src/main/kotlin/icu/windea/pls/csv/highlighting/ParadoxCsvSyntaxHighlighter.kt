package icu.windea.pls.csv.highlighting

import com.intellij.lexer.Lexer
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.fileTypes.SyntaxHighlighter
import com.intellij.openapi.project.Project
import com.intellij.psi.StringEscapesTokenTypes.*
import com.intellij.psi.TokenType.*
import com.intellij.psi.tree.IElementType
import icu.windea.pls.core.highlighting.TokenHighlightsBuilder
import icu.windea.pls.csv.lexer.ParadoxCsvLexerFactory
import icu.windea.pls.csv.psi.ParadoxCsvElementTypes.*

// NOTE 3.1.1 改为通过从 `TokenHighlightsBuilder` 构建得到的不可变静态映射查表，避免 when 线性分支与 SyntaxHighlighterBase.pack 分配。
//  - 参见：`documents/notes/adr/syntax-highlighter-optimization-v3.1.1.md`

/**
 * 提供 CSV 文件的基础语法高亮。
 */
class ParadoxCsvSyntaxHighlighter(
    private val project: Project?
) : SyntaxHighlighter {
    private object Constants {
        val ATTRIBUTES = TokenHighlightsBuilder()
            .put(ParadoxCsvHighlighterColors.SEPARATOR, SEPARATOR)
            .put(ParadoxCsvHighlighterColors.COMMENT, COMMENT)
            .put(ParadoxCsvHighlighterColors.STRING, COLUMN_TOKEN)
            .put(ParadoxCsvHighlighterColors.VALID_ESCAPE, VALID_STRING_ESCAPE_TOKEN)
            .put(ParadoxCsvHighlighterColors.INVALID_ESCAPE, INVALID_CHARACTER_ESCAPE_TOKEN, INVALID_UNICODE_ESCAPE_TOKEN)
            .put(ParadoxCsvHighlighterColors.BAD_CHARACTER, BAD_CHARACTER)
            .build()
    }

    override fun getTokenHighlights(tokenType: IElementType): Array<out TextAttributesKey> {
        return Constants.ATTRIBUTES[tokenType] ?: TextAttributesKey.EMPTY_ARRAY
    }

    override fun getHighlightingLexer(): Lexer {
        return ParadoxCsvLexerFactory.createHighlightingLexer(project)
    }
}
