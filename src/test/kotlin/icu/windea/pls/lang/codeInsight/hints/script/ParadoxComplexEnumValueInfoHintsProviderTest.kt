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
 * @see ParadoxComplexEnumValueInfoHintsProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxComplexEnumValueInfoHintsProviderTest : DeclarativeInlayHintsProviderTestCase(), ChronicleTestScope {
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
        markFileInfo(ParadoxGameType.Stellaris, "common/characters/tags/00_character_tags.txt")
        myFixture.configureByFile("features/inlayHints/common/characters/tags/00_character_tags.txt")

        markFileInfo(ParadoxGameType.Stellaris, "common/characters/00_characters.txt")
        val text = loadText("/inlayProviders/paradox.script.complexEnumValueInfo/preview.txt")
        doTest(text)
    }

    @Test
    fun resolvedAndUnresolvedValues_withIsolatedConfigs() {
        markRootDirectory("features/codeInsight_hints")
        markConfigDirectory("features/codeInsight_hints/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)

        markFileInfo(ParadoxGameType.Stellaris, "common/hint_tags/00_tags.txt")
        myFixture.configureByText("00_tags.txt", "tag_alpha")

        markFileInfo(ParadoxGameType.Stellaris, "common/hint_items/00_items.txt")
        doTest(
            """
            item_a = {
                enum_ref = tag_alpha/*<# : hint_tag #>*/
                enum_ref = tag_missing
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
                markFileInfo(gameType, "common/hint_tags/00_tags.txt")
                myFixture.configureByText("00_tags.txt", "tag_alpha")

                markFileInfo(gameType, "common/hint_items/00_items.txt")
                doTest("item_a = {\n enum_ref = tag_alpha/*<# : hint_tag #>*/\n}")
            }
        }
    }

    private fun doTest(text: String) {
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        doTestProvider("test.txt", text, ParadoxComplexEnumValueInfoHintsProvider(), verifyHintsPresence = true, testMode = ProviderTestMode.SIMPLE)
    }
}
