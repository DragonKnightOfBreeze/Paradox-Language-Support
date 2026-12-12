package icu.windea.pls.lang.actions

import com.intellij.openapi.vfs.VfsUtil
import com.intellij.psi.PsiManager
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.indexing.FileBasedIndex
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
 * @see ParadoxCreateDirectoryCompletionContributor
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxCreateDirectoryCompletionContributorTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val contributor = ParadoxCreateDirectoryCompletionContributor()
    private val tempDirs = mutableListOf<Path>()

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() {
        clearIntegrationTest()
        tempDirs.forEach { it.toFile().deleteRecursively() }
        tempDirs.clear()
    }

    @Test
    fun testGetVariants_atEntryRootIncludesDefaultsAndIndexedDirectories() {
        val customSubDir = myFixture.tempDirFixture.findOrCreateDir("indexed_root/common/custom_sub")
        customSubDir.injectFileInfo(ParadoxGameType.Stellaris, "common/custom_sub")
        FileBasedIndex.getInstance().requestReindex(customSubDir)

        val entryDir = myFixture.tempDirFixture.findOrCreateDir("entry_root")
        entryDir.injectFileInfo(ParadoxGameType.Stellaris, "", entry = "")
        val psiDir = PsiManager.getInstance(project).findDirectory(entryDir)!!

        val variantPaths = contributor.getVariants(psiDir).map { it.path }.toSet()
        Assert.assertTrue(variantPaths.containsAll(setOf("common", "events", "gfx", "interface", "localisation")))
        Assert.assertTrue(variantPaths.contains("common/custom_sub"))
        Assert.assertTrue(contributor.description.isNotEmpty())
    }

    @Test
    fun testGetVariants_insideSubdirectoryStripsPrefixAndSkipsDefaults() {
        val subAlphaDir = myFixture.tempDirFixture.findOrCreateDir("indexed_sub/common/sub_alpha")
        subAlphaDir.injectFileInfo(ParadoxGameType.Stellaris, "common/sub_alpha")
        FileBasedIndex.getInstance().requestReindex(subAlphaDir)

        val commonDir = myFixture.tempDirFixture.findOrCreateDir("entry_common")
        commonDir.injectFileInfo(ParadoxGameType.Stellaris, "common", entry = "")
        val psiDir = PsiManager.getInstance(project).findDirectory(commonDir)!!

        val variantPaths = contributor.getVariants(psiDir).map { it.path }.toSet()
        Assert.assertTrue(variantPaths.contains("sub_alpha"))
        Assert.assertFalse(variantPaths.contains("events"))
    }

    @Test
    fun testGetVariants_returnsEmptyWhenNotInEntryOrMissingFileInfo() {
        val plainDir = myFixture.tempDirFixture.findOrCreateDir("plain_dir_comp")
        val plainPsiDir = PsiManager.getInstance(project).findDirectory(plainDir)!!
        Assert.assertTrue(contributor.getVariants(plainPsiDir).isEmpty())

        val tempDir = Files.createTempDirectory("eu5_non_entry")
        tempDirs.add(tempDir)
        addAdditionalAllowedRoots(tempDir)
        val eu5Root = VfsUtil.findFile(tempDir, true)!!
        val metadata = object : ParadoxRootMetadata.Game {
            override val gameType: ParadoxGameType = ParadoxGameType.Eu5
            override val name: String = "Eu5"
            override val version: String? = null
            override val rootPath: Path = eu5Root.toNioPath()
            override val infoPath: Path? = null
            override val info: ParadoxRootMetadataInfo? = null
            override val infoPresentablePath: String? = null
        }
        eu5Root.injectFileInfo(ParadoxRootInfo.Game(eu5Root, metadata), "", entry = "")
        val eu5PsiDir = PsiManager.getInstance(project).findDirectory(eu5Root)!!
        Assert.assertTrue(contributor.getVariants(eu5PsiDir).isEmpty())
    }
}
