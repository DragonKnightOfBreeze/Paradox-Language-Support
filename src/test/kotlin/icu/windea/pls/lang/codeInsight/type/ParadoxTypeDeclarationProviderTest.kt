package icu.windea.pls.lang.codeInsight.type

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptStringExpressionElement
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxTypeDeclarationProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxTypeDeclarationProviderTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val provider = ParadoxTypeDeclarationProvider()

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/codeInsight_extra")
        markConfigDirectory("features/codeInsight_extra/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun getSymbolTypeDeclarations_forDefinitionWithSubtype_returnsTypeAndSubtypeConfigs() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_defs/defs.txt")
        myFixture.configureByText(
            "defs.txt",
            """
            <caret>my_def = {
                is_special = yes
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val property = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>()!!
        val fromProperty = provider.getSymbolTypeDeclarations(property)
        val fromKey = provider.getSymbolTypeDeclarations(property.propertyKey)

        assertNotNull(fromProperty)
        assertEquals(2, fromProperty!!.size)
        assertEquals(listOf("type[test_def_block]", "subtype[special]"), fromProperty.map { (it as CwtProperty).name })
        assertEquals(fromProperty.toList(), fromKey!!.toList())
    }

    @Test
    fun getSymbolTypeDeclarations_forComplexEnumValue_returnsComplexEnumConfig() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_enums/enums.txt")
        myFixture.configureByText("enums.txt", "<caret>custom_val")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val expr = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptStringExpressionElement>()!!
        val declarations = provider.getSymbolTypeDeclarations(expr)

        assertNotNull(declarations)
        assertEquals(1, declarations!!.size)
        assertEquals("complex_enum[test_complex_enum]", (declarations.single() as CwtProperty).name)
    }

    @Test
    fun getSymbolTypeDeclarations_forNonTypedElement_returnsNull() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_defs/defs.txt")
        myFixture.configureByText("defs.txt", "my_def = {\n    <caret>is_special = yes\n}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val inner = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>()!!
        assertNull(provider.getSymbolTypeDeclarations(inner))
    }
}
