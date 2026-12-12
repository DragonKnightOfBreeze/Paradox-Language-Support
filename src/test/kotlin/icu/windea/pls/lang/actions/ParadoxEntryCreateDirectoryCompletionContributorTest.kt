package icu.windea.pls.lang.actions

import com.intellij.openapi.vfs.VfsUtil
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiManager
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleIcons
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.ParadoxRootInfo
import icu.windea.pls.model.analysis.ParadoxRootMetadata
import icu.windea.pls.model.analysis.ParadoxRootMetadataInfo
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.nio.file.Files
import java.nio.file.Path

/**
 * @see ParadoxEntryCreateDirectoryCompletionContributor
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxEntryCreateDirectoryCompletionContributorTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val contributor = ParadoxEntryCreateDirectoryCompletionContributor()
    private val tempDirs = mutableListOf<Path>()

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() {
        clearIntegrationTest()
        tempDirs.forEach { it.toFile().deleteRecursively() }
        tempDirs.clear()
    }

    private fun createRealDir(prefix: String, subPath: String? = null): VirtualFile {
        val dir = Files.createTempDirectory(prefix)
        tempDirs.add(dir)
        addAdditionalAllowedRoots(dir)
        val target = if (subPath == null) dir else Files.createDirectories(dir.resolve(subPath))
        return VfsUtil.findFile(target, true)!!
    }

    private fun eu5RootInfo(rootFile: VirtualFile): ParadoxRootInfo.Game {
        val metadata = object : ParadoxRootMetadata.Game {
            override val gameType: ParadoxGameType = ParadoxGameType.Eu5
            override val name: String = "Eu5"
            override val version: String? = null
            override val rootPath: Path = rootFile.toNioPath()
            override val infoPath: Path? = null
            override val info: ParadoxRootMetadataInfo? = null
            override val infoPresentablePath: String? = null
        }
        return ParadoxRootInfo.Game(rootFile, metadata)
    }

    @Test
    fun testGetVariants_atGameRootListsPredefinedEntriesWithoutWildcards() {
        val rootDir = createRealDir("eu5_entry_root")
        val rootInfo = eu5RootInfo(rootDir)
        rootDir.injectFileInfo(rootInfo, "", entry = "")
        val psiDir = PsiManager.getInstance(project).findDirectory(rootDir)!!

        val variants = contributor.getVariants(psiDir)
        val paths = variants.map { it.path }.toSet()
        Assert.assertEquals(
            setOf(
                "clausewitz/loading_screen",
                "clausewitz/main_menu",
                "game/in_game",
                "game/loading_screen",
                "game/main_menu",
                "jomini/loading_screen",
                "jomini/main_menu",
            ),
            paths,
        )
        Assert.assertTrue(variants.all { it.icon == ChronicleIcons.General.EntryDirectory })
        Assert.assertTrue(contributor.description.isNotEmpty())
    }

    @Test
    fun testGetVariants_underIntermediateDirStripsPrefix() {
        val rootDir = createRealDir("eu5_entry_mid")
        val gameDir = VfsUtil.findFile(Files.createDirectories(rootDir.toNioPath().resolve("game")), true)!!
        val rootInfo = eu5RootInfo(rootDir)
        gameDir.injectFileInfo(rootInfo, "game", entry = "")
        val psiDir = PsiManager.getInstance(project).findDirectory(gameDir)!!

        val paths = contributor.getVariants(psiDir).map { it.path }.toSet()
        Assert.assertEquals(setOf("in_game", "loading_screen", "main_menu"), paths)
    }

    @Test
    fun testGetVariants_returnsEmptyWhenInsideEntryOrMissingFileInfo() {
        val rootDir = createRealDir("eu5_inside_entry")
        val inGameDir = VfsUtil.findFile(Files.createDirectories(rootDir.toNioPath().resolve("game/in_game")), true)!!
        val rootInfo = eu5RootInfo(rootDir)
        inGameDir.injectFileInfo(rootInfo, "", entry = "game/in_game")
        val inGamePsiDir = PsiManager.getInstance(project).findDirectory(inGameDir)!!
        Assert.assertTrue(contributor.getVariants(inGamePsiDir).isEmpty())

        val plainDir = myFixture.tempDirFixture.findOrCreateDir("plain_entry_dir")
        val plainPsiDir = PsiManager.getInstance(project).findDirectory(plainDir)!!
        Assert.assertTrue(contributor.getVariants(plainPsiDir).isEmpty())
    }
}
