package icu.windea.pls.script.formatter

import com.intellij.application.options.CodeStyleAbstractConfigurable
import com.intellij.application.options.CodeStyleAbstractPanel
import com.intellij.application.options.SmartIndentOptionsEditor
import com.intellij.openapi.util.NlsContexts
import com.intellij.psi.codeStyle.CodeStyleConfigurable
import com.intellij.psi.codeStyle.CodeStyleSettings
import com.intellij.psi.codeStyle.CodeStyleSettingsCustomizable
import com.intellij.psi.codeStyle.CodeStyleSettingsCustomizable.*
import com.intellij.psi.codeStyle.CodeStyleSettingsCustomizableOptions
import com.intellij.psi.codeStyle.CommonCodeStyleSettings
import com.intellij.psi.codeStyle.LanguageCodeStyleSettingsProvider
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.core.loadText
import icu.windea.pls.core.pass
import icu.windea.pls.script.ParadoxScriptLanguage
import kotlin.reflect.KMutableProperty1

class ParadoxScriptCodeStyleSettingsProvider : LanguageCodeStyleSettingsProvider() {
    private object Constants {
        val exampleText get() = loadText("/examples/example.codeStyleSettings.txt")
    }

    override fun getLanguage() = ParadoxScriptLanguage

    override fun createCustomSettings(settings: CodeStyleSettings) = ParadoxScriptCodeStyleSettings(settings)

    override fun createConfigurable(settings: CodeStyleSettings, modelSettings: CodeStyleSettings): CodeStyleConfigurable {
        return object : CodeStyleAbstractConfigurable(settings, modelSettings, configurableDisplayName) {
            override fun createPanel(settings: CodeStyleSettings): CodeStyleAbstractPanel {
                return ParadoxScriptCodeStylePanel(currentSettings, settings)
            }
        }
    }

    override fun getConfigurableDisplayName() = ChronicleBundle.message("script.codeStyle.settings.displayName")

    override fun getCodeSample(settingsType: SettingsType) = Constants.exampleText

    override fun getIndentOptionsEditor(): IndentOptionsEditor {
        // 需要重载这个方法以显示 indentOptions 设置页面
        return IndentOptionsEditor(this)
    }

    override fun customizeDefaults(commonSettings: CommonCodeStyleSettings, indentOptions: CommonCodeStyleSettings.IndentOptions) {
        indentOptions.INDENT_SIZE = 4
        indentOptions.CONTINUATION_INDENT_SIZE = 4
        indentOptions.KEEP_INDENTS_ON_EMPTY_LINES = false
        indentOptions.USE_TAB_CHARACTER = false
        commonSettings.LINE_COMMENT_AT_FIRST_COLUMN = false
        commonSettings.LINE_COMMENT_ADD_SPACE = true
    }

    override fun customizeSettings(consumer: CodeStyleSettingsCustomizable, settingsType: SettingsType) {
        when (settingsType) {
            SettingsType.INDENT_SETTINGS -> customizeIndentSettings(consumer)
            SettingsType.SPACING_SETTINGS -> customizeSpacingSettings(consumer)
            SettingsType.BLANK_LINES_SETTINGS -> customizeBlankLinesSettings(consumer)
            SettingsType.COMMENTER_SETTINGS -> customizeCommenterSettings(consumer)
            else -> pass()
        }
    }

    private fun customizeIndentSettings(consumer: CodeStyleSettingsCustomizable) {
        consumer.showStandardOptions(
            IndentOption.INDENT_SIZE.name,
            IndentOption.CONTINUATION_INDENT_SIZE.name,
            IndentOption.KEEP_INDENTS_ON_EMPTY_LINES.name,
            IndentOption.USE_TAB_CHARACTER.name,
        )
    }

    private fun customizeSpacingSettings(consumer: CodeStyleSettingsCustomizable) {
        val spacesAroundOperatorsGroup = CodeStyleSettingsCustomizableOptions.getInstance().SPACES_AROUND_OPERATORS
        consumer.showCustomOption(ParadoxScriptCodeStyleSettings::SPACE_AROUND_SCRIPTED_VARIABLE_SEPARATOR, ChronicleBundle.message("script.codeStyle.option.spacing.around.scriptedVariableSeparator"), spacesAroundOperatorsGroup)
        consumer.showCustomOption(ParadoxScriptCodeStyleSettings::SPACE_AROUND_PROPERTY_SEPARATOR, ChronicleBundle.message("script.codeStyle.option.spacing.around.propertySeparator"), spacesAroundOperatorsGroup)
        consumer.showCustomOption(ParadoxScriptCodeStyleSettings::SPACE_AROUND_INLINE_MATH_OPERATOR, ChronicleBundle.message("script.codeStyle.option.spacing.around.inlineMathOperator"), spacesAroundOperatorsGroup)

        val spacesWithinGroup = CodeStyleSettingsCustomizableOptions.getInstance().SPACES_WITHIN
        consumer.showCustomOption(ParadoxScriptCodeStyleSettings::SPACE_WITHIN_BRACES, ChronicleBundle.message("script.codeStyle.option.spacing.withIn.braces"), spacesWithinGroup)
        consumer.showCustomOption(ParadoxScriptCodeStyleSettings::SPACE_WITHIN_EMPTY_BRACES, ChronicleBundle.message("script.codeStyle.option.spacing.withIn.emptyBraces"), spacesWithinGroup)
        consumer.showCustomOption(ParadoxScriptCodeStyleSettings::SPACE_WITHIN_CONDITIONAL_BLOCK_BRACKETS, ChronicleBundle.message("script.codeStyle.option.spacing.withIn.conditionalBlockBrackets"), spacesWithinGroup)
        consumer.showCustomOption(ParadoxScriptCodeStyleSettings::SPACE_WITHIN_CONDITIONAL_EXPRESSION_BRACKETS, ChronicleBundle.message("script.codeStyle.option.spacing.withIn.conditionalExpressionBrackets"), spacesWithinGroup)
        consumer.showCustomOption(ParadoxScriptCodeStyleSettings::SPACE_WITHIN_INLINE_MATH_BRACKETS, ChronicleBundle.message("script.codeStyle.option.spacing.withIn.inlineMathBrackets"), spacesWithinGroup)
    }

    private fun customizeBlankLinesSettings(consumer: CodeStyleSettingsCustomizable) {
        consumer.showStandardOptions(
            BlankLinesOption.KEEP_BLANK_LINES_IN_CODE.name
        )
    }

    private fun customizeCommenterSettings(consumer: CodeStyleSettingsCustomizable) {
        consumer.showStandardOptions(
            CommenterOption.LINE_COMMENT_AT_FIRST_COLUMN.name,
            CommenterOption.LINE_COMMENT_ADD_SPACE_ON_REFORMAT.name,
            CommenterOption.LINE_COMMENT_ADD_SPACE.name,
        )
    }

    fun CodeStyleSettingsCustomizable.showCustomOption(property: KMutableProperty1<ParadoxScriptCodeStyleSettings, Boolean>, title: @NlsContexts.Label String, groupName: @NlsContexts.Label String?) {
        showCustomOption(ParadoxScriptCodeStyleSettings::class.java, property.name, title, groupName)
    }

    class IndentOptionsEditor(
        provider: LanguageCodeStyleSettingsProvider
    ) : SmartIndentOptionsEditor(provider)
}

