package icu.windea.pls.ai.context

import icu.windea.pls.lang.util.ParadoxLocaleManager

/**
 * AI 上下文注入器的不可变运行期选项。
 *
 * @property enabled 是否启用上下文注入总开关。
 * @property includeMetadata 是否注入游戏类型、模组名与文件路径等元信息。
 * @property includeKeyNamespaceHints 是否注入本地化键命名空间与常见后缀线索。
 * @property includeNeighborEntries 是否注入同文件邻近条目窗口上下文。
 * @property neighborWindowSize 批次前后各取多少条邻近条目作为窗口上下文。
 * @property includeOtherLocaleReferences 是否注入同一键在其他语言环境中的已有参考文本。
 * @property referenceLocales 优先查询的参考语言环境 ID 列表（如 `l_english`）。
 * @property maxReferenceEntries 单批最多注入多少条跨语言参考文本。
 * @property includeRichTextSyntaxNotes 是否按批次内实际出现的富文本 PSI 节点按需注入语法保留提示。
 * @property includeSyntheticMemory 是否注入上一批次末尾的合成锚点记忆。
 * @property maxMemoryAnchors 最多注入多少对 `(key: 原文 -> 结果)` 合成记忆锚点。
 * @property maxContextChars 上下文片段总字符预算上限。
 * @property maxEstimatedTokens 上下文片段粗略估算 Token 预算上限。
 */
data class AiContextOptions(
    val enabled: Boolean = true,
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
    val maxContextChars: Int = DEFAULT_MAX_CONTEXT_CHARS,
    val maxEstimatedTokens: Int = DEFAULT_MAX_ESTIMATED_TOKENS,
) {
    companion object {
        const val DEFAULT_NEIGHBOR_WINDOW_SIZE: Int = 3
        const val DEFAULT_MAX_REFERENCE_ENTRIES: Int = 5
        const val DEFAULT_MAX_MEMORY_ANCHORS: Int = 3
        const val DEFAULT_MAX_CONTEXT_CHARS: Int = 4_000
        const val DEFAULT_MAX_ESTIMATED_TOKENS: Int = 1_200
        val DEFAULT_REFERENCE_LOCALES: List<String> = listOf(ParadoxLocaleManager.ID_FALLBACK)

        val DEFAULT: AiContextOptions = AiContextOptions()
        val DISABLED: AiContextOptions = AiContextOptions(enabled = false)
    }
}
