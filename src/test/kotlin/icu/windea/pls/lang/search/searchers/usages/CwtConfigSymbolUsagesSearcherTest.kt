package icu.windea.pls.lang.search.searchers.usages

import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.search.UsageSearchContext
import com.intellij.psi.search.searches.ReferencesSearch
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.lang.wordRequests
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtConfigSymbolUsagesSearcher
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtConfigSymbolUsagesSearcherTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markConfigDirectory("features/index/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testProcessQuery_registersSymbolWordRequestInCwtScope() {
        val file = myFixture.configureByFile("features/index/.config/core/config_symbols.test.cwt")
        val target = PsiTreeUtil.findChildrenOfType(file, CwtProperty::class.java)
            .first { it.name == "type[test_type]" }
        val params = ReferencesSearch.SearchParameters(target, GlobalSearchScope.projectScope(project), false)

        CwtConfigSymbolUsagesSearcher().processQuery(params) { true }

        val requests = params.optimizer.wordRequests
        Assert.assertTrue("Expected word request for 'test_type', got: ${requests.map { it.word }}", requests.any { it.word == "test_type" })
        val req = requests.first { it.word == "test_type" }
        Assert.assertEquals(UsageSearchContext.IN_CODE.toInt(), req.searchContext.toInt())
        Assert.assertTrue(req.caseSensitive)
    }

    @Test
    fun testProcessQuery_nonCwtElement_addsNoWordRequest() {
        myFixture.configureByText("plain.txt", "<caret>grimoire_sample = {}")
        val target = myFixture.findElementAtCaret()!!
        val params = ReferencesSearch.SearchParameters(target, GlobalSearchScope.projectScope(project), false)

        CwtConfigSymbolUsagesSearcher().processQuery(params) { true }

        Assert.assertTrue(params.optimizer.wordRequests.isEmpty())
    }
}
