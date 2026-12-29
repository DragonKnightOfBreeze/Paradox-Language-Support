package icu.windea.pls.lang.search.searchers.usages

import com.intellij.psi.PsiElement
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.constraints.ParadoxReferenceConstraint
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptString
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxFilteredRequestResultProcessor
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxFilteredRequestResultProcessorTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/index")
        markConfigDirectory("features/index/.config")
        initConfigGroups(project, gameType)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testApplyFor_acceptsParadoxLanguageAndRejectsNonParadox() {
        markFileInfo(gameType, "common/grimoires/00_grimoires.txt")
        myFixture.configureByText("00_grimoires.txt", "<caret>grimoire = { name = book_of_breeze }")
        val paradoxElement = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptProperty>()!!

        myFixture.configureByText("other.cwt", "<caret>foo = bar")
        val cwtElement = myFixture.findElementAtCaret()!!

        val processor = ParadoxFilteredRequestResultProcessor(paradoxElement, ParadoxReferenceConstraint.Definition)
        // ParadoxFilteredRequestResultProcessor.applyFor 仅对 ParadoxLanguage 生效
        val applyFor = ParadoxFilteredRequestResultProcessor::class.java.getDeclaredMethod("applyFor", PsiElement::class.java)
            .apply { isAccessible = true }
        Assert.assertTrue(applyFor.invoke(processor, paradoxElement) as Boolean)
        Assert.assertFalse(applyFor.invoke(processor, cwtElement) as Boolean)
    }

    @Test
    fun testAcceptElement_matchesConstraintRule() {
        markFileInfo(gameType, "common/merged_samples/00_merged_samples.txt")
        myFixture.configureByText("00_merged_samples.txt", "sample = { description = \"<caret>LEDGER_TITLE\" }")
        val stringValue = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptString>()!!
        val property = stringValue.parentOfType<ParadoxScriptProperty>()!!

        val processor = ParadoxFilteredRequestResultProcessor(property, ParadoxReferenceConstraint.Localisation)
        val acceptElement = ParadoxFilteredRequestResultProcessor::class.java.getDeclaredMethod("acceptElement", PsiElement::class.java)
            .apply { isAccessible = true }
        Assert.assertTrue(acceptElement.invoke(processor, stringValue) as Boolean)
        Assert.assertFalse(acceptElement.invoke(processor, property) as Boolean)
    }
}
