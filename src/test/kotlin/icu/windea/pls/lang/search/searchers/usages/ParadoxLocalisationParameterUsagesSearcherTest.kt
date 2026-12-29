package icu.windea.pls.lang.search.searchers.usages

import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.search.UsageSearchContext
import com.intellij.psi.search.searches.ReferencesSearch
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.core.util.ReadWriteAccess
import icu.windea.pls.lang.psi.light.ParadoxLocalisationParameterLightElement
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
 * @see ParadoxLocalisationParameterUsagesSearcher
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationParameterUsagesSearcherTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testProcessQuery_registersCaseSensitiveWordRequest() {
        markFileInfo(gameType, "common/merged_samples/00_merged_samples.txt")
        val file = myFixture.configureByFile("features/index/common/merged_samples/00_merged_samples.txt")
        val target = ParadoxLocalisationParameterLightElement(
            parent = file,
            name = "LEDGER_PARAM",
            localisationName = "LEDGER_TITLE",
            localisationIcon = null,
            readWriteAccess = ReadWriteAccess.Write,
            gameType = gameType,
            project = project,
        )
        val params = ReferencesSearch.SearchParameters(target, GlobalSearchScope.projectScope(project), false)

        ParadoxLocalisationParameterUsagesSearcher().processQuery(params) { true }

        val req = params.optimizer.wordRequests.singleOrNull { it.word == "LEDGER_PARAM" }
        Assert.assertNotNull(req)
        req!!
        val expectedContext = UsageSearchContext.IN_CODE or UsageSearchContext.IN_COMMENTS
        Assert.assertEquals(expectedContext.toInt(), req.searchContext.toInt())
        Assert.assertTrue(req.caseSensitive)
    }

    @Test
    fun testProcessQuery_emptyName_addsNoWordRequest() {
        markFileInfo(gameType, "common/merged_samples/00_merged_samples.txt")
        val file = myFixture.configureByFile("features/index/common/merged_samples/00_merged_samples.txt")
        val target = ParadoxLocalisationParameterLightElement(
            parent = file,
            name = "",
            localisationName = "LEDGER_TITLE",
            localisationIcon = null,
            readWriteAccess = ReadWriteAccess.Write,
            gameType = gameType,
            project = project,
        )
        val params = ReferencesSearch.SearchParameters(target, GlobalSearchScope.projectScope(project), false)

        ParadoxLocalisationParameterUsagesSearcher().processQuery(params) { true }

        Assert.assertTrue(params.optimizer.wordRequests.isEmpty())
    }
}
