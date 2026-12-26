package icu.windea.pls.lang.search.searchers.implementations

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.search.searches.DefinitionsScopedSearch
import com.intellij.testFramework.IndexingTestUtil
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
 * @see ParadoxFileImplementationsSearcher
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxFileImplementationsSearcherTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/index")
        markConfigDirectory("features/index/.config")
        initConfigGroups(project, gameType)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testExecute_findsFilesWithSameRelativePath() {
        markFileInfo(gameType, "common/merchant_wolf/00_ledgers.txt")
        myFixture.configureByFile("features/index/common/merchant_wolf/00_ledgers.txt")
        markFileInfo(gameType, "common/merchant_wolf/00_ledgers.txt")
        val copyFile = myFixture.configureByText("00_ledgers_copy.txt", "wheat = { unit = sack }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val results = mutableListOf<PsiElement>()
        val params = DefinitionsScopedSearch.SearchParameters(copyFile, GlobalSearchScope.projectScope(project), false)
        ParadoxFileImplementationsSearcher().execute(params) {
            results += it
            true
        }

        Assert.assertEquals(2, results.size)
        Assert.assertTrue(results.all { it is PsiFile })
        Assert.assertEquals(
            setOf("00_ledgers.txt", "00_ledgers_copy.txt"),
            results.map { (it as PsiFile).name }.toSet(),
        )
    }

    @Test
    fun testExecute_fileWithoutFileInfo_returnsNothing() {
        val plainFile = myFixture.configureByText("plain.cwt", "a = 1")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val results = mutableListOf<PsiElement>()
        val params = DefinitionsScopedSearch.SearchParameters(plainFile, GlobalSearchScope.projectScope(project), false)
        ParadoxFileImplementationsSearcher().execute(params) {
            results += it
            true
        }

        Assert.assertTrue(results.isEmpty())
    }
}
