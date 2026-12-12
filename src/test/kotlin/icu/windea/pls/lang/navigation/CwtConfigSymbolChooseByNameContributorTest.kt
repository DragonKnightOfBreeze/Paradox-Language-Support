package icu.windea.pls.lang.navigation

import com.intellij.navigation.NavigationItem
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.indexing.FindSymbolParameters
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.config.CwtConfigTypes
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtConfigSymbolChooseByNameContributor
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtConfigSymbolChooseByNameContributorTest : BasePlatformTestCase(), ChronicleTestScope {
    private val contributor = CwtConfigSymbolChooseByNameContributor()
    private var oldSeForType = true
    private var oldSeForComplexEnum = true
    private var oldSeForTrigger = true
    private var oldSeForEffect = true

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markConfigDirectory("features/navigation_usages/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        val nav = ChronicleSettings.getInstance().state.navigation
        oldSeForType = nav.seForTypeConfigs
        oldSeForComplexEnum = nav.seForComplexEnumConfigs
        oldSeForTrigger = nav.seForTriggerConfigs
        oldSeForEffect = nav.seForEffectConfigs
        nav.seForTypeConfigs = true
        nav.seForComplexEnumConfigs = true
        nav.seForTriggerConfigs = true
        nav.seForEffectConfigs = true
    }

    @After
    fun doTearDown() {
        val nav = ChronicleSettings.getInstance().state.navigation
        nav.seForTypeConfigs = oldSeForType
        nav.seForComplexEnumConfigs = oldSeForComplexEnum
        nav.seForTriggerConfigs = oldSeForTrigger
        nav.seForEffectConfigs = oldSeForEffect
        clearIntegrationTest()
    }

    @Test
    fun processNamesAndElements_collectsDeclaredConfigSymbolsOnly() {
        myFixture.addFileToProject(
            "features/navigation_usages/.config/core/nav_symbols.cwt",
            """
            types = {
                type[nav_item] = {}
            }
            enums = {
                enum[nav_plain_enum] = { a b }
                complex_enum[nav_enum] = {}
            }
            alias[trigger:nav_trigger] = bool
            alias[effect:nav_effect] = bool
            holder = {
                ref = <nav_item>
            }
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val scope = GlobalSearchScope.projectScope(project)
        val names = mutableListOf<String>()
        contributor.processNames({ names += it; true }, scope, null)
        assertTrue("nav_item" in names)
        assertTrue("nav_enum" in names)
        assertFalse("nav_plain_enum" in names)
        assertTrue("nav_trigger" in names)
        assertTrue("nav_effect" in names)

        val items = mutableListOf<NavigationItem>()
        val params = FindSymbolParameters("nav_item", "nav_item", scope)
        contributor.processElementsWithName("nav_item", { items += it; true }, params)
        assertEquals(1, items.size)
        val item = items.single() as CwtConfigNavigationElement
        assertEquals("nav_item", item.name)
        assertEquals(CwtConfigTypes.Type.icon, item.getIcon(false))

        val enumItems = mutableListOf<NavigationItem>()
        contributor.processElementsWithName("nav_enum", { enumItems += it; true }, FindSymbolParameters("nav_enum", "nav_enum", scope))
        assertEquals(1, enumItems.size)
        val enumItem = enumItems.single() as CwtConfigNavigationElement
        assertEquals("nav_enum", enumItem.name)
        assertEquals(CwtConfigTypes.ComplexEnum.icon, enumItem.getIcon(false))
    }

    @Test
    fun processNamesAndElements_whenAllDisabled_returnsEmpty() {
        myFixture.addFileToProject("features/navigation_usages/.config/core/nav_disabled.cwt", "types = { type[nav_hidden] = {} }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val nav = ChronicleSettings.getInstance().state.navigation
        nav.seForTypeConfigs = false
        nav.seForComplexEnumConfigs = false
        nav.seForTriggerConfigs = false
        nav.seForEffectConfigs = false

        val scope = GlobalSearchScope.projectScope(project)
        val names = mutableListOf<String>()
        contributor.processNames({ names += it; true }, scope, null)
        assertTrue(names.isEmpty())

        val items = mutableListOf<NavigationItem>()
        contributor.processElementsWithName("nav_hidden", { items += it; true }, FindSymbolParameters("nav_hidden", "nav_hidden", scope))
        assertTrue(items.isEmpty())
    }
}
