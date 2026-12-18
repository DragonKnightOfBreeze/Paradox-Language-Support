package icu.windea.pls.lang.refactoring.rename.validators

import com.intellij.refactoring.rename.RenameInputValidator
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.ProcessingContext
import icu.windea.pls.lang.psi.properties
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxScriptPropertyRenameInputValidator
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScriptPropertyRenameInputValidatorTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val validator = ParadoxScriptPropertyRenameInputValidator()

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testRegisteredAndPatternMatchesOnlyScriptProperty() {
        val registered = RenameInputValidator.EP_NAME.extensionList.any { it is ParadoxScriptPropertyRenameInputValidator }
        Assert.assertTrue(registered)

        val psiFile = myFixture.configureByText("prop_validator.test.txt", "my_prop = 1") as ParadoxScriptFile
        val property = psiFile.properties().first()

        Assert.assertTrue(validator.pattern.accepts(property))
        Assert.assertFalse(validator.pattern.accepts(psiFile))
    }

    @Test
    fun testIsInputValid() {
        val psiFile = myFixture.configureByText("prop_validator_names.test.txt", "my_prop = 1") as ParadoxScriptFile
        val property = psiFile.properties().first()
        val context = ProcessingContext()

        Assert.assertTrue(validator.isInputValid("my_prop.v2-a", property, context))
        Assert.assertFalse(validator.isInputValid("", property, context))
        Assert.assertFalse(validator.isInputValid("bad prop", property, context))
        Assert.assertFalse(validator.isInputValid("bad'prop", property, context))
    }
}
