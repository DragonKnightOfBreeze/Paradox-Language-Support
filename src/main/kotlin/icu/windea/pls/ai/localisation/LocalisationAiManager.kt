package icu.windea.pls.ai.localisation

import com.intellij.openapi.application.smartReadAction
import com.intellij.openapi.diagnostic.debug
import com.intellij.openapi.diagnostic.logger
import icu.windea.pls.ai.ChronicleAiBundle
import icu.windea.pls.ai.audit.AiAuditChunkRecord
import icu.windea.pls.ai.audit.AiAuditContributorRecord
import icu.windea.pls.ai.audit.AiAuditManager
import icu.windea.pls.ai.audit.AiAuditSessionOutcome
import icu.windea.pls.ai.audit.AiAuditSessionStartInfo
import icu.windea.pls.ai.audit.AiAuditSessionStatus
import icu.windea.pls.ai.audit.AiAuditSink
import icu.windea.pls.ai.context.AiContextCollectionResult
import icu.windea.pls.ai.context.AiContextContributor
import icu.windea.pls.ai.context.AiContextManager
import icu.windea.pls.ai.localisation.context.LocalisationAiContextContributorRegistry
import icu.windea.pls.ai.localisation.context.LocalisationAiContextRequest
import icu.windea.pls.ai.localisation.context.LocalisationAiMemoryAnchor
import icu.windea.pls.ai.localisation.model.LocalisationAiOptions
import icu.windea.pls.ai.localisation.model.LocalisationAiProgressEvent
import icu.windea.pls.ai.localisation.model.LocalisationAiProgressStage
import icu.windea.pls.ai.localisation.model.LocalisationAiRequest
import icu.windea.pls.ai.localisation.model.LocalisationAiResult
import icu.windea.pls.ai.localisation.model.LocalisationAiSummary
import icu.windea.pls.ai.localisation.prompts.LocalisationAiOperation
import icu.windea.pls.ai.localisation.prompts.LocalisationAiPromptEntry
import icu.windea.pls.ai.localisation.prompts.LocalisationAiPromptManager
import icu.windea.pls.ai.localisation.validation.LocalisationRichTextValidationResult
import icu.windea.pls.ai.localisation.validation.LocalisationRichTextValidator
import icu.windea.pls.ai.model.AiError
import icu.windea.pls.ai.model.AiException
import icu.windea.pls.ai.model.AiFinishReason
import icu.windea.pls.ai.model.AiHttpException
import icu.windea.pls.ai.model.AiStreamChunk
import icu.windea.pls.ai.model.AiTokenEstimator
import icu.windea.pls.ai.model.AiUsage
import icu.windea.pls.ai.providers.AiProvider
import icu.windea.pls.ai.providers.AiProviderPresetRegistry
import icu.windea.pls.ai.providers.AiProviderRegistry
import icu.windea.pls.ai.settings.AiCredentialManager
import icu.windea.pls.ai.transport.AiErrorParser
import icu.windea.pls.ai.transport.AiHttpCallTelemetry
import icu.windea.pls.ai.transport.AiHttpTransport
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.core.coroutines.toLineFlow
import icu.windea.pls.core.truncate
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext
import icu.windea.pls.lang.selectGameType
import icu.windea.pls.lang.selectLocale
import icu.windea.pls.model.ParadoxGameType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapNotNull

/**
 * 本地化 AI 领域编排器。
 *
 * 负责统筹双阈值分块、只读作用域上下文收集（与网络 IO 严格隔离）、
 * 提示词拼装、流式响应逐行容错解析、跨批次合成锚点记忆维护、
 * 富文本定界符一致性告警以及按需会话审计落盘。
 */
object LocalisationAiManager {
    private val logger = logger<LocalisationAiManager>()
    private const val DEBUG_PREVIEW_LENGTH = 120

    /**
     * 按“最大条目数 + 最大估算字符数 / Token 数”双阈值对 [contexts] 进行分块。
     *
     * 单条条目自身超出字符或 Token 上限时，会独立成块（先冲刷已累积的前序分块），避免撑爆单次请求上下文。
     */
    fun chunkContexts(
        contexts: List<ParadoxLocalisationManipulationContext>,
        options: LocalisationAiOptions = LocalisationAiOptions.DEFAULT,
        tokenEstimator: AiTokenEstimator = AiTokenEstimator.DEFAULT,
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
            val entryTokens = estimateEntryTokens(context, tokenEstimator)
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
        request: LocalisationAiRequest,
        transport: AiHttpTransport = AiHttpTransport.DEFAULT,
        contributors: List<AiContextContributor> = LocalisationAiContextContributorRegistry.entries,
        richTextValidator: LocalisationRichTextValidator = LocalisationRichTextValidator.DEFAULT,
        tokenEstimator: AiTokenEstimator = AiTokenEstimator.DEFAULT,
        auditSink: AiAuditSink? = null,
        onProgress: suspend (LocalisationAiProgressEvent) -> Unit = {},
    ): Flow<LocalisationAiResult> {
        return flow {
            val reporter = ExecutionReporter()
            streamInternal(request, transport, contributors, richTextValidator, tokenEstimator, auditSink, reporter, onProgress) { _, result ->
                emit(result)
            }
        }
    }

    /**
     * 挂起执行完整的本地化 AI 批量编排，每产出一条结果回调 [onEntry]，最终返回包含用量与告警的汇总报告。
     */
    suspend fun execute(
        request: LocalisationAiRequest,
        transport: AiHttpTransport = AiHttpTransport.DEFAULT,
        contributors: List<AiContextContributor> = LocalisationAiContextContributorRegistry.entries,
        richTextValidator: LocalisationRichTextValidator = LocalisationRichTextValidator.DEFAULT,
        tokenEstimator: AiTokenEstimator = AiTokenEstimator.DEFAULT,
        auditSink: AiAuditSink? = null,
        onProgress: suspend (LocalisationAiProgressEvent) -> Unit = {},
        onEntry: suspend (ParadoxLocalisationManipulationContext, LocalisationAiResult) -> Unit = { _, _ -> },
    ): LocalisationAiSummary {
        val reporter = ExecutionReporter()
        streamInternal(request, transport, contributors, richTextValidator, tokenEstimator, auditSink, reporter, onProgress, onEntry)
        return reporter.buildSummary(totalCount = request.contexts.size)
    }

    private suspend fun streamInternal(
        request: LocalisationAiRequest,
        transport: AiHttpTransport,
        contributors: List<AiContextContributor>,
        richTextValidator: LocalisationRichTextValidator,
        tokenEstimator: AiTokenEstimator,
        auditSink: AiAuditSink?,
        reporter: ExecutionReporter,
        onProgress: suspend (LocalisationAiProgressEvent) -> Unit,
        onEntry: suspend (ParadoxLocalisationManipulationContext, LocalisationAiResult) -> Unit,
    ) {
        if (request.contexts.isEmpty()) return

        val chunks = chunkContexts(request.contexts, request.aiOptions, tokenEstimator)
        reporter.chunkCount = chunks.size
        val provider: AiProvider = AiProviderRegistry.get(request.providerOptions.protocol, transport)
        val memoryAnchors = mutableListOf<LocalisationAiMemoryAnchor>()
        val maxAnchors = request.aiOptions.contextOptions.maxMemoryAnchors.coerceAtLeast(0)

        val operation = request.operation
        val actionName = getActionName(operation)
        val taskName = getTaskName(operation)
        val resolvedSecret = request.providerOptions.resolveApiKey()
        val redactedEndpoint = AiErrorParser.redactSecrets(request.providerOptions.baseUrl, listOf(resolvedSecret))
        val auditSession = AiAuditManager.startSession(
            startInfo = AiAuditSessionStartInfo(
                taskName = taskName,
                providerId = request.providerOptions.id,
                presetId = request.presetId ?: AiProviderPresetRegistry.findById(request.providerOptions.id)?.id,
                protocol = request.providerOptions.protocol.name,
                modelId = request.modelOptions.id,
                endpoint = redactedEndpoint,
            ),
            options = request.aiOptions.auditOptions,
            sink = auditSink,
            secretsToRedact = listOf(resolvedSecret),
        )

        logger.info(
            "${request.logPrefix} $actionName ${request.contexts.size} localisation entries in ${chunks.size} chunk(s) " +
                "(provider=${request.providerOptions.id}, model=${request.modelOptions.id})...",
        )
        val startTime = System.currentTimeMillis()

        try {
            for ((chunkIdx, chunk) in chunks.withIndex()) {
                val chunkNumber = chunkIdx + 1
                // 1. 仅在 smartReadAction 内读取 PSI 与上下文；返回后立即释放读锁，绝不跨网络 IO 持锁
                val prepared = collectChunkContext(request, chunk, memoryAnchors, contributors, tokenEstimator)
                val gameType = prepared.gameType
                val sourceLocale = prepared.sourceLocale
                val contextResult = prepared.contextResult

                // 2. 在流式修改 newText 前捕获原始分块条目文本，并在读锁外拼装提示词
                val entries = chunk.map { LocalisationAiPromptEntry(it.key, it.newText) }
                val chunkInputText = LocalisationAiPromptManager.formatEntries(entries)
                val promptMessages = LocalisationAiPromptManager.buildLocalisationPrompts(
                    operation = operation,
                    entries = entries,
                    targetLocale = request.targetLocale,
                    sourceLocale = sourceLocale,
                    gameType = gameType,
                    extraInstructions = request.extraInstructions,
                    contextResult = contextResult,
                )
                val sysTokens = tokenEstimator.estimateTokens(promptMessages.systemPrompt)
                val userTokens = tokenEstimator.estimateTokens(promptMessages.userPrompt)
                logger.debug {
                    "${request.logPrefix} Chunk #$chunkNumber/${chunks.size} prompts prepared: " +
                        "systemLen=${promptMessages.systemPrompt.length} chars (~$sysTokens tokens, preview=\"${previewText(promptMessages.systemPrompt)}\"), " +
                        "userLen=${promptMessages.userPrompt.length} chars (~$userTokens tokens, preview=\"${previewText(promptMessages.userPrompt)}\")"
                }

                val chatRequest = promptMessages.toChatRequest()
                val chunkStartNs = System.nanoTime()

                // 3. 异步流式请求 + 逐行容错解析
                val thinkingBuffer = StringBuilder()
                val textBuffer = StringBuilder()
                var chunkUsage: AiUsage? = null
                var finishReason: AiFinishReason? = null
                var telemetry: AiHttpCallTelemetry? = null
                var chunkCursor = 0
                val chunkWarnings = mutableListOf<String>()
                val chunkNewAnchors = mutableListOf<LocalisationAiMemoryAnchor>()
                var chunkError: Throwable? = null
                var lastReportedStage: LocalisationAiProgressStage? = null

                suspend fun reportStage(stage: LocalisationAiProgressStage) {
                    if (lastReportedStage == stage) return
                    if (lastReportedStage == LocalisationAiProgressStage.STREAMING && stage == LocalisationAiProgressStage.THINKING) return
                    lastReportedStage = stage
                    onProgress(LocalisationAiProgressEvent(chunkNumber, chunks.size, stage))
                }

                try {
                    reportStage(LocalisationAiProgressStage.STARTING)
                    val textDeltaFlow = provider.streamChat(
                        providerOptions = request.providerOptions,
                        modelOptions = request.modelOptions,
                        request = chatRequest,
                        transport = transport,
                        onTelemetry = { telemetry = it },
                    ).mapNotNull { chunkEvent ->
                        when (chunkEvent) {
                            is AiStreamChunk.TextDelta -> {
                                if (chunkEvent.text.isNotEmpty()) {
                                    reportStage(LocalisationAiProgressStage.STREAMING)
                                }
                                textBuffer.append(chunkEvent.text)
                                chunkEvent.text
                            }
                            is AiStreamChunk.ThinkingDelta -> {
                                if (chunkEvent.text.isNotEmpty()) {
                                    reportStage(LocalisationAiProgressStage.THINKING)
                                }
                                thinkingBuffer.append(chunkEvent.text)
                                null
                            }
                            is AiStreamChunk.Usage -> {
                                chunkUsage = chunkEvent.usage
                                null
                            }
                            is AiStreamChunk.Finish -> {
                                finishReason = chunkEvent.reason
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
                            reporter.addWarning(warning)
                            chunkWarnings += warning
                            return@collect
                        }

                        val targetContext = chunk[chunkCursor]
                        if (parsed.key != targetContext.key) {
                            if (request.aiOptions.failOnKeyMismatch) {
                                throw IllegalStateException(
                                    ChronicleAiBundle.message("manipulation.localisation.error.mismatchedKey", targetContext.key, parsed.key),
                                )
                            }
                            val warning = "Chunk #$chunkNumber entry #$chunkCursor key mismatched (expected '${targetContext.key}', actual '${parsed.key}'); skipped"
                            logger.warn("${request.logPrefix} $warning")
                            reporter.addWarning(warning)
                            chunkWarnings += warning
                            return@collect
                        }

                        val sourceText = targetContext.newText
                        if (request.aiOptions.validateRichTextDelimiters) {
                            val checkResult = richTextValidator.validate(targetContext.key, sourceText, parsed.text)
                            if (checkResult.hasIssues) {
                                logger.warn("${request.logPrefix} Rich text delimiter warning for '${targetContext.key}': ${checkResult.issues.joinToString("; ")}")
                                reporter.addDelimiterWarning(checkResult)
                                chunkWarnings += "Delimiter warning for '${targetContext.key}': ${checkResult.issues.joinToString("; ")}"
                            }
                        }

                        targetContext.newText = parsed.text
                        chunkNewAnchors += LocalisationAiMemoryAnchor(
                            key = targetContext.key,
                            sourceText = sourceText,
                            resultText = parsed.text,
                        )
                        chunkCursor++
                        reporter.processedCount++
                        onEntry(targetContext, parsed)
                    }
                } catch (e: Throwable) {
                    chunkError = e
                    throw e
                } finally {
                    val chunkDurationMs = telemetry?.durationMs ?: ((System.nanoTime() - chunkStartNs) / 1_000_000L).coerceAtLeast(0L)
                    if (chunkError == null && chunkCursor < chunk.size) {
                        val warning = "Chunk #$chunkNumber returned only $chunkCursor/${chunk.size} entries"
                        logger.warn("${request.logPrefix} $warning")
                        reporter.addWarning(warning)
                        chunkWarnings += warning
                    }
                    logger.debug {
                        "${request.logPrefix} Chunk #$chunkNumber response summary: " +
                            "processed=$chunkCursor/${chunk.size}, status=${telemetry?.httpStatusCode ?: -1}, " +
                            "retries=${telemetry?.retryCount ?: 0}, ttft=${telemetry?.ttftMs ?: -1}ms, duration=${chunkDurationMs}ms, " +
                            "thinkingLen=${thinkingBuffer.length} chars, outputLen=${textBuffer.length} chars " +
                            "(preview=\"${previewText(textBuffer.toString())}\")"
                    }
                    chunkUsage?.let { reporter.addUsage(it) }

                    auditSession?.recordChunk(
                        AiAuditChunkRecord(
                            chunkIndex = chunkNumber,
                            entryCount = chunk.size,
                            processedCount = chunkCursor,
                            httpStatusCode = telemetry?.httpStatusCode ?: (chunkError as? AiHttpException)?.statusCode,
                            retryCount = telemetry?.retryCount ?: 0,
                            ttftMs = telemetry?.ttftMs,
                            durationMs = chunkDurationMs,
                            finishReason = finishReason,
                            usage = chunkUsage,
                            sanitizedHeaders = telemetry?.sanitizedHeaders.orEmpty(),
                            attemptLogs = telemetry?.attemptLogs.orEmpty(),
                            contextEnabled = request.aiOptions.contextOptions.enabled,
                            contextItemCount = contextResult.items.size,
                            contextChars = contextResult.totalChars,
                            contextEstimatedTokens = contextResult.estimatedTokens,
                            contextTruncated = contextResult.truncated,
                            contributorRecords = contextResult.contributorStats.map { stat ->
                                AiAuditContributorRecord(
                                    id = stat.contributorId,
                                    className = stat.contributorClass,
                                    itemCount = stat.itemCount,
                                    charCount = stat.charCount,
                                    acceptedCount = stat.acceptedCount,
                                )
                            },
                            systemPrompt = promptMessages.systemPrompt,
                            userPrompt = promptMessages.userPrompt,
                            inputText = chunkInputText,
                            thinkingText = thinkingBuffer.toString(),
                            outputText = textBuffer.toString(),
                            warnings = chunkWarnings.toList(),
                            error = chunkError?.let { AiCredentialManager.redactSecrets(it.message ?: it::class.java.simpleName, listOf(resolvedSecret)) },
                        ),
                    )
                }

                if (maxAnchors > 0 && chunkNewAnchors.isNotEmpty()) {
                    memoryAnchors.addAll(chunkNewAnchors)
                    while (memoryAnchors.size > maxAnchors) {
                        memoryAnchors.removeAt(0)
                    }
                }
            }

            val summary = reporter.buildSummary(totalCount = request.contexts.size)
            val costMs = System.currentTimeMillis() - startTime
            val totalWarnings = summary.warnings.size + summary.delimiterWarnings.size
            val status = if (summary.processedCount == summary.totalCount && totalWarnings == 0) {
                AiAuditSessionStatus.SUCCEEDED
            } else {
                AiAuditSessionStatus.PARTIAL_SUCCESS
            }
            auditSession?.finish(
                AiAuditSessionOutcome(
                    status = status,
                    usage = summary.usage,
                    warnings = summary.warnings + summary.delimiterWarnings.map { "${it.key}: ${it.issues.joinToString("; ")}" },
                ),
            )
            logger.info(
                "${request.logPrefix} $actionName localisation finished in $costMs ms " +
                    "(provider=${request.providerOptions.id}, model=${request.modelOptions.id}, " +
                    "processed=${summary.processedCount}/${summary.totalCount}, warnings=$totalWarnings, " +
                    "usage=[${formatUsage(summary.usage)}])",
            )
        } catch (e: CancellationException) { // super class of `ProcessCanceledException`
            val summary = reporter.buildSummary(totalCount = request.contexts.size)
            auditSession?.finish(
                AiAuditSessionOutcome(
                    status = AiAuditSessionStatus.FAILED,
                    usage = summary.usage,
                    warnings = summary.warnings,
                    error = "Cancelled",
                ),
            )
            throw e
        } catch (e: Throwable) {
            val summary = reporter.buildSummary(totalCount = request.contexts.size)
            val sanitizedError = AiCredentialManager.redactSecrets(e.message ?: e::class.java.simpleName, listOf(resolvedSecret))
            auditSession?.finish(
                AiAuditSessionOutcome(
                    status = AiAuditSessionStatus.FAILED,
                    usage = summary.usage,
                    warnings = summary.warnings,
                    error = sanitizedError,
                ),
            )
            throw e
        }
    }

    private fun getActionName(operation: LocalisationAiOperation): String {
        return when (operation) {
            LocalisationAiOperation.TRANSLATE -> "Translating"
            LocalisationAiOperation.POLISH -> "Polishing"
        }
    }

    private fun getTaskName(operation: LocalisationAiOperation): String {
        return when (operation) {
            LocalisationAiOperation.TRANSLATE -> "localisation-translation"
            LocalisationAiOperation.POLISH -> "localisation-polishing"
        }
    }

    private data class ChunkContextBundle(
        val gameType: ParadoxGameType,
        val sourceLocale: CwtLocaleConfig?,
        val contextResult: AiContextCollectionResult,
    )

    private suspend fun collectChunkContext(
        request: LocalisationAiRequest,
        chunk: List<ParadoxLocalisationManipulationContext>,
        memoryAnchors: List<LocalisationAiMemoryAnchor>,
        contributors: List<AiContextContributor>,
        tokenEstimator: AiTokenEstimator,
    ): ChunkContextBundle {
        val anchorSnapshot = memoryAnchors.toList()
        return smartReadAction(request.project) {
            val gameType = selectGameType(request.file) ?: ParadoxGameType.getDefault()
            val sourceLocale = selectLocale(request.file)
            val contextResult = if (request.aiOptions.contextOptions.enabled) {
                val contextRequest = LocalisationAiContextRequest(
                    project = request.project,
                    file = request.file,
                    allContexts = request.contexts,
                    batchContexts = chunk,
                    targetLocale = request.targetLocale,
                    memoryAnchors = anchorSnapshot,
                    options = request.aiOptions.contextOptions,
                )
                AiContextManager.collectInReadAction(contextRequest, contributors, tokenEstimator)
            } else {
                AiContextCollectionResult.EMPTY
            }
            ChunkContextBundle(gameType = gameType, sourceLocale = sourceLocale, contextResult = contextResult)
        }
    }

    private fun estimateEntryChars(context: ParadoxLocalisationManipulationContext): Int {
        return context.key.length + context.newText.length + 5
    }

    private fun estimateEntryTokens(
        context: ParadoxLocalisationManipulationContext,
        tokenEstimator: AiTokenEstimator,
    ): Int {
        return tokenEstimator.estimateTokens(context.key) + tokenEstimator.estimateTokens(context.newText) + 2
    }

    private fun previewText(text: String): String {
        val singleLine = text.replace("\r\n", "\\n").replace('\n', ' ').trim()
        return AiErrorParser.redactSecrets(singleLine).truncate(DEBUG_PREVIEW_LENGTH)
    }

    private fun formatUsage(usage: AiUsage?): String {
        if (usage == null) return "N/A"
        return "in=${usage.inputTokens}, out=${usage.outputTokens}, cached=${usage.cachedInputTokens}, reasoning=${usage.reasoningTokens}, total=${usage.totalTokens}"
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
        private val delimiterWarnings = mutableListOf<LocalisationRichTextValidationResult>()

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

        fun addDelimiterWarning(warning: LocalisationRichTextValidationResult) {
            delimiterWarnings += warning
        }

        fun buildSummary(totalCount: Int): LocalisationAiSummary {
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
            return LocalisationAiSummary(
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
