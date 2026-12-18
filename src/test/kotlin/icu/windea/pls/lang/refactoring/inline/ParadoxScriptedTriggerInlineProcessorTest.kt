package icu.windea.pls.lang.refactoring.inline

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.refactoring.BaseRefactoringProcessor
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.usageView.UsageInfo
import icu.windea.pls.lang.psi.properties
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
 * @see ParadoxScriptedTriggerInlineProcessor
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScriptedTriggerInlineProcessorTest : BasePlatformTestCase(), ChronicleTestScope {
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
    fun testInlineThisOnly_negatedCallWrapsInNotBlock() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_triggers/trigger_inline_single.test.txt")
        val file = myFixture.configureByText(
            "trigger_inline_single.test.txt",
            """
            my_trigger = {
                optimize_memory
                always = yes
            }
            caller_trigger = {
                <caret>my_trigger = no
                my_trigger = yes
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val declaration = file.properties().first { it.name == "my_trigger" }
        val reference = myFixture.findReferenceAtCaret()
        val processor = ParadoxScriptedTriggerInlineProcessor(
            project = project,
            scope = GlobalSearchScope.projectScope(project),
            element = declaration,
            reference = reference,
            editor = myFixture.editor,
            inlineThisOnly = true,
            keepTheDeclaration = false,
        )

        Assert.assertEquals("chronicle.refactoring.inline.scriptedTrigger", processor.callGetRefactoringId())
        val usages = processor.callFindUsages()
        Assert.assertEquals(1, usages.size)

        WriteCommandAction.runWriteCommandAction(project) {
            processor.callPerformRefactoring(usages)
        }

        myFixture.checkResult(
            """
            my_trigger = {
                optimize_memory
                always = yes
            }
            caller_trigger = {
                NOT = {
                    always = yes
                }
                my_trigger = yes
            }
            """.trimIndent()
        )
    }

    @Test
    fun testInlineAll_keepDeclaration_withParameterizedAndYesCall() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_triggers/trigger_inline_keep_decl.test.txt")
        val declFile = myFixture.configureByText(
            "trigger_inline_keep_decl.test.txt",
            """
            param_trigger = {
                always = ${'$'}VAL${'$'}
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_triggers/trigger_inline_keep_use.test.txt")
        val useFile = myFixture.configureByText(
            "trigger_inline_keep_use.test.txt",
            """
            caller_trigger = {
                <caret>param_trigger = { VAL = yes }
                param_trigger = yes
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val declaration = declFile.properties().single()
        val reference = myFixture.findReferenceAtCaret()
        val processor = ParadoxScriptedTriggerInlineProcessor(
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
            caller_trigger = {
                always = yes
                always = ${'$'}VAL${'$'}
            }
            """.trimIndent(),
            useFile.text
        )
    }

    @Test
    fun testInlineAll_deleteDeclaration() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_triggers/trigger_inline_del.test.txt")
        val file = myFixture.configureByText(
            "trigger_inline_del.test.txt",
            """
            temp_trigger = {
                always = yes
            }
            caller_trigger = {
                temp_trigger = yes
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val declaration = file.properties().first { it.name == "temp_trigger" }
        val processor = ParadoxScriptedTriggerInlineProcessor(
            project = project,
            scope = GlobalSearchScope.projectScope(project),
            element = declaration,
            reference = null,
            editor = null,
            inlineThisOnly = false,
            keepTheDeclaration = false,
        )

        val usages = processor.callFindUsages()
        Assert.assertEquals(1, usages.size)

        WriteCommandAction.runWriteCommandAction(project) {
            processor.callPerformRefactoring(usages)
        }

        Assert.assertFalse(declaration.isValid)
        Assert.assertEquals(
            """
            caller_trigger = {
                always = yes
            }
            """.trimIndent(),
            file.text.trim()
        )
    }

    // endregion
}
