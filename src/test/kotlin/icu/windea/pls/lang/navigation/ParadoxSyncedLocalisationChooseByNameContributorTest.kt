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
 * @see ParadoxSyncedLocalisationChooseByNameContributor
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxSyncedLocalisationChooseByNameContributorTest : BasePlatformTestCase(), ChronicleTestScope {
    private val contributor = ParadoxSyncedLocalisationChooseByNameContributor()
    private var oldEnabled = true

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/navigation_usages")
        markConfigDirectory("features/navigation_usages/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        val nav = ChronicleSettings.getInstance().state.navigation
        oldEnabled = nav.seForSyncedLocalisations
        nav.seForSyncedLocalisations = true
    }

    @After
    fun doTearDown() {
        ChronicleSettings.getInstance().state.navigation.seForSyncedLocalisations = oldEnabled
        clearIntegrationTest()
    }

    @Test
    fun processNamesAndElements_findsSyncedLocalisations() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation_synced/00_synced.yml")
        myFixture.configureByText("00_synced.yml", "l_default:\n nav_synced_key: \"Synced Value\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val scope = GlobalSearchScope.projectScope(project)
        val names = mutableListOf<String>()
        contributor.processNames({ names += it; true }, scope, null)
        assertTrue("nav_synced_key" in names)

        val items = mutableListOf<NavigationItem>()
        contributor.processElementsWithName("nav_synced_key", { items += it; true }, FindSymbolParameters("nav_synced_key", "nav_synced_key", scope))
        assertEquals(1, items.size)
        assertTrue(items.single() is ParadoxLocalisationProperty)
        assertEquals("nav_synced_key", items.single().name)
    }

    @Test
    fun processNamesAndElements_whenDisabled_returnsEmpty() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation_synced/00_synced.yml")
        myFixture.configureByText("00_synced.yml", "l_default:\n nav_synced_key: \"Synced Value\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        ChronicleSettings.getInstance().state.navigation.seForSyncedLocalisations = false
        val scope = GlobalSearchScope.projectScope(project)
        val names = mutableListOf<String>()
        contributor.processNames({ names += it; true }, scope, null)
        assertTrue(names.isEmpty())

        val items = mutableListOf<NavigationItem>()
        contributor.processElementsWithName("nav_synced_key", { items += it; true }, FindSymbolParameters("nav_synced_key", "nav_synced_key", scope))
        assertTrue(items.isEmpty())
    }
}
