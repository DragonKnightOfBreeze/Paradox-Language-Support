package icu.windea.pls.ai.localisation.context.contributors

import icu.windea.pls.ai.context.AiContextItem
import icu.windea.pls.ai.localisation.context.LocalisationAiContextContributor
import icu.windea.pls.ai.localisation.context.LocalisationAiContextOptions
import icu.windea.pls.ai.localisation.context.LocalisationAiContextRequest
import icu.windea.pls.ai.localisation.context.LocalisationAiContextSections
import icu.windea.pls.core.truncate
import icu.windea.pls.lang.manipulation.ParadoxLocalisationFileManipulationService
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile

/**
 * 注入同文件中位于当前批次前后的邻近本地化条目窗口，以辅助术语与语气保持连贯。
 */
class LocalisationNeighborContextContributor : LocalisationAiContextContributor() {
    override val id: String = "localisation.neighbor_entries"
    override val defaultPriority: Int = 40

    override fun isEnabled(options: LocalisationAiContextOptions): Boolean {
        return options.includeNeighborEntries && options.neighborWindowSize > 0
    }

    override fun contribute(request: LocalisationAiContextRequest): List<AiContextItem> {
        val windowSize = request.options.neighborWindowSize
        if (windowSize <= 0 || request.batchContexts.isEmpty()) return emptyList()

        val batchKeys = request.batchContexts.mapTo(hashSetOf()) { it.key }
        val (before, after) = collectFromAllContexts(request, batchKeys, windowSize)
            .let { (b, a) ->
                if (b.isNotEmpty() || a.isNotEmpty()) b to a
                else collectFromPsiFile(request, batchKeys, windowSize)
            }

        if (before.isEmpty() && after.isEmpty()) return emptyList()

        val content = buildString {
            appendLine("Adjacent entries in the same file (for context only, do NOT output these):")
            for ((key, text) in before) {
                appendLine("- [before] $key: \"${normalizePreview(text)}\"")
            }
            for ((key, text) in after) {
                appendLine("- [after] $key: \"${normalizePreview(text)}\"")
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

    private fun collectFromAllContexts(
        request: LocalisationAiContextRequest,
        batchKeys: Set<String>,
        windowSize: Int,
    ): Pair<List<Pair<String, String>>, List<Pair<String, String>>> {
        val all = request.allContexts
        if (all.isEmpty()) return emptyList<Pair<String, String>>() to emptyList()

        val matchedIndices = all.indices.filter { all[it].key in batchKeys }
        if (matchedIndices.isEmpty()) return emptyList<Pair<String, String>>() to emptyList()

        val firstIdx = matchedIndices.first()
        val lastIdx = matchedIndices.last()

        val before = buildList {
            for (i in (firstIdx - 1) downTo 0) {
                val item = all[i]
                if (item.key in batchKeys) continue
                add(item.key to item.text)
                if (size >= windowSize) break
            }
        }.asReversed()

        val after = buildList {
            for (i in (lastIdx + 1) until all.size) {
                val item = all[i]
                if (item.key in batchKeys) continue
                add(item.key to item.text)
                if (size >= windowSize) break
            }
        }

        return before to after
    }

    private fun collectFromPsiFile(
        request: LocalisationAiContextRequest,
        batchKeys: Set<String>,
        windowSize: Int,
    ): Pair<List<Pair<String, String>>, List<Pair<String, String>>> {
        val locFile = request.file as? ParadoxLocalisationFile ?: return emptyList<Pair<String, String>>() to emptyList()
        val entries = ParadoxLocalisationFileManipulationService.localisations(locFile)
            .mapNotNull { prop ->
                val value = prop.value ?: return@mapNotNull null
                prop.name to value
            }
            .toList()
        if (entries.isEmpty()) return emptyList<Pair<String, String>>() to emptyList()

        val matchedIndices = entries.indices.filter { entries[it].first in batchKeys }
        if (matchedIndices.isEmpty()) return emptyList<Pair<String, String>>() to emptyList()

        val firstIdx = matchedIndices.first()
        val lastIdx = matchedIndices.last()

        val before = buildList {
            for (i in (firstIdx - 1) downTo 0) {
                val (key, text) = entries[i]
                if (key in batchKeys) continue
                add(key to text)
                if (size >= windowSize) break
            }
        }.asReversed()

        val after = buildList {
            for (i in (lastIdx + 1) until entries.size) {
                val (key, text) = entries[i]
                if (key in batchKeys) continue
                add(key to text)
                if (size >= windowSize) break
            }
        }

        return before to after
    }

    private fun normalizePreview(text: String): String {
        return text.replace("\r\n", "\\n").replace("\n", "\\n").truncate(MAX_NEIGHBOR_TEXT_LENGTH)
    }

    companion object {
        private const val MAX_NEIGHBOR_TEXT_LENGTH = 180

        @JvmField
        val DEFAULT: LocalisationNeighborContextContributor = LocalisationNeighborContextContributor()
    }
}
