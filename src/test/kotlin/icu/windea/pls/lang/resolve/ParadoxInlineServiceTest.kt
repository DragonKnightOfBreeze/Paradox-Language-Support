package icu.windea.pls.lang.resolve

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxInlineService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxInlineServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/resolve_service")
        markConfigDirectory("features/resolve_service/.config")
        initInjectedConfigGroups(project, gameType)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Get Inlined Element

    @Test
    fun getInlinedElement_resolvesInlineScriptFileAndSkipsParameterizedOrNonInline() {
        markFileInfo(gameType, "common/inline_scripts/sub/target_inline.txt")
        val targetInline = myFixture.configureByText("target_inline.txt", "int_prop = 1") as ParadoxScriptFile
        markFileInfo(gameType, "common/any_items/00_inlines.txt")
        val hostFile = myFixture.configureByText(
            "00_inlines.txt",
            """
            d = {
                inline_script = "sub/target_inline"
                inline_script = "sub/${'$'}PARAM${'$'}"
                str_prop = "not_inline"
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val props = hostFile.block!!.propertyList[0].block!!.propertyList
        assertSame(targetInline, ParadoxInlineService.getInlinedElement(props[0]))
        assertNull(ParadoxInlineService.getInlinedElement(props[1]))
        assertNull(ParadoxInlineService.getInlinedElement(props[2]))
    }

    // endregion
}
