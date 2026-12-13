package icu.windea.pls.lang.codeInsight.completion

import com.intellij.codeInsight.completion.InsertHandler
import com.intellij.codeInsight.completion.InsertionContext
import com.intellij.codeInsight.lookup.LookupElement
import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.codeInsight.template.TemplateBuilder
import com.intellij.codeInsight.template.TemplateBuilderFactory
import com.intellij.codeInsight.template.TemplateManager
import com.intellij.codeInsight.template.impl.TextExpression
import com.intellij.openapi.command.impl.FinishMarkAction
import com.intellij.openapi.command.impl.StartMarkAction
import com.intellij.openapi.editor.EditorModificationUtil
import com.intellij.openapi.editor.ScrollType
import com.intellij.psi.PsiDocumentManager
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.config.CwtDataTypes
import icu.windea.pls.config.config.CwtConfig
import icu.windea.pls.config.config.CwtMemberConfig
import icu.windea.pls.config.config.CwtPropertyConfig
import icu.windea.pls.config.configExpression.CwtDataExpression
import icu.windea.pls.config.util.CwtConfigManager
import icu.windea.pls.core.castOrNull
import icu.windea.pls.core.codeInsight.template.TemplateEditingFinishedListener
import icu.windea.pls.core.codeInsight.template.buildInlineTemplate
import icu.windea.pls.core.executeWriteCommand
import icu.windea.pls.core.isEscapedCharAt
import icu.windea.pls.core.processChild
import icu.windea.pls.core.quoteIfNeeded
import icu.windea.pls.core.text.QuotePatterns
import icu.windea.pls.lang.ui.clause.ElementDescriptor
import icu.windea.pls.lang.ui.clause.ElementDescriptors
import icu.windea.pls.lang.ui.clause.ElementsContext
import icu.windea.pls.lang.ui.clause.ElementsInfo
import icu.windea.pls.lang.ui.clause.ExpandClauseTemplateDialog
import icu.windea.pls.script.formatter.ParadoxScriptCodeStyleSettings
import icu.windea.pls.script.psi.ParadoxScriptBlock
import icu.windea.pls.script.psi.ParadoxScriptElementFactory
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptValue
import icu.windea.pls.script.text.ParadoxScript

@Suppress("UnstableApiUsage")
object ParadoxClauseTemplateCompletionManager {
    private const val blockFolderText = "{ <generate via template> }"
    private const val blockFolderId = "{$...$}"

    fun buildLookupElement(context: ParadoxCompletionContext, config: CwtConfig<*>, lookupElement: LookupElementBuilder): LookupElementBuilder? {
        if (!ChronicleSettings.getInstance().state.completion.completeWithClauseTemplate) return null

        val entryConfigs = CwtConfigManager.getEntryConfigs(config)
        val insertHandler = getExpandInsertHandler(context, entryConfigs)
        if (insertHandler == null) return null
        val extraTailText = buildString {
            append(" = ").append(blockFolderText)
            if (lookupElement.patchableTailText != null) append(lookupElement.patchableTailText)
        }
        val result = lookupElement
            .withTailText(extraTailText, true)
            .withInsertHandler(insertHandler)
            .withCompletionId(lookupElement.lookupString + " = " + blockFolderId)
            .withPriority(lookupElement.priority)
        return result
    }

    fun buildBlockLookupElement(context: ParadoxCompletionContext, config: CwtConfig<*>): LookupElementBuilder? {
        if (!ChronicleSettings.getInstance().state.completion.completeWithClauseTemplate) return null

        val entryConfigs = CwtConfigManager.getEntryConfigs(config)
        val insertHandler = getExpandInsertHandler(context, entryConfigs) ?: return null
        val extraTailText = blockFolderText
        val result = LookupElementBuilder.create("")
            .withPresentableText(extraTailText)
            .withInsertHandler(insertHandler)
            .withCompletionId(blockFolderId)
            .withPriority(ParadoxCompletionPriorities.keyword)
        return result
    }

    fun getExpandInsertHandler(context: ParadoxCompletionContext, entryConfigs: List<CwtMemberConfig<*>>): InsertHandler<LookupElement>? {
        // 如果补全位置所在的子句为空或者都不精确匹配，显示对话框时默认列出的属性/值应该有数种情况，因此这里需要传入entryConfigs
        // 默认列出且仅允许选择直接的key为常量字符串的属性（忽略需要内联的情况）

        val file = context.parameters.originalFile
        val constantConfigGroupList = mutableListOf<Map<CwtDataExpression, List<CwtMemberConfig<*>>>>()
        val hasRemainList = mutableListOf<Boolean>()
        for (entry in entryConfigs) {
            val constantConfigGroup = entry.configs
                ?.filter { it is CwtPropertyConfig && it.configExpression.type == CwtDataTypes.Constant }
                ?.groupBy { it.configExpression }
                .orEmpty()
            if (constantConfigGroup.isEmpty()) continue // skip
            val configList = entry.configs
                ?.distinctBy { it.configExpression }
                .orEmpty()
            val hasRemain = constantConfigGroup.size != configList.size
            constantConfigGroupList.add(constantConfigGroup)
            hasRemainList.add(hasRemain)
        }
        if (constantConfigGroupList.isEmpty()) return null
        val config = context.config!!
        val propertyName = CwtConfigManager.getEntryName(config)

        val params = Params(
            quoted = context.leftQuoted,
            isKey = context.isKey,
            insertCurlyBraces = true,
        )

        return InsertHandler { c, _ ->
            if (params.isKey == true) {
                applyKeyWithValue(c, params)
            } else {
                applyBlock(c)
            }

            c.laterRunnable = Runnable {
                val project = file.project
                val editor = c.editor
                val descriptorsInfoList = constantConfigGroupList.indices.map { i ->
                    val descriptors = getDescriptors(constantConfigGroupList[i])
                    val hasRemain = hasRemainList[i]
                    ElementsInfo(descriptors, hasRemain)
                }
                val descriptorsContext = ElementsContext(project, editor, propertyName, descriptorsInfoList)

                val dialog = ExpandClauseTemplateDialog(project, editor, descriptorsContext)
                if (!dialog.showAndGet()) return@Runnable

                val descriptors = descriptorsContext.descriptorsInfo.resultDescriptors
                val hasRemain = descriptorsContext.descriptorsInfo.hasRemain

                val multiline = descriptors.size > ChronicleSettings.getInstance().state.completion.clauseTemplate.maxMemberCountInOneLine
                val around = ParadoxScriptCodeStyleSettings.getInstance(file).SPACE_AROUND_PROPERTY_SEPARATOR

                val commandName = ChronicleBundle.message("script.command.expandClauseTemplate.name")
                executeWriteCommand(project, commandName, makeWritable = file) {
                    val documentManager = PsiDocumentManager.getInstance(project)
                    documentManager.commitDocument(editor.document)
                    val caretOffset = editor.caretModel.offset
                    val elementOffset = if (around) caretOffset + 1 else caretOffset
                    val elementAtCaret = file.findElementAt(elementOffset)?.parent as ParadoxScriptValue
                    val clauseText = buildClauseText(descriptors, multiline, around)
                    val clauseElement = ParadoxScriptElementFactory.createValueFromText(project, clauseText)
                    val element = elementAtCaret.replace(clauseElement) as ParadoxScriptBlock
                    documentManager.doPostponedOperationsAndUnblockDocument(editor.document) // 提交文档更改

                    val startAction = StartMarkAction.start(editor, project, commandName)
                    val templateBuilder = TemplateBuilderFactory.getInstance().createTemplateBuilder(element)
                    processTemplateBuilder(templateBuilder, descriptors, element)
                    val textRange = element.textRange
                    val caretMarker = editor.document.createRangeMarker(textRange.startOffset, textRange.endOffset)
                    caretMarker.isGreedyToRight = true
                    editor.caretModel.moveToOffset(textRange.startOffset)
                    val template = templateBuilder.buildInlineTemplate()
                    TemplateManager.getInstance(project).startTemplate(editor, template, TemplateEditingFinishedListener { _, _ ->
                        try {
                            // 如果从句中没有其他可能的元素，将光标移到子句的末尾
                            if (!hasRemain) editor.caretModel.moveToOffset(caretMarker.endOffset)
                            editor.scrollingModel.scrollToCaret(ScrollType.MAKE_VISIBLE)
                        } finally {
                            FinishMarkAction.finish(project, editor, startAction)
                        }
                    })
                }
            }
        }
    }

    data class Params(
        val quoted: Boolean = false,
        val isKey: Boolean? = null,
        val insertCurlyBraces: Boolean = false,
    )

    private fun applyBlock(c: InsertionContext) {
        val spaceWithinBraces = ParadoxScriptCodeStyleSettings.getInstance(c.file).SPACE_WITHIN_BRACES
        val text = if (spaceWithinBraces) "{  }" else "{}"
        val length = if (spaceWithinBraces) text.length - 2 else text.length - 1
        EditorModificationUtil.insertStringAtCaret(c.editor, text, false, true, length)
    }

    fun applyKeyOrValue(c: InsertionContext, params: Params) {
        // `isKey` 如果是 `null`，则表示已经填充的只是键或值的其中一部分
        if (!params.quoted) return
        val editor = c.editor
        val caretOffset = editor.caretModel.offset
        val charsSequence = editor.document.charsSequence
        val rightQuoted = charsSequence.getOrNull(caretOffset) == '"' && !charsSequence.isEscapedCharAt(caretOffset)
        if (rightQuoted) {
            // 在必要时将光标移到右双引号之后
            if (params.isKey != null) editor.caretModel.moveToOffset(caretOffset + 1)
        } else {
            // 插入缺失的右双引号，且在必要时将光标移到右双引号之后
            EditorModificationUtil.insertStringAtCaret(editor, "\"", false, params.isKey != null)
        }
    }

    private fun applyKeyWithValue(c: InsertionContext, params: Params) {
        val editor = c.editor
        applyKeyOrValue(c, params)
        val spaceAroundPropertySeparator = ParadoxScriptCodeStyleSettings.getInstance(c.file).SPACE_AROUND_PROPERTY_SEPARATOR
        val spaceWithinBraces = ParadoxScriptCodeStyleSettings.getInstance(c.file).SPACE_WITHIN_BRACES
        val text = buildString {
            if (spaceAroundPropertySeparator) append(" ")
            append("=")
            if (spaceAroundPropertySeparator) append(" ")
            if (params.insertCurlyBraces) {
                if (spaceWithinBraces) append("{  }") else append("{}")
            }
        }
        val length = if (params.insertCurlyBraces) {
            if (spaceWithinBraces) text.length - 2 else text.length - 1
        } else {
            text.length
        }
        EditorModificationUtil.insertStringAtCaret(editor, text, false, true, length)
    }

    private fun getDescriptors(constantConfigGroup: Map<CwtDataExpression, List<CwtMemberConfig<*>>>): List<ElementDescriptor> {
        val descriptors = mutableListOf<ElementDescriptor>()
        for ((expression, constantConfigs) in constantConfigGroup) {
            if (expression.role.isKey()) {
                val name = expression.expressionString
                val constantValueExpressions = constantConfigs
                    .mapNotNull { it.castOrNull<CwtPropertyConfig>()?.valueExpression?.takeIf { e -> e.type == CwtDataTypes.Constant } }
                val mustBeConstantValue = constantValueExpressions.size == constantConfigs.size
                val value = if (mustBeConstantValue) constantValueExpressions.first().expressionString else ""
                val constantValues = if (constantValueExpressions.isEmpty()) emptyList() else buildList {
                    if (!mustBeConstantValue) add("")
                    constantValueExpressions.forEach { add(it.expressionString) }
                }
                val descriptor = ElementDescriptors.Property(name = name, value = value, constantValues = constantValues)
                descriptors.add(descriptor)
            } else {
                val descriptor = ElementDescriptors.Value(name = expression.expressionString)
                descriptors.add(descriptor)
            }
        }
        return descriptors
    }

    private fun buildClauseText(descriptors: MutableList<ElementDescriptor>, multiline: Boolean, around: Boolean): String {
        return buildString {
            append("{")
            if (multiline) append("\n")
            descriptors.forEach {
                when (it) {
                    is ElementDescriptors.Value -> {
                        append(it.name.quoteIfNeeded(QuotePatterns.ParadoxScript))
                    }
                    is ElementDescriptors.Property -> {
                        append(it.name.quoteIfNeeded(QuotePatterns.ParadoxScript))
                        if (around) append(" ")
                        append(it.separator)
                        if (around) append(" ")
                        append(it.value.ifEmpty { "v" })
                    }
                }
                if (multiline) append("\n") else append(" ")
            }
            append("}")
        }
    }

    private fun processTemplateBuilder(templateBuilder: TemplateBuilder, descriptors: MutableList<ElementDescriptor>, element: ParadoxScriptBlock) {
        var i = 0
        element.processChild { e ->
            if (e is ParadoxScriptProperty || e is ParadoxScriptValue) {
                val descriptor = descriptors[i]
                if (descriptor.editInTemplate) {
                    if (e is ParadoxScriptProperty && descriptor is ElementDescriptors.Property) {
                        val string = if (descriptor.value.isNotEmpty()) descriptor.value.quoteIfNeeded(QuotePatterns.ParadoxScript) else ""
                        val expression = TextExpression(string)
                        templateBuilder.replaceElement(e.propertyValue!!, "${descriptor.name}_$i", expression, true)
                    }
                }
                i++
            }
            true
        }
    }
}
