package icu.windea.pls.script.highlighting

import com.intellij.openapi.fileTypes.SyntaxHighlighterFactory
import com.intellij.openapi.options.colors.AttributesDescriptor
import com.intellij.openapi.options.colors.ColorDescriptor
import com.intellij.openapi.options.colors.ColorSettingsPage
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.ChronicleIcons
import icu.windea.pls.core.loadText
import icu.windea.pls.script.ParadoxScriptLanguage

class ParadoxScriptColorSettingsPage : ColorSettingsPage {
    private object Constants {
        val attributeDescriptors = arrayOf(
            AttributesDescriptor(ChronicleBundle.message("script.color.option.braces"), ParadoxScriptHighlighterColors.BRACES),
            AttributesDescriptor(ChronicleBundle.message("script.color.option.operator"), ParadoxScriptHighlighterColors.OPERATOR),
            AttributesDescriptor(ChronicleBundle.message("script.color.option.marker"), ParadoxScriptHighlighterColors.MARKER),
            AttributesDescriptor(ChronicleBundle.message("script.color.option.conditionalBlockBrackets"), ParadoxScriptHighlighterColors.CONDITIONAL_BLOCK_BRACKETS),
            AttributesDescriptor(ChronicleBundle.message("script.color.option.conditionalExpressionBrackets"), ParadoxScriptHighlighterColors.CONDITIONAL_EXPRESSION_BRACKETS),
            AttributesDescriptor(ChronicleBundle.message("script.color.option.inlineMathBrackets"), ParadoxScriptHighlighterColors.INLINE_MATH_BRACKETS),
            AttributesDescriptor(ChronicleBundle.message("script.color.option.inlineMathOperators"), ParadoxScriptHighlighterColors.INLINE_MATH_OPERATOR),
            AttributesDescriptor(ChronicleBundle.message("script.color.option.comment"), ParadoxScriptHighlighterColors.COMMENT),
            AttributesDescriptor(ChronicleBundle.message("script.color.option.keyword"), ParadoxScriptHighlighterColors.KEYWORD),
            AttributesDescriptor(ChronicleBundle.message("script.color.option.atSign"), ParadoxScriptHighlighterColors.AT_SIGN),
            AttributesDescriptor(ChronicleBundle.message("script.color.option.scriptedVariableName"), ParadoxScriptHighlighterColors.SCRIPTED_VARIABLE_NAME),
            AttributesDescriptor(ChronicleBundle.message("script.color.option.scriptedVariableReference"), ParadoxScriptHighlighterColors.SCRIPTED_VARIABLE_REFERENCE),
            AttributesDescriptor(ChronicleBundle.message("script.color.option.parameter"), ParadoxScriptHighlighterColors.PARAMETER),
            AttributesDescriptor(ChronicleBundle.message("script.color.option.conditionParameter"), ParadoxScriptHighlighterColors.CONDITION_PARAMETER),
            AttributesDescriptor(ChronicleBundle.message("script.color.option.argument"), ParadoxScriptHighlighterColors.ARGUMENT),
            AttributesDescriptor(ChronicleBundle.message("script.color.option.propertyKey"), ParadoxScriptHighlighterColors.PROPERTY_KEY),
            AttributesDescriptor(ChronicleBundle.message("script.color.option.number"), ParadoxScriptHighlighterColors.NUMBER),
            AttributesDescriptor(ChronicleBundle.message("script.color.option.string"), ParadoxScriptHighlighterColors.STRING),
            AttributesDescriptor(ChronicleBundle.message("script.color.option.color"), ParadoxScriptHighlighterColors.COLOR),
            AttributesDescriptor(ChronicleBundle.message("script.color.option.validEscape"), ParadoxScriptHighlighterColors.VALID_ESCAPE),
            AttributesDescriptor(ChronicleBundle.message("script.color.option.invalidEscape"), ParadoxScriptHighlighterColors.INVALID_ESCAPE),
            AttributesDescriptor(ChronicleBundle.message("script.color.option.badCharacter"), ParadoxScriptHighlighterColors.BAD_CHARACTER),

            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.operator"), ParadoxScriptHighlighterColors.SEMANTIC_OPERATOR),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.marker"), ParadoxScriptHighlighterColors.SEMANTIC_MARKER),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.keyword"), ParadoxScriptHighlighterColors.SEMANTIC_KEYWORD),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.argument"), ParadoxScriptHighlighterColors.SEMANTIC_ARGUMENT),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.string"), ParadoxScriptHighlighterColors.SEMANTIC_STRING),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.number"), ParadoxScriptHighlighterColors.SEMANTIC_NUMBER),

            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.definition"), ParadoxScriptHighlighterColors.DEFINITION),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.definitionName"), ParadoxScriptHighlighterColors.DEFINITION_NAME),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.definitionReference"), ParadoxScriptHighlighterColors.DEFINITION_REFERENCE),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.definitionReferenceSnippet"), ParadoxScriptHighlighterColors.DEFINITION_REFERENCE_SNIPPET),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.localisationReference"), ParadoxScriptHighlighterColors.LOCALISATION_REFERENCE),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.localisationReferenceSnippet"), ParadoxScriptHighlighterColors.LOCALISATION_REFERENCE_SNIPPET),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.defineNamespace"), ParadoxScriptHighlighterColors.DEFINE_NAMESPACE),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.defineVariable"), ParadoxScriptHighlighterColors.DEFINE_VARIABLE),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.enumValue"), ParadoxScriptHighlighterColors.ENUM_VALUE),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.complexEnumValue"), ParadoxScriptHighlighterColors.COMPLEX_ENUM_VALUE),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.dynamicValue"), ParadoxScriptHighlighterColors.DYNAMIC_VALUE),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.variable"), ParadoxScriptHighlighterColors.VARIABLE),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.modifier"), ParadoxScriptHighlighterColors.MODIFIER),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.trigger"), ParadoxScriptHighlighterColors.TRIGGER),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.effect"), ParadoxScriptHighlighterColors.EFFECT),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.systemScope"), ParadoxScriptHighlighterColors.SYSTEM_SCOPE),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.scope"), ParadoxScriptHighlighterColors.SCOPE),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.scopePrefix"), ParadoxScriptHighlighterColors.SCOPE_PREFIX),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.valueField"), ParadoxScriptHighlighterColors.VALUE_FIELD),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.valueFieldPrefix"), ParadoxScriptHighlighterColors.VALUE_FIELD_PREFIX),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.systemCommandScope"), ParadoxScriptHighlighterColors.SYSTEM_COMMAND_SCOPE),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.commandScope"), ParadoxScriptHighlighterColors.COMMAND_SCOPE),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.commandScopePrefix"), ParadoxScriptHighlighterColors.COMMAND_SCOPE_PREFIX),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.commandField"), ParadoxScriptHighlighterColors.COMMAND_FIELD),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.commandFieldPrefix"), ParadoxScriptHighlighterColors.COMMAND_FIELD_PREFIX),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.databaseObjectType"), ParadoxScriptHighlighterColors.DATABASE_OBJECT_TYPE),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.databaseObject"), ParadoxScriptHighlighterColors.DATABASE_OBJECT),

            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.tag"), ParadoxScriptHighlighterColors.TAG),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.macro"), ParadoxScriptHighlighterColors.MACRO),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.pathReference"), ParadoxScriptHighlighterColors.PATH_REFERENCE),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.shaderEffectReference"), ParadoxScriptHighlighterColors.SHADER_EFFECT_REFERENCE),
            AttributesDescriptor(ChronicleBundle.message("semantic.color.option.meshLocatorReference"), ParadoxScriptHighlighterColors.MESH_LOCATOR_REFERENCE),
        )

        val colorDescriptors = ColorDescriptor.EMPTY_ARRAY

        val tagToDescriptorMap = mapOf(
            "OPERATOR" to ParadoxScriptHighlighterColors.SEMANTIC_OPERATOR,
            "MARKER" to ParadoxScriptHighlighterColors.SEMANTIC_MARKER,
            "KEYWORD" to ParadoxScriptHighlighterColors.SEMANTIC_KEYWORD,
            "ARGUMENT" to ParadoxScriptHighlighterColors.SEMANTIC_ARGUMENT,
            "STRING" to ParadoxScriptHighlighterColors.SEMANTIC_STRING,
            "NUMBER" to ParadoxScriptHighlighterColors.SEMANTIC_NUMBER,

            "DEFINITION" to ParadoxScriptHighlighterColors.DEFINITION,
            "DEFINITION_NAME" to ParadoxScriptHighlighterColors.DEFINITION_NAME,
            "DEFINITION_REFERENCE" to ParadoxScriptHighlighterColors.DEFINITION_REFERENCE,
            "DEFINITION_REFERENCE_SNIPPET" to ParadoxScriptHighlighterColors.DEFINITION_REFERENCE_SNIPPET,
            "LOCALISATION_REFERENCE" to ParadoxScriptHighlighterColors.LOCALISATION_REFERENCE,
            "LOCALISATION_REFERENCE_SNIPPET" to ParadoxScriptHighlighterColors.LOCALISATION_REFERENCE_SNIPPET,
            "DEFINE_NAMESPACE" to ParadoxScriptHighlighterColors.DEFINE_NAMESPACE,
            "DEFINE_VARIABLE" to ParadoxScriptHighlighterColors.DEFINE_VARIABLE,
            "ENUM_VALUE" to ParadoxScriptHighlighterColors.ENUM_VALUE,
            "COMPLEX_ENUM_VALUE" to ParadoxScriptHighlighterColors.COMPLEX_ENUM_VALUE,
            "DYNAMIC_VALUE" to ParadoxScriptHighlighterColors.DYNAMIC_VALUE,
            "VARIABLE" to ParadoxScriptHighlighterColors.VARIABLE,
            "MODIFIER" to ParadoxScriptHighlighterColors.MODIFIER,
            "TRIGGER" to ParadoxScriptHighlighterColors.TRIGGER,
            "EFFECT" to ParadoxScriptHighlighterColors.EFFECT,
            "SYSTEM_SCOPE" to ParadoxScriptHighlighterColors.SYSTEM_SCOPE,
            "SCOPE" to ParadoxScriptHighlighterColors.SCOPE,
            "SCOPE_PREFIX" to ParadoxScriptHighlighterColors.SCOPE_PREFIX,
            "VALUE_FIELD" to ParadoxScriptHighlighterColors.VALUE_FIELD,
            "VALUE_FIELD_PREFIX" to ParadoxScriptHighlighterColors.VALUE_FIELD_PREFIX,
            "SYSTEM_COMMAND_SCOPE" to ParadoxScriptHighlighterColors.SYSTEM_COMMAND_SCOPE,
            "COMMAND_SCOPE" to ParadoxScriptHighlighterColors.COMMAND_SCOPE,
            "COMMAND_SCOPE_PREFIX" to ParadoxScriptHighlighterColors.COMMAND_SCOPE_PREFIX,
            "COMMAND_FIELD" to ParadoxScriptHighlighterColors.COMMAND_FIELD,
            "COMMAND_FIELD_PREFIX" to ParadoxScriptHighlighterColors.COMMAND_FIELD_PREFIX,
            "DATABASE_OBJECT_TYPE" to ParadoxScriptHighlighterColors.DATABASE_OBJECT_TYPE,
            "DATABASE_OBJECT" to ParadoxScriptHighlighterColors.DATABASE_OBJECT,

            "TAG" to ParadoxScriptHighlighterColors.TAG,
            "MACRO" to ParadoxScriptHighlighterColors.MACRO,
            "PATH_REFERENCE" to ParadoxScriptHighlighterColors.PATH_REFERENCE,
            "SHADER_EFFECT_REFERENCE" to ParadoxScriptHighlighterColors.SHADER_EFFECT_REFERENCE,
            "MESH_LOCATOR_REFERENCE" to ParadoxScriptHighlighterColors.MESH_LOCATOR_REFERENCE,
        )

        val exampleText get() = loadText("/examples/example.colorSettings.txt")
    }

    override fun getDisplayName() = ChronicleBundle.message("script.color.settings.displayName")

    override fun getIcon() = ChronicleIcons.FileTypes.ParadoxScript

    override fun getHighlighter() = SyntaxHighlighterFactory.getSyntaxHighlighter(ParadoxScriptLanguage, null, null)

    override fun getAttributeDescriptors() = Constants.attributeDescriptors

    override fun getColorDescriptors() = Constants.colorDescriptors

    override fun getAdditionalHighlightingTagToDescriptorMap() = Constants.tagToDescriptorMap

    override fun getDemoText() = Constants.exampleText
}
