package icu.windea.pls.lang.codeInsight.type

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.cwt.psi.CwtValue
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtTypeDeclarationProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtTypeDeclarationProviderTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val provider = CwtTypeDeclarationProvider()

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/codeInsight_extra")
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun getSymbolTypeDeclarations_forEnumValue_returnsEnclosingEnumProperty() {
        myFixture.configureByText(
            "enums.cwt",
            """
            enums = {
                enum[my_enum] = {
                    <caret>alpha
                }
            }
            """.trimIndent(),
        )

        val value = myFixture.findElementAtCaret()?.parentOfType<CwtValue>()!!
        val declarations = provider.getSymbolTypeDeclarations(value)

        assertNotNull(declarations)
        assertEquals(1, declarations!!.size)
        val block = declarations.single()
        assertEquals("enum[my_enum]", block.parentOfType<CwtProperty>()?.name)
    }

    @Test
    fun getSymbolTypeDeclarations_forDynamicValue_returnsEnclosingValuesProperty() {
        myFixture.configureByText(
            "values.cwt",
            """
            values = {
                value[my_flag] = {
                    <caret>flag_a
                }
            }
            """.trimIndent(),
        )

        val value = myFixture.findElementAtCaret()?.parentOfType<CwtValue>()!!
        val declarations = provider.getSymbolTypeDeclarations(value)

        assertNotNull(declarations)
        assertEquals(1, declarations!!.size)
        val block = declarations.single()
        assertEquals("value[my_flag]", block.parentOfType<CwtProperty>()?.name)
    }

    @Test
    fun getSymbolTypeDeclarations_forNonEnumOrDynamicValue_returnsNull() {
        myFixture.configureByText(
            "other.cwt",
            """
            types = {
                type[my_type] = {
                    path = <caret>"common/my_types"
                }
            }
            """.trimIndent(),
        )

        val value = myFixture.findElementAtCaret()?.parentOfType<CwtValue>()!!
        assertNull(provider.getSymbolTypeDeclarations(value))
    }
}
