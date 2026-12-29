package icu.windea.pls.lang.codeInsight.hints.script

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.utils.inlays.declarative.DeclarativeInlayHintsProviderTestCase
import icu.windea.pls.core.loadText
import icu.windea.pls.lang.codeInsight.hints.ParadoxDeclarativeHintsSettings
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.collectMatrixFailures
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxDefinitionInfoHintsProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDefinitionInfoHintsProviderTest : DeclarativeInlayHintsProviderTestCase(), ChronicleTestScope {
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
        val text = loadText("/inlayProviders/paradox.script.definitionInfo/preview.txt")
        doTest(text)
    }

    @Test
    fun definitionNameAndSubtypeOptions_withIsolatedConfigs() {
        markRootDirectory("features/codeInsight_hints")
        markConfigDirectory("features/codeInsight_hints/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)

        val settings = ParadoxDeclarativeHintsSettings.getInstance(project)
        val prevShowName = settings.showDefinitionName
        val prevShowSubtypes = settings.showDefinitionSubtypes
        val prevTruncate = settings.truncateDefinitionSubtypes
        try {
            markFileInfo(ParadoxGameType.Stellaris, "common/hint_items/00_items.txt")
            settings.showDefinitionName = true
            settings.showDefinitionSubtypes = true
            settings.truncateDefinitionSubtypes = -1
            doTest("item_multi/*<# : hint_item, alpha, beta #>*/ = {\n is_alpha = yes\n is_beta = yes\n}")

            settings.truncateDefinitionSubtypes = 1
            doTest("item_multi/*<# : hint_item, alpha, ... #>*/ = {\n is_alpha = yes\n is_beta = yes\n}")

            settings.showDefinitionSubtypes = false
            doTest("item_multi/*<# : hint_item #>*/ = {\n is_alpha = yes\n is_beta = yes\n}")
        } finally {
            settings.showDefinitionName = prevShowName
            settings.showDefinitionSubtypes = prevShowSubtypes
            settings.truncateDefinitionSubtypes = prevTruncate
        }
    }

    @Test
    fun multiGameTypes_supported() = collectMatrixFailures {
        markRootDirectory("features/codeInsight_hints")
        markConfigDirectory("features/codeInsight_hints/.config")
        for (gameType in listOf(ParadoxGameType.Stellaris, ParadoxGameType.Vic3)) {
            runCase(gameType.id) {
                initInjectedConfigGroups(project, gameType)
                markFileInfo(gameType, "common/hint_items/00_items.txt")
                doTest("item_single/*<# : hint_item, alpha #>*/ = {\n is_alpha = yes\n}")
            }
        }
    }

    private fun doTest(text: String) {
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        doTestProvider("test.txt", text, ParadoxDefinitionInfoHintsProvider(), verifyHintsPresence = true, testMode = ProviderTestMode.SIMPLE)
    }
}
