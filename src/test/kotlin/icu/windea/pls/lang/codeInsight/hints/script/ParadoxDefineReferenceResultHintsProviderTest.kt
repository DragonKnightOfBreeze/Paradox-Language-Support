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
        markConfigDirectory("features/inlayHints/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun preview() {
        markFileInfo(ParadoxGameType.Stellaris, "common/defines/00_journal_defines.txt")
        myFixture.configureByFile("features/inlayHints/common/defines/00_journal_defines.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/journal_notes.txt")
        val text = loadText("/inlayProviders/paradox.script.defineReferenceResult/preview.txt")
        doTest(text)
    }

    @Test
    fun scalarAndUnresolvedDefineReferences() {
        markFileInfo(ParadoxGameType.Stellaris, "common/defines/00_journal_defines.txt")
        myFixture.configureByText(
            "00_journal_defines.txt",
            """
            NJournal = {
                OPENING_NOTE = "Welcome"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/journal_notes.txt")
        doTest(
            """
            opening = define:NJournal|OPENING_NOTE/*<# => Welcome #>*/
            opening = define:NJournal|MISSING_KEY
            """.trimIndent(),
        )
    }

    @Test
    fun arrayDefineTruncationAndEmptyOptions() {
        markFileInfo(ParadoxGameType.Stellaris, "common/defines/00_journal_defines.txt")
        myFixture.configureByText(
            "00_journal_defines.txt",
            """
            NJournal = {
                BAGGAGE = {}
                GREETINGS = { "A" "B" "C" }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val settings = ParadoxDeclarativeHintsSettings.getInstance(project)
        val prevShow = settings.showArrayValueForDefines
        val prevTruncate = settings.truncateArrayValueForDefines
        try {
            markFileInfo(ParadoxGameType.Stellaris, "common/journal_notes.txt")
            settings.showArrayValueForDefines = true
            settings.truncateArrayValueForDefines = -1
            doTest("opening = define:NJournal|GREETINGS/*<# => { A B C } #>*/")
            doTest("opening = define:NJournal|BAGGAGE/*<# => {} #>*/")

            settings.truncateArrayValueForDefines = 2
            doTest("opening = define:NJournal|GREETINGS/*<# => { A B ... } #>*/")

            settings.truncateArrayValueForDefines = 0
            doTest("opening = define:NJournal|GREETINGS/*<# => { ... } #>*/")
            doTest("opening = define:NJournal|BAGGAGE/*<# => {} #>*/")

            settings.truncateArrayValueForDefines = 3
            doTest("opening = define:NJournal|GREETINGS/*<# => { A B C } #>*/")

            settings.showArrayValueForDefines = false
            doTest("// NO_HINTS\nopening = define:NJournal|GREETINGS")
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
                markFileInfo(gameType, "common/defines/00_journal_defines.txt")
                myFixture.configureByText("00_journal_defines.txt", "NJournal = { OPENING_NOTE = \"Hello\" }")
                IndexingTestUtil.waitUntilIndexesAreReady(project)

                markFileInfo(gameType, "common/journal_notes.txt")
                doTest("opening = define:NJournal|OPENING_NOTE/*<# => Hello #>*/")
            }
        }
    }

    private fun doTest(text: String) {
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        doTestProvider("test.txt", text, ParadoxDefineReferenceResultHintsProvider(), verifyHintsPresence = true, testMode = ProviderTestMode.SIMPLE)
    }
}
