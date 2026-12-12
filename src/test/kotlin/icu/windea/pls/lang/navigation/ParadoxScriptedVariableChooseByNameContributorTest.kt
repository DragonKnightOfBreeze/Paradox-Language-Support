package icu.windea.pls.lang.navigation

import com.intellij.navigation.NavigationItem
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.indexing.FindSymbolParameters
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariable
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxScriptedVariableChooseByNameContributor
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScriptedVariableChooseByNameContributorTest : BasePlatformTestCase(), ChronicleTestScope {
    private val contributor = ParadoxScriptedVariableChooseByNameContributor()
    private var oldEnabled = true

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/navigation_usages")
        markConfigDirectory("features/navigation_usages/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        val nav = ChronicleSettings.getInstance().state.navigation
        oldEnabled = nav.seForScriptedVariables
        nav.seForScriptedVariables = true
    }

    @After
    fun doTearDown() {
        ChronicleSettings.getInstance().state.navigation.seForScriptedVariables = oldEnabled
        clearIntegrationTest()
    }

    @Test
    fun processNamesAndElements_findsScriptedVariables() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_vars.txt")
        myFixture.configureByText("00_vars.txt", "@nav_sv = 42")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val scope = GlobalSearchScope.projectScope(project)
        val names = mutableListOf<String>()
        contributor.processNames({ names += it; true }, scope, null)
        assertTrue("nav_sv" in names)

        val items = mutableListOf<NavigationItem>()
        contributor.processElementsWithName("nav_sv", { items += it; true }, FindSymbolParameters("nav_sv", "nav_sv", scope))
        assertEquals(1, items.size)
        assertTrue(items.single() is ParadoxScriptScriptedVariable)
        assertEquals("nav_sv", items.single().name)
    }

    @Test
    fun processNamesAndElements_whenDisabled_returnsEmpty() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_vars.txt")
        myFixture.configureByText("00_vars.txt", "@nav_sv = 42")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        ChronicleSettings.getInstance().state.navigation.seForScriptedVariables = false
        val scope = GlobalSearchScope.projectScope(project)
        val names = mutableListOf<String>()
        contributor.processNames({ names += it; true }, scope, null)
        assertTrue(names.isEmpty())

        val items = mutableListOf<NavigationItem>()
        contributor.processElementsWithName("nav_sv", { items += it; true }, FindSymbolParameters("nav_sv", "nav_sv", scope))
        assertTrue(items.isEmpty())
    }
}
