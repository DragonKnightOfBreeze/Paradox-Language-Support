package icu.windea.pls.lang.refactoring.inline

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.refactoring.BaseRefactoringProcessor
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.usageView.UsageInfo
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxLocalisationInlineProcessor
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationInlineProcessorTest : BasePlatformTestCase(), ChronicleTestScope {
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
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/loc_inline_single_l_english.test.yml")
        val file = myFixture.configureByText(
            "loc_inline_single_l_english.test.yml",
            """
            l_english:
             sub_key: "World"
             k1: "Hello ${'$'}<caret>sub_key${'$'}"
             k2: "Hi ${'$'}sub_key${'$'}"
            """.trimIndent()
        ) as ParadoxLocalisationFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val declaration = file.properties.first { it.name == "sub_key" }
        val reference = myFixture.findReferenceAtCaret()
        val processor = ParadoxLocalisationInlineProcessor(
            project = project,
            scope = GlobalSearchScope.projectScope(project),
            element = declaration,
            reference = reference,
            editor = myFixture.editor,
            inlineThisOnly = true,
            keepTheDeclaration = false,
        )

        Assert.assertEquals("chronicle.refactoring.inline.localisation", processor.callGetRefactoringId())
        val usages = processor.callFindUsages()
        Assert.assertEquals(1, usages.size)

        WriteCommandAction.runWriteCommandAction(project) {
            processor.callPerformRefactoring(usages)
        }

        myFixture.checkResult(
            """
            l_english:
             sub_key: "World"
             k1: "Hello World"
             k2: "Hi ${'$'}sub_key${'$'}"
            """.trimIndent()
        )
    }

    @Test
    fun testInlineAll_keepDeclaration() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/loc_inline_keep_l_english.test.yml")
        val file = myFixture.configureByText(
            "loc_inline_keep_l_english.test.yml",
            """
            l_english:
             sub_key: "Friend"
             k1: "Hello ${'$'}<caret>sub_key${'$'}"
             k2: "Bye ${'$'}sub_key${'$'}"
            """.trimIndent()
        ) as ParadoxLocalisationFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val declaration = file.properties.first { it.name == "sub_key" }
        val reference = myFixture.findReferenceAtCaret()
        val processor = ParadoxLocalisationInlineProcessor(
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
        myFixture.checkResult(
            """
            l_english:
             sub_key: "Friend"
             k1: "Hello Friend"
             k2: "Bye Friend"
            """.trimIndent()
        )
    }

    @Test
    fun testInlineAll_deleteDeclaration() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/loc_inline_del_l_english.test.yml")
        val file = myFixture.configureByText(
            "loc_inline_del_l_english.test.yml",
            """
            l_english:
             sub_key: "Galaxy"
             k1: "Welcome to ${'$'}sub_key${'$'}"
            """.trimIndent()
        ) as ParadoxLocalisationFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val declaration = file.properties.first { it.name == "sub_key" }
        val processor = ParadoxLocalisationInlineProcessor(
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
            l_english:
             k1: "Welcome to Galaxy"
            """.trimIndent(),
            file.text.lines().filter { it.isNotBlank() }.joinToString("\n")
        )
    }

    // endregion
}
