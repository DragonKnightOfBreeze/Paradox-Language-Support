package icu.windea.pls.ai.localisation.model

import icu.windea.pls.ai.localisation.validation.LocalisationRichTextValidationResult
import icu.windea.pls.ai.model.AiUsage

/**
 * 单次本地化 AI 处理的汇总统计报告。
 */
data class LocalisationAiSummary(
    val totalCount: Int,
    val processedCount: Int,
    val chunkCount: Int,
    val usage: AiUsage? = null,
    val warnings: List<String> = emptyList(),
    val delimiterWarnings: List<LocalisationRichTextValidationResult> = emptyList(),
) {
    fun hasWarnings(): Boolean {
        return processedCount != totalCount || warnings.isNotEmpty() || delimiterWarnings.isNotEmpty()
    }
}
