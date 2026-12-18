package icu.windea.pls.lang.refactoring.actions

import com.intellij.codeInsight.template.impl.TemplateManagerImpl
import com.intellij.ide.DataManager
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see IntroduceLocalScriptedVariableHandler
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class IntroduceLocalScriptedVariableHandlerTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val handler = IntroduceLocalScriptedVariableHandler()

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
    fun testIsAvailable_numericLiteralInsideDefinition() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/local_var_avail_numeric.test.txt")
        myFixture.configureByText(
            "local_var_avail_numeric.test.txt",
            """
            my_effect = {
                count = 4<caret>2
            }
            """.trimIndent()
        )
        Assert.assertTrue(isAvailableAtCaret())
    }

    @Test
    fun testIsAvailable_booleanLiteralInsideDefinition() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/local_var_avail_boolean.test.txt")
        myFixture.configureByText(
            "local_var_avail_boolean.test.txt",
            """
            my_effect = {
                flag = y<caret>es
            }
            """.trimIndent()
        )
        Assert.assertTrue(isAvailableAtCaret())
    }

    @Test
    fun testIsAvailable_stringLiteralInsideDefinition() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/local_var_avail_string.test.txt")
        myFixture.configureByText(
            "local_var_avail_string.test.txt",
            """
            my_effect = {
                name = "te<caret>xt"
            }
            """.trimIndent()
        )
        Assert.assertTrue(isAvailableAtCaret())
    }

    @Test
    fun testIsAvailable_numericLiteralInsideInjection() {
        markFileInfo(ParadoxGameType.Vic3, "common/scripted_effects/local_var_inject.test.txt")
        myFixture.configureByText(
            "local_var_inject.test.txt",
            """
            INJECT:my_effect = {
                count = 1.<caret>5
            }
            """.trimIndent()
        )
        Assert.assertTrue(isAvailableAtCaret())
    }

    @Test
    fun testIsAvailable_falseOnPropertyKeyBlockOrTopLevelScriptedVariable() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/local_var_unavail.test.txt")

        myFixture.configureByText("local_var_unavail.test.txt", "my_effect = { <caret>count = 42 }")
        Assert.assertFalse(isAvailableAtCaret())

        myFixture.configureByText("local_var_unavail.test.txt", "my_effect = <caret>{ count = 42 }")
        Assert.assertFalse(isAvailableAtCaret())

        myFixture.configureByText("local_var_unavail.test.txt", "@existing = 4<caret>2")
        Assert.assertFalse(isAvailableAtCaret())
    }

    // endregion

    // region invokeAction

    @Test
    fun testInvokeAction_introducesVariableBeforeDefinitionAndReplacesValue() {
        TemplateManagerImpl.setTemplateTesting(testRootDisposable)
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/local_var_invoke.test.txt")
        myFixture.configureByText(
            "local_var_invoke.test.txt",
            """
            my_effect = {
                cost = 10<caret>0
            }
            """.trimIndent()
        )

        val dataContext = DataManager.getInstance().getDataContext(myFixture.editor.component)
        val result = handler.invokeAction(project, myFixture.editor, myFixture.file, dataContext)
        Assert.assertTrue(result)

        val templateState = TemplateManagerImpl.getTemplateState(myFixture.editor)
        Assert.assertNotNull(templateState)
        templateState?.gotoEnd(false)

        myFixture.checkResult(
            """
            @var = 100
            my_effect = {
                cost = @var
            }
            """.trimIndent()
        )
    }

    @Test
    fun testInvokeAction_insertsAfterPrecedingSiblingWithBlankOrCommentPreserved() {
        TemplateManagerImpl.setTemplateTesting(testRootDisposable)
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/local_var_sibling.test.txt")
        myFixture.configureByText(
            "local_var_sibling.test.txt",
            """
            @first = 1
            # comment
            my_effect = {
                ratio = 0.<caret>75
            }
            """.trimIndent()
        )

        val dataContext = DataManager.getInstance().getDataContext(myFixture.editor.component)
        Assert.assertTrue(handler.invokeAction(project, myFixture.editor, myFixture.file, dataContext))

        val templateState = TemplateManagerImpl.getTemplateState(myFixture.editor)
        Assert.assertNotNull(templateState)
        myFixture.type("custom_ratio")
        templateState?.gotoEnd(false)

        Assert.assertEquals(
            """
            @first = 1
            @custom_ratio = 0.75
            # comment
            my_effect = {
                ratio = @custom_ratio
            }
            """.trimIndent(),
            myFixture.file.text
        )
    }

    // endregion
}
