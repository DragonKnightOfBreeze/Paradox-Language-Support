package icu.windea.pls.lang.codeInsight.parameterInfo

import com.intellij.lang.parameterInfo.CreateParameterInfoContext
import com.intellij.lang.parameterInfo.ParameterInfoHandler
import com.intellij.lang.parameterInfo.ParameterInfoUIContext
import com.intellij.lang.parameterInfo.UpdateParameterInfoContext
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.UserDataHolderBase
import com.intellij.openapi.util.UserDataHolderEx
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.ParadoxParameterContextInfo
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.awt.Color

/**
 * @see ParadoxParameterInfoHandler
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxParameterInfoHandlerTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val handler = ParadoxParameterInfoHandler()

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/codeInsight_extra")
        markConfigDirectory("features/codeInsight_extra/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Parameter Info Resolution & Formatting

    @Test
    fun parameterInfo_forScriptedEffect_findsItemsAndFormatsRequiredOptionalAndType() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/effects.txt")
        myFixture.configureByText(
            "effects.txt",
            """
            test_param_effect = {
                set_flag = ${"$"}REQ_FLAG$
                [[OPT_FLAG]
                    set_flag = ${"$"}OPT_FLAG$
                ]
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/caller.txt")
        myFixture.configureByText(
            "caller.txt",
            """
            caller_effect = {
                test_param_effect = {
                    <caret>REQ_FLAG = flag_a
                }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val createContext = StubCreateParameterInfoContext(project, myFixture.file, myFixture.editor, myFixture.caretOffset)
        val owner = handler.findElementForParameterInfo(createContext)

        assertNotNull(owner)
        val items = createContext.itemsToShow
        assertNotNull(items)
        assertEquals(1, items!!.size)

        val info = items.single() as ParadoxParameterContextInfo
        val uiContext = StubParameterInfoUIContext(owner!!)
        handler.updateUI(info, uiContext)
        val text = uiContext.lastText!!
        assertTrue("Expected REQ_FLAG in '$text'", text.contains("REQ_FLAG"))
        assertTrue("Expected optional OPT_FLAG? in '$text'", text.contains("OPT_FLAG?"))

        val updateContext = StubUpdateParameterInfoContext(project, myFixture.file, myFixture.editor, myFixture.caretOffset, owner)
        assertSame(owner, handler.findElementForUpdatingParameterInfo(updateContext))
    }

    @Test
    fun parameterInfo_forInlineScript_findsParameters() {
        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/param_script.txt")
        myFixture.configureByText(
            "param_script.txt",
            """
            set_flag = ${"$"}SCRIPT_FLAG$
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/caller.txt")
        myFixture.configureByText(
            "caller.txt",
            """
            caller_effect = {
                inline_script = {
                    script = param_script
                    <caret>SCRIPT_FLAG = flag_b
                }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val createContext = StubCreateParameterInfoContext(project, myFixture.file, myFixture.editor, myFixture.caretOffset)
        val owner = handler.findElementForParameterInfo(createContext)

        assertNotNull(owner)
        val info = createContext.itemsToShow!!.single() as ParadoxParameterContextInfo
        val uiContext = StubParameterInfoUIContext(owner!!)
        handler.updateUI(info, uiContext)
        assertTrue(uiContext.lastText!!.contains("SCRIPT_FLAG"))
    }

    @Test
    fun parameterInfo_outsideParameterContext_returnsNull() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_defs/defs.txt")
        myFixture.configureByText("defs.txt", "my_def = {\n    <caret>is_special = yes\n}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val createContext = StubCreateParameterInfoContext(project, myFixture.file, myFixture.editor, myFixture.caretOffset)
        assertNull(handler.findElementForParameterInfo(createContext))
    }

    @Test
    fun parameterInfo_forScriptValueReference_respectsQuotedPipeBoundaryAndUpdates() {
        markFileInfo(ParadoxGameType.Stellaris, "common/script_values/script_values.txt")
        myFixture.configureByText(
            "script_values.txt",
            """
            my_sv = {
                base = ${"$"}SV1$
                add = ${"$"}SV2|0$
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/caller.txt")
        myFixture.configureByText(
            "caller.txt",
            """
            caller_effect = {
                val_field = "value:my_sv|SV1|${"$"}X$|SV2|20|"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val fileText = myFixture.file.text
        val pipeOffset = fileText.indexOf('|')

        // Left of opening pipe inside quoted expression must not trigger parameter info
        val beforePipeCreateContext = StubCreateParameterInfoContext(project, myFixture.file, myFixture.editor, pipeOffset)
        assertNull(handler.findElementForParameterInfo(beforePipeCreateContext))

        // Immediately after opening pipe (`pipeOffset + 1`) triggers parameter info
        val afterPipeCreateContext = StubCreateParameterInfoContext(project, myFixture.file, myFixture.editor, pipeOffset + 1)
        val owner = handler.findElementForParameterInfo(afterPipeCreateContext)
        assertNotNull(owner)
        val info = afterPipeCreateContext.itemsToShow!!.single() as ParadoxParameterContextInfo
        val uiContext = StubParameterInfoUIContext(owner!!)
        handler.updateUI(info, uiContext)
        val text = uiContext.lastText!!
        assertTrue("Expected SV1 in '$text'", text.contains("SV1"))
        assertTrue("Expected optional SV2? in '$text'", text.contains("SV2?"))

        // Moving caret into argument after prior parameter interpolation keeps the same owner
        val sv2Offset = fileText.indexOf("SV2")
        val afterInterpUpdateContext = StubUpdateParameterInfoContext(project, myFixture.file, myFixture.editor, sv2Offset, owner)
        assertSame(owner, handler.findElementForUpdatingParameterInfo(afterInterpUpdateContext))

        // Moving caret back to pipeOffset closes the parameter info hint
        val beforePipeUpdateContext = StubUpdateParameterInfoContext(project, myFixture.file, myFixture.editor, pipeOffset, owner)
        assertNull(handler.findElementForUpdatingParameterInfo(beforePipeUpdateContext))
    }

    // endregion

    // region Test Stubs

    private class StubCreateParameterInfoContext(
        private val projectValue: Project,
        private val fileValue: PsiFile,
        private val editorValue: Editor,
        private val offsetValue: Int,
    ) : CreateParameterInfoContext {
        private var items: Array<Any>? = null
        private var highlighted: PsiElement? = null

        override fun getProject() = projectValue
        override fun getFile() = fileValue
        override fun getOffset() = offsetValue
        override fun getEditor() = editorValue
        override fun getItemsToShow(): Array<Any>? = items
        override fun setItemsToShow(items: Array<Any>?) {
            this.items = items
        }

        override fun showHint(element: PsiElement, offset: Int, handler: ParameterInfoHandler<*, *>) {}
        override fun getParameterListStart() = offsetValue
        override fun getHighlightedElement(): PsiElement? = highlighted
        override fun setHighlightedElement(elements: PsiElement?) {
            highlighted = elements
        }
    }

    private class StubUpdateParameterInfoContext(
        private val projectValue: Project,
        private val fileValue: PsiFile,
        private val editorValue: Editor,
        private val offsetValue: Int,
        private var owner: PsiElement?,
    ) : UpdateParameterInfoContext {
        private val customContext = UserDataHolderBase()
        private var highlightedParam: Any? = null

        override fun getProject() = projectValue
        override fun getFile() = fileValue
        override fun getOffset() = offsetValue
        override fun getEditor() = editorValue
        override fun removeHint() {}
        override fun setParameterOwner(o: PsiElement?) {
            owner = o
        }

        override fun getParameterOwner() = owner
        override fun setHighlightedParameter(parameter: Any?) {
            highlightedParam = parameter
        }

        override fun getHighlightedParameter() = highlightedParam
        override fun setCurrentParameter(index: Int) {}
        override fun isUIComponentEnabled(index: Int) = true
        override fun setUIComponentEnabled(index: Int, enabled: Boolean) {}
        override fun getParameterListStart() = offsetValue
        override fun getObjectsToView(): Array<Any> = emptyArray()
        override fun isPreservedOnHintHidden() = false
        override fun setPreservedOnHintHidden(value: Boolean) {}
        override fun isInnermostContext() = true
        override fun isSingleParameterInfo() = false
        override fun getCustomContext(): UserDataHolderEx = customContext
    }

    private class StubParameterInfoUIContext(
        private val owner: PsiElement,
    ) : ParameterInfoUIContext {
        var lastText: String? = null
        private var enabled = true

        override fun setupUIComponentPresentation(
            text: String,
            highlightStartOffset: Int,
            highlightEndOffset: Int,
            isDisabled: Boolean,
            strikeout: Boolean,
            isDisabledBeforeHighlight: Boolean,
            background: Color?,
        ): String {
            lastText = text
            return text
        }

        override fun setupRawUIComponentPresentation(htmlText: String) {
            lastText = htmlText
        }

        override fun isUIComponentEnabled() = enabled
        override fun setUIComponentEnabled(enabled: Boolean) {
            this.enabled = enabled
        }

        override fun getCurrentParameterIndex() = 0
        override fun getParameterOwner() = owner
        override fun isSingleOverload() = true
        override fun isSingleParameterInfo() = false
        override fun getDefaultParameterColor(): Color = Color.WHITE
    }

    // endregion
}
