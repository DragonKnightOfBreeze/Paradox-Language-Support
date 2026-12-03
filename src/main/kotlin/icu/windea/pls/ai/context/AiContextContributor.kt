package icu.windea.pls.ai.context

/**
 * 显式、无状态的 AI 上下文贡献者组件契约。
 *
 * 所有实现应在只读作用域内基于不可变的 [AiContextRequest] 收集上下文片段，
 * 严禁在实现内部持有可变状态或执行任何网络/外部进程 IO。
 */
interface AiContextContributor {
    /** 贡献者唯一标识。 */
    val id: String

    /** 默认调度优先级（数值越小越优先保留）。 */
    val defaultPriority: Int get() = 100

    /** 根据 [options] 判断当前贡献者是否启用。 */
    fun isEnabled(options: AiContextOptions): Boolean

    /** 在读锁作用域内产出上下文片段列表。 */
    fun contribute(request: AiContextRequest): List<AiContextItem>
}
