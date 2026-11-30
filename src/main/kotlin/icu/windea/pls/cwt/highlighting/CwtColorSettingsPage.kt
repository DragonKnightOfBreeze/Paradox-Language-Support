package icu.windea.pls.cwt.highlighting

import com.intellij.openapi.fileTypes.SyntaxHighlighterFactory
import com.intellij.openapi.options.colors.AttributesDescriptor
import com.intellij.openapi.options.colors.ColorDescriptor
import com.intellij.openapi.options.colors.ColorSettingsPage
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.ChronicleIcons
import icu.windea.pls.core.loadText
import icu.windea.pls.cwt.CwtLanguage

class CwtColorSettingsPage : ColorSettingsPage {
    private object Constants {
        val attributeDescriptors = arrayOf(
            AttributesDescriptor(ChronicleBundle.message("cwt.color.option.braces"), CwtHighlighterColors.BRACES),
            AttributesDescriptor(ChronicleBundle.message("cwt.color.option.operator"), CwtHighlighterColors.OPERATOR),
            AttributesDescriptor(ChronicleBundle.message("cwt.color.option.comment"), CwtHighlighterColors.COMMENT),
            AttributesDescriptor(ChronicleBundle.message("cwt.color.option.optionComment"), CwtHighlighterColors.OPTION_COMMENT),
            AttributesDescriptor(ChronicleBundle.message("cwt.color.option.documentationComment"), CwtHighlighterColors.DOC_COMMENT),
            AttributesDescriptor(ChronicleBundle.message("cwt.color.option.keyword"), CwtHighlighterColors.KEYWORD),
            AttributesDescriptor(ChronicleBundle.message("cwt.color.option.propertyKey"), CwtHighlighterColors.PROPERTY_KEY),
            AttributesDescriptor(ChronicleBundle.message("cwt.color.option.optionKey"), CwtHighlighterColors.OPTION_KEY),
            AttributesDescriptor(ChronicleBundle.message("cwt.color.option.number"), CwtHighlighterColors.NUMBER),
            AttributesDescriptor(ChronicleBundle.message("cwt.color.option.string"), CwtHighlighterColors.STRING),
            AttributesDescriptor(ChronicleBundle.message("cwt.color.option.validEscape"), CwtHighlighterColors.VALID_ESCAPE),
            AttributesDescriptor(ChronicleBundle.message("cwt.color.option.invalidEscape"), CwtHighlighterColors.INVALID_ESCAPE),
            AttributesDescriptor(ChronicleBundle.message("cwt.color.option.badCharacter"), CwtHighlighterColors.BAD_CHARACTER)
        )

        val colorDescriptors = ColorDescriptor.EMPTY_ARRAY

        val exampleText get() = loadText("/examples/example.colorSettings.cwt")
    }

    override fun getDisplayName() = ChronicleBundle.message("cwt.settings.name")

    override fun getIcon() = ChronicleIcons.FileTypes.Cwt

    override fun getHighlighter() = SyntaxHighlighterFactory.getSyntaxHighlighter(CwtLanguage, null, null)

    override fun getAttributeDescriptors() = Constants.attributeDescriptors

    override fun getColorDescriptors() = Constants.colorDescriptors

    override fun getAdditionalHighlightingTagToDescriptorMap() = null

    override fun getDemoText() = Constants.exampleText
}
