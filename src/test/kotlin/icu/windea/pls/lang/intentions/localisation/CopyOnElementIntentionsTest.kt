package icu.windea.pls.lang.intentions.localisation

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

        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/loc_copy_vars.test.txt")
        myFixture.configureByText("loc_copy_vars.test.txt", "@hero_var = 42")
        markFileInfo(ParadoxGameType.Stellaris, "interface/loc_copy_sprites.test.gfx")
        myFixture.configureByText(
            "loc_copy_sprites.test.gfx",
            """
            spriteTypes = {
                spriteType = {
                    name = "GFX_alpha_sprite"
                }
            }
            """.trimIndent()
        )
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/loc_copy_defs_l_english.test.yml")
        myFixture.configureByText(
            "loc_copy_defs_l_english.test.yml",
            """
            l_english:
             hero_var: "Hero Variable"
             GFX_alpha_sprite: "Alpha Sprite"
             greet_key: "Hello §RWorld§!"
            """.trimIndent()
        )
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
    fun testCopyScriptedVariableNameAndPresentableNameInLocalisation() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/loc_copy_sv_l_english.test.yml")
        myFixture.configureByText(
            "loc_copy_sv_l_english.test.yml",
            """
            l_english:
             k1: "Value ${'$'}@<caret>hero_var${'$'}"
            """.trimIndent()
        )
        launchAndAssertClipboard("intention.copyScriptedVariableName", "hero_var")
        launchAndAssertClipboard("intention.copyScriptedVariablePresentableName", "Hero Variable")
    }

    @Test
    fun testCopyDefinitionNameAndPresentableNameInLocalisation() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/loc_copy_def_l_english.test.yml")
        myFixture.configureByText(
            "loc_copy_def_l_english.test.yml",
            """
            l_english:
             k1: "Icon £<caret>alpha_sprite£"
            """.trimIndent()
        )
        launchAndAssertClipboard("intention.copyDefinitionName", "GFX_alpha_sprite")
        launchAndAssertClipboard("intention.copyDefinitionPresentableName", "Alpha Sprite")
    }

    @Test
    fun testCopyLocalisationNameAndTextsInLocalisation() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/loc_copy_self_l_english.test.yml")
        myFixture.configureByText(
            "loc_copy_self_l_english.test.yml",
            """
            l_english:
             sub_<caret>key: "Sub §GText§! [Root.GetName]"
            """.trimIndent()
        )
        launchAndAssertClipboard("intention.copyLocalisationName", "sub_key")
        launchAndAssertClipboard("intention.copyLocalisationText", "Sub §GText§! [Root.GetName]")
        launchAndAssertClipboard("intention.copyLocalisationTextAsPlain", "Sub Text [Root.GetName]")
        launchAndAssertClipboard("intention.copyLocalisationTextAsHtml", "", assertHtml = true)
    }

    // region Negative Boundaries

    @Test
    fun testCopyIntentions_unavailableOnPlainTextAndUnresolvedReferences() {
        val svName = ChronicleIntentionBundle.message("intention.copyScriptedVariableName")
        val svPresentable = ChronicleIntentionBundle.message("intention.copyScriptedVariablePresentableName")
        val defName = ChronicleIntentionBundle.message("intention.copyDefinitionName")
        val defPresentable = ChronicleIntentionBundle.message("intention.copyDefinitionPresentableName")
        val locName = ChronicleIntentionBundle.message("intention.copyLocalisationName")

        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/loc_copy_neg_l_english.test.yml")
        myFixture.configureByText(
            "loc_copy_neg_l_english.test.yml",
            """
            l_english:
             k1: "Plain <caret>text"
            """.trimIndent(),
        )
        val plainTexts = myFixture.availableIntentions.map { it.text }.toSet()
        Assert.assertFalse(svName in plainTexts)
        Assert.assertFalse(defName in plainTexts)
        Assert.assertFalse(locName in plainTexts)

        myFixture.configureByText(
            "loc_copy_unresolved_sv_l_english.test.yml",
            """
            l_english:
             k1: "Value ${'$'}@<caret>missing_var${'$'}"
            """.trimIndent(),
        )
        val svTexts = myFixture.availableIntentions.map { it.text }.toSet()
        Assert.assertFalse(svName in svTexts)
        Assert.assertFalse(svPresentable in svTexts)

        myFixture.configureByText(
            "loc_copy_unresolved_icon_l_english.test.yml",
            """
            l_english:
             k1: "Icon £<caret>missing_sprite£"
            """.trimIndent(),
        )
        val iconTexts = myFixture.availableIntentions.map { it.text }.toSet()
        Assert.assertFalse(defName in iconTexts)
        Assert.assertFalse(defPresentable in iconTexts)
    }

    // endregion
}
