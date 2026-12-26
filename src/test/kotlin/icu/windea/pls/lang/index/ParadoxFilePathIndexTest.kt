package icu.windea.pls.lang.index

import com.intellij.psi.PsiFile
import com.intellij.testFramework.TestDataFile
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.indexing.FileBasedIndex
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxFilePathIndex
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxFilePathIndexTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Basic

    @Test
    fun test_Basic() {
        configureMarkedFile("features/index/common/briefest_history/local_vars.test.txt")

        val path = "common/briefest_history/local_vars.test.txt"
        val allKeys = FileBasedIndex.getInstance().getAllKeys(ChronicleIndexKeys.FilePath, project)
        Assert.assertTrue(path in allKeys)
    }

    @Test
    fun test_Localisation() {
        // 本地化文件应当被索引
        configureMarkedFile("features/index/localisation/grimoires/grimoires_l_english.test.yml")

        val path = "localisation/grimoires/grimoires_l_english.test.yml"
        val allKeys = FileBasedIndex.getInstance().getAllKeys(ChronicleIndexKeys.FilePath, project)
        Assert.assertTrue(path in allKeys)
    }

    // endregion

    private fun configureMarkedFile(@TestDataFile testDataPath: String, relPath: String = testDataPath.removePrefix("features/index/")): PsiFile {
        markFileInfo(gameType, relPath)
        return myFixture.configureByFile(testDataPath)
    }
}
