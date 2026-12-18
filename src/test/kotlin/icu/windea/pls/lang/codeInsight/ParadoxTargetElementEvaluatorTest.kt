package icu.windea.pls.lang.codeInsight

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.localisation.psi.ParadoxLocalisationArgument
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxTargetElementEvaluator
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxTargetElementEvaluatorTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val evaluator = ParadoxTargetElementEvaluator()

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/codeInsight_extra")
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun getNamedElement_argumentTokenInParameter_returnsArgumentParent() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/test_l_english.yml")
        myFixture.configureByText(
            "test_l_english.yml",
            """
            l_english:
             KEY:0 "${"$"}PARAM|<caret>R$"
            """.trimIndent(),
        )

        val token = myFixture.findElementAtCaret()!!
        val named = evaluator.getNamedElement(token)

        assertTrue(named is ParadoxLocalisationArgument)
        assertEquals("R", named!!.text)
    }

    @Test
    fun getNamedElement_argumentTokenInCommand_returnsArgumentParent() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/test_l_english.yml")
        myFixture.configureByText(
            "test_l_english.yml",
            """
            l_english:
             KEY:0 "[Root.GetName|<caret>Y]"
            """.trimIndent(),
        )

        val token = myFixture.findElementAtCaret()!!
        val named = evaluator.getNamedElement(token)

        assertTrue(named is ParadoxLocalisationArgument)
        assertEquals("Y", named!!.text)
    }

    @Test
    fun getNamedElement_nonArgumentToken_returnsNull() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/test_l_english.yml")
        myFixture.configureByText(
            "test_l_english.yml",
            """
            l_english:
             KEY:0 "${"$"}<caret>PARAM|R$"
            """.trimIndent(),
        )

        val token = myFixture.findElementAtCaret()!!
        assertNull(evaluator.getNamedElement(token))
    }
}
