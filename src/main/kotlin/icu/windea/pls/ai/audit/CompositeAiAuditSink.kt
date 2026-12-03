package icu.windea.pls.ai.audit

import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.progress.ProcessCanceledException
import kotlinx.coroutines.CancellationException

/**
 * 组合多个 [AiAuditSink] 并隔离各自异常的复合输出器。
 */
class CompositeAiAuditSink(
    private val sinks: List<AiAuditSink>,
) : AiAuditSink {
    private val logger = logger<CompositeAiAuditSink>()

    override fun onSessionStarted(sessionDirName: String, record: AiAuditSessionRecord) {
        forEachSafe { sink -> sink.onSessionStarted(sessionDirName, record) }
    }

    override fun onChunkRecorded(sessionDirName: String, record: AiAuditChunkRecord) {
        forEachSafe { sink -> sink.onChunkRecorded(sessionDirName, record) }
    }

    override fun onSessionFinished(sessionDirName: String, record: AiAuditSessionRecord) {
        forEachSafe { sink -> sink.onSessionFinished(sessionDirName, record) }
    }

    private inline fun forEachSafe(action: (AiAuditSink) -> Unit) {
        for (sink in sinks) {
            try {
                action(sink)
            } catch (e: ProcessCanceledException) {
                throw e
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                logger.warn("Audit sink ${sink::class.java.simpleName} failed: ${e.message}", e)
            }
        }
    }

    companion object {
        @JvmField
        val DEFAULT: CompositeAiAuditSink = CompositeAiAuditSink(emptyList())
    }
}
