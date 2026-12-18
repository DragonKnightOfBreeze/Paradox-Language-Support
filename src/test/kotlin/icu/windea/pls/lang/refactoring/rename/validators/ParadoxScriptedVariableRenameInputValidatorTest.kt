package icu.windea.pls.lang.refactoring.rename.validators

import com.intellij.refactoring.rename.RenameInputValidator
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.ProcessingContext
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxScriptedVariableRenameInputValidator
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScriptedVariableRenameInputValidatorTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val validator = ParadoxScriptedVariableRenameInputValidator()

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testRegisteredAndPatternMatchesOnlyScriptedVariable() {
        val registered = RenameInputValidator.EP_NAME.extensionList.any { it is ParadoxScriptedVariableRenameInputValidator }
        Assert.assertTrue(registered)

        val psiFile = myFixture.configureByText("sv_validator.test.txt", "@my_var = 1") as ParadoxScriptFile
        val scriptedVariable = psiFile.block!!.scriptedVariableList.first()

        Assert.assertTrue(validator.pattern.accepts(scriptedVariable))
        Assert.assertFalse(validator.pattern.accepts(psiFile))
    }

    @Test
    fun testIsInputValid() {
        val psiFile = myFixture.configureByText("sv_validator_names.test.txt", "@my_var = 1") as ParadoxScriptFile
        val scriptedVariable = psiFile.block!!.scriptedVariableList.first()
        val context = ProcessingContext()

        Assert.assertTrue(validator.isInputValid("valid_var_1", scriptedVariable, context))
        Assert.assertFalse(validator.isInputValid("", scriptedVariable, context))
        Assert.assertFalse(validator.isInputValid("bad-var", scriptedVariable, context))
        Assert.assertFalse(validator.isInputValid("bad.var", scriptedVariable, context))
        Assert.assertFalse(validator.isInputValid("bad var", scriptedVariable, context))
    }
}
