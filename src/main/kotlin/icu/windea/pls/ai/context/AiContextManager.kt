package icu.windea.pls.ai.context

import com.intellij.openapi.application.smartReadAction
import com.intellij.openapi.diagnostic.debug
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.progress.ProgressManager
import icu.windea.pls.ai.model.AiTokenEstimator

/**
 * 通用 AI 上下文注入编排器。
 *
 * 在只读作用域（[smartReadAction]）内调度所有已启用的 [AiContextContributor]，
 * 完成基于 `dedupKey` 的去重、按 [AiContextSection.order] 与优先级排序，以及总字符/估算 Token 双预算裁剪；
 * 收集完成后立即释放读锁，严禁跨网络 IO 持锁。
 */
object AiContextManager {
    private val logger = logger<AiContextManager>()

    /**
     * 在非阻塞智能读锁（[smartReadAction]）内收集并预算裁剪上下文片段。
     */
    suspend fun collect(
        request: AiContextRequest,
        contributors: List<AiContextContributor> = emptyList(),
        tokenEstimator: AiTokenEstimator = AiTokenEstimator.DEFAULT,
    ): AiContextCollectionResult {
        if (!request.options.enabled) return AiContextCollectionResult.EMPTY
        return smartReadAction(request.project) {
            collectInReadAction(request, contributors, tokenEstimator)
        }
    }

    /**
     * 在当前调用方已持有的读锁作用域内同步收集并预算裁剪上下文片段。
     */
    fun collectInReadAction(
        request: AiContextRequest,
        contributors: List<AiContextContributor> = emptyList(),
        tokenEstimator: AiTokenEstimator = AiTokenEstimator.DEFAULT,
    ): AiContextCollectionResult {
        val options = request.options
        if (!options.enabled) return AiContextCollectionResult.EMPTY
        if (options.maxContextChars <= 0 || options.maxEstimatedTokens <= 0) {
            return AiContextCollectionResult.EMPTY
        }

        val activeContributors = mutableListOf<AiContextContributor>()
        val rawItemCounts = linkedMapOf<String, Int>()
        val rawCharCounts = linkedMapOf<String, Int>()
        val contributorClassNames = linkedMapOf<String, String>()
        val collected = mutableListOf<Pair<String, AiContextItem>>()

        for (contributor in contributors) {
            ProgressManager.checkCanceled()
            if (!contributor.isEnabled(options)) continue
            activeContributors += contributor
            contributorClassNames[contributor.id] = contributor::class.java.simpleName
            val items = contributor.contribute(request).filter { it.content.isNotBlank() }
            rawItemCounts[contributor.id] = items.size
            rawCharCounts[contributor.id] = items.sumOf { it.content.trim().length }
            for (item in items) {
                collected += contributor.id to item
            }
        }

        val activeIds = activeContributors.map { it.id }
        if (collected.isEmpty()) {
            logger.debug {
                "[AI CONTEXT] activeContributors=${formatContributorClassSummary(activeContributors)}, items=0, chars=0, tokens=0, truncated=false"
            }
            return AiContextCollectionResult(
                activeContributorIds = activeIds,
                contributorStats = buildStats(activeContributors, rawItemCounts, rawCharCounts, emptyMap()),
            )
        }

        // 1. 去重：同一 dedupKey 只保留 priority 最小（优先级最高）的片段；同优先级按首次出现保留
        val deduplicated = linkedMapOf<String, Pair<String, AiContextItem>>()
        for (pair in collected) {
            val item = pair.second
            val existing = deduplicated[item.dedupKey]
            if (existing == null || item.priority < existing.second.priority) {
                deduplicated[item.dedupKey] = pair
            }
        }

        // 2. 排序：优先按优先级升序，其次按分区顺序与 ID 稳定排序
        val prioritized = deduplicated.values.sortedWith(
            compareBy<Pair<String, AiContextItem>>({ it.second.priority }, { it.second.section.order }, { it.second.id }),
        )

        // 3. 按总字符数与粗略 Token 预算裁剪
        val accepted = mutableListOf<Pair<String, AiContextItem>>()
        var usedChars = 0
        var usedTokens = 0
        var truncated = false

        for ((sourceContributorId, item) in prioritized) {
            val normalizedContent = item.content.trim()
            if (normalizedContent.isEmpty()) continue
            val separatorChars = if (accepted.isEmpty()) 0 else 2
            val itemTokens = tokenEstimator.estimateTokens(normalizedContent)

            val nextChars = usedChars + separatorChars + normalizedContent.length
            val nextTokens = usedTokens + itemTokens

            if (nextChars <= options.maxContextChars && nextTokens <= options.maxEstimatedTokens) {
                val finalItem = if (normalizedContent == item.content) item else item.copy(content = normalizedContent)
                accepted += sourceContributorId to finalItem
                usedChars = nextChars
                usedTokens = nextTokens
            } else if (accepted.isEmpty()) {
                val clipped = clipToBudget(normalizedContent, options.maxContextChars, options.maxEstimatedTokens, tokenEstimator)
                if (clipped.isNotEmpty()) {
                    accepted += sourceContributorId to item.copy(content = clipped)
                    usedChars = clipped.length
                    usedTokens = tokenEstimator.estimateTokens(clipped)
                }
                truncated = true
            } else {
                truncated = true
            }
        }

        val acceptedCounts = linkedMapOf<String, Int>()
        for ((sourceContributorId, _) in accepted) {
            acceptedCounts[sourceContributorId] = (acceptedCounts[sourceContributorId] ?: 0) + 1
        }
        val stats = buildStats(activeContributors, rawItemCounts, rawCharCounts, acceptedCounts)

        // 4. 输出顺序按 section 排序权重分组后再按 priority 排列，确保提示词结构稳定
        val ordered = accepted.map { it.second }.sortedWith(
            compareBy<AiContextItem>({ it.section.order }, { it.priority }, { it.id }),
        )

        logger.debug {
            "[AI CONTEXT] activeContributors=${formatContributorClassSummary(activeContributors)}, " +
                "items=${ordered.size}/${collected.size}, chars=$usedChars, tokens=$usedTokens, truncated=$truncated"
        }

        return AiContextCollectionResult(
            items = ordered,
            totalChars = usedChars,
            estimatedTokens = usedTokens,
            truncated = truncated,
            activeContributorIds = activeIds,
            contributorStats = stats,
        )
    }

    private fun formatContributorClassSummary(contributors: List<AiContextContributor>): String {
        if (contributors.isEmpty()) return "[]"
        return contributors.joinToString(prefix = "[", postfix = "]") { it::class.java.simpleName }
    }

    private fun buildStats(
        activeContributors: List<AiContextContributor>,
        rawItemCounts: Map<String, Int>,
        rawCharCounts: Map<String, Int>,
        acceptedCounts: Map<String, Int>,
    ): List<AiContextContributorStat> {
        return activeContributors.map { contributor ->
            AiContextContributorStat(
                contributorId = contributor.id,
                contributorClass = contributor::class.java.simpleName,
                itemCount = rawItemCounts[contributor.id] ?: 0,
                charCount = rawCharCounts[contributor.id] ?: 0,
                acceptedCount = acceptedCounts[contributor.id] ?: 0,
            )
        }
    }

    private fun clipToBudget(
        text: String,
        maxChars: Int,
        maxTokens: Int,
        tokenEstimator: AiTokenEstimator,
    ): String {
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
            if (candidate.length <= maxChars && tokenEstimator.estimateTokens(candidate) <= maxTokens) {
                return candidate
            }
            end = (end * 3) / 4
        }
        return ""
    }
}
