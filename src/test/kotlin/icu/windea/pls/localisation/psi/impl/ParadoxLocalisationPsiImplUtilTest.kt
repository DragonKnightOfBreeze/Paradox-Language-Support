package icu.windea.pls.localisation.psi.impl

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.localisation.psi.ParadoxLocalisationConceptCommand
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxLocalisationPsiImplUtil
 */
@RunWith(JUnit4::class)
class ParadoxLocalisationPsiImplUtilTest : BasePlatformTestCase(), ChronicleTestScope {
    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    // region ParadoxLocalisationConceptCommand

    @Test
    fun getPresentableText_forConceptCommand_withoutText() {
        myFixture.configureByText(
            "test.yml",
            """
            l_english:
             KEY:0 "Hello ['<caret>concept_foo']"
            """.trimIndent()
        )
        val element = myFixture.findElementAtCaret()?.parentOfType<ParadoxLocalisationConceptCommand>(withSelf = true)!!
        Assert.assertNull(element.conceptString)
        Assert.assertEquals("['concept_foo']", element.presentableText)
    }

    @Test
    fun getPresentableText_forConceptCommand_withText() {
        myFixture.configureByText(
            "test.yml",
            """
            l_english:
             KEY:0 "Hello ['<caret>concept_foo', Custom Text]"
            """.trimIndent()
        )
        val element = myFixture.findElementAtCaret()?.parentOfType<ParadoxLocalisationConceptCommand>(withSelf = true)!!
        Assert.assertNotNull(element.conceptString)
        Assert.assertEquals("['concept_foo', ...]", element.presentableText)
    }

    // endregion
}
