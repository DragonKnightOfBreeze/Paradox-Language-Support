package icu.windea.pls.lang.intentions.localisation

import com.intellij.psi.PsiErrorElement
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.intentions.ChronicleIntentionBundle
import icu.windea.pls.localisation.ParadoxLocalisationLanguage
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ReplaceScriptedVariableReferenceWithResolvedValueIntention
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ReplaceScriptedVariableReferenceWithResolvedValueIntentionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun configureScriptedVariables(text: String) {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/test.txt")
        myFixture.configureByText("test.txt", text)
        IndexingTestUtil.waitUntilIndexesAreReady(project)
    }

    @Test
    fun smoke_numericValue() {
        val intentionName = ChronicleIntentionBundle.message("intention.replaceScriptedVariableReferenceWithResolvedValue")
        configureScriptedVariables("@var = 1")

        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml", "l_english:\n key:0 \"value: \$<caret>@var\$\"")
        val intention = myFixture.findSingleIntention(intentionName)
        myFixture.launchAction(intention)
        myFixture.checkResult("l_english:\n key:0 \"value: 1\"")
        assertFalse(PsiTreeUtil.hasErrorElements(myFixture.file))
        assertTrue(PsiTreeUtil.collectElements(myFixture.file) { it.language != ParadoxLocalisationLanguage }.isEmpty())
    }

    @Test
    fun smoke_stringValue() {
        val intentionName = ChronicleIntentionBundle.message("intention.replaceScriptedVariableReferenceWithResolvedValue")
        configureScriptedVariables("@var = \"hello world\"")

        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml", "l_english:\n key:0 \"value: \$<caret>@var\$\"")
        val intention = myFixture.findSingleIntention(intentionName)
        myFixture.launchAction(intention)
        myFixture.checkResult("l_english:\n key:0 \"value: hello world\"")
        assertFalse(PsiTreeUtil.findChildrenOfType(myFixture.file, PsiErrorElement::class.java).isNotEmpty())
    }

    @Test
    fun emptyStringValue_deletesParameter() {
        val intentionName = ChronicleIntentionBundle.message("intention.replaceScriptedVariableReferenceWithResolvedValue")
        configureScriptedVariables("@var = \"\"")

        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml", "l_english:\n key:0 \"a\$<caret>@var\$b\"")
        val intention = myFixture.findSingleIntention(intentionName)
        myFixture.launchAction(intention)
        myFixture.checkResult("l_english:\n key:0 \"ab\"")
        assertFalse(PsiTreeUtil.hasErrorElements(myFixture.file))
    }

    @Test
    fun inColorfulText() {
        val intentionName = ChronicleIntentionBundle.message("intention.replaceScriptedVariableReferenceWithResolvedValue")
        configureScriptedVariables("@var = 42")

        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml", "l_english:\n key:0 \"§R\$<caret>@var\$§!\"")
        val intention = myFixture.findSingleIntention(intentionName)
        myFixture.launchAction(intention)
        myFixture.checkResult("l_english:\n key:0 \"§R42§!\"")
        assertFalse(PsiTreeUtil.hasErrorElements(myFixture.file))
    }

    @Test
    fun unresolved_notAvailable() {
        val intentionName = ChronicleIntentionBundle.message("intention.replaceScriptedVariableReferenceWithResolvedValue")
        configureScriptedVariables("@var = 1")

        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml", "l_english:\n key:0 \"value: \$<caret>@missing\$\"")
        assertThrows(AssertionError::class.java) { myFixture.findSingleIntention(intentionName) }
    }

    @Test
    fun inCommandText_notAvailable() {
        val intentionName = ChronicleIntentionBundle.message("intention.replaceScriptedVariableReferenceWithResolvedValue")
        configureScriptedVariables("@var = 1")

        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml", "l_english:\n key:0 \"[GetFoo\$<caret>@var\$]\"")
        assertThrows(AssertionError::class.java) { myFixture.findSingleIntention(intentionName) }
    }
}
