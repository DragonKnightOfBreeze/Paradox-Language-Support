package icu.windea.pls.lang.injection

import com.intellij.openapi.util.TextRange
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptNormalParameterArgument
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptString
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxLanguageInjectionService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLanguageInjectionServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/injection")
        markConfigDirectory("features/injection/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun configureInlineScriptCall(argumentValueText: String): ParadoxScriptString {
        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/set_flag.txt")
        myFixture.configureByText("set_flag.txt", "set_flag = \$FLAG$")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/test.txt")
        val hostFile = myFixture.configureByText(
            "test.txt",
            """
            test_effect = {
                inline_script = {
                    script = set_flag
                    FLAG = $argumentValueText
                }
            }
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        return PsiTreeUtil.findChildrenOfType(hostFile, ParadoxScriptProperty::class.java)
            .first { it.name == "FLAG" }
            .propertyValue as ParadoxScriptString
    }

    private fun configureLocalisationLogText(text: String): ParadoxScriptString {
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        val hostFile = myFixture.configureByText(
            "test.txt",
            """
            test = {
                log = $text
            }
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        return PsiTreeUtil.findChildrenOfType(hostFile, ParadoxScriptProperty::class.java)
            .first { it.name == "log" }
            .propertyValue as ParadoxScriptString
    }

    // region Parameter Value Injection

    @Test
    fun resolveAllParameterValueInjectionInfo_quotedArgumentValue_unquotesRangeInsideHost() {
        val host = configureInlineScriptCall("\"some_flag\"")

        val infos = ParadoxLanguageInjectionService.resolveAllParameterValueInjectionInfo(host)
        assertEquals(1, infos.size)
        val info = infos.single()
        assertTrue(info.parameterValueQuoted)
        assertEquals(TextRange.create(1, 10), info.rangeInsideHost)
        assertEquals("some_flag", info.rangeInsideHost.substring(host.text))
        assertEquals("FLAG", info.parameterElement?.name)
    }

    @Test
    fun resolveAllParameterValueInjectionInfo_unquotedArgumentValue_keepsRangeInsideHost() {
        val host = configureInlineScriptCall("some_flag")

        val infos = ParadoxLanguageInjectionService.resolveAllParameterValueInjectionInfo(host)
        assertEquals(1, infos.size)
        val info = infos.single()
        assertFalse(info.parameterValueQuoted)
        assertEquals(TextRange.create(0, 9), info.rangeInsideHost)
        assertEquals("some_flag", info.rangeInsideHost.substring(host.text))
        assertEquals("FLAG", info.parameterElement?.name)
    }

    @Test
    fun resolveAllParameterValueInjectionInfo_blankArgumentValue_isFilteredOut() {
        val host = configureInlineScriptCall("\"   \"")

        val infos = ParadoxLanguageInjectionService.resolveAllParameterValueInjectionInfo(host)
        assertTrue(infos.isEmpty())
    }

    @Test
    fun resolveAllParameterValueInjectionInfo_operatorArgumentValue_isFilteredOut() {
        val host = configureInlineScriptCall("\"=\"")

        val infos = ParadoxLanguageInjectionService.resolveAllParameterValueInjectionInfo(host)
        assertTrue(infos.isEmpty())
    }

    @Test
    fun resolveAllParameterValueInjectionInfo_parameterDefaultValue_resolvesInjectionInfo() {
        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/set_flag.txt")
        val hostFile = myFixture.configureByText("set_flag.txt", "set_flag = \$FLAG|some_flag$")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val host = PsiTreeUtil.findChildOfType(hostFile, ParadoxScriptNormalParameterArgument::class.java)!!
        val infos = ParadoxLanguageInjectionService.resolveAllParameterValueInjectionInfo(host)
        assertEquals(1, infos.size)
        val info = infos.single()
        assertFalse(info.parameterValueQuoted)
        assertEquals(TextRange.create(0, 9), info.rangeInsideHost)
        assertEquals("some_flag", info.rangeInsideHost.substring(host.text))
        assertEquals("FLAG", info.parameterElement?.name)
    }

    @Test
    fun resolveAllParameterValueInjectionInfo_disabledInSettings_returnsEmpty() {
        val host = configureInlineScriptCall("\"some_flag\"")
        val inference = ChronicleSettings.getInstance().state.inference
        val prev = inference.injectionForParameterValue
        try {
            inference.injectionForParameterValue = false
            val infos = ParadoxLanguageInjectionService.resolveAllParameterValueInjectionInfo(host)
            assertTrue(infos.isEmpty())
        } finally {
            inference.injectionForParameterValue = prev
        }
    }

    // endregion

    // region Localisation Text Injection

    @Test
    fun resolveAllLocalisationTextInjectionInfo_richQuotedText_excludesSurroundingQuotes() {
        val host = configureLocalisationLogText("\"Log: [Root.GetName]\"")

        val infos = ParadoxLanguageInjectionService.resolveAllLocalisationTextInjectionInfo(host)
        assertEquals(1, infos.size)
        val info = infos.single()
        assertEquals(TextRange.create(1, host.text.length - 1), info.rangeInsideHost)
        assertEquals("Log: [Root.GetName]", info.rangeInsideHost.substring(host.text))
        assertEquals("INJECTED", info.localisationName)
    }

    @Test
    fun resolveAllLocalisationTextInjectionInfo_plainQuotedText_returnsEmpty() {
        val host = configureLocalisationLogText("\"log: Root.GetName\"")

        val infos = ParadoxLanguageInjectionService.resolveAllLocalisationTextInjectionInfo(host)
        assertTrue(infos.isEmpty())
    }

    @Test
    fun resolveAllLocalisationTextInjectionInfo_disabledInSettings_returnsEmpty() {
        val host = configureLocalisationLogText("\"Log: [Root.GetName]\"")
        val inference = ChronicleSettings.getInstance().state.inference
        val prev = inference.injectionForLocalisationText
        try {
            inference.injectionForLocalisationText = false
            val infos = ParadoxLanguageInjectionService.resolveAllLocalisationTextInjectionInfo(host)
            assertTrue(infos.isEmpty())
        } finally {
            inference.injectionForLocalisationText = prev
        }
    }

    // endregion
}
