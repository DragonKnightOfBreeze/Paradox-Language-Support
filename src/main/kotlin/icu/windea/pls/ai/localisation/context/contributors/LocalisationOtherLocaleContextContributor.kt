package icu.windea.pls.ai.localisation.context.contributors

import icu.windea.pls.ai.context.AiContextItem
import icu.windea.pls.ai.localisation.context.LocalisationAiContextContributor
import icu.windea.pls.ai.localisation.context.LocalisationAiContextOptions
import icu.windea.pls.ai.localisation.context.LocalisationAiContextRequest
import icu.windea.pls.ai.localisation.context.LocalisationAiContextSections
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.core.truncate
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationService
import icu.windea.pls.lang.search.ParadoxLocalisationSearch
import icu.windea.pls.lang.search.util.contextSensitive
import icu.windea.pls.lang.search.util.locale
import icu.windea.pls.lang.selectLocale
import icu.windea.pls.lang.util.ParadoxLocaleManager

/**
 * 注入同一本地化键在其他语言环境中的已有参考文本。
 *
 * 复用 [ParadoxLocalisationManipulationService.searchTextFromLocale] 同源的索引查询机制，
 * 在只读作用域内完成检索，且不改动待处理条目自身的 `newText`。
 *
 * @see ParadoxLocalisationManipulationService.searchTextFromLocale
 */
class LocalisationOtherLocaleContextContributor : LocalisationAiContextContributor() {
    override val id: String = "localisation.other_locale_references"
    override val defaultPriority: Int = 30

    override fun isEnabled(options: LocalisationAiContextOptions): Boolean {
        return options.includeOtherLocaleReferences && options.maxReferenceEntries > 0
    }

    override fun contribute(request: LocalisationAiContextRequest): List<AiContextItem> {
        val maxEntries = request.options.maxReferenceEntries
        if (maxEntries <= 0 || request.batchContexts.isEmpty()) return emptyList()

        val sourceLocaleId = selectLocale(request.file)?.name
        val targetLocaleId = request.targetLocale?.name
        val candidateLocales = resolveCandidateLocales(
            request = request,
            sourceLocaleId = sourceLocaleId,
            targetLocaleId = targetLocaleId,
        )
        if (candidateLocales.isEmpty()) return emptyList()

        val lines = mutableListOf<String>()
        for (context in request.batchContexts) {
            if (lines.size >= maxEntries) break
            val element = context.element?.takeIf { it.isValid } ?: continue
            val type = element.type ?: continue

            for (locale in candidateLocales) {
                if (lines.size >= maxEntries) break
                val selector = ParadoxLocalisationSearch.selector(request.project, element)
                    .contextSensitive()
                    .locale(locale)
                val matched = ParadoxLocalisationSearch.search(context.key, selector, type).find() ?: continue
                val matchedLocaleId = selectLocale(matched)?.name
                if (matchedLocaleId != null && (matchedLocaleId == sourceLocaleId || matchedLocaleId == targetLocaleId)) continue
                val refText = matched.value?.takeIf { it.isNotBlank() && it != context.text } ?: continue
                val preview = refText.replace("\r\n", "\\n").replace("\n", "\\n").truncate(MAX_REFERENCE_TEXT_LENGTH)
                lines += "- [${locale.name}] ${context.key}: \"$preview\""
                break
            }
        }

        if (lines.isEmpty()) return emptyList()

        val content = buildString {
            appendLine("Reference texts in other locales:")
            for (line in lines) {
                appendLine(line)
            }
        }.trimEnd()

        return listOf(
            AiContextItem(
                id = id,
                section = LocalisationAiContextSections.CONTEXT,
                content = content,
                priority = defaultPriority,
            ),
        )
    }

    private fun resolveCandidateLocales(
        request: LocalisationAiContextRequest,
        sourceLocaleId: String?,
        targetLocaleId: String?,
    ): List<CwtLocaleConfig> {
        val seen = hashSetOf<String>()
        val candidates = buildList {
            for (rawId in request.options.referenceLocales) {
                val localeId = rawId.trim()
                if (localeId.isEmpty() || localeId == sourceLocaleId || localeId == targetLocaleId || !seen.add(localeId)) continue
                val config = runCatching { ParadoxLocaleManager.getLocaleConfig(localeId) }.getOrNull()
                    ?: if (localeId == ParadoxLocaleManager.ID_FALLBACK) CwtLocaleConfig.resolveFallback() else null
                if (config != null) add(config)
            }
        }
        if (candidates.size <= 1 || !request.options.preferPreferredLocaleForReferences) {
            return candidates
        }
        val preferredId = ParadoxLocaleManager.getPreferredLocaleConfig().name
        if (preferredId == sourceLocaleId || preferredId == targetLocaleId) return candidates
        val preferredIndex = candidates.indexOfFirst { it.name == preferredId }
        if (preferredIndex <= 0) return candidates
        return buildList(candidates.size) {
            add(candidates[preferredIndex])
            for ((index, config) in candidates.withIndex()) {
                if (index != preferredIndex) add(config)
            }
        }
    }

    companion object {
        private const val MAX_REFERENCE_TEXT_LENGTH = 240

        @JvmField
        val DEFAULT: LocalisationOtherLocaleContextContributor = LocalisationOtherLocaleContextContributor()
    }
}
