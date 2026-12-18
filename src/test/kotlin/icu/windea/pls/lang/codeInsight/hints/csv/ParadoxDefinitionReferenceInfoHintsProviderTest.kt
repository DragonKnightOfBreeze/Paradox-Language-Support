package icu.windea.pls.lang.codeInsight.hints.csv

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
        markConfigDirectory("chronicle/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun preview() {
        markFileInfo(ParadoxGameType.Stellaris, "common/chapters/00_chapters.txt")
        myFixture.configureByFile("features/inlayHints/common/chapters/00_chapters.txt")
        markFileInfo(ParadoxGameType.Stellaris, "common/chapters/categories/00_chapter_categories.txt")
        myFixture.configureByFile("features/inlayHints/common/chapters/categories/00_chapter_categories.txt")

        markFileInfo(ParadoxGameType.Stellaris, "common/chapters/00_chapter_pages.csv")
        val text = loadText("/inlayProviders/paradox.csv.definitionReferenceInfo/preview.csv")
        doTest(text)
    }

    @Test
    fun subtypeDisplayAndTruncationOptions() {
        markRootDirectory("features/codeInsight_hints")
        markConfigDirectory("features/codeInsight_hints/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)

        markFileInfo(ParadoxGameType.Stellaris, "common/hint_targets/00_targets.txt")
        myFixture.configureByText("00_targets.txt", "target_multi = { is_s1 = yes is_s2 = yes }")

        val settings = ParadoxDeclarativeHintsSettings.getInstance(project)
        val prevShowSubtypes = settings.showDefinitionSubtypesForReferences
        val prevTruncate = settings.truncateDefinitionSubtypesForReferences
        try {
            markFileInfo(ParadoxGameType.Stellaris, "common/hint_csv/00_rows.csv")
            settings.showDefinitionSubtypesForReferences = true
            settings.truncateDefinitionSubtypesForReferences = -1
            doTest(
                """
                id;target_ref;enum_ref;dyn_ref
                r1;target_multi/*<# : hint_target, s1, s2 #>*/;e1;d1
                """.trimIndent(),
            )

            settings.truncateDefinitionSubtypesForReferences = 1
            doTest(
                """
                id;target_ref;enum_ref;dyn_ref
                r1;target_multi/*<# : hint_target, s1, ... #>*/;e1;d1
                """.trimIndent(),
            )

            settings.showDefinitionSubtypesForReferences = false
            doTest(
                """
                id;target_ref;enum_ref;dyn_ref
                r1;target_multi/*<# : hint_target #>*/;e1;d1
                """.trimIndent(),
            )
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

                markFileInfo(gameType, "common/hint_csv/00_rows.csv")
                doTest(
                    """
                    id;target_ref;enum_ref;dyn_ref
                    r1;target_one/*<# : hint_target, s1 #>*/;e1;d1
                    """.trimIndent(),
                )
            }
        }
    }

    private fun doTest(text: String) {
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        doTestProvider("test.csv", text, ParadoxDefinitionReferenceInfoHintsProvider(), verifyHintsPresence = true, testMode = ProviderTestMode.SIMPLE)
    }
}
