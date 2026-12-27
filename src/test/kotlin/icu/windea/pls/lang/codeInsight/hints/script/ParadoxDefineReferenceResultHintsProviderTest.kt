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
 * @see ParadoxDefineReferenceResultHintsProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDefineReferenceResultHintsProviderTest : DeclarativeInlayHintsProviderTestCase(), ChronicleTestScope {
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
        markFileInfo(ParadoxGameType.Stellaris, "common/defines/00_defines.txt")
        myFixture.configureByFile("chronicle/common/defines/00_defines.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/entrance.txt")
        val text = loadText("/inlayProviders/paradox.script.defineReferenceResult/preview.txt")
        doTest(text)
    }

    @Test
    fun scalarAndUnresolvedDefineReferences() {
        markFileInfo(ParadoxGameType.Stellaris, "common/defines/00_defines.txt")
        myFixture.configureByText(
            "00_defines.txt",
            """
            NEntrance = {
                INTRODUCE = "Welcome"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/entrance.txt")
        doTest(
            """
            description = define:NEntrance|INTRODUCE/*<# => Welcome #>*/
            description = define:NEntrance|MISSING_KEY
            """.trimIndent(),
        )
    }

    @Test
    fun arrayDefineTruncationAndEmptyOptions() {
        markFileInfo(ParadoxGameType.Stellaris, "common/defines/00_defines.txt")
        myFixture.configureByText(
            "00_defines.txt",
            """
            NEntrance = {
                EMPTY = {}
                ITEMS = { "A" "B" "C" }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val settings = ParadoxDeclarativeHintsSettings.getInstance(project)
        val prevShow = settings.showArrayValueForDefines
        val prevTruncate = settings.truncateArrayValueForDefines
        try {
            markFileInfo(ParadoxGameType.Stellaris, "common/entrance.txt")
            settings.showArrayValueForDefines = true
            settings.truncateArrayValueForDefines = -1
            doTest("description = define:NEntrance|ITEMS/*<# => { A B C } #>*/")
            doTest("description = define:NEntrance|EMPTY/*<# => {} #>*/")

            settings.truncateArrayValueForDefines = 2
            doTest("description = define:NEntrance|ITEMS/*<# => { A B ... } #>*/")

            settings.truncateArrayValueForDefines = 0
            doTest("description = define:NEntrance|ITEMS/*<# => { ... } #>*/")
            doTest("description = define:NEntrance|EMPTY/*<# => {} #>*/")

            settings.truncateArrayValueForDefines = 3
            doTest("description = define:NEntrance|ITEMS/*<# => { A B C } #>*/")

            settings.showArrayValueForDefines = false
            doTest("// NO_HINTS\ndescription = define:NEntrance|ITEMS")
        } finally {
            settings.showArrayValueForDefines = prevShow
            settings.truncateArrayValueForDefines = prevTruncate
        }
    }

    @Test
    fun multiGameTypes_supported() = collectMatrixFailures {
        for (gameType in listOf(ParadoxGameType.Stellaris, ParadoxGameType.Vic3)) {
            runCase(gameType.id) {
                initConfigGroups(project, gameType)
                markFileInfo(gameType, "common/defines/00_defines.txt")
                myFixture.configureByText("00_defines.txt", "NEntrance = { INTRODUCE = \"Hello\" }")
                IndexingTestUtil.waitUntilIndexesAreReady(project)

                markFileInfo(gameType, "common/entrance.txt")
                doTest("description = define:NEntrance|INTRODUCE/*<# => Hello #>*/")
            }
        }
    }

    private fun doTest(text: String) {
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        doTestProvider("test.txt", text, ParadoxDefineReferenceResultHintsProvider(), verifyHintsPresence = true, testMode = ProviderTestMode.SIMPLE)
    }
}
