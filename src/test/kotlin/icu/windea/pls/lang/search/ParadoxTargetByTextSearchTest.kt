package icu.windea.pls.lang.search

import com.intellij.psi.PsiFile
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataFile
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.lang.definitionInfo
import icu.windea.pls.lang.psi.ParadoxDefinitionElement
import icu.windea.pls.lang.search.searchers.ParadoxTargetFromSubstringTextSearcher
import icu.windea.pls.lang.search.util.ParadoxSearchTargetType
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
 * @see ParadoxTargetByTextSearch
 * @see ParadoxTargetFromSubstringTextSearcher
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxTargetByTextSearchTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris
    private var oldEnabled = true

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/index")
        markConfigDirectory("features/index/.config")
        initConfigGroups(project, gameType)
        val navigation = ChronicleSettings.getInstance().state.navigation
        oldEnabled = navigation.seForTargetsByText
        navigation.seForTargetsByText = true
    }

    @After
    fun doTearDown() {
        ChronicleSettings.getInstance().state.navigation.seForTargetsByText = oldEnabled
        clearIntegrationTest()
    }

    @Test
    fun testSearch_allTypesAndTypeFiltering() {
        configureMarkedFile("features/index/common/grimoires/00_grimoires.txt")
        configureMarkedFile("features/index/localisation/grimoires/grimoires_l_english.test.yml")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val scope = GlobalSearchScope.projectScope(project)

        val allResults = ParadoxTargetByTextSearch.search("Curtain", project, scope).findAll()
        Assert.assertTrue(allResults.any { it is ParadoxLocalisationProperty && it.name == "book_of_the_curtain" })
        Assert.assertTrue(allResults.any { it is ParadoxDefinitionElement && it.definitionInfo?.name == "book_of_the_curtain" })

        val locOnly = ParadoxTargetByTextSearch.search(
            "Curtain",
            project,
            setOf(ParadoxSearchTargetType.Localisation),
            scope,
        ).findAll()
        Assert.assertTrue(locOnly.isNotEmpty())
        Assert.assertTrue(locOnly.all { it is ParadoxLocalisationProperty })
        Assert.assertTrue(locOnly.any { it.name == "book_of_the_curtain" })

        val defOnly = ParadoxTargetByTextSearch.search(
            "Curtain",
            project,
            setOf(ParadoxSearchTargetType.Definition),
            scope,
        ).findAll()
        Assert.assertTrue(defOnly.isNotEmpty())
        Assert.assertTrue(defOnly.all { it is ParadoxDefinitionElement })
        Assert.assertTrue(defOnly.any { it is ParadoxDefinitionElement && it.definitionInfo?.name == "book_of_the_curtain" })
    }

    @Test
    fun testSearch_inputBoundariesAndDuplicateLocalisation() {
        configureMarkedFile("features/index/localisation/grimoires/grimoires_l_english.test.yml")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val scope = GlobalSearchScope.projectScope(project)

        // 空白、过短片段（<2）、过长输入（>=40）均返回空
        Assert.assertTrue(ParadoxTargetByTextSearch.search("   ", project, scope).findAll().isEmpty())
        Assert.assertTrue(ParadoxTargetByTextSearch.search("a", project, scope).findAll().isEmpty())
        Assert.assertTrue(ParadoxTargetByTextSearch.search("x".repeat(40), project, scope).findAll().isEmpty())

        // 多个匹配片段指向同一本地化时不重复产出
        val multiWord = ParadoxTargetByTextSearch.search("Book Curtain", project, setOf(ParadoxSearchTargetType.Localisation), scope).findAll()
        val curtainMatches = multiWord.filter { it is ParadoxLocalisationProperty && it.name == "book_of_the_curtain" }
        Assert.assertEquals(1, curtainMatches.size)
    }

    @Test
    fun testSearch_disabledBySettingsAndEmptyScope_returnsEmpty() {
        configureMarkedFile("features/index/localisation/grimoires/grimoires_l_english.test.yml")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val scope = GlobalSearchScope.projectScope(project)
        Assert.assertTrue(ParadoxTargetByTextSearch.search("Curtain", project, GlobalSearchScope.EMPTY_SCOPE).findAll().isEmpty())

        ChronicleSettings.getInstance().state.navigation.seForTargetsByText = false
        Assert.assertTrue(ParadoxTargetByTextSearch.search("Curtain", project, scope).findAll().isEmpty())
    }

    private fun configureMarkedFile(@TestDataFile testDataPath: String, path: String = testDataPath.removePrefix("features/index/")): PsiFile {
        markFileInfo(gameType, path)
        return myFixture.configureByFile(testDataPath)
    }
}
