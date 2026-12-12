package icu.windea.pls.lang.codeInsight.type

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtTypeProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
@Suppress("DialogTitleCapitalization")
class CwtTypeProviderTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val provider = CwtTypeProvider()

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/codeInsight_extra")
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun typeInfo_forCwtExpressions_returnsBasicTypeAndAdvancedHtml() {
        myFixture.configureByText(
            "test.cwt",
            """
            types = {
                type[sample_type] = {
                    path = <caret>"common/samples"
                    flag = yes
                    count = 10
                }
            }
            """.trimIndent(),
        )

        val stringTarget = provider.getExpressionsAt(myFixture.findElementAtCaret()!!).single()
        assertEquals("string", provider.getInformationHint(stringTarget))
        val stringHtml = provider.getAdvancedInformationHint(stringTarget)
        assertTrue(stringHtml.startsWith("<table>") && stringHtml.endsWith("</table>"))
        assertTrue(stringHtml.contains("string"))
        assertTrue(stringHtml.contains("common/samples"))

        val boolOffset = myFixture.file.text.indexOf("yes")
        val boolTarget = provider.getExpressionsAt(myFixture.file.findElementAt(boolOffset)!!).single()
        assertEquals("boolean", provider.getInformationHint(boolTarget))

        val intOffset = myFixture.file.text.indexOf("10")
        val intTarget = provider.getExpressionsAt(myFixture.file.findElementAt(intOffset)!!).single()
        assertEquals("int", provider.getInformationHint(intTarget))
    }

    @Test
    fun typeInfo_forCwtEnumValueConfig_includesConfigTypeInAdvancedHint() {
        myFixture.configureByText(
            "enum.cwt",
            """
            enums = {
                enum[my_enum] = {
                    <caret>alpha
                }
            }
            """.trimIndent(),
        )

        val target = provider.getExpressionsAt(myFixture.findElementAtCaret()!!).single()
        assertEquals("string", provider.getInformationHint(target))
        val html = provider.getAdvancedInformationHint(target)
        assertTrue(html.contains("EnumValue"))
        assertTrue(html.contains("alpha"))
    }

    @Test
    fun typeInfo_forNonCwtFile_returnsEmptyAndErrorHintIsPresent() {
        myFixture.configureByText("plain.txt", "<caret>k = v")
        assertTrue(provider.getExpressionsAt(myFixture.findElementAtCaret()!!).isEmpty())
        assertTrue(provider.hasAdvancedInformation())
        assertTrue(provider.errorHint.isNotBlank())
    }
}
