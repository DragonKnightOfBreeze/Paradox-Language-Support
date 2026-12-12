package icu.windea.pls.lang.refactoring.inline

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.refactoring.BaseRefactoringProcessor
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.usageView.UsageInfo
import icu.windea.pls.lang.psi.properties
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxScriptedVariableInlineProcessor
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScriptedVariableInlineProcessorTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections")
        markConfigDirectory("features/inspections/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Reflection Helpers

    private fun BaseRefactoringProcessor.callFindUsages(): Array<UsageInfo> {
        val method = BaseRefactoringProcessor::class.java.getDeclaredMethod("findUsages")
        method.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        return method.invoke(this) as Array<UsageInfo>
    }

    private fun BaseRefactoringProcessor.callPerformRefactoring(usages: Array<UsageInfo>) {
        val method = BaseRefactoringProcessor::class.java.getDeclaredMethod("performRefactoring", Array<UsageInfo>::class.java)
        method.isAccessible = true
        method.invoke(this, usages)
    }

    private fun BaseRefactoringProcessor.callGetRefactoringId(): String? {
        val method = BaseRefactoringProcessor::class.java.getDeclaredMethod("getRefactoringId")
        method.isAccessible = true
        return method.invoke(this) as String?
    }

    // endregion

    // region Test Cases

    @Test
    fun testInlineThisOnly_keepsDeclarationAndOtherUsages() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/var_inline_single.test.txt")
        val file = myFixture.configureByText(
            "var_inline_single.test.txt",
            """
            @my_var = 42
            test_effect = {
                a = @<caret>my_var
                b = @my_var
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val declaration = file.block!!.scriptedVariableList.single()
        val reference = myFixture.findReferenceAtCaret()
        val processor = ParadoxScriptedVariableInlineProcessor(
            project = project,
            scope = GlobalSearchScope.projectScope(project),
            element = declaration,
            reference = reference,
            editor = myFixture.editor,
            inlineThisOnly = true,
            keepTheDeclaration = false,
        )

        Assert.assertEquals("chronicle.refactoring.inline.scriptedVariable", processor.callGetRefactoringId())
        val usages = processor.callFindUsages()
        Assert.assertEquals(1, usages.size)

        WriteCommandAction.runWriteCommandAction(project) {
            processor.callPerformRefactoring(usages)
        }

        myFixture.checkResult(
            """
            @my_var = 42
            test_effect = {
                a = 42
                b = @my_var
            }
            """.trimIndent()
        )
    }

    @Test
    fun testInlineAll_keepDeclaration() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/var_inline_keep_vars.test.txt")
        val declFile = myFixture.configureByText(
            "var_inline_keep_vars.test.txt",
            "@shared_var = 100"
        ) as ParadoxScriptFile
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/var_inline_keep_use.test.txt")
        val useFile = myFixture.configureByText(
            "var_inline_keep_use.test.txt",
            """
            test_effect = {
                x = @<caret>shared_var
                y = @shared_var
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val declaration = declFile.block!!.scriptedVariableList.single()
        val reference = myFixture.findReferenceAtCaret()
        val processor = ParadoxScriptedVariableInlineProcessor(
            project = project,
            scope = GlobalSearchScope.projectScope(project),
            element = declaration,
            reference = reference,
            editor = null,
            inlineThisOnly = false,
            keepTheDeclaration = true,
        )

        val usages = processor.callFindUsages()
        Assert.assertEquals(2, usages.size)

        WriteCommandAction.runWriteCommandAction(project) {
            processor.callPerformRefactoring(usages)
        }

        Assert.assertTrue(declaration.isValid)
        Assert.assertEquals(
            """
            test_effect = {
                x = 100
                y = 100
            }
            """.trimIndent(),
            useFile.text
        )
    }

    @Test
    fun testInlineAll_deleteDeclarationAndInlineInLocalisation() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/var_inline_del_vars.test.txt")
        val declFile = myFixture.configureByText(
            "var_inline_del_vars.test.txt",
            "@global_var = \"hello\""
        ) as ParadoxScriptFile
        markFileInfo(ParadoxGameType.Stellaris, "localisation/var_inline_del_l_english.test.yml")
        val locFile = myFixture.configureByText(
            "var_inline_del_l_english.test.yml",
            """
            l_english:
             k1: "Text ${'$'}@global_var${'$'}"
            """.trimIndent()
        ) as ParadoxLocalisationFile
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/var_inline_del_use.test.txt")
        val useFile = myFixture.configureByText(
            "var_inline_del_use.test.txt",
            """
            test_effect = {
                z = @global_var
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val declaration = declFile.block!!.scriptedVariableList.single()
        val processor = ParadoxScriptedVariableInlineProcessor(
            project = project,
            scope = GlobalSearchScope.projectScope(project),
            element = declaration,
            reference = null,
            editor = null,
            inlineThisOnly = false,
            keepTheDeclaration = false,
        )

        val usages = processor.callFindUsages()
        Assert.assertEquals(2, usages.size)

        WriteCommandAction.runWriteCommandAction(project) {
            processor.callPerformRefactoring(usages)
        }

        Assert.assertFalse(declaration.isValid)
        Assert.assertEquals("test_effect = {\n    z = \"hello\"\n}", useFile.text)
        Assert.assertEquals("l_english:\n k1: \"Text hello\"", locFile.text)
        Assert.assertEquals("hello", useFile.properties().first().properties().first().value)
    }

    @Test
    fun testInlineThisOnly_withNullReferenceReturnsEmptyUsages() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/var_inline_empty.test.txt")
        val file = myFixture.configureByText(
            "var_inline_empty.test.txt",
            "@unused_var = 1"
        ) as ParadoxScriptFile
        val declaration = file.block!!.scriptedVariableList.single()
        val processor = ParadoxScriptedVariableInlineProcessor(
            project = project,
            scope = GlobalSearchScope.projectScope(project),
            element = declaration,
            reference = null,
            editor = null,
            inlineThisOnly = true,
            keepTheDeclaration = false,
        )

        Assert.assertTrue(processor.callFindUsages().isEmpty())
    }

    // endregion
}
