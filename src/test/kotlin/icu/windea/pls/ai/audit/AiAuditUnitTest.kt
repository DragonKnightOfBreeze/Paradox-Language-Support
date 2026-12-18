package icu.windea.pls.ai.audit

import icu.windea.pls.ai.model.AiFinishReason
import icu.windea.pls.ai.model.AiUsage
import icu.windea.pls.ai.transport.AiHttpAttemptTelemetry
import icu.windea.pls.core.util.io.deleteQuietly
import kotlinx.coroutines.CancellationException
import org.junit.After
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.nio.file.Files
import java.nio.file.Path

/**
 * @see AiAuditOptions
 * @see AiAuditSession
 * @see CompositeAiAuditSink
 * @see ConsoleAiAuditSink
 * @see FileAiAuditSink
 */
@RunWith(JUnit4::class)
class AiAuditUnitTest {
    private val testDir = Path.of("build", "tmp", "ai-audit-unit-test").toAbsolutePath().normalize()

    @After
    fun cleanUp() {
        testDir.deleteQuietly(recursive = true)
    }

    @Test
    fun defaultSessionDirectoryName_handlesIllegalCharsBlankAndHyphens() {
        Assert.assertEquals("ai-task@session", AiAuditOptions.defaultSessionDirectoryName("///", "   "))
        Assert.assertEquals("loc-translate@s1", AiAuditOptions.defaultSessionDirectoryName("--loc/translate--", " s1 "))
    }

    @Test
    fun session_finishIsIdempotentAndRecordChunkAggregatesContributors() {
        var finishCalls = 0
        var lastFinishedRecord: AiAuditSessionRecord? = null
        val recordingSink = object : AiAuditSink {
            override fun onSessionStarted(sessionDirName: String, record: AiAuditSessionRecord) {}
            override fun onChunkRecorded(sessionDirName: String, record: AiAuditChunkRecord) {}
            override fun onSessionFinished(sessionDirName: String, record: AiAuditSessionRecord) {
                finishCalls++
                lastFinishedRecord = record
            }
        }

        val session = AiAuditSession(
            sessionId = "s-1",
            sessionDirName = "task@s-1",
            startInfo = AiAuditSessionStartInfo("task", "p", null, "OPENAI", "m", "https://api.test/v1?key=AIzaTopSecret"),
            sink = recordingSink,
            secretsToRedact = listOf("sk-secret-1234"),
        )
        session.notifyStarted()

        val c1Stat = AiAuditContributorRecord("ctx-a", "ClassA", itemCount = 2, charCount = 30, acceptedCount = 1)
        val c2Stat = AiAuditContributorRecord("ctx-b", "ClassB", itemCount = 1, charCount = 10, acceptedCount = 1)
        session.recordChunk(
            AiAuditChunkRecord(
                chunkIndex = 1,
                entryCount = 2,
                processedCount = 2,
                attemptLogs = listOf(AiHttpAttemptTelemetry(attempt = 1, statusCode = 500, error = "fail sk-secret-1234")),
                contributorRecords = listOf(c1Stat),
                warnings = listOf("warn Bearer sk-secret-1234"),
                error = "err sk-secret-1234",
            ),
        )
        session.recordChunk(
            AiAuditChunkRecord(
                chunkIndex = 2,
                entryCount = 1,
                processedCount = 1,
                contributorRecords = listOf(c1Stat, c2Stat),
            ),
        )

        session.finish(AiAuditSessionOutcome(status = AiAuditSessionStatus.SUCCEEDED))
        session.finish(AiAuditSessionOutcome(status = AiAuditSessionStatus.FAILED))

        Assert.assertEquals(1, finishCalls)
        val finalRecord = lastFinishedRecord!!
        Assert.assertEquals(AiAuditSessionStatus.SUCCEEDED, finalRecord.status)
        Assert.assertEquals(listOf("ctx-a", "ctx-b"), finalRecord.contextContributors)
        val aggA = finalRecord.contextStats.first { it.id == "ctx-a" }
        Assert.assertEquals(4, aggA.itemCount)
        Assert.assertEquals(60, aggA.charCount)
        Assert.assertEquals(2, aggA.acceptedCount)
    }

    @Test
    fun compositeSink_rethrowsCancellationAndIsolatesNormalErrors() {
        val normalFailureSink = object : AiAuditSink {
            override fun onSessionStarted(sessionDirName: String, record: AiAuditSessionRecord) = throw IllegalStateException("boom")
            override fun onChunkRecorded(sessionDirName: String, record: AiAuditChunkRecord) = Unit
            override fun onSessionFinished(sessionDirName: String, record: AiAuditSessionRecord) = Unit
        }
        var secondCalled = false
        val healthySink = object : AiAuditSink {
            override fun onSessionStarted(sessionDirName: String, record: AiAuditSessionRecord) {
                secondCalled = true
            }

            override fun onChunkRecorded(sessionDirName: String, record: AiAuditChunkRecord) = Unit
            override fun onSessionFinished(sessionDirName: String, record: AiAuditSessionRecord) = Unit
        }
        val dummyRecord = AiAuditSessionRecord("s1", "task", AiAuditSessionStatus.RUNNING, "now", providerId = "p", protocol = "OPENAI", modelId = "m", endpoint = "http://x")
        CompositeAiAuditSink(listOf(normalFailureSink, healthySink)).onSessionStarted("dir", dummyRecord)
        Assert.assertTrue(secondCalled)

        val cancelSink = object : AiAuditSink {
            override fun onSessionStarted(sessionDirName: String, record: AiAuditSessionRecord) = throw CancellationException("cancelled")
            override fun onChunkRecorded(sessionDirName: String, record: AiAuditChunkRecord) = Unit
            override fun onSessionFinished(sessionDirName: String, record: AiAuditSessionRecord) = Unit
        }
        Assert.assertThrows(CancellationException::class.java) {
            CompositeAiAuditSink(listOf(cancelSink, healthySink)).onSessionStarted("dir", dummyRecord)
        }
    }

    @Test
    fun consoleSink_handlesNullUsageEmptyContributorsAndNullError() {
        val lines = mutableListOf<String>()
        val sink = ConsoleAiAuditSink(printer = { lines += it }, sessionDirectoryResolver = null)
        val record = AiAuditSessionRecord("s1", "task", AiAuditSessionStatus.SUCCEEDED, "now", providerId = "p", protocol = "OPENAI", modelId = "m", endpoint = "http://x")
        sink.onSessionStarted("dir", record)
        sink.onChunkRecorded("dir", AiAuditChunkRecord(chunkIndex = 1, entryCount = 1, processedCount = 1, usage = null))
        sink.onSessionFinished("dir", record)

        val output = lines.joinToString("\n")
        Assert.assertTrue("usage=[N/A]" in output)
        Assert.assertTrue("contributors=[none]" in output)
    }

    @Test
    fun fileSink_appendsMultipleChunksToSessionLogAndRethrowsCancellation() {
        Files.createDirectories(testDir)
        val sink = FileAiAuditSink { testDir }
        val startRecord = AiAuditSessionRecord("s1", "task", AiAuditSessionStatus.RUNNING, "t0", providerId = "p", presetId = null, protocol = "OPENAI", modelId = "m", endpoint = "http://x")
        sink.onSessionStarted("run@1", startRecord)
        sink.onChunkRecorded("run@1", AiAuditChunkRecord(chunkIndex = 1, entryCount = 1, processedCount = 1, finishReason = AiFinishReason.STOP, usage = AiUsage(1, 2, 3)))
        sink.onChunkRecorded("run@1", AiAuditChunkRecord(chunkIndex = 2, entryCount = 1, processedCount = 0, warnings = listOf("w1"), error = "e1"))
        sink.onSessionFinished("run@1", startRecord.copy(status = AiAuditSessionStatus.PARTIAL_SUCCESS))

        val sessionDir = testDir.resolve("run@1")
        val logText = Files.readString(sessionDir.resolve("session.log"))
        Assert.assertTrue("--- Chunk #001 ---" in logText)
        Assert.assertTrue("--- Chunk #002 ---" in logText)
        Assert.assertTrue("=== AI Audit Session Finished ===" in logText)
        Assert.assertTrue(Files.isRegularFile(sessionDir.resolve("chunks/001/metadata.json")))
        Assert.assertTrue(Files.isRegularFile(sessionDir.resolve("chunks/002/metadata.json")))

        val cancellingSink = FileAiAuditSink { throw CancellationException("cancelled") }
        Assert.assertThrows(CancellationException::class.java) {
            cancellingSink.onSessionStarted("run@cancel", startRecord)
        }
    }
}
