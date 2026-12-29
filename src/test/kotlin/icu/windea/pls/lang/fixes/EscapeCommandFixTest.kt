package icu.windea.pls.lang.fixes

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.core.executeWriteCommand
import icu.windea.pls.lang.inspections.ChronicleInspectionBundle
import icu.windea.pls.localisation.psi.ParadoxLocalisationCommand
import icu.windea.pls.localisation.psi.ParadoxLocalisationConceptCommand
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see EscapeCommandFix
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class EscapeCommandFixTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun escapeCommand_insertsOpeningBracketBeforeCommand() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText(
            "test_l_english.yml",
            "l_english:\n key:0 \"Hello [<caret>GetName]!\""
        )
        val caretElement = myFixture.findElementAtCaret()!!
        val command = caretElement.parentOfType<ParadoxLocalisationCommand>(withSelf = true)!!
        val childElement = command.firstChild!!
        val fix = EscapeCommandFix(childElement)

        assertEquals(ChronicleInspectionBundle.message("fix.escapeCommand.name"), fix.familyName)
        assertEquals(fix.familyName, fix.text)

        executeWriteCommand(project, "Escape Command", makeWritable = myFixture.file) {
            fix.invoke(project, myFixture.file, myFixture.editor, childElement, childElement)
        }
        myFixture.checkResult("l_english:\n key:0 \"Hello [[GetName]!\"")
    }

    @Test
    fun escapeCommand_conceptCommand_insertsOpeningBracketBeforeConceptCommand() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText(
            "test_l_english.yml",
            "l_english:\n key:0 \"Hello ['<caret>civic:test', \"Label\"]!\""
        )
        val caretElement = myFixture.findElementAtCaret()!!
        val concept = caretElement.parentOfType<ParadoxLocalisationConceptCommand>(withSelf = true)!!
        val nameElement = concept.children.first { it != concept.firstChild && it.text.contains("civic:test") }
        val fix = EscapeCommandFix(nameElement)

        executeWriteCommand(project, "Escape Command", makeWritable = myFixture.file) {
            fix.invoke(project, myFixture.file, myFixture.editor, nameElement, nameElement)
        }
        myFixture.checkResult("l_english:\n key:0 \"Hello [['civic:test', \"Label\"]!\"")
    }

    @Test
    fun escapeCommand_conceptCommandAfterEscapedBrackets_insertsOpeningBracket() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText(
            "test_l_english.yml",
            "l_english:\n key:0 \"[[['<caret>civic:test']\""
        )
        val caretElement = myFixture.findElementAtCaret()!!
        val concept = caretElement.parentOfType<ParadoxLocalisationConceptCommand>(withSelf = true)!!
        val nameElement = concept.children.first { it.text.contains("civic:test") }
        val fix = EscapeCommandFix(nameElement)

        executeWriteCommand(project, "Escape Command", makeWritable = myFixture.file) {
            fix.invoke(project, myFixture.file, myFixture.editor, nameElement, nameElement)
        }
        myFixture.checkResult("l_english:\n key:0 \"[[[['civic:test']\"")
    }

    @Test
    fun escapeCommand_notInCommand_noOp() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText(
            "test_l_english.yml",
            "l_english:\n key:0 \"<caret>plain text\""
        )
        val caretElement = myFixture.findElementAtCaret()!!
        val fix = EscapeCommandFix(caretElement)

        executeWriteCommand(project, "Escape Command", makeWritable = myFixture.file) {
            fix.invoke(project, myFixture.file, myFixture.editor, caretElement, caretElement)
        }
        myFixture.checkResult("l_english:\n key:0 \"plain text\"")
    }
}
