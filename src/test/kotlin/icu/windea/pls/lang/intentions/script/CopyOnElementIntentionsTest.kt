package icu.windea.pls.lang.intentions.script

import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.intentions.ChronicleIntentionBundle
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.awt.datatransfer.DataFlavor

/**
 * @see CopyScriptedVariableNameIntention
 * @see CopyScriptedVariablePresentableNameIntention
 * @see CopyDefinitionNameIntention
 * @see CopyDefinitionPresentableNameIntention
 * @see CopyLocalisationNameIntention
 * @see CopyLocalisationTextIntention
 * @see CopyLocalisationTextAsPlainIntention
 * @see CopyLocalisationTextAsHtmlIntention
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CopyOnElementIntentionsTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/intentions_copy")
        markConfigDirectory("features/intentions_copy/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)

        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/script_copy_l_english.test.yml")
        myFixture.configureByText(
            "script_copy_l_english.test.yml",
            """
            l_english:
             hero_var: "Hero Variable"
             alpha_target: "Alpha Display"
             greet_key: "Hello §GWorld§! [Root.GetName]"
            """.trimIndent()
        )
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/script_copy_vars.test.txt")
        myFixture.configureByText("script_copy_vars.test.txt", "@hero_var = 42")
        markFileInfo(ParadoxGameType.Stellaris, "common/copy_targets/script_copy_targets.test.txt")
        myFixture.configureByText("script_copy_targets.test.txt", "alpha_target = { is_s1 = yes }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun launchAndAssertClipboard(intentionKey: String, expected: String, assertHtml: Boolean = false) {
        val text = ChronicleIntentionBundle.message(intentionKey)
        val intention = myFixture.availableIntentions.first { it.text == text }
        myFixture.launchAction(intention)
        val actual = CopyPasteManager.getInstance().getContents<String>(DataFlavor.stringFlavor)
        if (assertHtml) {
            Assert.assertTrue(actual != null && actual.contains("<code>[Root.GetName]</code>"))
        } else {
            Assert.assertEquals(expected, actual)
        }
    }

    @Test
    fun testCopyScriptedVariableNameAndPresentableName() {
        markFileInfo(ParadoxGameType.Stellaris, "common/copy_items/sv_copy.test.txt")
        myFixture.configureByText("sv_copy.test.txt", "item_1 = { val = @<caret>hero_var }")
        launchAndAssertClipboard("intention.copyScriptedVariableName", "hero_var")
        launchAndAssertClipboard("intention.copyScriptedVariablePresentableName", "Hero Variable")
    }

    @Test
    fun testCopyDefinitionNameAndPresentableName() {
        markFileInfo(ParadoxGameType.Stellaris, "common/copy_items/def_copy.test.txt")
        myFixture.configureByText("def_copy.test.txt", "item_1 = { target_ref = <caret>alpha_target }")
        launchAndAssertClipboard("intention.copyDefinitionName", "alpha_target")
        launchAndAssertClipboard("intention.copyDefinitionPresentableName", "Alpha Display")
    }

    @Test
    fun testCopyLocalisationNameAndTexts() {
        markFileInfo(ParadoxGameType.Stellaris, "common/copy_items/loc_copy.test.txt")
        myFixture.configureByText("loc_copy.test.txt", "item_1 = { loc_ref = <caret>greet_key }")
        launchAndAssertClipboard("intention.copyLocalisationName", "greet_key")
        launchAndAssertClipboard("intention.copyLocalisationText", "Hello §GWorld§! [Root.GetName]")
        launchAndAssertClipboard("intention.copyLocalisationTextAsPlain", "Hello World [Root.GetName]")
        launchAndAssertClipboard("intention.copyLocalisationTextAsHtml", "", assertHtml = true)
    }
}
