package icu.windea.pls.lang.refactoring.inline

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.refactoring.BaseRefactoringProcessor
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.usageView.UsageInfo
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
 * @see ParadoxInlineScriptInlineProcessor
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxInlineScriptInlineProcessorTest : BasePlatformTestCase(), ChronicleTestScope {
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
    fun testInlineThisOnly_keepsInlineScriptFileAndSecondUsage() {
        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/test_inline_single.txt")
        val inlineFile = myFixture.configureByText(
            "test_inline_single.txt",
            "pass = yes"
        ) as ParadoxScriptFile
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/inline_single_use.test.txt")
        val useFile = myFixture.configureByText(
            "inline_single_use.test.txt",
            """
            test_effect = {
                inline_script = <caret>test_inline_single
                inline_script = test_inline_single
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val reference = myFixture.findReferenceAtCaret()
        val processor = ParadoxInlineScriptInlineProcessor(
            project = project,
            scope = GlobalSearchScope.projectScope(project),
            element = inlineFile,
            reference = reference,
            editor = myFixture.editor,
            inlineThisOnly = true,
            keepTheDeclaration = false,
        )

        Assert.assertEquals("chronicle.refactoring.inline.inlineScript", processor.callGetRefactoringId())
        val usages = processor.callFindUsages()
        Assert.assertEquals(1, usages.size)

        WriteCommandAction.runWriteCommandAction(project) {
            processor.callPerformRefactoring(usages)
        }

        Assert.assertTrue(inlineFile.isValid)
        Assert.assertEquals(
            """
            test_effect = {
                pass = yes
                inline_script = test_inline_single
            }
            """.trimIndent(),
            useFile.text
        )
    }

    @Test
    fun testInlineAll_keepDeclaration_withParameterizedBlockUsage() {
        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/test_inline_keep.txt")
        val inlineFile = myFixture.configureByText(
            "test_inline_keep.txt",
            "set_fleet_flag = ${'$'}FLAG${'$'}"
        ) as ParadoxScriptFile
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/inline_keep_use.test.txt")
        val useFile = myFixture.configureByText(
            "inline_keep_use.test.txt",
            """
            test_effect = {
                inline_script = {
                    script = <caret>test_inline_keep
                    FLAG = flag_1
                }
                inline_script = {
                    script = test_inline_keep
                    FLAG = flag_2
                }
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val reference = myFixture.findReferenceAtCaret()
        val processor = ParadoxInlineScriptInlineProcessor(
            project = project,
            scope = GlobalSearchScope.projectScope(project),
            element = inlineFile,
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

        Assert.assertTrue(inlineFile.isValid)
        Assert.assertEquals(
            """
            test_effect = {
                set_fleet_flag = flag_1
                set_fleet_flag = flag_2
            }
            """.trimIndent(),
            useFile.text
        )
    }

    @Test
    fun testInlineAll_deleteDeclaration() {
        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/test_inline_del.txt")
        val inlineFile = myFixture.configureByText(
            "test_inline_del.txt",
            "pass = yes"
        ) as ParadoxScriptFile
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/inline_del_use.test.txt")
        val useFile = myFixture.configureByText(
            "inline_del_use.test.txt",
            """
            test_effect = {
                inline_script = test_inline_del
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val processor = ParadoxInlineScriptInlineProcessor(
            project = project,
            scope = GlobalSearchScope.projectScope(project),
            element = inlineFile,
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

        Assert.assertFalse(inlineFile.isValid)
        Assert.assertEquals(
            """
            test_effect = {
                pass = yes
            }
            """.trimIndent(),
            useFile.text
        )
    }

    // endregion
}
