package icu.windea.pls.lang.search

import com.intellij.psi.PsiFile
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataFile
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.core.util.ReadWriteAccess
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
 * @see ParadoxParameterSearch
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxParameterSearchTest : BasePlatformTestCase(), ChronicleTestScope {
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
        configureMarkedFile("features/index/events/01_l_cluster_links.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val selector = ParadoxParameterSearch.selector(project, myFixture.file)
            .withSearchScope(GlobalSearchScope.projectScope(project))
        val contextKey = "scripted_effect@l_cluster_apply_nanites"

        val allParams = ParadoxParameterSearch.search(null, contextKey, selector).findAll()
        Assert.assertEquals(setOf("TARGET_TOOLTIP", "REQUIRED_FLAG", "OPTIONAL_AMOUNT"), allParams.map { it.name }.toSet())
        Assert.assertTrue(allParams.all { it.contextKey == contextKey && it.readWriteAccess == ReadWriteAccess.Write })

        val single = ParadoxParameterSearch.search("REQUIRED_FLAG", contextKey, selector).findAll()
        Assert.assertEquals(1, single.size)
        Assert.assertEquals("REQUIRED_FLAG", single.single().name)
        Assert.assertNotNull(single.single().virtualFile)
    }

    @Test
    fun testSearch_distinctAndNotFound() {
        configureMarkedFile("features/index/events/01_l_cluster_links.txt")
        markFileInfo(gameType, "events/02_l_cluster_extra_call.txt")
        myFixture.configureByText(
            "02_l_cluster_extra_call.txt",
            """
            namespace = l_cluster
            country_event = {
                id = l_cluster.99
                immediate = {
                    l_cluster_apply_nanites = {
                        TARGET_TOOLTIP = l_cluster.99.desc
                        REQUIRED_FLAG = l_gate_open
                    }
                }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val contextKey = "scripted_effect@l_cluster_apply_nanites"
        val scope = GlobalSearchScope.projectScope(project)

        val all = ParadoxParameterSearch.search("REQUIRED_FLAG", contextKey, ParadoxParameterSearch.selector(project, myFixture.file).withSearchScope(scope)).findAll()
        Assert.assertEquals(2, all.size)

        val distinct = ParadoxParameterSearch.search("REQUIRED_FLAG", contextKey, ParadoxParameterSearch.selector(project, myFixture.file).withSearchScope(scope).distinct()).findAll()
        Assert.assertEquals(1, distinct.size)

        val wrongContext = ParadoxParameterSearch.search(null, "scripted_effect@nonexistent", ParadoxParameterSearch.selector(project, myFixture.file).withSearchScope(scope)).findAll()
        Assert.assertTrue(wrongContext.isEmpty())
    }

    private fun configureMarkedFile(@TestDataFile testDataPath: String, path: String = testDataPath.removePrefix("features/index/")): PsiFile {
        markFileInfo(gameType, path)
        return myFixture.configureByFile(testDataPath)
    }
}
