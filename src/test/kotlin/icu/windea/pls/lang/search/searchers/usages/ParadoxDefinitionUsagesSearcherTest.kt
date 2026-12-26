package icu.windea.pls.lang.search.searchers.usages

import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.search.UsageSearchContext
import com.intellij.psi.search.searches.ReferencesSearch
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.wordRequests
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import kotlin.experimental.or

/**
 * @see ParadoxDefinitionUsagesSearcher
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDefinitionUsagesSearcherTest : BasePlatformTestCase(), ChronicleTestScope {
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
    fun testProcessQuery_nameFieldDefinition_usesDefinitionName() {
        markFileInfo(gameType, "common/l_cluster/species/00_species.txt")
        myFixture.configureByText(
            "00_species.txt",
            """
            <caret>dessanu = {
                species_name = dessanu_consanguinity
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val target = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptProperty>()!!
        val params = ReferencesSearch.SearchParameters(target, GlobalSearchScope.projectScope(project), false)

        ParadoxDefinitionUsagesSearcher().processQuery(params) { true }

        val req = params.optimizer.wordRequests.singleOrNull { it.word == "dessanu_consanguinity" }
        Assert.assertNotNull(req)
        req!!
        val expectedContext = UsageSearchContext.IN_CODE or UsageSearchContext.IN_STRINGS or UsageSearchContext.IN_COMMENTS
        Assert.assertEquals(expectedContext.toInt(), req.searchContext.toInt())
        Assert.assertTrue(req.caseSensitive)
    }

    @Test
    fun testProcessQuery_anonymousDefinition_isSkipped() {
        markFileInfo(gameType, "common/empty_tome/anonymous_pages/00_anonymous_pages.txt")
        myFixture.configureByText("00_anonymous_pages.txt", "<caret>wygol_village = { }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val target = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptProperty>()!!
        val params = ReferencesSearch.SearchParameters(target, GlobalSearchScope.projectScope(project), false)

        ParadoxDefinitionUsagesSearcher().processQuery(params) { true }

        Assert.assertTrue(params.optimizer.wordRequests.isEmpty())
    }
}
