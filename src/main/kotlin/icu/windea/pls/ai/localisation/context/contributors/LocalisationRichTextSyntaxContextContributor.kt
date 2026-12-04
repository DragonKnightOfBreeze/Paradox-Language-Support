package icu.windea.pls.ai.localisation.context.contributors

import com.intellij.openapi.progress.ProgressManager
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiRecursiveElementVisitor
import com.intellij.psi.util.elementType
import icu.windea.pls.ai.context.AiContextItem
import icu.windea.pls.ai.localisation.context.LocalisationAiContextContributor
import icu.windea.pls.ai.localisation.context.LocalisationAiContextOptions
import icu.windea.pls.ai.localisation.context.LocalisationAiContextRequest
import icu.windea.pls.ai.localisation.context.LocalisationAiContextSections
import icu.windea.pls.ai.localisation.prompts.LocalisationAiRichTextFeature
import icu.windea.pls.ai.prompts.AiPromptManager
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext
import icu.windea.pls.localisation.psi.ParadoxLocalisationColorfulText
import icu.windea.pls.localisation.psi.ParadoxLocalisationCommand
import icu.windea.pls.localisation.psi.ParadoxLocalisationConceptCommand
import icu.windea.pls.localisation.psi.ParadoxLocalisationElementTypes
import icu.windea.pls.localisation.psi.ParadoxLocalisationIcon
import icu.windea.pls.localisation.psi.ParadoxLocalisationParameter
import icu.windea.pls.localisation.psi.ParadoxLocalisationRichText
import icu.windea.pls.localisation.psi.ParadoxLocalisationTextFormat
import icu.windea.pls.localisation.psi.ParadoxLocalisationTextIcon
import java.util.*

/**
 * 扫描当前批次内实际出现的 [ParadoxLocalisationRichText] PSI 节点，并按需注入对应语法保留规则与最小示例。
 *
 * 仅对批次内真实出现过的结构注入说明；若批次全部为纯文本，则不产生任何语法提示。
 */
class LocalisationRichTextSyntaxContextContributor : LocalisationAiContextContributor() {
    override val id: String = "localisation.rich_text_syntax"
    override val defaultPriority: Int = 15

    override fun isEnabled(options: LocalisationAiContextOptions): Boolean = options.includeRichTextSyntaxNotes

    override fun contribute(request: LocalisationAiContextRequest): List<AiContextItem> {
        val detected = scanFeatures(request.batchContexts)
        if (detected.isEmpty()) return emptyList()

        return detected.map { feature ->
            val snippet = AiPromptManager.load(feature.resourcePath).trim()
            AiContextItem(
                id = "localisation.syntax.${feature.id}",
                section = LocalisationAiContextSections.SYNTAX_NOTES,
                content = snippet,
                priority = defaultPriority + feature.ordinal,
            )
        }
    }

    /**
     * 扫描 [contexts] 中实际出现的富文本 PSI 节点类型，返回按声明顺序排列的集合。
     *
     * 需在只读作用域内调用。
     */
    fun scanFeatures(contexts: Collection<ParadoxLocalisationManipulationContext>): Set<LocalisationAiRichTextFeature> {
        if (contexts.isEmpty()) return emptySet()
        val found = EnumSet.noneOf(LocalisationAiRichTextFeature::class.java)
        val totalFeatures = LocalisationAiRichTextFeature.entries.size

        val visitor = object : PsiRecursiveElementVisitor() {
            override fun visitElement(element: PsiElement) {
                ProgressManager.checkCanceled()
                when (element) {
                    is ParadoxLocalisationColorfulText -> found += LocalisationAiRichTextFeature.COLORFUL_TEXT
                    is ParadoxLocalisationParameter -> found += LocalisationAiRichTextFeature.PARAMETER
                    is ParadoxLocalisationCommand -> found += LocalisationAiRichTextFeature.COMMAND
                    is ParadoxLocalisationIcon -> found += LocalisationAiRichTextFeature.ICON
                    is ParadoxLocalisationConceptCommand -> found += LocalisationAiRichTextFeature.CONCEPT_COMMAND
                    is ParadoxLocalisationTextFormat -> found += LocalisationAiRichTextFeature.TEXT_FORMAT
                    is ParadoxLocalisationTextIcon -> found += LocalisationAiRichTextFeature.TEXT_ICON
                    else -> when (element.elementType) {
                        ParadoxLocalisationElementTypes.COLORFUL_TEXT_END -> found += LocalisationAiRichTextFeature.COLORFUL_TEXT
                        ParadoxLocalisationElementTypes.TEXT_FORMAT_END -> found += LocalisationAiRichTextFeature.TEXT_FORMAT
                    }
                }
                if (found.size < totalFeatures) {
                    super.visitElement(element)
                }
            }
        }

        for (context in contexts) {
            ProgressManager.checkCanceled()
            if (found.size >= totalFeatures) break
            val propertyValue = context.element?.takeIf { it.isValid }?.propertyValue ?: continue
            val root = propertyValue.tokenElement ?: propertyValue
            root.accept(visitor)
        }

        return found
    }

    companion object {
        @JvmField
        val DEFAULT: LocalisationRichTextSyntaxContextContributor = LocalisationRichTextSyntaxContextContributor()
    }
}
