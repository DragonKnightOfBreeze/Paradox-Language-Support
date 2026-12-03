package icu.windea.pls.ai.localisation.context

import com.intellij.openapi.progress.ProgressManager
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiRecursiveElementVisitor
import com.intellij.psi.util.elementType
import icu.windea.pls.ai.context.AiContextItem
import icu.windea.pls.ai.prompts.AiPromptLoader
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
import java.util.EnumSet

/**
 * 可在 Paradox 本地化文本中出现的富文本语法特性枚举。
 */
enum class LocalisationRichTextFeature(
    val id: String,
    val resourcePath: String,
) {
    COLORFUL_TEXT("colorful_text", "/prompts/localisation/syntax/colorful-text.md"),
    PARAMETER("parameter", "/prompts/localisation/syntax/parameter.md"),
    COMMAND("command", "/prompts/localisation/syntax/command.md"),
    ICON("icon", "/prompts/localisation/syntax/icon.md"),
    CONCEPT_COMMAND("concept_command", "/prompts/localisation/syntax/concept-command.md"),
    TEXT_FORMAT("text_format", "/prompts/localisation/syntax/text-format.md"),
    TEXT_ICON("text_icon", "/prompts/localisation/syntax/text-icon.md"),
}

/**
 * 扫描当前批次内实际出现的 [ParadoxLocalisationRichText] PSI 节点，并按需注入对应语法保留规则与最小示例。
 *
 * 仅对批次内真实出现过的结构注入说明；若批次全部为纯文本，则不产生任何语法提示。
 */
class LocalisationRichTextSyntaxContextContributor(
    private val promptLoader: AiPromptLoader = AiPromptLoader.DEFAULT,
) : LocalisationAiContextContributorBase() {
    override val id: String = "localisation.rich_text_syntax"
    override val defaultPriority: Int = 15

    override fun isEnabled(options: LocalisationAiContextOptions): Boolean = options.includeRichTextSyntaxNotes

    override fun contribute(request: LocalisationAiContextRequest): List<AiContextItem> {
        val detected = scanFeatures(request.batchContexts)
        if (detected.isEmpty()) return emptyList()

        return detected.map { feature ->
            val snippet = promptLoader.load(feature.resourcePath).trim()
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
    fun scanFeatures(contexts: Collection<ParadoxLocalisationManipulationContext>): Set<LocalisationRichTextFeature> {
        if (contexts.isEmpty()) return emptySet()
        val found = EnumSet.noneOf(LocalisationRichTextFeature::class.java)
        val totalFeatures = LocalisationRichTextFeature.entries.size

        val visitor = object : PsiRecursiveElementVisitor() {
            override fun visitElement(element: PsiElement) {
                ProgressManager.checkCanceled()
                when (element) {
                    is ParadoxLocalisationColorfulText -> found += LocalisationRichTextFeature.COLORFUL_TEXT
                    is ParadoxLocalisationParameter -> found += LocalisationRichTextFeature.PARAMETER
                    is ParadoxLocalisationCommand -> found += LocalisationRichTextFeature.COMMAND
                    is ParadoxLocalisationIcon -> found += LocalisationRichTextFeature.ICON
                    is ParadoxLocalisationConceptCommand -> found += LocalisationRichTextFeature.CONCEPT_COMMAND
                    is ParadoxLocalisationTextFormat -> found += LocalisationRichTextFeature.TEXT_FORMAT
                    is ParadoxLocalisationTextIcon -> found += LocalisationRichTextFeature.TEXT_ICON
                    else -> when (element.elementType) {
                        ParadoxLocalisationElementTypes.COLORFUL_TEXT_END -> found += LocalisationRichTextFeature.COLORFUL_TEXT
                        ParadoxLocalisationElementTypes.TEXT_FORMAT_END -> found += LocalisationRichTextFeature.TEXT_FORMAT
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
