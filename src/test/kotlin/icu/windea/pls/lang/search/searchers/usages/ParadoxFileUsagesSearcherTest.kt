package icu.windea.pls.lang.search.searchers.usages

import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.search.UsageSearchContext
import com.intellij.psi.search.searches.ReferencesSearch
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.wordRequests
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import kotlin.experimental.or

/**
 * @see ParadoxFileUsagesSearcher
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxFileUsagesSearcherTest : BasePlatformTestCase(), ChronicleTestScope {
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
    fun testProcessQuery_inlineScriptFile_registersExpressionWordRequest() {
        markFileInfo(gameType, "common/inline_scripts/solved_mystery_entry.txt")
        val target = myFixture.configureByFile("features/index/common/inline_scripts/solved_mystery_entry.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val params = ReferencesSearch.SearchParameters(target, GlobalSearchScope.projectScope(project), false)
        ParadoxFileUsagesSearcher().processQuery(params) { true }

        val expectedContext = UsageSearchContext.IN_CODE or UsageSearchContext.IN_STRINGS or UsageSearchContext.IN_COMMENTS
        val req = params.optimizer.wordRequests.firstOrNull { it.word == "solved_mystery_entry" }
        Assert.assertNotNull("Expected 'solved_mystery_entry' in ${params.optimizer.wordRequests.map { it.word }}", req)
        req!!
        Assert.assertEquals(expectedContext.toInt(), req.searchContext.toInt())
        Assert.assertTrue(req.caseSensitive)
    }

    @Test
    fun testProcessQuery_fileWithoutFileInfo_addsNoWordRequest() {
        val target = myFixture.configureByText("plain.cwt", "a = 1")
        val params = ReferencesSearch.SearchParameters(target, GlobalSearchScope.projectScope(project), false)

        ParadoxFileUsagesSearcher().processQuery(params) { true }

        Assert.assertTrue(params.optimizer.wordRequests.isEmpty())
    }
}
