package icu.windea.pls.lang.intentions.script

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.intentions.ChronicleIntentionBundle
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

    @Test
    fun smoke_test() {
        val intentionName = ChronicleIntentionBundle.message("intention.replaceScriptedVariableReferenceWithResolvedValue")

        markFileInfo(ParadoxGameType.Stellaris, "common/test/scripted_variable_references.test.txt")
        myFixture.configureByText("scripted_variable_references.test.txt", "@var = 1\nkey = <caret>@var")
        val intention = myFixture.findSingleIntention(intentionName)
        myFixture.launchAction(intention)
        myFixture.checkResult("@var = 1\nkey = 1")
    }

    @Test
    fun unresolved_notAvailable_test() {
        val intentionName = ChronicleIntentionBundle.message("intention.replaceScriptedVariableReferenceWithResolvedValue")

        markFileInfo(ParadoxGameType.Stellaris, "common/test/scripted_variable_references.test.txt")
        myFixture.configureByText("scripted_variable_references.test.txt", "@var = 1\nkey = <caret>@v")
        assertThrows(AssertionError::class.java) { myFixture.findSingleIntention(intentionName) }
    }

    // region Value Forms and Negative Boundaries

    @Test
    fun signedFloatAndStringValues_test() {
        val intentionName = ChronicleIntentionBundle.message("intention.replaceScriptedVariableReferenceWithResolvedValue")

        markFileInfo(ParadoxGameType.Stellaris, "common/test/sv_signed.test.txt")
        myFixture.configureByText("sv_signed.test.txt", "@neg = -3.5\nkey = <caret>@neg")
        myFixture.launchAction(myFixture.findSingleIntention(intentionName))
        myFixture.checkResult("@neg = -3.5\nkey = -3.5")

        markFileInfo(ParadoxGameType.Stellaris, "common/test/sv_string.test.txt")
        myFixture.configureByText("sv_string.test.txt", "@label = \"hello world\"\nkey = <caret>@label")
        myFixture.launchAction(myFixture.findSingleIntention(intentionName))
        myFixture.checkResult("@label = \"hello world\"\nkey = \"hello world\"")
    }

    @Test
    fun inlineMathAndTrailingCommentValues_test() {
        val intentionName = ChronicleIntentionBundle.message("intention.replaceScriptedVariableReferenceWithResolvedValue")

        markFileInfo(ParadoxGameType.Stellaris, "common/test/sv_inline_math.test.txt")
        myFixture.configureByText("sv_inline_math.test.txt", "@calc = @[ 1 + 2 ]\nkey = <caret>@calc")
        myFixture.launchAction(myFixture.findSingleIntention(intentionName))
        myFixture.checkResult("@calc = @[ 1 + 2 ]\nkey = @[ 1 + 2 ]")

        markFileInfo(ParadoxGameType.Stellaris, "common/test/sv_comment.test.txt")
        myFixture.configureByText("sv_comment.test.txt", "@tag = alpha # trailing note\nkey = <caret>@tag")
        myFixture.launchAction(myFixture.findSingleIntention(intentionName))
        myFixture.checkResult("@tag = alpha # trailing note\nkey = alpha")
    }

    @Test
    fun booleanAndMissingValue_test() {
        val intentionName = ChronicleIntentionBundle.message("intention.replaceScriptedVariableReferenceWithResolvedValue")

        markFileInfo(ParadoxGameType.Stellaris, "common/test/sv_bool.test.txt")
        myFixture.configureByText("sv_bool.test.txt", "@flag = yes\nkey = <caret>@flag")
        myFixture.launchAction(myFixture.findSingleIntention(intentionName))
        myFixture.checkResult("@flag = yes\nkey = yes")

        markFileInfo(ParadoxGameType.Stellaris, "common/test/sv_missing_value.test.txt")
        myFixture.configureByText("sv_missing_value.test.txt", "@empty =\nkey = <caret>@empty")
        assertThrows(AssertionError::class.java) { myFixture.findSingleIntention(intentionName) }
    }

    @Test
    fun nonReferenceCaret_notAvailable_test() {
        val intentionName = ChronicleIntentionBundle.message("intention.replaceScriptedVariableReferenceWithResolvedValue")

        markFileInfo(ParadoxGameType.Stellaris, "common/test/sv_decl.test.txt")
        myFixture.configureByText("sv_decl.test.txt", "@<caret>var = 1\nkey = @var")
        assertThrows(AssertionError::class.java) { myFixture.findSingleIntention(intentionName) }

        markFileInfo(ParadoxGameType.Stellaris, "common/test/sv_plain.test.txt")
        myFixture.configureByText("sv_plain.test.txt", "key = <caret>123")
        assertThrows(AssertionError::class.java) { myFixture.findSingleIntention(intentionName) }
    }

    // endregion
}
