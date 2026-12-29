package icu.windea.pls.lang.codeInsight.hints.script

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
 * @see ParadoxDynamicValueInfoHintsProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDynamicValueInfoHintsProviderTest : DeclarativeInlayHintsProviderTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inlayHints")
        markConfigDirectory("features/inlayHints/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun preview() {
        markFileInfo(ParadoxGameType.Stellaris, "common/waypoints/00_waypoints.txt")
        val text = loadText("/inlayProviders/paradox.script.dynamicValueInfo/preview.txt")
        doTest(text)
    }

    @Test
    fun dynamicValueAndPlainValue_withIsolatedConfigs() {
        markRootDirectory("features/codeInsight_hints")
        markConfigDirectory("features/codeInsight_hints/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)

        markFileInfo(ParadoxGameType.Stellaris, "common/hint_items/00_items.txt")
        doTest(
            """
            item_a = {
                dyn_set = dyn_alpha/*<# : hint_dyn #>*/
                dyn_ref = dyn_alpha/*<# : hint_dyn #>*/
            }
            """.trimIndent(),
        )
    }

    @Test
    fun multiGameTypes_supported() = collectMatrixFailures {
        markRootDirectory("features/codeInsight_hints")
        markConfigDirectory("features/codeInsight_hints/.config")
        for (gameType in listOf(ParadoxGameType.Stellaris, ParadoxGameType.Vic3)) {
            runCase(gameType.id) {
                initInjectedConfigGroups(project, gameType)
                markFileInfo(gameType, "common/hint_items/00_items.txt")
                doTest("item_a = {\n dyn_ref = dyn_alpha/*<# : hint_dyn #>*/\n}")
            }
        }
    }

    private fun doTest(text: String) {
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        doTestProvider("test.txt", text, ParadoxDynamicValueInfoHintsProvider(), verifyHintsPresence = true, testMode = ProviderTestMode.SIMPLE)
    }
}
