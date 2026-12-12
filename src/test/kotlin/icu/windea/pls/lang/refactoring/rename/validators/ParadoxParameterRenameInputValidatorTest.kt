package icu.windea.pls.lang.refactoring.rename.validators

import com.intellij.refactoring.rename.RenameInputValidator
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.ProcessingContext
import icu.windea.pls.core.util.ReadWriteAccess
import icu.windea.pls.lang.psi.light.ParadoxParameterLightElement
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxParameterRenameInputValidator
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxParameterRenameInputValidatorTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val validator = ParadoxParameterRenameInputValidator()

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testRegisteredAndPatternMatchesOnlyParameterLightElement() {
        val registered = RenameInputValidator.EP_NAME.extensionList.any { it is ParadoxParameterRenameInputValidator }
        Assert.assertTrue(registered)

        val psiFile = myFixture.configureByText("param_validator.test.txt", "a = 1")
        val lightElement = ParadoxParameterLightElement(
            psiFile,
            "PARAM",
            "test_def",
            null,
            "test:test_def",
            ReadWriteAccess.Read,
            ParadoxGameType.Stellaris,
            project,
        )

        Assert.assertTrue(validator.pattern.accepts(lightElement))
        Assert.assertFalse(validator.pattern.accepts(psiFile))
    }

    @Test
    fun testIsInputValid() {
        val psiFile = myFixture.configureByText("param_validator_names.test.txt", "a = 1")
        val context = ProcessingContext()

        Assert.assertTrue(validator.isInputValid("PARAM_1", psiFile, context))
        Assert.assertTrue(validator.isInputValid("param", psiFile, context))
        Assert.assertFalse(validator.isInputValid("", psiFile, context))
        Assert.assertFalse(validator.isInputValid("bad-name", psiFile, context))
        Assert.assertFalse(validator.isInputValid("bad.name", psiFile, context))
        Assert.assertFalse(validator.isInputValid("bad name", psiFile, context))
    }
}
