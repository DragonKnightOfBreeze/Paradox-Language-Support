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
 * @see ParadoxDefineVariableImplementationsSearcher
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDefineVariableImplementationsSearcherTest : BasePlatformTestCase(), ChronicleTestScope {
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
    fun testExecute_findsSameNamedDefineVariablesAcrossFiles() {
        markFileInfo(gameType, "common/defines/00_base_defines.txt")
        myFixture.configureByText(
            "00_base_defines.txt",
            """
            NGameplay = {
                MARINE = 1
            }
            """.trimIndent(),
        )
        markFileInfo(gameType, "common/defines/01_override_defines.txt")
        myFixture.configureByText(
            "01_override_defines.txt",
            """
            NGameplay = {
                <caret>MARINE = 2
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val target = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptProperty>()!!
        val results = mutableListOf<PsiElement>()
        val params = DefinitionsScopedSearch.SearchParameters(target, GlobalSearchScope.projectScope(project), false)
        ParadoxDefineVariableImplementationsSearcher().execute(params) {
            results += it
            true
        }

        Assert.assertEquals(2, results.size)
        Assert.assertEquals(
            setOf("00_base_defines.txt", "01_override_defines.txt"),
            results.map { it.containingFile.name }.toSet(),
        )
    }

    @Test
    fun testExecute_nonDefineProperty_returnsNothing() {
        markFileInfo(gameType, "common/grimoires/00_grimoires.txt")
        myFixture.configureByText("00_grimoires.txt", "<caret>grimoire = { name = book_of_breeze }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val target = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptProperty>()!!
        val results = mutableListOf<PsiElement>()
        val params = DefinitionsScopedSearch.SearchParameters(target, GlobalSearchScope.projectScope(project), false)
        ParadoxDefineVariableImplementationsSearcher().execute(params) {
            results += it
            true
        }

        Assert.assertTrue(results.isEmpty())
    }
}
