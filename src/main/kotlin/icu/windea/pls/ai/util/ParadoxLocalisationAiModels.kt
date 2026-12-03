package icu.windea.pls.ai.util

import com.intellij.openapi.project.Project
import com.intellij.psi.PsiFile
import icu.windea.pls.ai.context.AiContextOptions
import icu.windea.pls.ai.model.AiUsage
import icu.windea.pls.ai.prompts.LocalisationAiOperation
import icu.windea.pls.ai.providers.AiModelOptions
import icu.windea.pls.ai.providers.AiProviderOptions
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext
import java.util.concurrent.atomic.AtomicInteger

/**
 * [ParadoxLocalisationAiManager] 的不可变运行期配置选项。
 *
 * @property chunkMaxEntries 单个分块允许的最大本地化条目数。
 * @property chunkMaxChars 单个分块允许的最大估算字符数。
 * @property chunkMaxEstimatedTokens 单个分块允许的最大估算 Token 数。
 * @property contextOptions 上下文收集与预算选项。
 * @property validateRichTextDelimiters 是否在结果收集阶段执行轻量富文本定界符校验与告警。
 * @property failOnKeyMismatch 当模型返回键名与输入条目顺序不一致时，是否抛出异常中止当前批次。
 */
data class ParadoxLocalisationAiOptions(
    val chunkMaxEntries: Int = DEFAULT_CHUNK_MAX_ENTRIES,
    val chunkMaxChars: Int = DEFAULT_CHUNK_MAX_CHARS,
    val chunkMaxEstimatedTokens: Int = DEFAULT_CHUNK_MAX_ESTIMATED_TOKENS,
    val contextOptions: AiContextOptions = AiContextOptions.DEFAULT,
    val validateRichTextDelimiters: Boolean = true,
    val failOnKeyMismatch: Boolean = true,
) {
    companion object {
        const val DEFAULT_CHUNK_MAX_ENTRIES: Int = 50
        const val DEFAULT_CHUNK_MAX_CHARS: Int = 6_000
        const val DEFAULT_CHUNK_MAX_ESTIMATED_TOKENS: Int = 1_800

        val DEFAULT: ParadoxLocalisationAiOptions = ParadoxLocalisationAiOptions()
    }
}

/**
 * 本地化 AI 批量处理请求模型（协议中立且与持久化设置解耦）。
 *
 * @property operation 操作类型（翻译或润色）。
 * @property project 当前 IntelliJ 项目。
 * @property file 当前本地化 PSI 文件。
 * @property contexts 待处理的本地化条目上下文列表。
 * @property providerOptions 目标 AI 提供商配置（含协议、端点与密钥解析策略）。
 * @property modelOptions 目标模型配置（含模型 ID 与采样参数）。
 * @property targetLocale 目标语言环境（当 [operation] 为 [LocalisationAiOperation.TRANSLATE] 时必填）。
 * @property extraInstructions 多行自定义附加说明（保留完整多行文本）。
 * @property aiOptions 分块、上下文与解析校验选项。
 * @property requestId 用于日志追踪的请求唯一编号。
 */
data class ParadoxLocalisationAiRequest(
    val operation: LocalisationAiOperation,
    val project: Project,
    val file: PsiFile,
    val contexts: List<ParadoxLocalisationManipulationContext>,
    val providerOptions: AiProviderOptions,
    val modelOptions: AiModelOptions,
    val targetLocale: CwtLocaleConfig? = null,
    val extraInstructions: String? = null,
    val aiOptions: ParadoxLocalisationAiOptions = ParadoxLocalisationAiOptions.DEFAULT,
    val requestId: String = nextRequestId(),
) {
    val logPrefix: String get() = "[AI LOC #$requestId]"

    init {
        if (operation == LocalisationAiOperation.TRANSLATE) {
            requireNotNull(targetLocale) { "targetLocale is required for TRANSLATE operation" }
        }
    }

    companion object {
        private val idGenerator = AtomicInteger()

        private fun nextRequestId(): String = idGenerator.incrementAndGet().toString()
    }
}

/**
 * 本地化 AI 批量执行完成后的汇总报告。
 *
 * @property totalCount 输入请求中的条目总数。
 * @property processedCount 实际成功匹配并回填 `newText` 的条目数。
 * @property chunkCount 实际切分并请求的分块数量。
 * @property usage 跨所有分块累计的 Token 用量统计（若服务端上报）。
 * @property warnings 执行过程中产生的告警消息列表（如返回行数不足或多余行）。
 * @property delimiterWarnings 轻量富文本定界符校验检测到的告警详情列表。
 */
data class ParadoxLocalisationAiSummary(
    val totalCount: Int,
    val processedCount: Int,
    val chunkCount: Int,
    val usage: AiUsage? = null,
    val warnings: List<String> = emptyList(),
    val delimiterWarnings: List<ParadoxLocalisationRichTextCheckResult> = emptyList(),
)
