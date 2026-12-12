package icu.windea.pls.lang.util.renderers

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataFile
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.ui.ColorUtil
import com.jetbrains.rd.util.AtomicInteger
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.core.ui.toAtomicProperty
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.awt.Color

/**
 * @see ParadoxLocalisationTextQuickDocRenderer
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationTextQuickDocRendererTest : BasePlatformTestCase(), ChronicleTestScope {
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
        assertResult("Value<br>\nNew line", "Value\\nNew line")
        assertResult("Value", "Value\nNew line")
    }

    @Test
    fun text_empty() {
        assertResult("", "")
    }

    @Test
    fun text_escapeXml() {
        assertResult("Value &lt;b&gt; &amp;", "Value <b> &")
    }

    @Test
    fun text_withQuotes() {
        // HTML output should escape quotes.
        assertResult("Value &quot;quoted&quot;", "Value \"quoted\"")
    }

    @Test
    fun text_escapedTab() {
        assertResult("a&emsp;b", "a\\tb")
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
        assertResult("Scripted variable: <code>$@unresolved$</code>", "Scripted variable: $@unresolved$")
    }

    // endregion

    // region Empty Markers and Color Styling

    @Test
    fun parameter_empty() {
        assertResult("Empty: <code>$$</code>", "Empty: $$")
    }

    @Test
    fun command_empty() {
        val r = render("Empty: []")
        Assert.assertTrue(r.startsWith("Empty: <code>["))
        Assert.assertTrue(r.endsWith("]</code>"))
    }

    @Test
    fun text_withColor() {
        val c = Color(1, 2, 3)
        val hex = ColorUtil.toHex(c, true)
        assertResult("<span style=\"color: #$hex\">Value</span>", "Value") { color = c }
    }

    @Test
    fun colorfulText_withColorful_true() {
        configureMarkedFile("features/renderers/interface/fonts.gfx")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        withColorful(true) {
            val redColor = Color(252, 86, 70)
            val redHex = ColorUtil.toHex(redColor, true)
            assertResult("Colorful text: <span style=\"color: #$redHex\">Red text</span>", "Colorful text: §RRed text§!")
            assertResult("Colorful text: Green text", "Colorful text: §GGreen text§!")
        }
    }

    @Test
    fun colorfulText_withColorful_false() {
        configureMarkedFile("features/renderers/interface/fonts.gfx")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        withColorful(false) {
            assertResult("Colorful text: Red text", "Colorful text: §RRed text§!")
        }
    }

    @Test
    fun colorfulText_unknownColorId() {
        configureMarkedFile("features/renderers/interface/fonts.gfx")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        withColorful(true) {
            // `X` is not defined in fonts.gfx -> should not apply any span, but should strip markers
            assertResult("Colorful text: Unknown", "Colorful text: §XUnknown§!")
        }
    }

    @Test
    fun colorfulText_empty() {
        withColorful(true) {
            assertResult("Colorful text: ", "Colorful text: §R§!")
        }
    }

    // endregion

    // region Parameters, Commands, and Concepts

    @Test
    fun parameter_withColorful_true() {
        configureMarkedFile("features/renderers/interface/fonts.gfx")
        configureMarkedFile("features/renderers/localisation/main.test.yml")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        withColorful(true) {
            assertResult("Parameter: <code>\$KEY$</code> and <code>\$KEY|Y$</code>", "Parameter: \$KEY$ and \$KEY|Y$")
            assertResult("Unresolved: <code>\$unresolved$</code>", "Unresolved: \$unresolved$")

            // recursion: `$key$` 会解析到同名本地化，QuickDoc 渲染器会生成 psi_element 链接
            assertResultContains("psi_element://", "Recursion: \$key$") { r ->
                Assert.assertTrue(r.contains("<code>"))
                Assert.assertTrue(r.contains("key"))
            }

            assertResult("Hello world from Windea", "Hello world from \$name_windea$")

            val blueColor = Color(51, 167, 255)
            val blueHex = ColorUtil.toHex(blueColor, true)
            assertResult("Windea <span style=\"color: #$blueHex\">The Unfading</span>", "\$name_windea$ \$title_windea|B$")
        }
    }

    @Test
    fun parameter_withColorful_false() {
        configureMarkedFile("features/renderers/interface/fonts.gfx")
        configureMarkedFile("features/renderers/localisation/main.test.yml")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        withColorful(false) {
            assertResult("Windea The Unfading", "\$name_windea$ \$title_windea|B$")
        }
    }

    @Test
    fun command_simple() {
        val r = render("Command: [Root.GetName]")
        Assert.assertTrue(r.startsWith("Command: <code>["))
        Assert.assertTrue(r.endsWith("]</code>"))
        // QuickDoc 链接协议应为 psi_element，不应出现 file 协议
        Assert.assertFalse(r.contains("file:/"))
        Assert.assertFalse(r.contains("file:///"))
    }

    @Test
    fun conceptCommand_simple() {
        // 注入一个 game_concept 定义：concept_foo
        configureMarkedFile("features/renderers/common/game_concepts/game_concepts.test.txt")
        configureMarkedFile("features/renderers/localisation/game_concepts.test.yml")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val r = render("Concept command: ['concept_foo', Foo]")
        Assert.assertTrue(r.contains("psi_element://"))
        Assert.assertTrue(r.contains("Foo"))
        Assert.assertFalse(r.contains("file:/"))
        Assert.assertFalse(r.contains("file:///"))
    }

    @Test
    fun conceptCommand_alias_simple() {
        configureMarkedFile("features/renderers/common/game_concepts/game_concepts_alias.test.txt")
        configureMarkedFile("features/renderers/localisation/game_concepts.test.yml")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val r = render("Concept command: ['concept_bar', Bar]")
        Assert.assertTrue(r.contains("psi_element://"))
        Assert.assertTrue(r.contains("Bar"))
        Assert.assertFalse(r.contains("file:/"))
        Assert.assertFalse(r.contains("file:///"))
    }

    @Test
    fun conceptCommand_tooltipOverride_simple() {
        configureMarkedFile("features/renderers/common/game_concepts/game_concepts_override.test.txt")
        configureMarkedFile("features/renderers/localisation/game_concepts_override.test.yml")

        IndexingTestUtil.waitUntilIndexesAreReady(project)

        // no explicit conceptString -> should use tooltip_override
        val r = render("Concept command: ['concept_foo']")
        // should still link to definition, but display override text
        Assert.assertTrue(r.contains("Tooltip Text"))
        Assert.assertTrue(r.contains("psi_element://"))
        Assert.assertFalse(r.contains("file:/"))
        Assert.assertFalse(r.contains("file:///"))
    }

    // endregion

    // region Helpers

    private fun configureMarkedFile(@TestDataFile testDataPath: String, path: String = testDataPath.removePrefix("features/renderers/")): String {
        markFileInfo(gameType, path)
        myFixture.configureByFile(testDataPath)
        return testDataPath
    }

    private fun <R> withColorful(value: Boolean, action: () -> R) {
        val property = ChronicleSettings.getInstance().state.others::renderLocalisationColorfulText.toAtomicProperty()
        val old = property.get()
        try {
            property.set(value)
            action()
        } finally {
            property.set(old)
        }
    }

    private fun render(input: String, configure: ParadoxLocalisationTextQuickDocRenderSettings.() -> Unit = {}): String {
        val id = counter.getAndIncrement()
        markFileInfo(gameType, "localisation/renderer_test_$id.yml")
        myFixture.configureByText("renderer_test_$id.yml", "l_english:\n key:0 \"$input\"")
        val file = myFixture.file as ParadoxLocalisationFile
        val property = file.properties.first()
        val renderer = ParadoxLocalisationTextQuickDocRenderer().apply { settings.configure() }
        return renderer.render(property)
    }

    private fun assertResult(expect: String, input: String, configure: ParadoxLocalisationTextQuickDocRenderSettings.() -> Unit = {}) {
        val result = render(input, configure)
        Assert.assertEquals(expect, result)
    }

    private fun assertResultContains(expectContains: String, input: String, configure: ParadoxLocalisationTextQuickDocRenderSettings.() -> Unit = {}, assertion: (String) -> Unit = {}) {
        val result = render(input, configure)
        Assert.assertTrue(result.contains(expectContains))
        assertion(result)
    }

    // endregion
}
