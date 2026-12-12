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
 * @see ParadoxInlineMathResultHintsProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxInlineMathResultHintsProviderTest : DeclarativeInlayHintsProviderTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun preview() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test.txt")
        val text = loadText("/inlayProviders/paradox.script.inlineMathResult/preview.txt")
        doTest(text)
    }

    @Test
    fun simple() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test.txt")
        val text = """
key = @[ 1 + 1 ]/*<# => 2 #>*/
        """.trimIndent()
        doTest(text)
    }

    @Test
    fun withLocalSv() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test.txt")
        val text = """
@var = 1
key = @[ var + 1 ]/*<# => 2 #>*/
        """.trimIndent()
        doTest(text)
    }

    @Test
    fun withGlobalSv() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/global.txt")
        myFixture.configureByText("global.txt", "@var = 1")

        markFileInfo(ParadoxGameType.Stellaris, "common/test.txt")
        val text = """
key = @[ var + 1 ]/*<# => 2 #>*/
        """.trimIndent()
        doTest(text)
    }

    @Test
    fun withUnresolvedSv() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test.txt")
        val text = """
// NO_HINTS
key = @[ var + 1 ]
        """.trimIndent()
        doTest(text)
    }

    @Test
    fun withParameter() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test.txt")
        val p = "\$PARAM|1$"
        val text = """
key = @[ $p + 1 ]/*<# => 2 #>*/
        """.trimIndent()
        doTest(text)
    }

    @Test
    fun withUnresolvedParameter() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test.txt")
        val p = "\$PARAM$"
        val text = """
// NO_HINTS
key = @[ $p + 1 ]
        """.trimIndent()
        doTest(text)
    }

    @Test
    fun multiGameTypes_evaluatesConsistently() = collectMatrixFailures {
        for (gameType in listOf(ParadoxGameType.Stellaris, ParadoxGameType.Vic3, ParadoxGameType.Ck3)) {
            runCase(gameType.id) {
                markFileInfo(gameType, "common/test.txt")
                doTest("key = @[ 2 + 3 ]/*<# => 5 #>*/")
            }
        }
    }

    private fun doTest(text: String) {
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        doTestProvider("test.txt", text, ParadoxInlineMathResultHintsProvider(), verifyHintsPresence = true, testMode = ProviderTestMode.SIMPLE)
    }
}
