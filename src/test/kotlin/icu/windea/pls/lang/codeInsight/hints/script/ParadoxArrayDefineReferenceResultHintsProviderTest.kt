package icu.windea.pls.lang.codeInsight.hints.script

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.utils.inlays.declarative.DeclarativeInlayHintsProviderTestCase
import icu.windea.pls.core.loadText
import icu.windea.pls.lang.codeInsight.hints.ParadoxDeclarativeHintsSettings
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxArrayDefineReferenceResultHintsProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxArrayDefineReferenceResultHintsProviderTest : DeclarativeInlayHintsProviderTestCase(), ChronicleTestScope {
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
        val text = loadText("/inlayProviders/paradox.script.arrayDefineReferenceResult/preview.txt")
        doTest(text)
    }

    @Test
    fun arrayDefineTruncationAndHideOptions() {
        markFileInfo(ParadoxGameType.Stellaris, "common/defines/00_defines.txt")
        myFixture.configureByText(
            "00_defines.txt",
            """
            NEntrance = {
                WELCOMES = {
                    { "A" "B" "C" }
                }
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
            doTest("tip = array_define:NEntrance|WELCOMES|0/*<# => { A B C } #>*/")

            settings.truncateArrayValueForDefines = 2
            doTest("tip = array_define:NEntrance|WELCOMES|0/*<# => { A B ... } #>*/")

            settings.truncateArrayValueForDefines = 0
            doTest("tip = array_define:NEntrance|WELCOMES|0/*<# => { ... } #>*/")

            settings.truncateArrayValueForDefines = 3
            doTest("tip = array_define:NEntrance|WELCOMES|0/*<# => { A B C } #>*/")

            settings.showArrayValueForDefines = false
            doTest("// NO_HINTS\ntip = array_define:NEntrance|WELCOMES|0")
        } finally {
            settings.showArrayValueForDefines = prevShow
            settings.truncateArrayValueForDefines = prevTruncate
        }
    }

    @Test
    fun unresolvedArrayDefine_noHints() {
        markFileInfo(ParadoxGameType.Stellaris, "common/entrance.txt")
        doTest("// NO_HINTS\ntip = array_define:NEntrance|MISSING_ARRAY|0")
    }

    private fun doTest(text: String) {
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        doTestProvider("test.txt", text, ParadoxArrayDefineReferenceResultHintsProvider(), verifyHintsPresence = true, testMode = ProviderTestMode.SIMPLE)
    }
}
