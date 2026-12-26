package icu.windea.pls.lang.search

import com.intellij.psi.PsiFile
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataFile
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.search.util.withSearchScope
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxLocalisationParameterSearch
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationParameterSearchTest : BasePlatformTestCase(), ChronicleTestScope {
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
    fun testSearch_allAndByName() {
        configureMarkedFile("features/index/common/merged_samples/00_merged_samples.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val selector = ParadoxLocalisationParameterSearch.selector(project, myFixture.file)
            .withSearchScope(GlobalSearchScope.projectScope(project))

        val all = ParadoxLocalisationParameterSearch.search(null, "LEDGER_TITLE", selector).findAll()
        Assert.assertEquals(1, all.size)
        Assert.assertEquals("LEDGER_PARAM", all.single().name)
        Assert.assertEquals("LEDGER_TITLE", all.single().localisationName)
        Assert.assertNotNull(all.single().virtualFile)

        val exact = ParadoxLocalisationParameterSearch.search("LEDGER_PARAM", "LEDGER_TITLE", selector).findAll()
        Assert.assertEquals(1, exact.size)
        Assert.assertEquals("LEDGER_PARAM", exact.single().name)
    }

    @Test
    fun testSearch_distinctAndNotFound() {
        configureMarkedFile("features/index/common/merged_samples/00_merged_samples.txt")
        markFileInfo(gameType, "common/merged_samples/02_merged_samples_dup.txt")
        myFixture.configureByText(
            "02_merged_samples_dup.txt",
            """
            ledger_dup_sample = {
                description = "LEDGER_TITLE"
                description_parameters = {
                    LEDGER_PARAM = "amber"
                }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val scope = GlobalSearchScope.projectScope(project)
        val all = ParadoxLocalisationParameterSearch.search("LEDGER_PARAM", "LEDGER_TITLE", ParadoxLocalisationParameterSearch.selector(project, myFixture.file).withSearchScope(scope)).findAll()
        Assert.assertEquals(2, all.size)

        val distinct = ParadoxLocalisationParameterSearch.search("LEDGER_PARAM", "LEDGER_TITLE", ParadoxLocalisationParameterSearch.selector(project, myFixture.file).withSearchScope(scope).distinct()).findAll()
        Assert.assertEquals(1, distinct.size)

        val missingLoc = ParadoxLocalisationParameterSearch.search(null, "UNKNOWN_TITLE", ParadoxLocalisationParameterSearch.selector(project, myFixture.file).withSearchScope(scope)).findAll()
        Assert.assertTrue(missingLoc.isEmpty())

        val missingParam = ParadoxLocalisationParameterSearch.search("UNKNOWN_PARAM", "LEDGER_TITLE", ParadoxLocalisationParameterSearch.selector(project, myFixture.file).withSearchScope(scope)).findAll()
        Assert.assertTrue(missingParam.isEmpty())
    }

    private fun configureMarkedFile(@TestDataFile testDataPath: String, path: String = testDataPath.removePrefix("features/index/")): PsiFile {
        markFileInfo(gameType, path)
        return myFixture.configureByFile(testDataPath)
    }
}
