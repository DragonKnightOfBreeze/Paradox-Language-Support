package icu.windea.pls.lang.refactoring.rename.validators

import com.intellij.refactoring.rename.RenameInputValidator
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.ProcessingContext
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxLocalisationPropertyRenameInputValidator
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationPropertyRenameInputValidatorTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val validator = ParadoxLocalisationPropertyRenameInputValidator()

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testRegisteredAndPatternMatchesOnlyLocalisationProperty() {
        val registered = RenameInputValidator.EP_NAME.extensionList.any { it is ParadoxLocalisationPropertyRenameInputValidator }
        Assert.assertTrue(registered)

        val psiFile = myFixture.configureByText("loc_prop_validator_l_english.test.yml", "l_english:\n k1: \"Hi\"") as ParadoxLocalisationFile
        val property = psiFile.properties.first()

        Assert.assertTrue(validator.pattern.accepts(property))
        Assert.assertFalse(validator.pattern.accepts(psiFile))
    }

    @Test
    fun testIsInputValid() {
        val psiFile = myFixture.configureByText("loc_prop_validator_names_l_english.test.yml", "l_english:\n k1: \"Hi\"") as ParadoxLocalisationFile
        val property = psiFile.properties.first()
        val context = ProcessingContext()

        Assert.assertTrue(validator.isInputValid("k1.sub-name", property, context))
        Assert.assertFalse(validator.isInputValid("", property, context))
        Assert.assertFalse(validator.isInputValid("bad key", property, context))
        Assert.assertFalse(validator.isInputValid("bad'key", property, context))
    }
}
