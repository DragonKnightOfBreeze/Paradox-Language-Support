package icu.windea.pls.lang.highlighting

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.core.getDefaultProject
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.dsl.configureByText
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import icu.windea.pls.script.highlighting.ParadoxScriptHighlighterColors as Colors

/**
 * @see ParadoxScriptSemanticHighlightingAnnotator
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScriptSemanticHighlightingAnnotatorTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/highlighting")
        markConfigDirectory("features/highlighting/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        initInjectedConfigGroups(getDefaultProject(), ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun annotate_definitionAndNameField_highlightsDefinitionAndName() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/items.txt")
        myFixture.configureByText("items.txt") {
            """
            ${info(Colors.DEFINITION)}item_one${infoEnd()} = {
                item_name = ${info(Colors.DEFINITION_NAME)}"Item One"${infoEnd()}
                kind = ${info(Colors.ENUM_VALUE)}alpha${infoEnd()}
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting(false, true, false)
    }

    @Test
    fun annotate_defines_highlightsNamespaceAndVariable() {
        markFileInfo(ParadoxGameType.Stellaris, "common/defines/00_defines.txt")
        myFixture.configureByText("00_defines.txt") {
            """
            ${info(Colors.DEFINE_NAMESPACE)}NGameplay${infoEnd()} = {
                ${info(Colors.DEFINE_VARIABLE)}MAX_COUNT${infoEnd()} = 10
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting(false, true, false)
    }

    @Test
    fun annotate_inlineScriptAndDefinitionInjection_highlightsMacroMarkerAndTarget() {
        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/some_script.txt")
        myFixture.configureByText("some_script.txt", "item_ref = item_base")
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/items.txt")
        myFixture.configureByText("items.txt") {
            """
            item_base = {
                item_name = "Base"
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/injected.txt")
        myFixture.configureByText("injected.txt") {
            """
            ${info(Colors.MACRO)}inline_script${infoEnd()} = ${info(Colors.PATH_REFERENCE)}some_script${infoEnd()}
            ${info(Colors.MACRO)}inject${infoEnd()}${info(Colors.SEMANTIC_MARKER)}:${infoEnd()}${info(Colors.DEFINITION_REFERENCE)}item_base${infoEnd()} = {}
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting(false, true, false)
    }

    @Test
    fun annotate_complexEnumAndTagAndExpression_highlightsExpectedKeys() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_enums/enums.txt")
        myFixture.configureByText("enums.txt") {
            """
            ${info(Colors.COMPLEX_ENUM_VALUE)}custom_val${infoEnd()}
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting(false, true, false)

        markFileInfo(ParadoxGameType.Stellaris, "common/test_effects/eff.txt")
        myFixture.configureByText("eff.txt") {
            """
            ${info(Colors.DEFINITION)}my_effect${infoEnd()} = {
                ${info(Colors.TAG)}optimize_memory${infoEnd()}
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting(false, true, false)
    }
}
