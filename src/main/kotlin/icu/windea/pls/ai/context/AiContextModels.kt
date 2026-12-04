package icu.windea.pls.ai.context

import com.intellij.openapi.project.Project

/**
 * 上下文片段在提示词中的逻辑分区开放标识模型。
 *
 * 通用层不预设绑定特定语言的分区枚举，各业务领域可定义自有常量并通过 [order] 控制稳定输出顺序。
 *
 * @property id 分区唯一标识。
 * @property order 分区在提示词中的排序权重（数值越小越靠前）。
 */
data class AiContextSection(
    val id: String,
    val order: Int = 100,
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
 * 提交给 [AiContextManager] 与 [AiContextContributor] 的通用不可变上下文收集请求契约。
 *
 * 特定领域上下文携带的额外状态由具体请求子类型扩展提供。
 */
interface AiContextRequest {
    val project: Project
    val options: AiContextOptions
}

/**
 * 通用 [AiContextRequest] 的默认不可变实现。
 */
data class BasicAiContextRequest(
    override val project: Project,
    override val options: AiContextOptions = AiContextOptions.DEFAULT,
) : AiContextRequest

/**
 * 单个上下文贡献者在本批次中的采集统计，用于审计与调试诊断。
 */
data class AiContextContributorStat(
    val contributorId: String,
    val contributorClass: String,
    val itemCount: Int,
    val charCount: Int,
    val acceptedCount: Int,
)

/**
 * 经 [AiContextManager] 去重、排序与预算裁剪后的上下文收集结果。
 *
 * @property items 最终保留并排好序的上下文片段。
 * @property totalChars 保留片段格式化后的总字符数。
 * @property estimatedTokens 保留片段的粗略估算 Token 数。
 * @property truncated 是否因字符或 Token 预算触发了截断或丢弃。
 * @property activeContributorIds 本批次启用并参与采集的贡献者 ID 列表。
 * @property contributorStats 各活跃贡献者的片段与字符统计明细。
 */
data class AiContextCollectionResult(
    val items: List<AiContextItem> = emptyList(),
    val totalChars: Int = 0,
    val estimatedTokens: Int = 0,
    val truncated: Boolean = false,
    val activeContributorIds: List<String> = emptyList(),
    val contributorStats: List<AiContextContributorStat> = emptyList(),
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
        return selected.joinToString("\n\n") { it.content }
    }

    companion object {
        @JvmField
        val EMPTY: AiContextCollectionResult = AiContextCollectionResult()
    }
}
