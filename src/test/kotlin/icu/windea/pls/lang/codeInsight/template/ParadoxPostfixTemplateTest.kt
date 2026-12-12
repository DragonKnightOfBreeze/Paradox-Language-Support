package icu.windea.pls.lang.codeInsight.template

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.codeInsight.template.postfix.ParadoxPostfixTemplateProvider
import icu.windea.pls.lang.codeInsight.template.postfix.ParadoxVariableOperationExpressionPostfixTemplate
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxPostfixTemplateProvider
 * @see ParadoxVariableOperationExpressionPostfixTemplate
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxPostfixTemplateTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val provider = ParadoxPostfixTemplateProvider()

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/codeInsight_extra")
        markConfigDirectory("features/codeInsight_extra/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun providerMetadata_andBuiltInVariableOperationTemplates_areLoaded() {
        assertEquals("paradox.script", provider.id)
        assertTrue(provider.isTerminalSymbol('.'))
        assertFalse(provider.isTerminalSymbol(':'))
        val keys = provider.templates.map { it.key }.toSet()
        assertTrue(".setv" in keys)
        assertTrue(".chav" in keys)
    }

    @Test
    fun isApplicable_and_expand_transformsVariableIdentifierIntoSetVariable() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_effects/eff.txt")
        myFixture.configureByText(
            "eff.txt",
            """
            eff_a = {
                my_var<caret>
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val setv = provider.templates.first { it.key == ".setv" } as ParadoxVariableOperationExpressionPostfixTemplate
        val context = myFixture.file.findElementAt(myFixture.caretOffset - 1)!!
        assertTrue(setv.isApplicable(context, myFixture.editor.document, myFixture.caretOffset))

        WriteCommandAction.runWriteCommandAction(project) {
            setv.expand(context, myFixture.editor)
        }
        myFixture.checkResult(
            """
            eff_a = {
                set_variable = { which = my_var value = v }
            }
            """.trimIndent(),
        )
    }

    @Test
    fun isApplicable_inNonMatchingDefinitionOrNonVariableValue_returnsFalse() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_defs/defs.txt")
        myFixture.configureByText(
            "defs.txt",
            """
            my_def = {
                some_token<caret>
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val setv = provider.templates.first { it.key == ".setv" } as ParadoxVariableOperationExpressionPostfixTemplate
        val context = myFixture.file.findElementAt(myFixture.caretOffset - 1)!!
        assertFalse(setv.isApplicable(context, myFixture.editor.document, myFixture.caretOffset))
    }
}
