package icu.windea.pls.ai.localisation.context.contributors

import icu.windea.pls.ai.context.AiContextItem
import icu.windea.pls.ai.localisation.context.LocalisationAiContextContributor
import icu.windea.pls.ai.localisation.context.LocalisationAiContextOptions
import icu.windea.pls.ai.localisation.context.LocalisationAiContextRequest
import icu.windea.pls.ai.localisation.context.LocalisationAiContextSections

/**
 * 基于当前批次本地化键名提取命名空间前缀与常见后缀语义线索。
 */
class LocalisationKeyNamespaceContextContributor : LocalisationAiContextContributor() {
    override val id: String = "localisation.key_namespace"
    override val defaultPriority: Int = 20

    override fun isEnabled(options: LocalisationAiContextOptions): Boolean = options.includeKeyNamespaceHints

    override fun contribute(request: LocalisationAiContextRequest): List<AiContextItem> {
        if (request.batchContexts.isEmpty()) return emptyList()

        val prefixCounts = linkedMapOf<String, Int>()
        val detectedSuffixes = linkedMapOf<String, String>()

        for (context in request.batchContexts) {
            val key = context.key
            extractPrefix(key)?.let { prefix ->
                prefixCounts[prefix] = (prefixCounts[prefix] ?: 0) + 1
            }
            val lower = key.lowercase()
            for ((suffix, hint) in suffixHints) {
                if (lower.endsWith(suffix) && lower.length > suffix.length) {
                    detectedSuffixes.putIfAbsent(suffix, hint)
                    break
                }
            }
        }

        val significantPrefixes = prefixCounts.entries
            .filter { it.value >= 2 || prefixCounts.size <= 3 }
            .sortedByDescending { it.value }
            .take(MAX_PREFIX_HINTS)

        if (significantPrefixes.isEmpty() && detectedSuffixes.isEmpty()) return emptyList()

        val content = buildString {
            appendLine("Key naming clues:")
            if (significantPrefixes.isNotEmpty()) {
                val formatted = significantPrefixes.joinToString(", ") { "${it.key} (${it.value})" }
                appendLine("- Key namespaces/prefixes: $formatted")
            }
            if (detectedSuffixes.isNotEmpty()) {
                val formatted = detectedSuffixes.entries.joinToString(", ") { "`${it.key}` -> ${it.value}" }
                appendLine("- Key suffix roles: $formatted")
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

    private fun extractPrefix(key: String): String? {
        val dotIndex = key.indexOf('.')
        if (dotIndex > 0) return key.substring(0, dotIndex) + ".*"
        val underscoreIndex = key.indexOf('_')
        if (underscoreIndex > 0) return key.substring(0, underscoreIndex) + "_*"
        return null
    }

    companion object {
        private const val MAX_PREFIX_HINTS = 5

        private val suffixHints = listOf(
            "_description" to "description / flavor text",
            "_desc" to "description / flavor text",
            "_tooltip" to "UI tooltip",
            "_tt" to "UI tooltip",
            "_effects" to "effect summary",
            "_effect" to "effect summary",
            "_title" to "title / heading",
            "_name" to "display name",
            "_plural" to "plural noun form",
            "_adjective" to "adjective form",
            "_adj" to "adjective form",
            "_flavor" to "flavor text",
            "_warning" to "warning message",
            "_alert" to "alert notification",
            "_intro" to "narrative intro",
            "_outro" to "narrative outro",
        )

        @JvmField
        val DEFAULT: LocalisationKeyNamespaceContextContributor = LocalisationKeyNamespaceContextContributor()
    }
}
