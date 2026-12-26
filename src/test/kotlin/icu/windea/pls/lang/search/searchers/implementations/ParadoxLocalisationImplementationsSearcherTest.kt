package icu.windea.pls.lang.search.searchers.implementations

import com.intellij.psi.PsiElement
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.search.searches.DefinitionsScopedSearch
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxLocalisationImplementationsSearcher
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationImplementationsSearcherTest : BasePlatformTestCase(), ChronicleTestScope {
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
    fun testExecute_findsLocalisationsAcrossLocales() {
        markFileInfo(gameType, "localisation/simp_chinese/merchant_ledger_l_simp_chinese.test.yml")
        myFixture.configureByFile("features/index/localisation/simp_chinese/merchant_ledger_l_simp_chinese.test.yml")
        markFileInfo(gameType, "localisation/english/merchant_ledger_l_english.test.yml")
        myFixture.configureByText(
            "merchant_ledger_l_english.test.yml",
            "l_english:\n <caret>merchant_wheat:0 \"Wheat\"\n",
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val target = myFixture.findElementAtCaret()!!.parentOfType<ParadoxLocalisationProperty>()!!
        val results = mutableListOf<PsiElement>()
        val params = DefinitionsScopedSearch.SearchParameters(target, GlobalSearchScope.projectScope(project), false)
        ParadoxLocalisationImplementationsSearcher().execute(params) {
            results += it
            true
        }

        Assert.assertEquals(2, results.size)
        Assert.assertEquals(
            setOf("merchant_ledger_l_english.test.yml", "merchant_ledger_l_simp_chinese.test.yml"),
            results.map { it.containingFile.name }.toSet(),
        )
    }
}
