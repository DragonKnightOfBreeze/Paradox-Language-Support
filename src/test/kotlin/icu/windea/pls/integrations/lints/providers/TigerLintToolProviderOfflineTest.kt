package icu.windea.pls.integrations.lints.providers

import com.intellij.openapi.application.runWriteAction
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.base.settings.ChronicleIntegrationSettings
import icu.windea.pls.core.util.io.deleteQuietly
import icu.windea.pls.integrations.lints.LintRequest
import icu.windea.pls.integrations.lints.TigerConfFileListener
import icu.windea.pls.integrations.lints.TigerLintToolService
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.collectMatrixFailures
import kotlinx.coroutines.runBlocking
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.absolutePathString
import kotlin.io.path.createDirectories

/**
 * @see TigerLintToolProvider
 * @see TigerConfFileListener
 * @see TigerLintToolService
 */
@RunWith(JUnit4::class)
class TigerLintToolProviderOfflineTest : BasePlatformTestCase() {
    private val tempDir = Path.of("build", "tmp", "tiger-lint-provider-offline-test").toAbsolutePath().normalize()
    private val lintState get() = ChronicleIntegrationSettings.getInstance().state.lint

    private var origEnableTiger = false
    private var origCk3Path: String? = null
    private var origEu5Path: String? = null
    private var origHoi4Path: String? = null
    private var origIrPath: String? = null
    private var origVic3Path: String? = null

    override fun setUp() {
        super.setUp()
        tempDir.deleteQuietly(recursive = true)
        tempDir.createDirectories()
        origEnableTiger = lintState.enableTiger
        origCk3Path = lintState.ck3TigerPath
        origEu5Path = lintState.eu5TigerPath
        origHoi4Path = lintState.hoi4TigerPath
        origIrPath = lintState.irTigerPath
        origVic3Path = lintState.vic3TigerPath
        lintState.enableTiger = true
    }

    override fun tearDown() {
        try {
            lintState.enableTiger = origEnableTiger
            lintState.ck3TigerPath = origCk3Path
            lintState.eu5TigerPath = origEu5Path
            lintState.hoi4TigerPath = origHoi4Path
            lintState.irTigerPath = origIrPath
            lintState.vic3TigerPath = origVic3Path
            tempDir.deleteQuietly(recursive = true)
        } finally {
            super.tearDown()
        }
    }

    // region Providers

    @Test
    fun allConcreteProviders_supportGameTypesAndValidateExecutableAndConfPathsOffline() {
        val cases = listOf(
            Triple(TigerLintToolProvider.Ck3(), ParadoxGameType.Ck3) { p: String? -> lintState.ck3TigerPath = p },
            Triple(TigerLintToolProvider.Eu5(), ParadoxGameType.Eu5) { p: String? -> lintState.eu5TigerPath = p },
            Triple(TigerLintToolProvider.Hoi4(), ParadoxGameType.Hoi4) { p: String? -> lintState.hoi4TigerPath = p },
            Triple(TigerLintToolProvider.Ir(), ParadoxGameType.Ir) { p: String? -> lintState.irTigerPath = p },
            Triple(TigerLintToolProvider.Vic3(), ParadoxGameType.Vic3) { p: String? -> lintState.vic3TigerPath = p },
        )
        collectMatrixFailures("TigerLintToolProvider offline matrix") {
            for ((provider, gameType, setPath) in cases) {
                runCase(provider.name) {
                    Assert.assertTrue(provider.isEnabled())
                    Assert.assertTrue(provider.isSupported(gameType))
                    Assert.assertFalse(provider.isSupported(ParadoxGameType.Stellaris))

                    val exe = tempDir.resolve("${provider.name}.exe").also { Files.writeString(it, "stub") }
                    val wrongName = tempDir.resolve("other.exe").also { Files.writeString(it, "stub") }
                    setPath(exe.absolutePathString())
                    Assert.assertEquals(exe, provider.getExecutablePath())
                    Assert.assertTrue(provider.validateExecutablePath(exe))
                    Assert.assertFalse(provider.validateExecutablePath(wrongName))
                    Assert.assertFalse(provider.validateExecutablePath(tempDir))

                    val conf = tempDir.resolve("${provider.name}.conf").also { Files.writeString(it, "") }
                    val txt = tempDir.resolve("${provider.name}.txt").also { Files.writeString(it, "") }
                    Assert.assertTrue(provider.validateConfPath(conf))
                    Assert.assertFalse(provider.validateConfPath(txt))
                    Assert.assertFalse(provider.validateConfPath(tempDir))
                }
            }
        }
    }

    @Test
    fun validateRootDirectory_rejectsNonTigerRequest() {
        val invalidRequest = object : LintRequest {
            override val name: String = "other"
            override val gameType: ParadoxGameType = ParadoxGameType.Ck3
        }
        Assert.assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                TigerLintToolProvider.Eu5().validateRootDirectory(invalidRequest)
            }
        }
    }

    // endregion

    // region TigerConfFileListener & TigerLintToolService

    private val ck3Tracker get() = TigerLintToolService.getInstance().getModificationTracker(ParadoxGameType.Ck3)
    private val eu5Tracker get() = TigerLintToolService.getInstance().getModificationTracker(ParadoxGameType.Eu5)

    @Test
    fun confFileListener_creatingMatchingConfFileBumpsOnlyMatchingGameTypeTracker() {
        val ck3Before = ck3Tracker.modificationCount
        val eu5Before = eu5Tracker.modificationCount

        myFixture.addFileToProject("ck3-tiger.conf", "")

        Assert.assertTrue(ck3Tracker.modificationCount > ck3Before)
        Assert.assertEquals(eu5Before, eu5Tracker.modificationCount)
    }

    @Test
    fun confFileListener_changingMatchingConfFileContentBumpsMatchingGameTypeTracker() {
        val confFile = myFixture.addFileToProject("ck3-tiger.conf", "").virtualFile
        val ck3Before = ck3Tracker.modificationCount

        runWriteAction { VfsUtil.saveText(confFile, "changed = yes") }

        Assert.assertTrue(ck3Tracker.modificationCount > ck3Before)
    }

    @Test
    fun confFileListener_ignoresNonConfFiles() {
        val ck3Before = ck3Tracker.modificationCount
        val eu5Before = eu5Tracker.modificationCount

        myFixture.addFileToProject("notes.txt", "")

        Assert.assertEquals(ck3Before, ck3Tracker.modificationCount)
        Assert.assertEquals(eu5Before, eu5Tracker.modificationCount)
    }

    @Test
    fun tigerLintToolService_collectRequestReturnsNullForNonParadoxFile() {
        val nonParadox = myFixture.configureByText("plain.md", "# hi")
        Assert.assertNull(TigerLintToolService.getInstance().collectRequest(nonParadox))
    }

    @Test
    fun tigerLintToolService_collectRequestReturnsNullWhenTigerDisabled() {
        lintState.enableTiger = false
        val service = TigerLintToolService.getInstance()
        val script = myFixture.configureByText("test.txt", "a = b")
        Assert.assertNull(service.collectRequest(script))
        Assert.assertNull(service.findTool(ParadoxGameType.Ck3))
    }

    // endregion
}
