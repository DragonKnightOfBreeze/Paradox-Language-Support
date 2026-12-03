package icu.windea.pls.ai.localisation.context

import com.intellij.psi.PsiElement
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.core.truncate
import icu.windea.pls.lang.psi.ParadoxDefinitionElement
import icu.windea.pls.lang.search.ParadoxLocalisationSearch
import icu.windea.pls.lang.search.util.contextSensitive
import icu.windea.pls.lang.search.util.preferLocale
import icu.windea.pls.lang.selectLocale
import icu.windea.pls.lang.util.ParadoxDefinitionManager
import icu.windea.pls.lang.util.ParadoxLocaleManager
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.model.ParadoxLocalisationType

/**
 * 本地化引用解析类上下文贡献者共享的语言优先级解析与文本预览辅助工具。
 */
internal object LocalisationAiContextResolutionSupport {
    private const val MAX_PREVIEW_LENGTH: Int = 220

    /**
     * 按 [LocalisationAiContextOptions.preferPreferredLocaleForReferences] 计算候选语言顺序。
     */
    fun resolveCandidateLocales(request: LocalisationAiContextRequest): List<CwtLocaleConfig> {
        val preferred = ParadoxLocaleManager.getPreferredLocaleConfig()
        val contextLocale = request.targetLocale ?: selectLocale(request.file)
        val result = ArrayList<CwtLocaleConfig>(3)
        if (request.options.preferPreferredLocaleForReferences) {
            result += preferred
            if (contextLocale != null && contextLocale !in result) result += contextLocale
        } else {
            if (contextLocale != null) result += contextLocale
            if (preferred !in result) result += preferred
        }
        val fallback = CwtLocaleConfig.resolveFallback()
        if (fallback !in result) result += fallback
        return result
    }

    /**
     * 按候选语言优先级解析本地化键对应的 [ParadoxLocalisationProperty]。
     *
     * 若候选语言均未命中，则回退匹配任意可用语言下的同名本地化条目。
     */
    fun resolveLocalisationProperty(
        name: String,
        contextElement: PsiElement,
        candidateLocales: List<CwtLocaleConfig>,
    ): ParadoxLocalisationProperty? {
        if (name.isBlank()) return null
        val project = contextElement.project
        val type = ParadoxLocalisationType.resolve(contextElement.containingFile) ?: ParadoxLocalisationType.Normal
        val baseSelector = ParadoxLocalisationSearch.selector(project, contextElement).contextSensitive()
        for (locale in candidateLocales) {
            val selector = ParadoxLocalisationSearch.selector(project, contextElement)
                .contextSensitive()
                .preferLocale(locale)
            ParadoxLocalisationSearch.search(name, selector, type).find()?.let { return it }
        }
        return ParadoxLocalisationSearch.search(name, baseSelector, type).findAll().firstOrNull()
    }

    /**
     * 按候选语言优先级提取定义的相关本地化属性列表。
     */
    fun resolveRelatedLocalisationsWithFallback(
        definition: ParadoxDefinitionElement,
        candidateLocales: List<CwtLocaleConfig>,
    ): List<ParadoxLocalisationProperty> {
        for (locale in candidateLocales) {
            val matched = ParadoxDefinitionManager.getRelatedLocalisations(definition, preferredLocale = locale)
            if (matched.isNotEmpty()) return matched
        }
        return emptyList()
    }

    /**
     * 规范化引用本地化文本的单行预览并做长度截断。
     */
    fun formatPreview(rawText: String, maxLength: Int = MAX_PREVIEW_LENGTH): String {
        return rawText
            .replace("\r\n", "\\n")
            .replace("\n", "\\n")
            .trim()
            .truncate(maxLength)
    }
}
