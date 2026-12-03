package icu.windea.pls.ai.util

import com.intellij.openapi.application.smartReadAction
import com.intellij.openapi.diagnostic.debug
import com.intellij.openapi.diagnostic.logger
import icu.windea.pls.ai.ChronicleAiBundle
import icu.windea.pls.ai.context.AiContextCollectionResult
import icu.windea.pls.ai.context.AiContextManager
import icu.windea.pls.ai.context.AiContextMemoryAnchor
import icu.windea.pls.ai.context.AiContextRequest
import icu.windea.pls.ai.model.AiError
import icu.windea.pls.ai.model.AiException
import icu.windea.pls.ai.model.AiFinishReason
import icu.windea.pls.ai.model.AiStreamChunk
import icu.windea.pls.ai.model.AiTokenEstimator
import icu.windea.pls.ai.model.AiUsage
import icu.windea.pls.ai.model.results.LocalisationAiResult
import icu.windea.pls.ai.prompts.AiPromptManager
import icu.windea.pls.ai.prompts.LocalisationAiOperation
import icu.windea.pls.ai.providers.AiProviders
import icu.windea.pls.ai.transport.AiHttpTransport
import icu.windea.pls.core.coroutines.toLineFlow
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext
import icu.windea.pls.lang.selectGameType
import icu.windea.pls.model.ParadoxGameType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapNotNull

/**
 * 本地化 AI 领域编排器。
 *
 * 负责统筹双阈值分块、只读作用域上下文收集（与网络 IO 严格隔离）、
 * Prompt Caching 友好的提示词拼装、流式响应逐行容错解析、跨批次合成锚点记忆维护
 * 以及富文本定界符一致性告警。
 */
object ParadoxLocalisationAiManager {
    private val logger = logger<ParadoxLocalisationAiManager>()

    /**
     * 按“最大条目数 + 最大估算字符数 / Token 数”双阈值对 [contexts] 进行分块。
     *
     * 单条条目自身超出字符或 Token 上限时，会独立成块（先冲刷已累积的前序分块），避免撑爆单次请求上下文。
     */
    fun chunkContexts(
        contexts: List<ParadoxLocalisationManipulationContext>,
        options: ParadoxLocalisationAiOptions = ParadoxLocalisationAiOptions.DEFAULT,
    ): List<List<ParadoxLocalisationManipulationContext>> {
        if (contexts.isEmpty()) return emptyList()
        val maxEntries = options.chunkMaxEntries.coerceAtLeast(1)
        val maxChars = options.chunkMaxChars.coerceAtLeast(1)
        val maxTokens = options.chunkMaxEstimatedTokens.coerceAtLeast(1)

        val chunks = mutableListOf<List<ParadoxLocalisationManipulationContext>>()
        val current = mutableListOf<ParadoxLocalisationManipulationContext>()
        var currentChars = 0
        var currentTokens = 0

        for (context in contexts) {
            val entryChars = estimateEntryChars(context)
            val entryTokens = estimateEntryTokens(context)
            val isOversizedSingle = entryChars > maxChars || entryTokens > maxTokens

            if (isOversizedSingle) {
                if (current.isNotEmpty()) {
                    chunks += current.toList()
                    current.clear()
                    currentChars = 0
                    currentTokens = 0
                }
                chunks += listOf(context)
                continue
            }

            val wouldExceed = current.isNotEmpty() && (
                current.size >= maxEntries ||
                    currentChars + entryChars > maxChars ||
                    currentTokens + entryTokens > maxTokens
                )
            if (wouldExceed) {
                chunks += current.toList()
                current.clear()
                currentChars = 0
                currentTokens = 0
            }

            current += context
            currentChars += entryChars
            currentTokens += entryTokens
        }

        if (current.isNotEmpty()) {
            chunks += current.toList()
        }
        return chunks
    }

    /**
     * 执行流式本地化 AI 编排，逐条返回解析后的 [LocalisationAiResult]，
     * 并在内部同步更新对应条目的 `newText` 与跨批次合成记忆锚点。
     */
    fun manipulate(
        request: ParadoxLocalisationAiRequest,
        transport: AiHttpTransport = AiHttpTransport.DEFAULT,
        contextManager: AiContextManager = AiContextManager,
        promptManager: AiPromptManager = AiPromptManager,
    ): Flow<LocalisationAiResult> {
        return flow {
            streamInternal(request, transport, contextManager, promptManager, null) { _, result ->
                emit(result)
            }
        }
    }

    /**
     * 挂起执行完整的本地化 AI 批量编排，每产出一条结果回调 [onEntry]，最终返回包含用量与告警的汇总报告。
     */
    suspend fun execute(
        request: ParadoxLocalisationAiRequest,
        transport: AiHttpTransport = AiHttpTransport.DEFAULT,
        contextManager: AiContextManager = AiContextManager,
        promptManager: AiPromptManager = AiPromptManager,
        onEntry: suspend (ParadoxLocalisationManipulationContext, LocalisationAiResult) -> Unit = { _, _ -> },
    ): ParadoxLocalisationAiSummary {
        val reporter = ExecutionReporter()
        streamInternal(request, transport, contextManager, promptManager, reporter, onEntry)
        return reporter.buildSummary(totalCount = request.contexts.size)
    }

    private suspend fun streamInternal(
        request: ParadoxLocalisationAiRequest,
        transport: AiHttpTransport,
        contextManager: AiContextManager,
        promptManager: AiPromptManager,
        reporter: ExecutionReporter?,
        onEntry: suspend (ParadoxLocalisationManipulationContext, LocalisationAiResult) -> Unit,
    ) {
        if (request.contexts.isEmpty()) return

        val chunks = chunkContexts(request.contexts, request.aiOptions)
        reporter?.chunkCount = chunks.size
        val provider = AiProviders.get(request.providerOptions.protocol)
        val memoryAnchors = mutableListOf<AiContextMemoryAnchor>()
        val maxAnchors = request.aiOptions.contextOptions.maxMemoryAnchors.coerceAtLeast(0)

        val actionName = when (request.operation) {
            LocalisationAiOperation.TRANSLATE -> "Translating"
            LocalisationAiOperation.POLISH -> "Polishing"
        }
        logger.info("${request.logPrefix} $actionName ${request.contexts.size} localisation entries in ${chunks.size} chunk(s)...")
        val startTime = System.currentTimeMillis()

        for ((chunkIdx, chunk) in chunks.withIndex()) {
            val chunkNumber = chunkIdx + 1
            // 1. 仅在 smartReadAction 内读取 PSI 与上下文；返回后立即释放读锁，绝不跨网络 IO 持锁
            val (gameType, contextResult) = collectChunkContext(request, chunk, memoryAnchors, contextManager)

            // 2. 在读锁外拼装提示词并转换为协议中立请求
            val promptMessages = promptManager.buildLocalisationPromptsFromContexts(
                operation = request.operation,
                contexts = chunk,
                targetLocale = request.targetLocale,
                gameType = gameType,
                extraInstructions = request.extraInstructions,
                contextResult = contextResult,
            )
            logger.debug { "${request.logPrefix} Chunk #$chunkNumber/${chunks.size} systemPrompt:\n${promptMessages.systemPrompt}" }
            logger.debug { "${request.logPrefix} Chunk #$chunkNumber/${chunks.size} userPrompt:\n${promptMessages.userPrompt}" }

            val chatRequest = promptMessages.toChatRequest()

            // 3. 异步流式请求 + 逐行容错解析
            val thinkingBuffer = StringBuilder()
            val textBuffer = StringBuilder()
            var chunkUsage: AiUsage? = null
            var chunkCursor = 0
            val chunkNewAnchors = mutableListOf<AiContextMemoryAnchor>()

            val textDeltaFlow = provider.streamChat(
                providerOptions = request.providerOptions,
                modelOptions = request.modelOptions,
                request = chatRequest,
                transport = transport,
            ).mapNotNull { chunkEvent ->
                when (chunkEvent) {
                    is AiStreamChunk.TextDelta -> {
                        textBuffer.append(chunkEvent.text)
                        chunkEvent.text
                    }
                    is AiStreamChunk.ThinkingDelta -> {
                        thinkingBuffer.append(chunkEvent.text)
                        null
                    }
                    is AiStreamChunk.Usage -> {
                        chunkUsage = chunkEvent.usage
                        null
                    }
                    is AiStreamChunk.Finish -> {
                        chunkEvent.usage?.let { chunkUsage = it }
                        if (chunkEvent.reason == AiFinishReason.ERROR) {
                            throw AiException(AiError.Unknown("AI stream finished with ERROR reason"))
                        }
                        null
                    }
                    is AiStreamChunk.Error -> throw AiException(chunkEvent.error)
                }
            }

            textDeltaFlow.toLineFlow().collect { line ->
                val parsed = LocalisationAiResult.fromLine(line)
                if (parsed == LocalisationAiResult.EMPTY) return@collect

                if (chunkCursor >= chunk.size) {
                    val warning = "Chunk #$chunkNumber emitted extra entry '${parsed.key}' beyond expected ${chunk.size} entries; ignored"
                    logger.warn("${request.logPrefix} $warning")
                    reporter?.addWarning(warning)
                    return@collect
                }

                val targetContext = chunk[chunkCursor]
                if (parsed.key != targetContext.key) {
                    if (request.aiOptions.failOnKeyMismatch) {
                        throw IllegalStateException(
                            ChronicleAiBundle.message("manipulation.localisation.error.3", targetContext.key, parsed.key),
                        )
                    }
                    val warning = "Chunk #$chunkNumber entry #$chunkCursor key mismatched (expected '${targetContext.key}', actual '${parsed.key}'); skipped"
                    logger.warn("${request.logPrefix} $warning")
                    reporter?.addWarning(warning)
                    return@collect
                }

                val sourceText = targetContext.newText
                if (request.aiOptions.validateRichTextDelimiters) {
                    val checkResult = ParadoxLocalisationRichTextValidator.validate(targetContext.key, sourceText, parsed.text)
                    if (checkResult.hasIssues) {
                        logger.warn("${request.logPrefix} Rich text delimiter warning for '${targetContext.key}': ${checkResult.issues.joinToString("; ")}")
                        reporter?.addDelimiterWarning(checkResult)
                    }
                }

                targetContext.newText = parsed.text
                chunkNewAnchors += AiContextMemoryAnchor(
                    key = targetContext.key,
                    sourceText = sourceText,
                    resultText = parsed.text,
                )
                chunkCursor++
                reporter?.processedCount++
                onEntry(targetContext, parsed)
            }

            if (thinkingBuffer.isNotEmpty()) {
                logger.debug { "${request.logPrefix} Chunk #$chunkNumber thinking:\n$thinkingBuffer" }
            }
            if (textBuffer.isNotEmpty()) {
                logger.debug { "${request.logPrefix} Chunk #$chunkNumber raw output:\n$textBuffer" }
            }
            chunkUsage?.let { reporter?.addUsage(it) }

            if (chunkCursor < chunk.size) {
                val warning = "Chunk #$chunkNumber returned only $chunkCursor/${chunk.size} entries"
                logger.warn("${request.logPrefix} $warning")
                reporter?.addWarning(warning)
            }

            if (maxAnchors > 0 && chunkNewAnchors.isNotEmpty()) {
                memoryAnchors.addAll(chunkNewAnchors)
                while (memoryAnchors.size > maxAnchors) {
                    memoryAnchors.removeAt(0)
                }
            }
        }

        val costMs = System.currentTimeMillis() - startTime
        logger.info("${request.logPrefix} $actionName localisation finished in $costMs ms")
    }

    private suspend fun collectChunkContext(
        request: ParadoxLocalisationAiRequest,
        chunk: List<ParadoxLocalisationManipulationContext>,
        memoryAnchors: List<AiContextMemoryAnchor>,
        contextManager: AiContextManager,
    ): Pair<ParadoxGameType, AiContextCollectionResult> {
        val anchorSnapshot = memoryAnchors.toList()
        return smartReadAction(request.project) {
            val gameType = selectGameType(request.file) ?: ParadoxGameType.getDefault()
            val contextResult = if (request.aiOptions.contextOptions.enabled) {
                val contextRequest = AiContextRequest(
                    project = request.project,
                    file = request.file,
                    allContexts = request.contexts,
                    batchContexts = chunk,
                    targetLocale = request.targetLocale,
                    memoryAnchors = anchorSnapshot,
                    options = request.aiOptions.contextOptions,
                )
                contextManager.collectInReadAction(contextRequest)
            } else {
                AiContextCollectionResult.EMPTY
            }
            gameType to contextResult
        }
    }

    private fun estimateEntryChars(context: ParadoxLocalisationManipulationContext): Int {
        // `{key}: "{text}"\n`
        return context.key.length + context.newText.length + 5
    }

    private fun estimateEntryTokens(context: ParadoxLocalisationManipulationContext): Int {
        return AiTokenEstimator.estimateTokens(context.key) + AiTokenEstimator.estimateTokens(context.newText) + 2
    }

    private class ExecutionReporter {
        var processedCount: Int = 0
        var chunkCount: Int = 0
        private var inputTokens: Int = 0
        private var outputTokens: Int = 0
        private var totalTokens: Int = 0
        private var cachedInputTokens: Int = 0
        private var reasoningTokens: Int = 0
        private var hasUsage: Boolean = false
        private val warnings = mutableListOf<String>()
        private val delimiterWarnings = mutableListOf<ParadoxLocalisationRichTextCheckResult>()

        fun addUsage(usage: AiUsage) {
            hasUsage = true
            inputTokens += usage.inputTokens
            outputTokens += usage.outputTokens
            totalTokens += usage.totalTokens
            cachedInputTokens += usage.cachedInputTokens
            reasoningTokens += usage.reasoningTokens
        }

        fun addWarning(warning: String) {
            warnings += warning
        }

        fun addDelimiterWarning(warning: ParadoxLocalisationRichTextCheckResult) {
            delimiterWarnings += warning
        }

        fun buildSummary(totalCount: Int): ParadoxLocalisationAiSummary {
            val aggregatedUsage = if (hasUsage) {
                AiUsage(
                    inputTokens = inputTokens,
                    outputTokens = outputTokens,
                    totalTokens = totalTokens,
                    cachedInputTokens = cachedInputTokens,
                    reasoningTokens = reasoningTokens,
                )
            } else {
                null
            }
            return ParadoxLocalisationAiSummary(
                totalCount = totalCount,
                processedCount = processedCount,
                chunkCount = chunkCount,
                usage = aggregatedUsage,
                warnings = warnings.toList(),
                delimiterWarnings = delimiterWarnings.toList(),
            )
        }
    }
}
