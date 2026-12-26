package icu.windea.pls.lang.search.searchers.implementations

import com.intellij.psi.PsiElement
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.search.searches.DefinitionsScopedSearch
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxDefinitionImplementationsSearcher
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDefinitionImplementationsSearcherTest : BasePlatformTestCase(), ChronicleTestScope {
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
    fun testExecute_findsSameNamedDefinitionsAcrossFiles() {
        markFileInfo(gameType, "common/l_cluster/vessels/00_vessels.txt")
        myFixture.configureByFile("features/index/common/l_cluster/vessels/00_vessels.txt")
        markFileInfo(gameType, "common/l_cluster/vessels/03_vessels_override.txt")
        myFixture.configureByText(
            "03_vessels_override.txt",
            """
            <caret>nanite_scout = {
                hull = 200
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val target = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptProperty>()!!
        val results = mutableListOf<PsiElement>()
        val params = DefinitionsScopedSearch.SearchParameters(target, GlobalSearchScope.projectScope(project), false)
        ParadoxDefinitionImplementationsSearcher().execute(params) {
            results += it
            true
        }

        Assert.assertEquals(2, results.size)
        Assert.assertEquals(
            setOf("00_vessels.txt", "03_vessels_override.txt"),
            results.map { it.containingFile.name }.toSet(),
        )
    }

    @Test
    fun testExecute_nonDefinitionElement_returnsNothing() {
        markFileInfo(gameType, "common/briefest_history/local_vars.test.txt")
        myFixture.configureByText("local_vars.test.txt", "<caret>@time_unit = 1")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val target = myFixture.findElementAtCaret()!!
        val results = mutableListOf<PsiElement>()
        val params = DefinitionsScopedSearch.SearchParameters(target, GlobalSearchScope.projectScope(project), false)
        ParadoxDefinitionImplementationsSearcher().execute(params) {
            results += it
            true
        }

        Assert.assertTrue(results.isEmpty())
    }
}
