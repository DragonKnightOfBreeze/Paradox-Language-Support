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
 * @see ParadoxInlineScriptUsageSearch
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxInlineScriptUsageSearchTest : BasePlatformTestCase(), ChronicleTestScope {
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
    fun testSearch_allAndByExpression() {
        configureMarkedFile("features/index/common/solved_mysteries/usage_direct_stellaris.test.txt")
        configureMarkedFile("features/index/common/solved_mysteries/usage_block_stellaris.test.txt")
        configureMarkedFile("features/index/common/solved_mysteries/usage_parameterized_stellaris.test.txt")
        configureMarkedFile("features/index/common/solved_mysteries/usage_variable_ref_stellaris.test.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val selector = ParadoxInlineScriptUsageSearch.selector(project, myFixture.file)
            .withSearchScope(GlobalSearchScope.projectScope(project))

        val allUsages = ParadoxInlineScriptUsageSearch.search(null, selector).findAll()
        Assert.assertEquals(2, allUsages.size)
        Assert.assertTrue(allUsages.all { it.name == "inline_script" })

        val matched = ParadoxInlineScriptUsageSearch.search("solved_mystery_entry", selector).findAll()
        Assert.assertEquals(2, matched.size)
        Assert.assertEquals(
            setOf("usage_direct_stellaris.test.txt", "usage_block_stellaris.test.txt"),
            matched.map { it.containingFile.name }.toSet(),
        )
    }

    @Test
    fun testSearch_emptyParameterizedAndNotFound_returnsEmpty() {
        configureMarkedFile("features/index/common/solved_mysteries/usage_direct_stellaris.test.txt")
        configureMarkedFile("features/index/common/solved_mysteries/usage_parameterized_stellaris.test.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val selector = ParadoxInlineScriptUsageSearch.selector(project, myFixture.file)
            .withSearchScope(GlobalSearchScope.projectScope(project))

        Assert.assertTrue(ParadoxInlineScriptUsageSearch.search("", selector).findAll().isEmpty())
        Assert.assertTrue(ParadoxInlineScriptUsageSearch.search("solved_mystery_\$PARAM\$", selector).findAll().isEmpty())
        Assert.assertTrue(ParadoxInlineScriptUsageSearch.search("nonexistent_entry", selector).findAll().isEmpty())
    }

    private fun configureMarkedFile(@TestDataFile testDataPath: String, path: String = testDataPath.removePrefix("features/index/")): PsiFile {
        markFileInfo(gameType, path)
        return myFixture.configureByFile(testDataPath)
    }
}
