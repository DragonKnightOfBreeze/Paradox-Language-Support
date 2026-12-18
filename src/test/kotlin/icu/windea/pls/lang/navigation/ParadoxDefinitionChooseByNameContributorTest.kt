package icu.windea.pls.lang.navigation

import com.intellij.navigation.NavigationItem
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.indexing.FindSymbolParameters
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxDefinitionChooseByNameContributor
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDefinitionChooseByNameContributorTest : BasePlatformTestCase(), ChronicleTestScope {
    private val contributor = ParadoxDefinitionChooseByNameContributor()
    private var oldEnabled = true

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/navigation_usages")
        markConfigDirectory("features/navigation_usages/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        val nav = ChronicleSettings.getInstance().state.navigation
        oldEnabled = nav.seForDefinitions
        nav.seForDefinitions = true
    }

    @After
    fun doTearDown() {
        ChronicleSettings.getInstance().state.navigation.seForDefinitions = oldEnabled
        clearIntegrationTest()
    }

    @Test
    fun processNamesAndElements_findsDefinitionsAndSupportsEventIdPattern() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        myFixture.configureByText("00_items.txt", "nav_alpha_item = { hp = 1 }")
        markFileInfo(ParadoxGameType.Stellaris, "events/00_events.txt")
        myFixture.configureByText("00_events.txt", "namespace = nav_ns\ntest_event = { id = nav_ns.1 }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val scope = GlobalSearchScope.projectScope(project)
        val names = mutableListOf<String>()
        contributor.processNames({ names += it; true }, scope, null)
        assertTrue("nav_alpha_item" in names)
        assertTrue("nav_ns.1" in names)

        val defItems = mutableListOf<NavigationItem>()
        contributor.processElementsWithName("nav_alpha_item", { defItems += it; true }, FindSymbolParameters("nav_alpha_item", "nav_alpha_item", scope))
        assertEquals(1, defItems.size)
        assertTrue(defItems.single() is ParadoxDefinitionNavigationElement)
        assertEquals("nav_alpha_item", defItems.single().name)

        val eventItems = mutableListOf<NavigationItem>()
        contributor.processElementsWithName("1", { eventItems += it; true }, FindSymbolParameters("nav_ns.1", "nav_ns.1", scope))
        assertEquals(1, eventItems.size)
        assertEquals("nav_ns.1", eventItems.single().name)
    }

    @Test
    fun processNamesAndElements_whenDisabled_returnsEmpty() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        myFixture.configureByText("00_items.txt", "nav_alpha_item = { hp = 1 }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        ChronicleSettings.getInstance().state.navigation.seForDefinitions = false
        val scope = GlobalSearchScope.projectScope(project)
        val names = mutableListOf<String>()
        contributor.processNames({ names += it; true }, scope, null)
        assertTrue(names.isEmpty())

        val items = mutableListOf<NavigationItem>()
        contributor.processElementsWithName("nav_alpha_item", { items += it; true }, FindSymbolParameters("nav_alpha_item", "nav_alpha_item", scope))
        assertTrue(items.isEmpty())
    }
}
