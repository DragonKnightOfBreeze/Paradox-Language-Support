package icu.windea.pls.lang.refactoring.actions

import com.intellij.ide.DataManager
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.PsiDocumentManager
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.psi.ParadoxPsiService
import icu.windea.pls.lang.psi.properties
import icu.windea.pls.lang.util.ParadoxScriptedVariableManager
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptElementFactory
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see IntroduceGlobalScriptedVariableHandler
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class IntroduceGlobalScriptedVariableHandlerTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val handler = IntroduceGlobalScriptedVariableHandler()

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections")
        markConfigDirectory("features/inspections/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris, ParadoxGameType.Vic3)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun isAvailableAtCaret(): Boolean {
        val dataContext = DataManager.getInstance().getDataContext(myFixture.editor.component)
        return handler.isAvailable(myFixture.editor, myFixture.file, dataContext)
    }

    // region isAvailable

    @Test
    fun testIsAvailable_validLiteralsInsideDefinitionAndInjection() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/global_var_avail.test.txt")
        myFixture.configureByText(
            "global_var_avail.test.txt",
            """
            my_effect = {
                cost = 5<caret>0
            }
            """.trimIndent()
        )
        Assert.assertTrue(isAvailableAtCaret())

        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/global_var_inject.test.txt")
        myFixture.configureByText(
            "global_var_inject.test.txt",
            """
            INJECT:my_effect = {
                label = "ab<caret>c"
            }
            """.trimIndent()
        )
        Assert.assertTrue(isAvailableAtCaret())
    }

    @Test
    fun testIsAvailable_falseOnPropertyKeyBlockOrTopLevelScriptedVariable() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/global_var_unavail.test.txt")

        myFixture.configureByText("global_var_unavail.test.txt", "my_effect = { <caret>cost = 50 }")
        Assert.assertFalse(isAvailableAtCaret())

        myFixture.configureByText("global_var_unavail.test.txt", "my_effect = <caret>{ cost = 50 }")
        Assert.assertFalse(isAvailableAtCaret())

        myFixture.configureByText("global_var_unavail.test.txt", "@existing = 5<caret>0")
        Assert.assertFalse(isAvailableAtCaret())
    }

    // endregion

    // region Core Insertion and Rewriting

    @Test
    fun testCoreInsertion_replacesLiteralAndAppendsGlobalScriptedVariableAfterLastVariable() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_vars.test.txt")
        val targetFile = myFixture.configureByText(
            "00_vars.test.txt",
            """
            @first = 1
            # trailing comment
            """.trimIndent()
        ) as ParadoxScriptFile

        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/global_var_use.test.txt")
        val sourceFile = myFixture.configureByText(
            "global_var_use.test.txt",
            """
            my_effect = {
                cost = 250
            }
            """.trimIndent()
        ) as ParadoxScriptFile

        // Injected virtual root is not MetadataBased, so getGlobalScriptedVariablesDirectory returns null
        Assert.assertNull(ParadoxScriptedVariableManager.getGlobalScriptedVariablesDirectory(sourceFile.virtualFile))

        val literalValue = sourceFile.properties().first().properties().first().propertyValue!!
        WriteCommandAction.runWriteCommandAction(project) {
            val newRef = ParadoxScriptElementFactory.createScriptedVariableReference(project, "global_cost")
            literalValue.replace(newRef)
            ParadoxPsiService.introduceGlobalScriptedVariable("global_cost", "250", targetFile, project)
            PsiDocumentManager.getInstance(project).commitAllDocuments()
        }

        Assert.assertEquals("my_effect = {\n    cost = @global_cost\n}", sourceFile.text)
        Assert.assertEquals(
            """
            @first = 1
            @global_cost = 250
            # trailing comment
            """.trimIndent(),
            targetFile.text
        )
    }

    @Test
    fun testCoreInsertion_appendsAtEndWhenTargetFileHasNoVariables() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/01_empty_vars.test.txt")
        val targetFile = myFixture.configureByText(
            "01_empty_vars.test.txt",
            "# header comment"
        ) as ParadoxScriptFile

        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxPsiService.introduceGlobalScriptedVariable("new_global", "\"abc\"", targetFile, project)
            PsiDocumentManager.getInstance(project).commitAllDocuments()
        }

        Assert.assertEquals(
            """
            # header comment
            @new_global = "abc"
            """.trimIndent(),
            targetFile.text
        )
    }

    // endregion
}
