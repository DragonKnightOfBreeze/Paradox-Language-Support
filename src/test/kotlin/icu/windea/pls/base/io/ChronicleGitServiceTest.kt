package icu.windea.pls.base.io

import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.core.execution.ExecutionTimeouts
import icu.windea.pls.core.execution.ProcessExecutor
import icu.windea.pls.core.util.io.deleteQuietly
import org.junit.Assert
import org.junit.Assume
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.readText
import kotlin.io.path.writeText

/**
 * @see ChronicleGitService
 * @see ChronicleGitServiceImpl
 */
@RunWith(Enclosed::class)
class ChronicleGitServiceTest {
    @RunWith(JUnit4::class)
    class UnitTests {
        private val service = ChronicleGitServiceImpl()
        private val root = Path.of("build/tmp/base-io-git-unit-test")

        @Before
        fun doSetUp() {
            root.deleteQuietly(recursive = true)
            root.createDirectories()
        }

        @After
        fun doTearDown() {
            root.deleteQuietly(recursive = true)
        }

        @Test
        fun getRepositoryPathFromUrl_stripsOptionalGitSuffix() {
            Assert.assertEquals("repo", service.getRepositoryPathFromUrl("https://example.com/repo.git"))
            Assert.assertEquals("repo", service.getRepositoryPathFromUrl("https://example.com/repo"))
        }

        @Test
        fun isUpdateToDate_matchesUpToDateOutputs() {
            Assert.assertTrue(service.isUpdateToDate(null))
            Assert.assertTrue(service.isUpdateToDate(""))
            Assert.assertTrue(service.isUpdateToDate("Already up to date."))
            Assert.assertFalse(service.isUpdateToDate("Updated 1 file"))
        }

        @Test
        fun lsRemote_andCheckRemote_returnMatchingRemoteRefs() {
            assumeGitAvailable()
            val source = createRepository(root, "ls-source")
            val remoteUrl = remoteUrlOf(source)

            val lsOutput = service.lsRemote(remoteUrl)
            Assert.assertTrue(lsOutput.contains("refs/heads/master") || lsOutput.contains("refs/heads/main"))
            Assert.assertEquals(lsOutput, service.checkRemote(remoteUrl))
        }

        @Test
        fun clone_clonesRepositoryContentIntoTargetDirectory() {
            assumeGitAvailable()
            val source = createRepository(root, "clone-source")
            val parent = root.resolve("clone-target").also { it.createDirectories() }

            service.clone(remoteUrlOf(source), parent)

            val cloned = parent.resolve(source.fileName.toString())
            Assert.assertTrue(Files.isRegularFile(cloned.resolve("file.txt")))
            Assert.assertEquals("initial", cloned.resolve("file.txt").readText())
        }

        @Test
        fun pull_fetchesNewCommitsIntoClonedRepository() {
            assumeGitAvailable()
            val source = createRepository(root, "pull-source")
            val remoteUrl = remoteUrlOf(source)
            val parent = root.resolve("pull-target").also { it.createDirectories() }
            service.clone(remoteUrl, parent)
            val cloned = parent.resolve(source.fileName.toString())

            source.resolve("file.txt").writeText("updated")
            runGit(source, "add", ".")
            runGit(source, "commit", "-m", "update")

            val output = service.pull(remoteUrl, cloned)
            Assert.assertTrue(output.isNotEmpty())
            Assert.assertEquals("updated", cloned.resolve("file.txt").readText())
        }

        @Test
        fun syncFromRemote_clonesInitiallyThenPullsUpdates() {
            assumeGitAvailable()
            val source = createRepository(root, "sync-source")
            val remoteUrl = remoteUrlOf(source)
            val parent = root.resolve("sync-target").also { it.createDirectories() }

            service.syncFromRemote(remoteUrl, parent.toString())
            val cloned = parent.resolve(source.fileName.toString())
            Assert.assertEquals("initial", cloned.resolve("file.txt").readText())

            source.resolve("file.txt").writeText("updated")
            runGit(source, "add", ".")
            runGit(source, "commit", "-m", "update")

            service.syncFromRemote(remoteUrl, parent.toString())
            Assert.assertEquals("updated", cloned.resolve("file.txt").readText())
        }
    }

    @RunWith(JUnit4::class)
    class PlatformTests : BasePlatformTestCase() {
        private val service = ChronicleGitServiceImpl()
        private val root = Path.of("build/tmp/base-io-git-platform-test")

        @Before
        fun doSetUp() {
            assumeGitAvailable()
            root.deleteQuietly(recursive = true)
            root.createDirectories()
        }

        @After
        fun doTearDown() {
            root.deleteQuietly(recursive = true)
        }

        @Test
        fun getRemoteUrls_readsConfiguredOriginUrlFromVirtualFile() {
            val repository = createRepository(root, "remote-url-repo")
            runGit(repository, "remote", "add", "origin", "https://example.com/demo.git")

            val vFile = ApplicationManager.getApplication().runWriteAction<VirtualFile?> {
                VfsUtil.findFileByIoFile(repository.toFile(), true)
            }
            Assert.assertNotNull(vFile)
            Assert.assertEquals(listOf("https://example.com/demo.git"), service.getRemoteUrls(vFile!!))
        }
    }

    private companion object {
        private fun remoteUrlOf(path: Path): String {
            return path.toUri().toString().removeSuffix("/")
        }

        private fun createRepository(root: Path, name: String): Path {
            val repository = root.resolve(name).also { it.createDirectories() }
            runGit(repository, "init")
            repository.resolve("file.txt").writeText("initial")
            runGit(repository, "add", ".")
            runGit(repository, "commit", "-m", "initial")
            return repository
        }

        private fun runGit(workDirectory: Path, vararg arguments: String) {
            val commandLine = GeneralCommandLine(
                listOf(
                    "git",
                    "-c", "user.name=Chronicle Test",
                    "-c", "user.email=chronicle-test@example.com",
                ) + arguments,
            ).withWorkingDirectory(workDirectory).withCharset(Charsets.UTF_8)
            val output = ProcessExecutor(commandLine).withTimeout(ExecutionTimeouts.normal).execute()
            Assert.assertEquals("git ${arguments.joinToString(" ")} failed: ${output.stderr}", 0, output.exitCode)
        }

        private fun assumeGitAvailable() {
            val output = runCatching {
                ProcessExecutor(GeneralCommandLine("git", "--version"))
                    .withTimeout(ExecutionTimeouts.short)
                    .execute()
            }.getOrNull()
            Assume.assumeTrue("Git is not available", output != null && output.exitCode == 0)
        }
    }
}
