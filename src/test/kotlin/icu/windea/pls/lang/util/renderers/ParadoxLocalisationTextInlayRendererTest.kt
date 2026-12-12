@file:Suppress("UnstableApiUsage")

package icu.windea.pls.lang.util.renderers

import com.intellij.codeInsight.hints.InlayHintsSink
import com.intellij.codeInsight.hints.presentation.PresentationFactory
import com.intellij.openapi.editor.impl.EditorImpl
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.base.settings.ChroniclePresentationSettings
import icu.windea.pls.lang.codeInsight.hints.ParadoxHintsContext
import icu.windea.pls.lang.codeInsight.hints.ParadoxHintsSettings
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.lang.reflect.Proxy

/**
 * @see ParadoxLocalisationTextInlayRenderer
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationTextInlayRendererTest : BasePlatformTestCase(), ChronicleTestScope {
    private var oldLengthLimit = 36

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/renderers")
        initConfigGroups(project, ParadoxGameType.Stellaris)
        oldLengthLimit = ChroniclePresentationSettings.getInstance().state.inlayLocalisationTextLengthLimit
        ChroniclePresentationSettings.getInstance().state.inlayLocalisationTextLengthLimit = 36
    }

    @After
    fun doTearDown() {
        ChroniclePresentationSettings.getInstance().state.inlayLocalisationTextLengthLimit = oldLengthLimit
        clearIntegrationTest()
    }

    private fun createHintsContext(): ParadoxHintsContext {
        val sink = Proxy.newProxyInstance(
            InlayHintsSink::class.java.classLoader,
            arrayOf(InlayHintsSink::class.java),
        ) { _, _, _ -> null } as InlayHintsSink
        val editor = myFixture.editor
        val factory = PresentationFactory(editor as EditorImpl)
        return ParadoxHintsContext(myFixture.file, editor, ParadoxHintsSettings(), sink, factory)
    }

    @Test
    fun render_plainTextAndEscapedLineBreakTruncation() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_inlay_l_english.yml")
        val file = myFixture.configureByText(
            "00_inlay_l_english.yml",
            """
            l_english:
             short_key: "  Hello world"
             multiline_key: "First line\nSecond line"
            """.trimIndent()
        )
        val shortProp = file.findElementAt(file.text.indexOf("short_key"))!!.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!
        val multiProp = file.findElementAt(file.text.indexOf("multiline_key"))!!.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!

        val renderer = ParadoxLocalisationTextInlayRenderer(createHintsContext())
        val shortPresentation = renderer.render(shortProp)
        val multiPresentation = renderer.render(multiProp)

        assertNotNull(shortPresentation)
        assertTrue(shortPresentation.toString().contains("Hello world"))
        assertFalse(shortPresentation.toString().contains("  Hello"))

        assertNotNull(multiPresentation)
        val multiText = multiPresentation.toString()
        assertTrue(multiText.contains("First line"))
        assertTrue(multiText.contains("..."))
        assertFalse(multiText.contains("Second line"))
    }

    @Test
    fun render_lengthLimitTruncationAndParameterExpansion() {
        ChroniclePresentationSettings.getInstance().state.inlayLocalisationTextLengthLimit = 10
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_vars.txt")
        myFixture.configureByText("00_vars.txt", "@num = 99")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_inlay_l_english.yml")
        val file = myFixture.configureByText(
            "00_inlay_l_english.yml",
            $$"""
            l_english:
             long_key: "1234567890abcdef"
             param_key: "Val: $@num$"
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val longProp = file.findElementAt(file.text.indexOf("long_key"))!!.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!
        val paramProp = file.findElementAt(file.text.indexOf("param_key"))!!.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!

        val renderer = ParadoxLocalisationTextInlayRenderer(createHintsContext())
        val longText = renderer.render(longProp).toString()
        assertTrue(longText.contains("1234567890"))
        assertTrue(longText.contains("..."))
        assertFalse(longText.contains("abcdef"))

        val paramText = renderer.render(paramProp).toString()
        assertTrue(paramText.contains("Val: "))
        assertTrue(paramText.contains("99"))
    }
}
