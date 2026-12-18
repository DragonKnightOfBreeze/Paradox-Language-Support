package icu.windea.pls.lang.fixes.error

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.inspections.ChronicleInspectionBundle
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.constants.ChronicleStrings
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxLocalisationErrorQuickFixProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationErrorQuickFixProviderTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun unclosedParameter_insertsParameterEndMarker() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml", "l_english:\n key:0 \"\$PARAM|<caret>§R§!\$\"")
        myFixture.doHighlighting()

        val fixName = ChronicleInspectionBundle.message("fix.insertMissingToken", ChronicleStrings.localisationParameterEndMarker)
        val fix = myFixture.findSingleIntention(fixName)
        myFixture.launchAction(fix)
        myFixture.checkResult("l_english:\n key:0 \"\$PARAM|\$§R§!\$\"")
    }

    @Test
    fun unclosedCommand_insertsCommandEndMarker() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml", "l_english:\n key:0 \"[GetName<caret>\"")
        myFixture.doHighlighting()

        val fixName = ChronicleInspectionBundle.message("fix.insertMissingToken", ChronicleStrings.localisationCommandEndMarker)
        val fix = myFixture.findSingleIntention(fixName)
        myFixture.launchAction(fix)
        myFixture.checkResult("l_english:\n key:0 \"[GetName]\"")
    }

    @Test
    fun unclosedConceptCommand_insertsCommandEndMarker() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml", "l_english:\n key:0 \"['civic:x'<caret>\"")
        myFixture.doHighlighting()

        val fixName = ChronicleInspectionBundle.message("fix.insertMissingToken", ChronicleStrings.localisationCommandEndMarker)
        val fix = myFixture.findSingleIntention(fixName)
        myFixture.launchAction(fix)
        myFixture.checkResult("l_english:\n key:0 \"['civic:x']\"")
    }

    @Test
    fun unclosedIcon_insertsIconEndMarker() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml", "l_english:\n key:0 \"£energy<caret>\"")
        myFixture.doHighlighting()

        val fixName = ChronicleInspectionBundle.message("fix.insertMissingToken", ChronicleStrings.localisationIconEndMarker)
        val fix = myFixture.findSingleIntention(fixName)
        myFixture.launchAction(fix)
        myFixture.checkResult("l_english:\n key:0 \"£energy£\"")
    }

    @Test
    fun unclosedTextIcon_insertsTextIconEndMarker() {
        markFileInfo(ParadoxGameType.Eu5, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml", "l_english:\n key:0 \"@icon<caret>\"")
        myFixture.doHighlighting()

        val fixName = ChronicleInspectionBundle.message("fix.insertMissingToken", ChronicleStrings.localisationTextIconEndMarker)
        val fix = myFixture.findSingleIntention(fixName)
        myFixture.launchAction(fix)
        myFixture.checkResult("l_english:\n key:0 \"@icon!\"")
    }

    @Test
    fun unclosedTextFormat_optionalEndMarker_noMissingTokenFix() {
        // `TEXT_FORMAT_END?` is optional in ParadoxLocalisation.bnf, so unclosed `#bold` has no syntax error
        markFileInfo(ParadoxGameType.Eu5, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml", "l_english:\n key:0 \"#bold text<caret>\"")
        myFixture.doHighlighting()

        val fixName = ChronicleInspectionBundle.message("fix.insertMissingToken", ChronicleStrings.localisationTextFormatEndMarker)
        assertEmpty(myFixture.filterAvailableIntentions(fixName))
    }
}
