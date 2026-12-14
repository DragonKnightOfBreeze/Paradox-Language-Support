package icu.windea.pls.cwt.highlighting

// TODO [review] 3.1.1 迁移后移除，考虑迁移到 `CwtSyntaxHighlighter.Constants`，其他自定义语言同理

object CwtHighlighterColorSets {
    @JvmField val BRACES = arrayOf(CwtHighlighterColors.BRACES)
    @JvmField val OPERATOR = arrayOf(CwtHighlighterColors.OPERATOR)
    @JvmField val COMMENT = arrayOf(CwtHighlighterColors.COMMENT)
    @JvmField val OPTION_COMMENT = arrayOf(CwtHighlighterColors.OPTION_COMMENT)
    @JvmField val DOC_COMMENT = arrayOf(CwtHighlighterColors.DOC_COMMENT)
    @JvmField val KEYWORD = arrayOf(CwtHighlighterColors.KEYWORD)
    @JvmField val PROPERTY_KEY = arrayOf(CwtHighlighterColors.PROPERTY_KEY)
    @JvmField val OPTION_KEY = arrayOf(CwtHighlighterColors.OPTION_KEY)
    @JvmField val NUMBER = arrayOf(CwtHighlighterColors.NUMBER)
    @JvmField val STRING = arrayOf(CwtHighlighterColors.STRING)
    @JvmField val VALID_ESCAPE = arrayOf(CwtHighlighterColors.VALID_ESCAPE)
    @JvmField val INVALID_ESCAPE = arrayOf(CwtHighlighterColors.INVALID_ESCAPE)
    @JvmField val BAD_CHARACTER = arrayOf(CwtHighlighterColors.BAD_CHARACTER)
}
