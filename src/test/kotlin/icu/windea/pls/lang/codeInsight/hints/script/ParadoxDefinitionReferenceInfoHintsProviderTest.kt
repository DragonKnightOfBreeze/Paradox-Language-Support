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
 * @see ParadoxDefinitionReferenceInfoHintsProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDefinitionReferenceInfoHintsProviderTest : DeclarativeInlayHintsProviderTestCase(), ChronicleTestScope {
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
        markFileInfo(ParadoxGameType.Stellaris, "common/routes/00_routes.txt")
        myFixture.configureByFile("features/inlayHints/common/routes/00_routes.txt")

        markFileInfo(ParadoxGameType.Stellaris, "common/waypoints/00_waypoints.txt")
        val text = loadText("/inlayProviders/paradox.script.definitionReferenceInfo/preview.txt")
        doTest(text)
    }

    @Test
    fun referenceSubtypeDisplayAndTruncationOptions() {
        markRootDirectory("features/codeInsight_hints")
        markConfigDirectory("features/codeInsight_hints/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)

        markFileInfo(ParadoxGameType.Stellaris, "common/hint_targets/00_targets.txt")
        myFixture.configureByText("00_targets.txt", "target_multi = { is_s1 = yes is_s2 = yes }")

        val settings = ParadoxDeclarativeHintsSettings.getInstance(project)
        val prevShowSubtypes = settings.showDefinitionSubtypesForReferences
        val prevTruncate = settings.truncateDefinitionSubtypesForReferences
        try {
            markFileInfo(ParadoxGameType.Stellaris, "common/hint_items/00_items.txt")
            settings.showDefinitionSubtypesForReferences = true
            settings.truncateDefinitionSubtypesForReferences = -1
            doTest("item_a = {\n target_ref = target_multi/*<# : hint_target, s1, s2 #>*/\n}")

            settings.truncateDefinitionSubtypesForReferences = 1
            doTest("item_a = {\n target_ref = target_multi/*<# : hint_target, s1, ... #>*/\n}")

            settings.showDefinitionSubtypesForReferences = false
            doTest("item_a = {\n target_ref = target_multi/*<# : hint_target #>*/\n}")
        } finally {
            settings.showDefinitionSubtypesForReferences = prevShowSubtypes
            settings.truncateDefinitionSubtypesForReferences = prevTruncate
        }
    }

    @Test
    fun multiGameTypes_supported() = collectMatrixFailures {
        markRootDirectory("features/codeInsight_hints")
        markConfigDirectory("features/codeInsight_hints/.config")
        for (gameType in listOf(ParadoxGameType.Stellaris, ParadoxGameType.Vic3)) {
            runCase(gameType.id) {
                initInjectedConfigGroups(project, gameType)
                markFileInfo(gameType, "common/hint_targets/00_targets.txt")
                myFixture.configureByText("00_targets.txt", "target_one = { is_s1 = yes }")

                markFileInfo(gameType, "common/hint_items/00_items.txt")
                doTest("item_a = {\n target_ref = target_one/*<# : hint_target, s1 #>*/\n}")
            }
        }
    }

    private fun doTest(text: String) {
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        doTestProvider("test.txt", text, ParadoxDefinitionReferenceInfoHintsProvider(), verifyHintsPresence = true, testMode = ProviderTestMode.SIMPLE)
    }
}
