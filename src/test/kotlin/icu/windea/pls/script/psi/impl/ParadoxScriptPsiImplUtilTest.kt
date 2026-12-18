package icu.windea.pls.script.psi.impl

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.script.psi.ParadoxScriptConditionalExpression
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxScriptPsiImplUtil
 */
@RunWith(JUnit4::class)
class ParadoxScriptPsiImplUtilTest : BasePlatformTestCase(), ChronicleTestScope {
    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    // region ParadoxScriptConditionalExpression

    @Test
    fun getPresentableText_forConditionalExpression_positive() {
        myFixture.configureByText(
            "test.txt",
            """
            k = { [[<caret>PARAM] a = 1 ] }
            """.trimIndent()
        )
        val element = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptConditionalExpression>(withSelf = true)!!
        Assert.assertEquals("PARAM", element.presentableText)
    }

    @Test
    fun getPresentableText_forConditionalExpression_negated() {
        myFixture.configureByText(
            "test.txt",
            """
            k = { [[!<caret>PARAM] a = 1 ] }
            """.trimIndent()
        )
        val element = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptConditionalExpression>(withSelf = true)!!
        Assert.assertEquals("!PARAM", element.presentableText)
    }

    // endregion
}
