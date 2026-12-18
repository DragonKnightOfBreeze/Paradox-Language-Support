package icu.windea.pls.lang.actions

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CopyPathFromRootProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CopyPathFromRootProviderTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val provider = CopyPathFromRootProvider()

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testGetPathToElement_combinesEntryAndPath() {
        val fileWithEntry = myFixture.configureByText("root_rel_1.test.txt", "a = 1")
        fileWithEntry.virtualFile.injectFileInfo(ParadoxGameType.Eu5, "common/test.txt", entry = "game/in_game")
        Assert.assertEquals(
            "game/in_game/common/test.txt",
            provider.getPathToElement(project, fileWithEntry.virtualFile, myFixture.editor),
        )

        val fileWithoutEntry = myFixture.configureByText("root_rel_2.test.txt", "a = 1")
        fileWithoutEntry.virtualFile.injectFileInfo(ParadoxGameType.Stellaris, "common/test.txt", entry = "")
        Assert.assertEquals(
            "common/test.txt",
            provider.getPathToElement(project, fileWithoutEntry.virtualFile, myFixture.editor),
        )

        val entryDir = myFixture.tempDirFixture.findOrCreateDir("sub_entry")
        entryDir.injectFileInfo(ParadoxGameType.Eu5, "", entry = "game/in_game")
        Assert.assertEquals(
            "game/in_game",
            provider.getPathToElement(project, entryDir, null),
        )
    }

    @Test
    fun testGetPathToElement_excludesRootDirectoryItselfAndMissingFileInfo() {
        val rootDir = myFixture.tempDirFixture.findOrCreateDir("root_dir")
        rootDir.injectFileInfo(ParadoxGameType.Stellaris, "", entry = "")
        Assert.assertNull(provider.getPathToElement(project, rootDir, null))

        val plainDir = myFixture.tempDirFixture.findOrCreateDir("plain_root")
        Assert.assertNull(provider.getPathToElement(project, plainDir, null))
        Assert.assertNull(provider.getPathToElement(project, null, null))
    }
}
