package icu.windea.pls.lang.highlighting

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.dsl.configureByText
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.awt.Color
import icu.windea.pls.localisation.highlighting.ParadoxLocalisationHighlighterColors as Colors

/**
 * @see ParadoxLocalisationSemanticHighlightingAnnotator
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationSemanticHighlightingAnnotatorTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/highlighting")
        markConfigDirectory("features/highlighting/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun annotate_parameterAndCommand_highlightsLocalisationAndCommandNodes() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             BASE_KEY:0 "Base"
             USE_KEY:0 "$${info(Colors.LOCALISATION_REFERENCE)}BASE_KEY${infoEnd()}$ [${info(Colors.SYSTEM_COMMAND_SCOPE)}Root${infoEnd()}${info(Colors.SEMANTIC_OPERATOR)}.${infoEnd()}${info(Colors.COMMAND_SCOPE)}test_static_scope${infoEnd()}${info(Colors.SEMANTIC_OPERATOR)}.${infoEnd()}${info(Colors.COMMAND_SCOPE_PREFIX)}event_target:${infoEnd()}my_target${info(Colors.SEMANTIC_OPERATOR)}.${infoEnd()}${info(Colors.COMMAND_FIELD)}GetName${infoEnd()}]"
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting(false, true, false)
    }

    @Test
    fun annotate_colorfulText_respectsColorIdSetting() {
        markFileInfo(ParadoxGameType.Stellaris, "interface/fonts.gfx")
        myFixture.configureByText(
            "fonts.gfx",
            """
            bitmapfonts = {
                textcolors = {
                    R = { 242 86 70 }
                }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val others = ChronicleSettings.getInstance().state.others
        val prev = others.highlightLocalisationColorId
        try {
            others.highlightLocalisationColorId = true
            val colorKey = ParadoxSemanticHighlighterColors.color(Color(242, 86, 70))
            markFileInfo(ParadoxGameType.Stellaris, "localisation/colors_l_english.yml")
            myFixture.configureByText("colors_l_english.yml") {
                """
                l_english:
                 COLOR_KEY:0 "§${info(colorKey)}R${infoEnd()}Alert§!"
                """.trimIndent()
            }
            IndexingTestUtil.waitUntilIndexesAreReady(project)
            myFixture.checkHighlighting(false, true, false)
        } finally {
            others.highlightLocalisationColorId = prev
        }
    }
}
