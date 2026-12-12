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
 * @see CopyPathFromEntryProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CopyPathFromEntryProviderTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val provider = CopyPathFromEntryProvider()

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testGetPathToElement_returnsPathRelativeToEntry() {
        val psiFile = myFixture.configureByText("entry_rel.test.txt", "a = 1")
        psiFile.virtualFile.injectFileInfo(ParadoxGameType.Eu5, "common/scripted_effects/test.txt", entry = "game/in_game")

        Assert.assertEquals(
            "common/scripted_effects/test.txt",
            provider.getPathToElement(project, psiFile.virtualFile, myFixture.editor),
        )
    }

    @Test
    fun testGetPathToElement_excludesEntryDirectoryItselfAndMissingFileInfo() {
        val entryDir = myFixture.tempDirFixture.findOrCreateDir("entry_dir")
        entryDir.injectFileInfo(ParadoxGameType.Eu5, "", entry = "game/in_game")
        Assert.assertNull(provider.getPathToElement(project, entryDir, null))

        val plainDir = myFixture.tempDirFixture.findOrCreateDir("plain_dir")
        Assert.assertNull(provider.getPathToElement(project, plainDir, null))
        Assert.assertNull(provider.getPathToElement(project, null, null))
    }
}
