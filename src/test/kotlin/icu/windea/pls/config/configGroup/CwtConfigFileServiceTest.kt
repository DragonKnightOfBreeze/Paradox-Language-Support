package icu.windea.pls.config.configGroup

import com.intellij.openapi.vfs.VfsUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.core.util.io.toPathOrNull
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleAssume
import icu.windea.pls.test.ChronicleTestScope
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.nio.file.Files
import java.nio.file.Path

/**
 * @see CwtConfigFileService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtConfigFileServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Test
    fun isInternalFile_byPath_checksInternalPrefix() {
        val service = CwtConfigFileService.getInstance()
        Assert.assertTrue(service.isInternalFile("internal/schema.cwt"))
        Assert.assertFalse(service.isInternalFile("common/test.cwt"))
        Assert.assertFalse(service.isInternalFile("schema.cwt"))
    }

    @Test
    fun isInternalFile_virtualFile_requiresConfigDirectoryContext() {
        val service = CwtConfigFileService.getInstance()
        val regularFile = myFixture.addFileToProject("internal/schema.cwt", "properties = {}\n").virtualFile

        Assert.assertNull(service.getFilePath(regularFile, project))
        Assert.assertNull(service.getContainingConfigGroup(regularFile, project))
        Assert.assertFalse(service.isInternalFile(regularFile, project))
        Assert.assertFalse(service.isRootDirectory(regularFile.parent, project))
    }

    @Test
    fun getGameTypeFromRepoFile_coreRepo_test() {
        val projectRoot = findProjectRoot() ?: error("Cannot find project root")
        addAdditionalAllowedRoots(projectRoot)
        val service = CwtConfigFileService.getInstance()

        assertGameTypeFromRepoFile(service, projectRoot, "cwt/core", ParadoxGameType.Core)
    }

    @Test
    fun getGameTypeFromRepoFile_localConfigRepos_test() {
        // 本地规则仓库目录 `cwt/cwtools-*-config` 会被 `.gitignore` 忽略且未作为 git submodules，
        // 属于本地环境依赖：未显式启用时跳过，启用后则要求必须存在并进行校验。
        ChronicleAssume.includeLocalEnv()
        val projectRoot = findProjectRoot() ?: error("Cannot find project root")
        addAdditionalAllowedRoots(projectRoot)
        val service = CwtConfigFileService.getInstance()

        val repoDirs = Files.list(projectRoot.resolve("cwt")).use { stream ->
            stream.filter { Files.isDirectory(it) && it.fileName.toString().startsWith("cwtools-") }
                .sorted()
                .toList()
        }
        Assert.assertFalse("已启用本地环境校验，应存在本地规则仓库目录", repoDirs.isEmpty())

        for (repoDir in repoDirs) {
            val repoName = repoDir.fileName.toString()
            val gameTypeId = repoName.removePrefix("cwtools-").removeSuffix("-config")
            val expectedGameType = ParadoxGameType.get(gameTypeId)
            Assert.assertNotNull("Unknown game type id: $gameTypeId", expectedGameType)
            assertGameTypeFromRepoFile(service, projectRoot, "cwt/$repoName", expectedGameType!!)
        }
    }

    private fun assertGameTypeFromRepoFile(
        service: CwtConfigFileService,
        projectRoot: Path,
        relativeRepoPath: String,
        expectedGameType: ParadoxGameType,
    ) {
        val repoPath = projectRoot.resolve(relativeRepoPath)
        val cwtFile = Files.walk(repoPath).use { stream ->
            stream.filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".cwt") }
                .sorted()
                .findFirst()
                .orElse(null)
        }
        Assert.assertNotNull("No CWT file found under $relativeRepoPath", cwtFile)

        val virtualFile = VfsUtil.findFileByIoFile(cwtFile!!.toFile(), true)
            ?: error("Cannot find virtual file: $cwtFile")
        val gameType = service.getGameTypeFromRepoFile(virtualFile)
        Assert.assertEquals(
            "repo=$relativeRepoPath, file=${virtualFile.path}",
            expectedGameType,
            gameType,
        )
    }

    private fun findProjectRoot(): Path? {
        val testDataPath = getTestDataPath().toPathOrNull()?.toAbsolutePath()?.normalize() ?: return null
        return generateSequence(testDataPath) { it.parent }
            .firstOrNull { Files.isDirectory(it.resolve(".git")) }
    }
}
