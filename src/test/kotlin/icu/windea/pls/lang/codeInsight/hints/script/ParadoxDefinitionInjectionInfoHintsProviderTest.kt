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
 * @see ParadoxDefinitionInjectionInfoHintsProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDefinitionInjectionInfoHintsProviderTest : DeclarativeInlayHintsProviderTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inlayHints")
        markConfigDirectory("features/inlayHints/.config")
        initConfigGroups(project, ParadoxGameType.Vic3)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun preview() {
        markFileInfo(ParadoxGameType.Vic3, "common/waypoints/00_waypoints.txt")
        val text = loadText("/inlayProviders/paradox.script.definitionInjectionInfo/preview.txt")
        doTest(text)
    }

    @Test
    fun injectionSubtypeDisplayAndTruncationOptions() {
        markRootDirectory("features/codeInsight_hints")
        markConfigDirectory("features/codeInsight_hints/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Vic3)

        markFileInfo(ParadoxGameType.Vic3, "common/hint_targets/00_targets.txt")
        myFixture.configureByText("00_targets.txt", "target_multi = { is_s1 = yes is_s2 = yes }")

        val settings = ParadoxDeclarativeHintsSettings.getInstance(project)
        val prevShowSubtypes = settings.showDefinitionSubtypesForInjections
        val prevTruncate = settings.truncateDefinitionSubtypesForInjections
        try {
            markFileInfo(ParadoxGameType.Vic3, "common/hint_targets/01_inject.txt")
            settings.showDefinitionSubtypesForInjections = true
            settings.truncateDefinitionSubtypesForInjections = -1
            doTest("INJECT:target_multi/*<# : hint_target, s1, s2 #>*/ = {}")

            settings.truncateDefinitionSubtypesForInjections = 1
            doTest("INJECT:target_multi/*<# : hint_target, s1, ... #>*/ = {}")

            settings.showDefinitionSubtypesForInjections = false
            doTest("INJECT:target_multi/*<# : hint_target #>*/ = {}")
        } finally {
            settings.showDefinitionSubtypesForInjections = prevShowSubtypes
            settings.truncateDefinitionSubtypesForInjections = prevTruncate
        }
    }

    @Test
    fun multiGameTypes_supportedAndUnresolvedInjectionNoHints() = collectMatrixFailures {
        markRootDirectory("features/codeInsight_hints")
        markConfigDirectory("features/codeInsight_hints/.config")
        for (gameType in listOf(ParadoxGameType.Vic3, ParadoxGameType.Ck3, ParadoxGameType.Eu5)) {
            runCase(gameType.id) {
                initInjectedConfigGroups(project, gameType)
                markFileInfo(gameType, "common/hint_targets/00_targets.txt")
                myFixture.configureByText("00_targets.txt", "target_one = { is_s1 = yes }")

                markFileInfo(gameType, "common/hint_targets/01_inject.txt")
                doTest("INJECT:target_one/*<# : hint_target, s1 #>*/ = {}")
            }
        }
    }

    private fun doTest(text: String) {
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        doTestProvider("test.txt", text, ParadoxDefinitionInjectionInfoHintsProvider(), verifyHintsPresence = true, testMode = ProviderTestMode.SIMPLE)
    }
}
