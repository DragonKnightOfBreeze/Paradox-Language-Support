package icu.windea.pls.lang.codeInsight.type

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxTypeProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxTypeProviderTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val provider = ParadoxTypeProvider()

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/codeInsight_extra")
        markConfigDirectory("features/codeInsight_extra/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Script Type Info

    @Test
    fun typeInfo_forDefinitionProperty_returnsDefinitionTypeAndAdvancedHtml() {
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

        val elements = provider.getExpressionsAt(myFixture.findElementAtCaret()!!)
        assertFalse(elements.isEmpty())
        val target = elements.first()

        assertEquals("test_def_block, special", provider.getInformationHint(target))
        val html = provider.getAdvancedInformationHint(target)
        assertTrue(html.startsWith("<table>") && html.endsWith("</table>"))
        assertTrue("Expected definition name in '$html'", html.contains("my_def"))
        assertTrue("Expected definition type in '$html'", html.contains("test_def_block, special"))
    }

    @Test
    fun typeInfo_forConfigMatchedValue_returnsConfigExpressionHint() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_defs/defs.txt")
        myFixture.configureByText(
            "defs.txt",
            """
            my_def = {
                kind = <caret>alpha
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val elements = provider.getExpressionsAt(myFixture.findElementAtCaret()!!)
        assertFalse(elements.isEmpty())
        val target = elements.first()

        assertEquals("enum[test_kind]", provider.getInformationHint(target))
        val html = provider.getAdvancedInformationHint(target)
        assertTrue(html.contains("enum[test_kind]"))
        assertTrue(html.contains("alpha"))
    }

    @Test
    fun typeInfo_forScriptedVariable_returnsBasicTypeAndName() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_defs/vars.txt")
        myFixture.configureByText("vars.txt", "@<caret>my_var = 42")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val elements = provider.getExpressionsAt(myFixture.findElementAtCaret()!!)
        assertFalse(elements.isEmpty())
        val target = elements.first()

        assertEquals("int", provider.getInformationHint(target))
        val html = provider.getAdvancedInformationHint(target)
        assertTrue(html.contains("my_var"))
        assertTrue(html.contains("int"))
    }

    // endregion

    // region Localisation & Fallback

    @Test
    fun typeInfo_forLocalisationProperty_returnsLocalisationType() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml", "l_english:\n <caret>MY_LOC:0 \"Hello\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val elements = provider.getExpressionsAt(myFixture.findElementAtCaret()!!)
        assertFalse(elements.isEmpty())
        val target = elements.first()

        assertEquals("localisation", provider.getInformationHint(target))
        val html = provider.getAdvancedInformationHint(target)
        assertTrue(html.contains("MY_LOC"))
        assertTrue(html.contains("localisation"))
    }

    @Test
    fun typeInfo_forNonParadoxLanguage_returnsEmptyAndErrorHintIsPresent() {
        myFixture.configureByText("plain.cwt", "<caret>k = v")
        assertTrue(provider.getExpressionsAt(myFixture.findElementAtCaret()!!).isEmpty())
        assertTrue(provider.hasAdvancedInformation())
        assertTrue(provider.errorHint.isNotBlank())
    }

    // endregion
}
