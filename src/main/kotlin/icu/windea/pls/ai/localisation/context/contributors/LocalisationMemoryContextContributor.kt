package icu.windea.pls.ai.localisation.context.contributors

import icu.windea.pls.ai.context.AiContextItem
import icu.windea.pls.ai.localisation.context.LocalisationAiContextContributor
import icu.windea.pls.ai.localisation.context.LocalisationAiContextOptions
import icu.windea.pls.ai.localisation.context.LocalisationAiContextRequest
import icu.windea.pls.ai.localisation.context.LocalisationAiContextSections
import icu.windea.pls.core.truncate

/**
 * 将上一批次末尾若干对 `(key: 原文 -> 结果)` 合成锚点作为可控上下文片段注入。
 *
 * 替代旧版仅保留用户输入且存在 `memorySize=0` 边界异常的 `MessageWindowChatMemory`，
 * 帮助模型在跨批次处理时保持术语、人称与格式一致。
 */
class LocalisationMemoryContextContributor : LocalisationAiContextContributor() {
    override val id: String = "localisation.synthetic_memory"
    override val defaultPriority: Int = 25

    override fun isEnabled(options: LocalisationAiContextOptions): Boolean {
        return options.includeSyntheticMemory && options.maxMemoryAnchors > 0
    }

    override fun contribute(request: LocalisationAiContextRequest): List<AiContextItem> {
        val maxAnchors = request.options.maxMemoryAnchors
        if (maxAnchors <= 0 || request.memoryAnchors.isEmpty()) return emptyList()

        val anchors = request.memoryAnchors.takeLast(maxAnchors)
        val content = buildString {
            appendLine("Previous batch reference pairs (for consistency only, do NOT re-output these):")
            for (anchor in anchors) {
                val src = normalizePreview(anchor.sourceText)
                val dst = normalizePreview(anchor.resultText)
                appendLine("- ${anchor.key}: \"$src\" -> \"$dst\"")
            }
        }.trimEnd()

        return listOf(
            AiContextItem(
                id = id,
                section = LocalisationAiContextSections.MEMORY,
                content = content,
                priority = defaultPriority,
            ),
        )
    }

    private fun normalizePreview(text: String): String {
        return text.replace("\r\n", "\\n").replace("\n", "\\n").truncate(MAX_ANCHOR_TEXT_LENGTH)
    }

    companion object {
        private const val MAX_ANCHOR_TEXT_LENGTH = 180

        @JvmField
        val DEFAULT: LocalisationMemoryContextContributor = LocalisationMemoryContextContributor()
    }
}
