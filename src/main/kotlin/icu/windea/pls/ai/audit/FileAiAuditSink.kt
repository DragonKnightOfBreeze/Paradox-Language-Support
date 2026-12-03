package icu.windea.pls.ai.audit

import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.progress.ProcessCanceledException
import icu.windea.pls.base.io.ChronicleDataPathService
import icu.windea.pls.core.data.JsonOptions
import icu.windea.pls.core.data.JsonService
import icu.windea.pls.core.util.io.PathService
import kotlinx.coroutines.CancellationException
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption

/**
 * 将 AI 会话与逐分块审计产物持久化至本地目录的 [AiAuditSink] 实现。
 *
 * 默认根目录为 `ChronicleDataPathService.aiAuditPath`，每个会话写入独立目录：
 * - `session.json` / `session.log`
 * - `chunks/<001>/metadata.json`、`context.json`、`system-prompt.md`、`user-prompt.md`、`input.txt`、`thinking.txt`、`output.txt`
 */
class FileAiAuditSink(
    private val baseDirectoryProvider: () -> Path = { ChronicleDataPathService.getInstance().aiAuditPath },
) : AiAuditSink {
    private val logger = logger<FileAiAuditSink>()
    private val logLock = Any()

    /** 返回指定 [sessionDirName] 对应的完整会话目录路径。 */
    fun resolveSessionDirectory(sessionDirName: String): Path {
        return baseDirectoryProvider().resolve(sessionDirName)
    }

    override fun onSessionStarted(sessionDirName: String, record: AiAuditSessionRecord) {
        runSafely("write session start audit for '$sessionDirName'") {
            val sessionDir = resolveSessionDirectory(sessionDirName)
            PathService.ensureDirectoryCreated(sessionDir)
            writeJson(sessionDir.resolve("session.json"), record)

            val headerLog = buildString {
                appendLine("=== AI Audit Session Started ===")
                appendLine("Session ID : ${record.sessionId}")
                appendLine("Task       : ${record.taskName}")
                appendLine("Started At : ${record.startedAt}")
                appendLine("Provider   : ${record.providerId}${record.presetId?.let { " (preset: $it)" }.orEmpty()}")
                appendLine("Protocol   : ${record.protocol}")
                appendLine("Model      : ${record.modelId}")
                appendLine("Endpoint   : ${record.endpoint}")
                appendLine()
            }
            Files.writeString(
                sessionDir.resolve("session.log"),
                headerLog,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING,
            )
        }
    }

    override fun onChunkRecorded(sessionDirName: String, record: AiAuditChunkRecord) {
        runSafely("write chunk #${record.chunkIndex} audit for '$sessionDirName'") {
            val sessionDir = resolveSessionDirectory(sessionDirName)
            val chunkDirName = record.chunkIndex.toString().padStart(3, '0')
            val chunkDir = sessionDir.resolve("chunks").resolve(chunkDirName)
            PathService.ensureDirectoryCreated(chunkDir)

            val metadata = AiAuditChunkMetadata(
                chunkIndex = record.chunkIndex,
                entryCount = record.entryCount,
                processedCount = record.processedCount,
                httpStatusCode = record.httpStatusCode,
                retryCount = record.retryCount,
                ttftMs = record.ttftMs,
                durationMs = record.durationMs,
                finishReason = record.finishReason?.name,
                usage = record.usage?.let(AiAuditUsageSnapshot::from),
                warnings = record.warnings,
                error = record.error,
            )
            writeJson(chunkDir.resolve("metadata.json"), metadata)

            val contextSnapshot = AiAuditChunkContext(
                enabled = record.contextEnabled,
                itemCount = record.contextItemCount,
                totalChars = record.contextChars,
                estimatedTokens = record.contextEstimatedTokens,
                truncated = record.contextTruncated,
                contributors = record.contributorRecords,
            )
            writeJson(chunkDir.resolve("context.json"), contextSnapshot)

            Files.writeString(chunkDir.resolve("system-prompt.md"), record.systemPrompt, StandardCharsets.UTF_8)
            Files.writeString(chunkDir.resolve("user-prompt.md"), record.userPrompt, StandardCharsets.UTF_8)
            Files.writeString(chunkDir.resolve("input.txt"), record.inputText, StandardCharsets.UTF_8)
            Files.writeString(chunkDir.resolve("thinking.txt"), record.thinkingText, StandardCharsets.UTF_8)
            Files.writeString(chunkDir.resolve("output.txt"), record.outputText, StandardCharsets.UTF_8)

            val logEntry = buildString {
                appendLine("--- Chunk #$chunkDirName ---")
                appendLine(
                    "Entries    : ${record.processedCount}/${record.entryCount}, " +
                        "HTTP=${record.httpStatusCode ?: "N/A"}, Retries=${record.retryCount}, " +
                        "TTFT=${record.ttftMs ?: -1}ms, Duration=${record.durationMs}ms, Finish=${record.finishReason ?: "N/A"}",
                )
                if (record.sanitizedHeaders.isNotEmpty()) {
                    appendLine("Headers    : ${record.sanitizedHeaders}")
                }
                if (record.attemptLogs.isNotEmpty()) {
                    val attemptsSummary = record.attemptLogs.joinToString("; ") { attempt ->
                        buildString {
                            append("#").append(attempt.attempt)
                            append(" status=").append(attempt.statusCode ?: -1)
                            append(" cost=").append(attempt.durationMs).append("ms")
                            attempt.retryDelayMs?.let { append(" backoff=").append(it).append("ms") }
                            attempt.error?.let { append(" err=").append(it) }
                        }
                    }
                    appendLine("Attempts   : $attemptsSummary")
                }
                appendLine(
                    "Context    : enabled=${record.contextEnabled}, items=${record.contextItemCount}, " +
                        "chars=${record.contextChars}, estTokens=${record.contextEstimatedTokens}, truncated=${record.contextTruncated}",
                )
                if (record.contributorRecords.isNotEmpty()) {
                    val contribSummary = record.contributorRecords.joinToString { "${it.id}(${it.acceptedCount}/${it.itemCount})" }
                    appendLine("Contrib    : $contribSummary")
                }
                record.usage?.let { usage ->
                    appendLine(
                        "Usage      : in=${usage.inputTokens}, out=${usage.outputTokens}, " +
                            "cached=${usage.cachedInputTokens}, reasoning=${usage.reasoningTokens}, total=${usage.totalTokens}",
                    )
                }
                for (warning in record.warnings) {
                    appendLine("Warning    : $warning")
                }
                record.error?.let { err ->
                    appendLine("Error      : $err")
                }
                appendLine()
            }
            appendSessionLog(sessionDir, logEntry)
        }
    }

    override fun onSessionFinished(sessionDirName: String, record: AiAuditSessionRecord) {
        runSafely("write session finish audit for '$sessionDirName'") {
            val sessionDir = resolveSessionDirectory(sessionDirName)
            PathService.ensureDirectoryCreated(sessionDir)
            writeJson(sessionDir.resolve("session.json"), record)

            val footerLog = buildString {
                appendLine("=== AI Audit Session Finished ===")
                appendLine("Status     : ${record.status}")
                appendLine("Finished At: ${record.finishedAt.orEmpty()} (${record.durationMs}ms)")
                record.usage?.let { usage ->
                    appendLine(
                        "Total Usage: in=${usage.inputTokens}, out=${usage.outputTokens}, " +
                            "cached=${usage.cachedInputTokens}, reasoning=${usage.reasoningTokens}, total=${usage.totalTokens}",
                    )
                }
                appendLine("Chunks     : ${record.chunks.size}, Warnings: ${record.warnings.size}")
                if (record.contextContributors.isNotEmpty()) {
                    appendLine("Contributors: ${record.contextContributors.joinToString()}")
                }
                record.error?.let { err ->
                    appendLine("Error      : $err")
                }
            }
            appendSessionLog(sessionDir, footerLog)
        }
    }

    private fun appendSessionLog(sessionDir: Path, text: String) {
        synchronized(logLock) {
            PathService.ensureDirectoryCreated(sessionDir)
            Files.writeString(
                sessionDir.resolve("session.log"),
                text,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND,
            )
        }
    }

    private inline fun <reified T> writeJson(path: Path, value: T) {
        PathService.ensureParentDirectoryCreated(path)
        val jsonText = JsonService.write(value, AUDIT_JSON_OPTIONS)
        Files.writeString(path, jsonText, StandardCharsets.UTF_8)
    }

    private inline fun runSafely(action: String, block: () -> Unit) {
        try {
            block()
        } catch (e: ProcessCanceledException) {
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            logger.warn("Failed to $action: ${e.message}", e)
        }
    }

    companion object {
        private val AUDIT_JSON_OPTIONS = JsonOptions(
            prettyPrint = true,
            prettyPrintIndent = "  ",
            encodeDefaults = true,
            explicitNulls = false,
        )

        @JvmField
        val DEFAULT: FileAiAuditSink = FileAiAuditSink()
    }
}
