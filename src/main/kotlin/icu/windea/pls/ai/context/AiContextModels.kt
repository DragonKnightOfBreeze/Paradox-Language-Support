package icu.windea.pls.ai.context

import com.intellij.openapi.project.Project
import com.intellij.psi.PsiFile
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext

/**
 * 上下文片段在提示词中的逻辑分区。
 */
enum class AiContextSection {
    /** 游戏类型、模组与文件等基础元信息。 */
    METADATA,

    /** 键命名空间、同文件邻近条目与跨语言参考等语境上下文。 */
    CONTEXT,

    /** 按需扫描得到的富文本语法保留规则与示例。 */
    SYNTAX_NOTES,

    /** 上一批次末尾的 `(key: 原文 -> 结果)` 合成锚点记忆。 */
    MEMORY,
}

/**
 * 上一批次产出的本地化对齐锚点，用于跨批次合成记忆注入。
 *
 * @property key 本地化键名。
 * @property sourceText 本批次送入模型前的原文文本。
 * @property resultText 模型返回并经校验后的结果文本。
 */
data class AiContextMemoryAnchor(
    val key: String,
    val sourceText: String,
    val resultText: String,
)

/**
 * 单个 [AiContextContributor] 产出的标准化上下文片段。
 *
 * @property id 片段唯一标识符。
 * @property section 所属提示词逻辑分区。
 * @property content 片段正文内容。
 * @property priority 调度优先级（数值越小优先级越高，预算不足时优先保留）。
 * @property dedupKey 去重键；相同键只保留优先级更高（数值更小）的片段。
 */
data class AiContextItem(
    val id: String,
    val section: AiContextSection,
    val content: String,
    val priority: Int = 100,
    val dedupKey: String = id,
)

/**
 * 提交给 [AiContextManager] 与 [AiContextContributor] 的不可变上下文收集请求。
 *
 * @property project 当前 IntelliJ 项目实例。
 * @property file 当前处理的本地化 PSI 文件。
 * @property allContexts 本次任务待处理的全部条目列表。
 * @property batchContexts 当前分块正在处理的条目子集。
 * @property targetLocale 目标语言环境（翻译场景下提供，润色场景可为 `null`）。
 * @property memoryAnchors 来自上一批次末尾的合成记忆锚点。
 * @property options 上下文开关与预算选项。
 */
data class AiContextRequest(
    val project: Project,
    val file: PsiFile,
    val allContexts: List<ParadoxLocalisationManipulationContext>,
    val batchContexts: List<ParadoxLocalisationManipulationContext>,
    val targetLocale: CwtLocaleConfig? = null,
    val memoryAnchors: List<AiContextMemoryAnchor> = emptyList(),
    val options: AiContextOptions = AiContextOptions.DEFAULT,
)

/**
 * 经 [AiContextManager] 去重、排序与预算裁剪后的上下文收集结果。
 *
 * @property items 最终保留并排好序的上下文片段。
 * @property totalChars 保留片段格式化后的总字符数。
 * @property estimatedTokens 保留片段的粗略估算 Token 数。
 * @property truncated 是否因字符或 Token 预算触发了截断或丢弃。
 */
data class AiContextCollectionResult(
    val items: List<AiContextItem>,
    val totalChars: Int,
    val estimatedTokens: Int,
    val truncated: Boolean = false,
) {
    /** 返回属于指定 [sections] 的所有上下文片段。 */
    fun itemsFor(vararg sections: AiContextSection): List<AiContextItem> {
        if (sections.isEmpty()) return emptyList()
        val set = sections.toSet()
        return items.filter { it.section in set }
    }

    /** 将指定 [sections] 内的片段格式化为文本；若无匹配片段则返回空字符串。 */
    fun formatSections(vararg sections: AiContextSection): String {
        val selected = itemsFor(*sections)
        if (selected.isEmpty()) return ""
        return selected.joinToString("\n\n") { it.content.trim() }.trim()
    }

    /** 用于填充 `<context>` 区块的上下文正文（含元信息、语境参考与合成记忆）。 */
    val contextText: String
        get() = formatSections(AiContextSection.METADATA, AiContextSection.CONTEXT, AiContextSection.MEMORY)

    /** 用于填充 `<syntax_notes>` 区块的按需富文本语法提示正文。 */
    val syntaxNotesText: String
        get() = formatSections(AiContextSection.SYNTAX_NOTES)

    companion object {
        val EMPTY: AiContextCollectionResult = AiContextCollectionResult(
            items = emptyList(),
            totalChars = 0,
            estimatedTokens = 0,
            truncated = false,
        )
    }
}
