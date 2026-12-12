package icu.windea.pls.lang.navigation

import com.intellij.navigation.NavigationItem
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.indexing.FindSymbolParameters
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxLocalisationChooseByNameContributor
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationChooseByNameContributorTest : BasePlatformTestCase(), ChronicleTestScope {
    private val contributor = ParadoxLocalisationChooseByNameContributor()
    private var oldEnabled = true

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/navigation_usages")
        markConfigDirectory("features/navigation_usages/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        val nav = ChronicleSettings.getInstance().state.navigation
        oldEnabled = nav.seForLocalisations
        nav.seForLocalisations = true
    }

    @After
    fun doTearDown() {
        ChronicleSettings.getInstance().state.navigation.seForLocalisations = oldEnabled
        clearIntegrationTest()
    }

    @Test
    fun processNamesAndElements_findsNormalLocalisations() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_test_l_english.yml")
        myFixture.configureByText("00_test_l_english.yml", "l_english:\n nav_loc_key: \"Hello\"\n ns.1: \"Event Loc\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val scope = GlobalSearchScope.projectScope(project)
        val names = mutableListOf<String>()
        contributor.processNames({ names += it; true }, scope, null)
        assertTrue("nav_loc_key" in names)

        val items = mutableListOf<NavigationItem>()
        contributor.processElementsWithName("nav_loc_key", { items += it; true }, FindSymbolParameters("nav_loc_key", "nav_loc_key", scope))
        assertEquals(1, items.size)
        assertTrue(items.single() is ParadoxLocalisationProperty)

        val dottedItems = mutableListOf<NavigationItem>()
        contributor.processElementsWithName("1", { dottedItems += it; true }, FindSymbolParameters("ns.1", "ns.1", scope))
        assertEquals(1, dottedItems.size)
        assertEquals("ns.1", dottedItems.single().name)
    }

    @Test
    fun processNamesAndElements_whenDisabled_returnsEmpty() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_test_l_english.yml")
        myFixture.configureByText("00_test_l_english.yml", "l_english:\n nav_loc_key: \"Hello\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        ChronicleSettings.getInstance().state.navigation.seForLocalisations = false
        val scope = GlobalSearchScope.projectScope(project)
        val names = mutableListOf<String>()
        contributor.processNames({ names += it; true }, scope, null)
        assertTrue(names.isEmpty())

        val items = mutableListOf<NavigationItem>()
        contributor.processElementsWithName("nav_loc_key", { items += it; true }, FindSymbolParameters("nav_loc_key", "nav_loc_key", scope))
        assertTrue(items.isEmpty())
    }
}
