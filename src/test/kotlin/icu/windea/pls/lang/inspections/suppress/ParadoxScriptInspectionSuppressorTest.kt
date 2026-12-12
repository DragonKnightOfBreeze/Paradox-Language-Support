package icu.windea.pls.lang.inspections.suppress

import com.intellij.codeInspection.InspectionManager
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.SuppressionUtil
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.inspections.ChronicleInspectionBundle
import icu.windea.pls.lang.inspections.script.common.DuplicateScriptedVariablesInspection
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.constants.ChronicleConstants
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxScriptInspectionSuppressor
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScriptInspectionSuppressorTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val suppressor = ParadoxScriptInspectionSuppressor()
    private val toolId = "ParadoxScriptDuplicateScriptedVariables"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_script")
        markConfigDirectory("features/inspections_script/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Vic3)
        myFixture.enableInspections(DuplicateScriptedVariablesInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Suppression Checks

    @Test
    fun suppressedByMemberComment_isSuppressedAndSkipsHighlighting() {
        markFileInfo(ParadoxGameType.Vic3, "common/test/test.txt")
        myFixture.configureByText(
            "test.txt",
            """
            #noinspection $toolId
            <caret>@v = 1
            @v = 2
            """.trimIndent()
        )
        val element = myFixture.findElementAtCaret()!!
        assertTrue(suppressor.isSuppressedFor(element, toolId))
        assertFalse(suppressor.isSuppressedFor(element, "SomeOtherTool"))
    }

    @Test
    fun suppressedByFileComment_isSuppressed() {
        markFileInfo(ParadoxGameType.Vic3, "common/test/test.txt")
        myFixture.configureByText(
            "test.txt",
            """
            #noinspection ALL

            <caret>@v = 1
            @v = 2
            """.trimIndent()
        )
        val element = myFixture.findElementAtCaret()!!
        assertTrue(suppressor.isSuppressedFor(element, toolId))
        myFixture.checkHighlighting()
    }

    // endregion

    // region Suppress Actions

    @Test
    fun getSuppressActions_includesFileDefinitionInjectionAndMemberActions() {
        markFileInfo(ParadoxGameType.Vic3, "common/test_mechs/01_inject.txt")
        myFixture.configureByText(
            "01_inject.txt",
            """
            INJECT:mech_a = {
                <caret>hp = 100
            }
            """.trimIndent()
        )
        val element = myFixture.findElementAtCaret()!!
        val actions = suppressor.getSuppressActions(element, toolId)
        val texts = actions.map { it.name }
        assertTrue(ChronicleInspectionBundle.message("suppress.for.file.all", "01_inject.txt") in texts)
        assertTrue(ChronicleInspectionBundle.message("suppress.for.file", "01_inject.txt") in texts)
        assertTrue(ChronicleInspectionBundle.message("suppress.for.definitionInjection", "INJECT:mech_a") in texts)
        assertTrue(ChronicleInspectionBundle.message("suppress.for.member") in texts)
    }

    @Test
    fun getSuppressActions_includesDefinitionActionAndAppliesSuppressForFile() {
        markFileInfo(ParadoxGameType.Vic3, "common/test_mechs/00_mechs.txt")
        myFixture.configureByText(
            "00_mechs.txt",
            """
            mech_a = {
                <caret>hp = 100
            }
            """.trimIndent()
        )
        val element = myFixture.findElementAtCaret()!!
        val actions = suppressor.getSuppressActions(element, toolId)
        val texts = actions.map { it.name }
        assertTrue(ChronicleInspectionBundle.message("suppress.for.definition", "mech_a") in texts)

        val suppressAll = actions.first { it.name == ChronicleInspectionBundle.message("suppress.for.file.all", "00_mechs.txt") }
        val descriptor = InspectionManager.getInstance(project).createProblemDescriptor(
            element,
            element,
            "",
            ProblemHighlightType.GENERIC_ERROR_OR_WARNING,
            false,
        )
        WriteCommandAction.runWriteCommandAction(project) {
            suppressAll.applyFix(project, descriptor)
        }
        assertTrue(myFixture.file.text.startsWith("#${ChronicleConstants.suppressInspectionsTagName} ${SuppressionUtil.ALL}"))
    }

    // endregion
}
