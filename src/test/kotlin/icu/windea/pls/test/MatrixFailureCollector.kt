package icu.windea.pls.test

import icu.windea.pls.model.ParadoxGameType
import org.junit.AssumptionViolatedException
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.coroutines.cancellation.CancellationException

/**
 * 矩阵测试的延迟统一报错辅助工具。
 *
 * 作为全仓参数化、多组合及多游戏类型（[ParadoxGameType]）遍历矩阵测试的统一方案，
 * 无论纯单元测试还是平台集成测试均使用本工具收集全部失败单元格，并在整轮矩阵执行完毕后统一汇总抛出，
 * 避免首个失败中断后续组合并隐藏其他回归问题。
 *
 * 注意：在遍历本地已安装游戏等环境相关循环中，前置整体门控（如 [ChronicleAssume.includeLocalEnv]）应置于外层；
 * 单款未安装或不适用的游戏应直接跳过并按需计数，避免在 [runCase] 内直接抛出 `AssumptionViolatedException` 中断后续游戏。
 */
class MatrixFailureCollector(
    private val title: String = "Matrix assertions failed",
) {
    private val failures = CopyOnWriteArrayList<Entry>()

    /**
     * 单个矩阵单元格的失败记录。
     */
    data class Entry(
        val caseName: String,
        val error: Throwable,
    )

    /**
     * 记录单个矩阵单元格的失败异常。
     */
    fun record(caseName: String, error: Throwable) {
        failures += Entry(caseName, error)
    }

    /**
     * 执行单个矩阵单元格的断言逻辑，捕获断言失败与常规异常并按 [caseName] 记录。
     *
     * 协程取消与 JUnit 前置假设跳过（[AssumptionViolatedException]）会直接向上传播，不会被当作失败收集。
     */
    inline fun runCase(caseName: String, block: () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: AssumptionViolatedException) {
            throw e
        } catch (e: AssertionError) {
            record(caseName, e)
        } catch (e: Exception) {
            record(caseName, e)
        }
    }

    /**
     * 如果已收集到任何失败记录，则汇总全部单元格名称与失败详情后抛出 [AssertionError]。
     */
    fun verify() {
        if (failures.isEmpty()) return
        val summary = buildString {
            append(title)
            append(" (").append(failures.size).append(" case(s) failed):")
            for ((index, entry) in failures.withIndex()) {
                append('\n')
                append(index + 1).append(". [").append(entry.caseName).append("] ")
                val detail = entry.error.message?.lineSequence()?.firstOrNull()?.takeIf { it.isNotBlank() }
                    ?: entry.error::class.java.simpleName
                append(entry.error::class.java.simpleName).append(": ").append(detail)
            }
        }
        val assertionError = AssertionError(summary)
        failures.forEach { assertionError.addSuppressed(it.error) }
        throw assertionError
    }
}

/**
 * 在作用域内收集矩阵测试各个单元格的失败，并在结束时调用 [MatrixFailureCollector.verify] 统一报错。
 */
inline fun collectMatrixFailures(
    title: String = "Matrix assertions failed",
    block: MatrixFailureCollector.() -> Unit,
) {
    val collector = MatrixFailureCollector(title)
    var primary: Throwable? = null
    try {
        collector.block()
    } catch (e: Throwable) {
        primary = e
    }
    try {
        collector.verify()
    } catch (e: Throwable) {
        // 聚合失败优先抛出，同时保留矩阵块自身逃逸的原始异常，避免上下文丢失
        primary?.let { e.addSuppressed(it) }
        throw e
    }
    primary?.let { throw it }
}
