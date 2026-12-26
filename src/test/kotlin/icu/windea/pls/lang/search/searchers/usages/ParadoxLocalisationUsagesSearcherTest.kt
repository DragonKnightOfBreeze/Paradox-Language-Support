package icu.windea.pls.lang.search.searchers.usages

import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.search.UsageSearchContext
import com.intellij.psi.search.searches.ReferencesSearch
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.wordRequests
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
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
 * @see ParadoxLocalisationUsagesSearcher
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationUsagesSearcherTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testProcessQuery_normalLocalisation_isCaseSensitive() {
        markFileInfo(gameType, "localisation/grimoires/grimoires_l_english.test.yml")
        myFixture.configureByText("grimoires_l_english.test.yml", "l_english:\n <caret>book_of_breeze:0 \"Book of Breeze\"\n")
        val target = myFixture.findElementAtCaret()!!.parentOfType<ParadoxLocalisationProperty>()!!
        val params = ReferencesSearch.SearchParameters(target, GlobalSearchScope.projectScope(project), false)

        ParadoxLocalisationUsagesSearcher().processQuery(params) { true }

        val req = params.optimizer.wordRequests.singleOrNull { it.word == "book_of_breeze" }
        Assert.assertNotNull(req)
        req!!
        val expectedContext = UsageSearchContext.IN_CODE or UsageSearchContext.IN_COMMENTS
        Assert.assertEquals(expectedContext.toInt(), req.searchContext.toInt())
        Assert.assertTrue(req.caseSensitive)
    }

    @Test
    fun testProcessQuery_modifierLocalisation_isCaseInsensitive() {
        markFileInfo(gameType, "localisation/english/merchant_modifiers_l_english.test.yml")
        myFixture.configureByText("merchant_modifiers_l_english.test.yml", "l_english:\n <caret>MOD_AMBER_TRADE_ADD:0 \"Amber Trade Value\"\n")
        val target = myFixture.findElementAtCaret()!!.parentOfType<ParadoxLocalisationProperty>()!!
        val params = ReferencesSearch.SearchParameters(target, GlobalSearchScope.projectScope(project), false)

        ParadoxLocalisationUsagesSearcher().processQuery(params) { true }

        val req = params.optimizer.wordRequests.singleOrNull { it.word == "MOD_AMBER_TRADE_ADD" }
        Assert.assertNotNull(req)
        req!!
        Assert.assertFalse(req.caseSensitive)
    }
}
