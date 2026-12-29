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
 * @see ParadoxShaderEffectSearch
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxShaderEffectSearchTest : BasePlatformTestCase(), ChronicleTestScope {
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
    fun testSearch_allByNameAndNotFound() {
        configureMarkedFile("features/index/common/merged_samples/00_merged_samples.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val selector = ParadoxShaderEffectSearch.selector(project, myFixture.file)
            .withSearchScope(GlobalSearchScope.projectScope(project))

        val all = ParadoxShaderEffectSearch.search(null, selector).findAll()
        Assert.assertEquals(listOf("effects/paradox_test_shader"), all.map { it.name })
        Assert.assertNotNull(all.single().virtualFile)

        val exact = ParadoxShaderEffectSearch.search("effects/paradox_test_shader", selector).findAll()
        Assert.assertEquals(1, exact.size)
        Assert.assertEquals("effects/paradox_test_shader", exact.single().name)

        Assert.assertTrue(ParadoxShaderEffectSearch.search("effects/missing_shader", selector).findAll().isEmpty())
    }

    @Test
    fun testSearch_distinctAcrossFiles() {
        configureMarkedFile("features/index/common/merged_samples/00_merged_samples.txt")
        markFileInfo(gameType, "common/merged_samples/02_shader_dup.txt")
        myFixture.configureByText(
            "02_shader_dup.txt",
            """
            ledger_shader_dup = {
                shader = "effects/paradox_test_shader"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val scope = GlobalSearchScope.projectScope(project)
        val all = ParadoxShaderEffectSearch.search("effects/paradox_test_shader", ParadoxShaderEffectSearch.selector(project, myFixture.file).withSearchScope(scope)).findAll()
        Assert.assertEquals(2, all.size)

        val distinct = ParadoxShaderEffectSearch.search("effects/paradox_test_shader", ParadoxShaderEffectSearch.selector(project, myFixture.file).withSearchScope(scope).distinct()).findAll()
        Assert.assertEquals(1, distinct.size)
    }

    private fun configureMarkedFile(@TestDataFile testDataPath: String, path: String = testDataPath.removePrefix("features/index/")): PsiFile {
        markFileInfo(gameType, path)
        return myFixture.configureByFile(testDataPath)
    }
}
