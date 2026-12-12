package icu.windea.pls.lang.refactoring.rename.validators

import com.intellij.refactoring.rename.RenameInputValidator
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.ProcessingContext
import icu.windea.pls.core.util.ReadWriteAccess
import icu.windea.pls.lang.psi.light.ParadoxLocalisationParameterLightElement
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxLocalisationParameterRenameInputValidator
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationParameterRenameInputValidatorTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val validator = ParadoxLocalisationParameterRenameInputValidator()

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testRegisteredAndPatternMatchesOnlyLocalisationParameterLightElement() {
        val registered = RenameInputValidator.EP_NAME.extensionList.any { it is ParadoxLocalisationParameterRenameInputValidator }
        Assert.assertTrue(registered)

        val psiFile = myFixture.configureByText("loc_param_validator_l_english.test.yml", "l_english:\n k1: \"Hi\"")
        val lightElement = ParadoxLocalisationParameterLightElement(
            psiFile,
            "KEY_1",
            "k1",
            null,
            ReadWriteAccess.Read,
            ParadoxGameType.Stellaris,
            project,
        )

        Assert.assertTrue(validator.pattern.accepts(lightElement))
        Assert.assertFalse(validator.pattern.accepts(psiFile))
    }

    @Test
    fun testIsInputValid() {
        val psiFile = myFixture.configureByText("loc_param_validator_names_l_english.test.yml", "l_english:\n k1: \"Hi\"")
        val context = ProcessingContext()

        Assert.assertTrue(validator.isInputValid("KEY_1", psiFile, context))
        Assert.assertTrue(validator.isInputValid("key.sub-name'1", psiFile, context))
        Assert.assertFalse(validator.isInputValid("", psiFile, context))
        Assert.assertFalse(validator.isInputValid("bad name", psiFile, context))
        Assert.assertFalse(validator.isInputValid("bad!", psiFile, context))
    }
}
