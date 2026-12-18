package icu.windea.pls.localisation.psi

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import kotlin.test.assertNotEquals

/**
 * @see ParadoxLocalisationPsiService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationPsiServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    // region findStartElementToExtract + findEndElementToExtract

    @Test
    fun findElementsToExtract_emptyPropertyValueReturnsNull() {
        val element = configurePropertyValue(
            """
            l_english:
             my_key:0 <caret>""
            """.trimIndent(),
        )
        assertNull(ParadoxLocalisationPsiService.findStartElementToExtract(element))
        assertNull(ParadoxLocalisationPsiService.findEndElementToExtract(element))
    }

    @Test
    fun findElementsToExtract_simpleTextReturnsSameStartAndEnd() {
        val element = configurePropertyValue(
            """
            l_english:
             my_key:0 <caret>"Hello World"
            """.trimIndent(),
        )
        val start = ParadoxLocalisationPsiService.findStartElementToExtract(element)
        assertNotNull(start)
        assertEquals(start, ParadoxLocalisationPsiService.findEndElementToExtract(element))
    }

    @Test
    fun findElementsToExtract_richTextReturnsDistinctStartAndEnd() {
        val element = configurePropertyValue(
            """
            l_english:
             my_key:0 <caret>"Hello [Root.GetName]"
            """.trimIndent(),
        )
        val start = ParadoxLocalisationPsiService.findStartElementToExtract(element)
        val end = ParadoxLocalisationPsiService.findEndElementToExtract(element)
        assertNotNull(start)
        assertNotNull(end)
        assertNotEquals(start, end)
    }

    // endregion

    // region isLocalisationLocaleLike

    @Test
    fun isLocalisationLocaleLike_localeToken() {
        myFixture.configureByText(
            "test.yml",
            """
            <caret>l_english:
             KEY:0 "Value"
            """.trimIndent(),
        )
        val element = myFixture.findElementAtCaret()!!
        assertTrue(ParadoxLocalisationPsiService.isLocalisationLocaleLike(element))
    }

    @Test
    fun isLocalisationLocaleLike_propertyKeyAtLineStart_withPropertyValue() {
        myFixture.configureByText(
            "test.yml",
            """
            l_english:
            <caret>KEY:0 "Value"
            """.trimIndent(),
        )
        val element = myFixture.findElementAtCaret()!!
        assertFalse(ParadoxLocalisationPsiService.isLocalisationLocaleLike(element))
    }

    @Test
    fun isLocalisationLocaleLike_propertyKeyAtLineStart_bareOrTrailingColon() {
        myFixture.configureByText(
            "test_colon.yml",
            """
            l_english:
            <caret>KEY:
            """.trimIndent(),
        )
        assertTrue(ParadoxLocalisationPsiService.isLocalisationLocaleLike(myFixture.findElementAtCaret()!!))

        myFixture.configureByText(
            "test_newline.yml",
            """
            l_english:
            <caret>KEY
             OTHER:0 "v"
            """.trimIndent(),
        )
        assertTrue(ParadoxLocalisationPsiService.isLocalisationLocaleLike(myFixture.findElementAtCaret()!!))
    }

    @Test
    fun isLocalisationLocaleLike_indentedPropertyKey() {
        myFixture.configureByText(
            "test.yml",
            """
            l_english:
             <caret>KEY:0 "Value"
            """.trimIndent(),
        )
        val element = myFixture.findElementAtCaret()!!
        assertFalse(ParadoxLocalisationPsiService.isLocalisationLocaleLike(element))
    }

    // endregion

    private fun configurePropertyValue(text: String): ParadoxLocalisationPropertyValue {
        myFixture.configureByText("test.yml", text)
        return myFixture.findElementAtCaret()?.parentOfType<ParadoxLocalisationPropertyValue>()!!
    }
}
