package icu.windea.pls.ai.context

import com.intellij.openapi.application.smartReadAction
import com.intellij.openapi.progress.ProgressManager
import icu.windea.pls.ai.model.AiTokenEstimator

/**
 * AI 上下文注入编排器。
 *
 * 在只读作用域（[smartReadAction]）内调度所有已启用的 [AiContextContributor]，
 * 完成基于 `dedupKey` 的去重、按优先级与逻辑分区的稳定排序，以及总字符与估算 Token 双预算裁剪；
 * 收集完成后立即释放读锁，严禁跨网络 IO 持锁。
 */
object AiContextManager {
    val DEFAULT_CONTRIBUTORS: List<AiContextContributor> = listOf(
        LocalisationMetadataContextContributor,
        LocalisationRichTextSyntaxContextContributor,
        LocalisationKeyNamespaceContextContributor,
        SyntheticMemoryContextContributor,
        LocalisationOtherLocaleContextContributor,
        LocalisationNeighborContextContributor,
    )

    /**
     * 在非阻塞智能读锁（[smartReadAction]）内收集并预算裁剪上下文片段。
     */
    suspend fun collect(
        request: AiContextRequest,
        contributors: List<AiContextContributor> = DEFAULT_CONTRIBUTORS,
    ): AiContextCollectionResult {
        if (!request.options.enabled) return AiContextCollectionResult.EMPTY
        return smartReadAction(request.project) {
            collectInReadAction(request, contributors)
        }
    }

    /**
     * 在当前调用方已持有的读锁作用域内同步收集并预算裁剪上下文片段。
     */
    fun collectInReadAction(
        request: AiContextRequest,
        contributors: List<AiContextContributor> = DEFAULT_CONTRIBUTORS,
    ): AiContextCollectionResult {
        val options = request.options
        if (!options.enabled) return AiContextCollectionResult.EMPTY
        if (options.maxContextChars <= 0 || options.maxEstimatedTokens <= 0) {
            return AiContextCollectionResult.EMPTY
        }

        val collected = mutableListOf<AiContextItem>()
        for (contributor in contributors) {
            ProgressManager.checkCanceled()
            if (!contributor.isEnabled(options)) continue
            val items = contributor.contribute(request)
            for (item in items) {
                if (item.content.isNotBlank()) {
                    collected += item
                }
            }
        }
        if (collected.isEmpty()) return AiContextCollectionResult.EMPTY

        // 1. 去重：同一 dedupKey 只保留 priority 最小（优先级最高）的片段；同优先级按首次出现保留
        val deduplicated = linkedMapOf<String, AiContextItem>()
        for (item in collected) {
            val existing = deduplicated[item.dedupKey]
            if (existing == null || item.priority < existing.priority) {
                deduplicated[item.dedupKey] = item
            }
        }

        // 2. 排序：优先按优先级升序，其次按分区顺序与 ID 稳定排序
        val prioritized = deduplicated.values.sortedWith(
            compareBy<AiContextItem>({ it.priority }, { it.section.ordinal }, { it.id }),
        )

        // 3. 按总字符数与粗略 Token 预算裁剪
        val accepted = mutableListOf<AiContextItem>()
        var usedChars = 0
        var usedTokens = 0
        var truncated = false

        for (item in prioritized) {
            val normalizedContent = item.content.trim()
            if (normalizedContent.isEmpty()) continue
            val separatorChars = if (accepted.isEmpty()) 0 else 2
            val itemTokens = AiTokenEstimator.estimateTokens(normalizedContent)

            val nextChars = usedChars + separatorChars + normalizedContent.length
            val nextTokens = usedTokens + itemTokens

            if (nextChars <= options.maxContextChars && nextTokens <= options.maxEstimatedTokens) {
                accepted += if (normalizedContent == item.content) item else item.copy(content = normalizedContent)
                usedChars = nextChars
                usedTokens = nextTokens
            } else if (accepted.isEmpty()) {
                // 若最高优先级单条片段本身超出预算，则对其正文做安全截断，避免整批上下文完全退化为空
                val clipped = clipToBudget(normalizedContent, options.maxContextChars, options.maxEstimatedTokens)
                if (clipped.isNotEmpty()) {
                    accepted += item.copy(content = clipped)
                    usedChars = clipped.length
                    usedTokens = AiTokenEstimator.estimateTokens(clipped)
                }
                truncated = true
            } else {
                truncated = true
            }
        }

        if (accepted.isEmpty()) {
            return AiContextCollectionResult(
                items = emptyList(),
                totalChars = 0,
                estimatedTokens = 0,
                truncated = truncated,
            )
        }

        // 4. 输出顺序按 section 分组后再按 priority 排列，确保提示词结构稳定
        val ordered = accepted.sortedWith(
            compareBy<AiContextItem>({ it.section.ordinal }, { it.priority }, { it.id }),
        )
        return AiContextCollectionResult(
            items = ordered,
            totalChars = usedChars,
            estimatedTokens = usedTokens,
            truncated = truncated,
        )
    }

    private fun clipToBudget(text: String, maxChars: Int, maxTokens: Int): String {
        if (maxChars <= 0 || maxTokens <= 0) return ""
        val suffix = "..."
        val charLimit = minOf(text.length, maxChars)
        var end = charLimit
        while (end > 0) {
            val candidate = if (end < text.length && end > suffix.length) {
                text.substring(0, end - suffix.length).trimEnd() + suffix
            } else {
                text.substring(0, end).trimEnd()
            }
            if (candidate.length <= maxChars && AiTokenEstimator.estimateTokens(candidate) <= maxTokens) {
                return candidate
            }
            end = (end * 3) / 4
        }
        return ""
    }
}
