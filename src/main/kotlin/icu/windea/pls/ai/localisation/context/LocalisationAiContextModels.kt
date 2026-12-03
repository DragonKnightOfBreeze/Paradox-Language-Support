package icu.windea.pls.ai.localisation.context

import com.intellij.openapi.project.Project
import com.intellij.psi.PsiFile
import icu.windea.pls.ai.context.AiContextContributor
import icu.windea.pls.ai.context.AiContextItem
import icu.windea.pls.ai.context.AiContextOptions
import icu.windea.pls.ai.context.AiContextRequest
import icu.windea.pls.ai.context.AiContextSection
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext
import icu.windea.pls.lang.util.ParadoxLocaleManager

/**
 * 本地化领域专用的 [AiContextSection] 常量定义。
 */
object LocalisationAiContextSections {
    @JvmField val METADATA = AiContextSection("metadata", order = 10)
    @JvmField val CONTEXT = AiContextSection("context", order = 20)
    @JvmField val SYNTAX_NOTES = AiContextSection("syntax_notes", order = 30)
    @JvmField val MEMORY = AiContextSection("memory", order = 40)
}

/**
 * 上一批次产出的本地化对齐锚点，用于跨批次合成记忆注入。
 */
data class LocalisationAiMemoryAnchor(
    val key: String,
    val sourceText: String,
    val resultText: String,
)

/**
 * 本地化上下文注入器的不可变运行期选项。
 */
data class LocalisationAiContextOptions(
    override val enabled: Boolean = true,
    val includeMetadata: Boolean = true,
    val includeKeyNamespaceHints: Boolean = true,
    val includeNeighborEntries: Boolean = true,
    val neighborWindowSize: Int = DEFAULT_NEIGHBOR_WINDOW_SIZE,
    val includeOtherLocaleReferences: Boolean = true,
    val referenceLocales: List<String> = DEFAULT_REFERENCE_LOCALES,
    val maxReferenceEntries: Int = DEFAULT_MAX_REFERENCE_ENTRIES,
    val includeRichTextSyntaxNotes: Boolean = true,
    val includeSyntheticMemory: Boolean = true,
    val maxMemoryAnchors: Int = DEFAULT_MAX_MEMORY_ANCHORS,
    val includeParameterResolutions: Boolean = true,
    val includeConceptResolutions: Boolean = true,
    val maxResolutionDepth: Int = DEFAULT_MAX_RESOLUTION_DEPTH,
    val maxResolvedReferences: Int = DEFAULT_MAX_RESOLVED_REFERENCES,
    val preferPreferredLocaleForReferences: Boolean = true,
    override val maxContextChars: Int = AiContextOptions.DEFAULT_MAX_CONTEXT_CHARS,
    override val maxEstimatedTokens: Int = AiContextOptions.DEFAULT_MAX_ESTIMATED_TOKENS,
) : AiContextOptions {
    companion object {
        const val DEFAULT_NEIGHBOR_WINDOW_SIZE: Int = 3
        const val DEFAULT_MAX_REFERENCE_ENTRIES: Int = 5
        const val DEFAULT_MAX_MEMORY_ANCHORS: Int = 3
        const val DEFAULT_MAX_RESOLUTION_DEPTH: Int = 2
        const val DEFAULT_MAX_RESOLVED_REFERENCES: Int = 8
        val DEFAULT_REFERENCE_LOCALES: List<String> = listOf(ParadoxLocaleManager.ID_FALLBACK)

        @JvmField val DEFAULT: LocalisationAiContextOptions = LocalisationAiContextOptions()
        @JvmField val DISABLED: LocalisationAiContextOptions = LocalisationAiContextOptions(enabled = false)
    }
}

/**
 * 提交给本地化 [AiContextContributor] 的不可变上下文收集请求。
 */
data class LocalisationAiContextRequest(
    override val project: Project,
    val file: PsiFile,
    val allContexts: List<ParadoxLocalisationManipulationContext>,
    val batchContexts: List<ParadoxLocalisationManipulationContext>,
    val targetLocale: CwtLocaleConfig? = null,
    val memoryAnchors: List<LocalisationAiMemoryAnchor> = emptyList(),
    override val options: LocalisationAiContextOptions = LocalisationAiContextOptions.DEFAULT,
) : AiContextRequest

/**
 * 本地化领域上下文贡献者公共契约。
 *
 * 在通用 [AiContextContributor] 之上完成 [LocalisationAiContextOptions] 与 [LocalisationAiContextRequest] 类型收敛，
 * 避免各贡献者实现类重复编写类型判断。
 */
abstract class LocalisationAiContextContributorBase : AiContextContributor {
    override fun isEnabled(options: AiContextOptions): Boolean {
        val locOptions = options as? LocalisationAiContextOptions ?: return false
        return isEnabled(locOptions)
    }

    override fun contribute(request: AiContextRequest): List<AiContextItem> {
        val locRequest = request as? LocalisationAiContextRequest ?: return emptyList()
        return contribute(locRequest)
    }

    protected abstract fun isEnabled(options: LocalisationAiContextOptions): Boolean

    protected abstract fun contribute(request: LocalisationAiContextRequest): List<AiContextItem>
}

/**
 * 本地化上下文贡献者默认组件组合。
 */
object LocalisationAiContextContributors {
    val DEFAULT: List<AiContextContributor> = listOf(
        LocalisationMetadataContextContributor.DEFAULT,
        LocalisationRichTextSyntaxContextContributor.DEFAULT,
        LocalisationKeyNamespaceContextContributor.DEFAULT,
        LocalisationMemoryContextContributor.DEFAULT,
        LocalisationOtherLocaleContextContributor.DEFAULT,
        LocalisationParameterResolutionContextContributor.DEFAULT,
        LocalisationConceptResolutionContextContributor.DEFAULT,
        LocalisationNeighborContextContributor.DEFAULT,
    )
}
