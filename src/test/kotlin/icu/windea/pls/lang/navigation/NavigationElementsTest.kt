package icu.windea.pls.lang.navigation

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleIcons
import icu.windea.pls.config.CwtConfigTypes
import icu.windea.pls.cwt.psi.CwtStringExpressionElement
import icu.windea.pls.lang.definitionInfo
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtConfigNavigationElement
 * @see ParadoxDefinitionNavigationElement
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class NavigationElementsTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/navigation_usages")
        markConfigDirectory("features/navigation_usages/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun cwtConfigNavigationElement_exposesNamePresentableTextLocationAndIcon() {
        val cwtFile = myFixture.configureByText("types.cwt", "types = { type[alpha] = {} }")
        val keyElement = cwtFile.findElementAt(cwtFile.text.indexOf("type[alpha]"))!!.parentOfType<CwtStringExpressionElement>(withSelf = true)!!

        val nav = CwtConfigNavigationElement(keyElement, "alpha", CwtConfigTypes.Type)
        assertEquals("alpha", nav.name)
        assertEquals("alpha", nav.presentableText)
        assertEquals(CwtConfigTypes.Type.icon, nav.getIcon(false))
        assertNotNull(nav.locationString)
    }

    @Test
    fun paradoxDefinitionNavigationElement_exposesDefinitionNameLocationAndIcon() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val scriptFile = myFixture.configureByText("00_items.txt", "alpha_item = { hp = 1 }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val defProp = scriptFile.findElementAt(0)!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val defInfo = defProp.definitionInfo!!
        val nav = ParadoxDefinitionNavigationElement(defProp, defInfo)

        assertEquals("alpha_item", nav.name)
        assertEquals("alpha_item", nav.presentableText)
        assertEquals(ChronicleIcons.Nodes.Definition("test_item"), nav.getIcon(false))
        assertTrue(nav.locationString!!.contains("common/test_items/00_items.txt"))
    }
}
