package icu.windea.pls.lang.search.searchers.usages

import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.search.UsageSearchContext
import com.intellij.psi.search.searches.ReferencesSearch
import com.intellij.psi.util.parentOfType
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
 * @see CwtConfigUsagesSearcher
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtConfigUsagesSearcherTest : BasePlatformTestCase(), ChronicleTestScope {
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
    fun testProcessQuery_aliasRule_extractsSubNameCaseInsensitively() {
        myFixture.configureByText("alias_rule.cwt", "<caret>alias[trigger:grimoire_trigger_sub] = bool")
        val target = myFixture.findElementAtCaret()!!.parentOfType<CwtProperty>()!!
        val params = ReferencesSearch.SearchParameters(target, GlobalSearchScope.projectScope(project), false)

        CwtConfigUsagesSearcher().processQuery(params) { true }

        val req = params.optimizer.wordRequests.singleOrNull { it.word == "grimoire_trigger_sub" }
        Assert.assertNotNull(req)
        req!!
        Assert.assertEquals(UsageSearchContext.IN_CODE.toInt(), req.searchContext.toInt())
        Assert.assertFalse(req.caseSensitive)
    }

    @Test
    fun testProcessQuery_macroRule_extractsMacroName() {
        myFixture.configureByText("macro_rule.cwt", "<caret>macro[grimoire_macro] = scalar")
        val target = myFixture.findElementAtCaret()!!.parentOfType<CwtProperty>()!!
        val params = ReferencesSearch.SearchParameters(target, GlobalSearchScope.projectScope(project), false)

        CwtConfigUsagesSearcher().processQuery(params) { true }

        Assert.assertTrue(params.optimizer.wordRequests.any { it.word == "grimoire_macro" && !it.caseSensitive })
    }

    @Test
    fun testProcessQuery_linkRule_extractsPrefixWithAndWithoutColon() {
        myFixture.configureByText(
            "link_rule.cwt",
            """
            links = {
                <caret>grimoire_link = {
                    prefix = "grimoire:"
                }
            }
            """.trimIndent(),
        )
        val target = myFixture.findElementAtCaret()!!.parentOfType<CwtProperty>()!!
        val params = ReferencesSearch.SearchParameters(target, GlobalSearchScope.projectScope(project), false)

        CwtConfigUsagesSearcher().processQuery(params) { true }

        val words = params.optimizer.wordRequests.map { it.word }.toSet()
        Assert.assertEquals(setOf("grimoire:", "grimoire"), words)
    }
}
