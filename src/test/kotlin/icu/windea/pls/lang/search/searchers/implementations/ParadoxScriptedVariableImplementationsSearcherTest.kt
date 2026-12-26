package icu.windea.pls.lang.search.searchers.implementations

import com.intellij.psi.PsiElement
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.search.searches.DefinitionsScopedSearch
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariable
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxScriptedVariableImplementationsSearcher
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScriptedVariableImplementationsSearcherTest : BasePlatformTestCase(), ChronicleTestScope {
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
    fun testExecute_findsBothLocalAndGlobalScriptedVariables() {
        markFileInfo(gameType, "common/scripted_variables/00_time.txt")
        myFixture.configureByText("00_time.txt", "@time_unit = 1\n")
        markFileInfo(gameType, "common/briefest_history/local_vars.txt")
        myFixture.configureByText("local_vars.txt", "@time_unit = 0\n<caret>@time_unit = 2\n@time_unit = 3\n")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val target = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptScriptedVariable>()!!
        val results = mutableListOf<PsiElement>()
        val params = DefinitionsScopedSearch.SearchParameters(target, GlobalSearchScope.projectScope(project), false)
        ParadoxScriptedVariableImplementationsSearcher().execute(params) {
            results += it
            true
        }

        Assert.assertEquals(4, results.size)
        Assert.assertEquals(
            setOf("00_time.txt", "local_vars.txt"),
            results.map { it.containingFile.name }.toSet(),
        )
        Assert.assertEquals(
            setOf("@time_unit = 0", "@time_unit = 1", "@time_unit = 2", "@time_unit = 3"),
            results.map { it.text }.toSet(),
        )
    }
}
