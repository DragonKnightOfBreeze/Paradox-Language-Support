package icu.windea.pls.cwt.formatter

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
import icu.windea.pls.cwt.CwtLanguage
import kotlin.reflect.KMutableProperty1

class CwtCodeStyleSettingsProvider : LanguageCodeStyleSettingsProvider() {
    private object Constants {
        val exampleText get() = loadText("/examples/example.codeStyleSettings.cwt")
    }

    override fun getLanguage() = CwtLanguage

    override fun createCustomSettings(settings: CodeStyleSettings) = CwtCodeStyleSettings(settings)

    override fun createConfigurable(settings: CodeStyleSettings, modelSettings: CodeStyleSettings): CodeStyleConfigurable {
        return object : CodeStyleAbstractConfigurable(settings, modelSettings, configurableDisplayName) {
            override fun createPanel(settings: CodeStyleSettings): CodeStyleAbstractPanel {
                return CwtCodeStylePanel(currentSettings, settings)
            }
        }
    }

    override fun getConfigurableDisplayName() = ChronicleBundle.message("cwt.settings.name")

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
        consumer.showCustomOption(CwtCodeStyleSettings::SPACE_AROUND_OPTION_SEPARATOR, ChronicleBundle.message("cwt.codeStyle.option.spacing.around.optionSeparator"), spacesAroundOperatorsGroup)
        consumer.showCustomOption(CwtCodeStyleSettings::SPACE_AROUND_PROPERTY_SEPARATOR, ChronicleBundle.message("cwt.codeStyle.option.spacing.around.propertySeparator"), spacesAroundOperatorsGroup)

        val spacesWithinGroup = CodeStyleSettingsCustomizableOptions.getInstance().SPACES_WITHIN
        consumer.showCustomOption(CwtCodeStyleSettings::SPACE_WITHIN_BRACES, ChronicleBundle.message("cwt.codeStyle.option.spacing.withIn.braces"), spacesWithinGroup)
        consumer.showCustomOption(CwtCodeStyleSettings::SPACE_WITHIN_EMPTY_BRACES, ChronicleBundle.message("cwt.codeStyle.option.spacing.withIn.emptyBraces"), spacesWithinGroup)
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

        // NOTE 2.1.8 这里不能通过 `consumer.showCustomOption(...)` 方便地自定义选项（如果要自定义也会破坏 `CommenterForm` 中的更改状态判断逻辑）
    }

    fun CodeStyleSettingsCustomizable.showCustomOption(property: KMutableProperty1<CwtCodeStyleSettings, Boolean>, title: @NlsContexts.Label String, groupName: @NlsContexts.Label String?) {
        showCustomOption(CwtCodeStyleSettings::class.java, property.name, title, groupName)
    }

    class IndentOptionsEditor(
        provider: LanguageCodeStyleSettingsProvider
    ) : SmartIndentOptionsEditor(provider)
}
