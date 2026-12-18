package icu.windea.pls.lang.inspections.suppress

import com.intellij.codeInspection.InspectionManager
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.inspections.ChronicleInspectionBundle
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.constants.ChronicleConstants
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxCsvInspectionSuppressor
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxCsvInspectionSuppressorTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val suppressor = ParadoxCsvInspectionSuppressor()
    private val toolId = "ParadoxCsvIncorrectColumnSize"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun suppressedByFileComment_isSuppressed() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test.csv")
        myFixture.configureByText(
            "test.csv",
            """
            #noinspection $toolId
            col1;col2
            <caret>a;b
            """.trimIndent()
        )
        val element = myFixture.findElementAtCaret()!!
        assertTrue(suppressor.isSuppressedFor(element, toolId))
        assertFalse(suppressor.isSuppressedFor(element, "OtherTool"))
    }

    @Test
    fun getSuppressActions_returnsFileFixesAndAppliesSuppressionComment() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test.csv")
        myFixture.configureByText(
            "test.csv",
            """
            col1;col2
            <caret>a;b
            """.trimIndent()
        )
        val element = myFixture.findElementAtCaret()!!
        val actions = suppressor.getSuppressActions(element, toolId)
        val texts = actions.map { it.name }
        assertEquals(2, actions.size)
        assertTrue(ChronicleInspectionBundle.message("suppress.for.file.all", "test.csv") in texts)
        assertTrue(ChronicleInspectionBundle.message("suppress.for.file", "test.csv") in texts)

        val suppressFile = actions.first { it.name == ChronicleInspectionBundle.message("suppress.for.file", "test.csv") }
        val descriptor = InspectionManager.getInstance(project).createProblemDescriptor(
            element,
            element,
            "",
            ProblemHighlightType.GENERIC_ERROR_OR_WARNING,
            false,
        )
        WriteCommandAction.runWriteCommandAction(project) {
            suppressFile.applyFix(project, descriptor)
        }
        assertTrue(myFixture.file.text.startsWith("#${ChronicleConstants.suppressInspectionsTagName} $toolId"))
    }
}
