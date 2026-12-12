package icu.windea.pls.lang.inspections.suppress

import com.intellij.codeInspection.InspectionManager
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.inspections.ChronicleInspectionBundle
import icu.windea.pls.lang.inspections.localisation.common.DuplicatePropertiesInspection
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.constants.ChronicleConstants
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxLocalisationInspectionSuppressor
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationInspectionSuppressorTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val suppressor = ParadoxLocalisationInspectionSuppressor()
    private val toolId = "ParadoxLocalisationDuplicateProperties"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        myFixture.enableInspections(DuplicatePropertiesInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun suppressedByPropertyComment_isSuppressed() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText(
            "test_l_english.yml",
            """
            l_english:
             #noinspection $toolId
             <caret>key:0 "a"
             key:0 "b"
            """.trimIndent()
        )
        val element = myFixture.findElementAtCaret()!!
        assertTrue(suppressor.isSuppressedFor(element, toolId))
        assertFalse(suppressor.isSuppressedFor(element, "OtherTool"))
    }

    @Test
    fun suppressedByFileComment_isSuppressed() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText(
            "test_l_english.yml",
            """
            #noinspection ALL
            l_english:
             <caret>key:0 "a"
             key:0 "b"
            """.trimIndent()
        )
        val element = myFixture.findElementAtCaret()!!
        assertTrue(suppressor.isSuppressedFor(element, toolId))
        myFixture.checkHighlighting()
    }

    @Test
    fun getSuppressActions_returnsFileAndPropertyFixesAndAppliesForFile() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText(
            "test_l_english.yml",
            """
            l_english:
             <caret>key:0 "a"
            """.trimIndent()
        )
        val element = myFixture.findElementAtCaret()!!
        val actions = suppressor.getSuppressActions(element, toolId)
        val texts = actions.map { it.name }
        assertEquals(3, actions.size)
        assertTrue(ChronicleInspectionBundle.message("suppress.for.file.all", "test_l_english.yml") in texts)
        assertTrue(ChronicleInspectionBundle.message("suppress.for.file", "test_l_english.yml") in texts)
        assertTrue(ChronicleInspectionBundle.message("suppress.for.property") in texts)

        val suppressFile = actions.first { it.name == ChronicleInspectionBundle.message("suppress.for.file", "test_l_english.yml") }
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
