package icu.windea.pls.csv.highlighting

import com.intellij.openapi.fileTypes.SyntaxHighlighterFactory
import com.intellij.openapi.options.colors.AttributesDescriptor
import com.intellij.openapi.options.colors.ColorDescriptor
import com.intellij.openapi.options.colors.ColorSettingsPage
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.ChronicleIcons
import icu.windea.pls.core.loadText
import icu.windea.pls.csv.ParadoxCsvLanguage

class ParadoxCsvColorSettingsPage : ColorSettingsPage {
    private object Constants {
        val attributeDescriptors = arrayOf(
            AttributesDescriptor(ChronicleBundle.message("csv.color.option.separator"), ParadoxCsvHighlighterColors.SEPARATOR),
            AttributesDescriptor(ChronicleBundle.message("csv.color.option.keyword"), ParadoxCsvHighlighterColors.KEYWORD),
            AttributesDescriptor(ChronicleBundle.message("csv.color.option.comment"), ParadoxCsvHighlighterColors.COMMENT),
            AttributesDescriptor(ChronicleBundle.message("csv.color.option.header"), ParadoxCsvHighlighterColors.HEADER),
            AttributesDescriptor(ChronicleBundle.message("csv.color.option.number"), ParadoxCsvHighlighterColors.NUMBER),
            AttributesDescriptor(ChronicleBundle.message("csv.color.option.string"), ParadoxCsvHighlighterColors.STRING),
            AttributesDescriptor(ChronicleBundle.message("csv.color.option.validEscape"), ParadoxCsvHighlighterColors.VALID_ESCAPE),
            AttributesDescriptor(ChronicleBundle.message("csv.color.option.invalidEscape"), ParadoxCsvHighlighterColors.INVALID_ESCAPE),
            AttributesDescriptor(ChronicleBundle.message("csv.color.option.badCharacter"), ParadoxCsvHighlighterColors.BAD_CHARACTER),

            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.definitionReference"), ParadoxCsvHighlighterColors.DEFINITION_REFERENCE),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.definitionReferenceSnippet"), ParadoxCsvHighlighterColors.DEFINITION_REFERENCE_SNIPPET),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.enumValue"), ParadoxCsvHighlighterColors.ENUM_VALUE),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.complexEnumValue"), ParadoxCsvHighlighterColors.COMPLEX_ENUM_VALUE),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.dynamicValue"), ParadoxCsvHighlighterColors.DYNAMIC_VALUE),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.variable"), ParadoxCsvHighlighterColors.VARIABLE),
        )

        val colorDescriptors = ColorDescriptor.EMPTY_ARRAY

        val tagToDescriptorMap = mapOf(
            "KEYWORD" to ParadoxCsvHighlighterColors.KEYWORD,
            "HEADER" to ParadoxCsvHighlighterColors.HEADER,
            "NUMBER" to ParadoxCsvHighlighterColors.NUMBER,

            "DEFINITION_REFERENCE" to ParadoxCsvHighlighterColors.DEFINITION_REFERENCE,
            "DEFINITION_REFERENCE_SNIPPET" to ParadoxCsvHighlighterColors.DEFINITION_REFERENCE_SNIPPET,
            "ENUM_VALUE" to ParadoxCsvHighlighterColors.ENUM_VALUE,
            "COMPLEX_ENUM_VALUE" to ParadoxCsvHighlighterColors.COMPLEX_ENUM_VALUE,
            "DYNAMIC_VALUE" to ParadoxCsvHighlighterColors.DYNAMIC_VALUE,
            "VARIABLE" to ParadoxCsvHighlighterColors.VARIABLE,
        )

        val exampleText get() = loadText("/examples/example.colorSettings.csv")
    }

    override fun getDisplayName() = ChronicleBundle.message("csv.color.settings.displayName")

    override fun getIcon() = ChronicleIcons.FileTypes.ParadoxCsv

    override fun getHighlighter() = SyntaxHighlighterFactory.getSyntaxHighlighter(ParadoxCsvLanguage, null, null)

    override fun getAttributeDescriptors() = Constants.attributeDescriptors

    override fun getColorDescriptors() = Constants.colorDescriptors

    override fun getAdditionalHighlightingTagToDescriptorMap() = Constants.tagToDescriptorMap

    override fun getDemoText() = Constants.exampleText
}
