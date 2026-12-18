package icu.windea.pls.lang.util.renderers

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataFile
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.jetbrains.rd.util.AtomicInteger
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxLocalisationTextPlainRenderer
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationTextPlainRendererTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris
    private val counter = AtomicInteger()

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/renderers")
        initConfigGroups(project, gameType)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Plain Text and Escaping

    @Test
    fun text() {
        assertResult("Value", "Value")
        assertResult("Value\nNew line", "Value\\nNew line") // line break character should be escaped in input text, to render correctly
        assertResult("Value", "Value\nNew line") // line break character is not escaped in input text, so syntax error, and hence truncated
    }

    @Test
    fun text_empty() {
        assertResult("", "")
    }

    @Test
    fun text_escapedTab() {
        assertResult("a\tb", "a\\tb")
    }

    @Test
    fun text_doubleBracketEscape() {
        assertResult("[text", "[[text")
    }

    @Test
    fun text_withSv() {
        configureMarkedFile("features/renderers/common/scripted_variables/global.test.txt")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        assertResult("Scripted variable: 1", "Scripted variable: $@var$")
        assertResult("Scripted variable: $@unresolved$", "Scripted variable: $@unresolved$")
    }

    // endregion

    // region Colorful Text

    @Test
    fun colorfulText() {
        configureMarkedFile("features/renderers/interface/fonts.gfx")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        assertResult("Colorful text: Red text", "Colorful text: §RRed text§!")
        assertResult("Colorful text: Green text", "Colorful text: §GGreen text§!")
    }

    @Test
    fun colorfulText_unknownColorId() {
        assertResult("Colorful text: Unknown", "Colorful text: §XUnknown§!")
    }

    @Test
    fun colorfulText_empty() {
        assertResult("Colorful text: ", "Colorful text: §R§!")
    }

    // endregion

    // region Parameters, Commands, and Concepts

    @Test
    fun parameter() {
        configureMarkedFile("features/renderers/interface/fonts.gfx")
        configureMarkedFile("features/renderers/localisation/main.test.yml")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        assertResult("Parameter: \$KEY$ and \$KEY|Y$", "Parameter: \$KEY$ and \$KEY|Y$")
        assertResult("Unresolved: \$unresolved$", "Unresolved: \$unresolved$")
        assertResult("Recursion: \$key$", "Recursion: \$key$")

        assertResult("Hello world from Windea", "Hello world from \$name_windea$")
        assertResult("Windea The Unfading", "\$name_windea$ \$title_windea|B$")
    }

    @Test
    fun parameter_empty() {
        assertResult("Empty: $$", "Empty: $$")
    }

    @Test
    fun command_simple() {
        assertResult("Command: [Root.GetName]", "Command: [Root.GetName]")
    }

    @Test
    fun command_empty() {
        assertResult("Empty: []", "Empty: []")
    }

    @Test
    fun conceptCommand_simple() {
        configureMarkedFile("features/renderers/common/game_concepts/game_concepts.test.txt")
        configureMarkedFile("features/renderers/localisation/game_concepts.test.yml")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val r = render("Concept command: ['concept_foo', Foo]")
        Assert.assertTrue(r.contains("Foo"))
    }

    @Test
    fun conceptCommand_alias_simple() {
        configureMarkedFile("features/renderers/common/game_concepts/game_concepts_alias.test.txt")
        configureMarkedFile("features/renderers/localisation/game_concepts.test.yml")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(gameType, "common/game_concepts/test_alias.txt")
        myFixture.configureByText(
            "test_alias.txt",
            """
                concept_foo = {
                    alias = { concept_bar }
                }
            """.trimIndent()
        )

        val r = render("Concept command: ['concept_bar', Bar]")
        Assert.assertTrue(r.contains("Bar"))
    }

    @Test
    fun conceptCommand_tooltipOverride_simple() {
        configureMarkedFile("features/renderers/common/game_concepts/game_concepts_override.test.txt")
        configureMarkedFile("features/renderers/localisation/game_concepts_override.test.yml")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val r = render("Concept command: ['concept_foo']")
        Assert.assertTrue(r.contains("Tooltip Text"))
    }

    // endregion

    // region Helpers

    private fun configureMarkedFile(@TestDataFile testDataPath: String, path: String = testDataPath.removePrefix("features/renderers/")): String {
        markFileInfo(gameType, path)
        myFixture.configureByFile(testDataPath)
        return testDataPath
    }

    private fun render(input: String, configure: ParadoxLocalisationTextPlainRenderSettings.() -> Unit = {}): String {
        val id = counter.getAndIncrement()
        markFileInfo(gameType, "localisation/renderer_test_$id.yml")
        myFixture.configureByText("renderer_test.yml", "l_english:\n key:0 \"$input\"")
        val file = myFixture.file as ParadoxLocalisationFile
        val property = file.properties.first()
        val renderer = ParadoxLocalisationTextPlainRenderer().apply { settings.configure() }
        return renderer.render(property)
    }

    private fun assertResult(expect: String, input: String, configure: ParadoxLocalisationTextPlainRenderSettings.() -> Unit = {}) {
        val result = render(input, configure)
        Assert.assertEquals(expect, result)
    }

    // endregion
}
