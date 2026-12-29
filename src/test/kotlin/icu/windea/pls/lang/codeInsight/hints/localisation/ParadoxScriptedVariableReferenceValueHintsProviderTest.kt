package icu.windea.pls.lang.codeInsight.hints.localisation

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.utils.inlays.declarative.DeclarativeInlayHintsProviderTestCase
import icu.windea.pls.core.loadText
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.collectMatrixFailures
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxScriptedVariableReferenceValueHintsProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScriptedVariableReferenceValueHintsProviderTest : DeclarativeInlayHintsProviderTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun preview() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_travel_vars.txt")
        myFixture.configureByText("00_travel_vars.txt", "@horizon_distance = 12")

        markFileInfo(ParadoxGameType.Stellaris, "localisation/travel_notes_l_default.yml")
        val text = loadText("/inlayProviders/paradox.localisation.scriptedVariableReferenceValue/preview.yml")
        doTest(text)
    }

    @Test
    fun global() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/global.txt")
        myFixture.configureByText("global.txt", "@var = 1")

        markFileInfo(ParadoxGameType.Stellaris, "common/test.yml")
        val text = """
l_default:
 key:0 "value: $@var/*<# => 1 #>*/$"
        """.trimIndent()
        doTest(text)
    }

    @Test
    fun unresolved() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test.yml")
        val text = """
// NO_HINTS
l_default:
 key:0 "value: $@var$"
        """.trimIndent()
        doTest(text)
    }

    @Test
    fun nonNumericScriptedVariable_showsFormattedValue() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/global.txt")
        myFixture.configureByText("global.txt", "@label = \"quoted_label\"")

        markFileInfo(ParadoxGameType.Stellaris, "localisation/test.yml")
        val text = """
l_default:
 key:0 "value: $@label/*<# => quoted_label #>*/$"
        """.trimIndent()
        doTest(text)
    }

    @Test
    fun multiGameTypes_resolvesInAllSupportedGames() = collectMatrixFailures {
        val games = listOf(ParadoxGameType.Stellaris, ParadoxGameType.Vic3, ParadoxGameType.Ck3, ParadoxGameType.Hoi4, ParadoxGameType.Eu5)
        for (gameType in games) {
            runCase(gameType.id) {
                markFileInfo(gameType, "common/scripted_variables/global.txt")
                myFixture.configureByText("global.txt", "@var = 42")

                markFileInfo(gameType, "localisation/test.yml")
                val text = """
l_default:
 key:0 "value: $@var/*<# => 42 #>*/$"
                """.trimIndent()
                doTest(text)
            }
        }
    }

    private fun doTest(text: String) {
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        doTestProvider("test.yml", text, ParadoxScriptedVariableReferenceValueHintsProvider(), verifyHintsPresence = true, testMode = ProviderTestMode.SIMPLE)
    }
}
