package icu.windea.pls.test.issues

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.dsl.configureByText
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import icu.windea.pls.localisation.highlighting.ParadoxLocalisationHighlighterColors as Colors

/**
 * [#418](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/418) 的回归测试。
 *
 * 包含两处回归：
 * - 以前导空白（如前导 `\n`）开头的本地化文本无法在内嵌提示中渲染。
 * - 包含命令（如 `[This.GetName]`）的 `<effect>log` 文本未被识别为本地化文本，导致无法像本地化一样注入与渲染。
 *
 * 原因：
 * - 本地化语言注入服务中未对富本地化文本判定取反，导致仅对纯文本（非富文本）接受注入。
 * - 本地化文本内嵌渲染上下文在渲染前未裁剪整段文本的前导空白，导致以空白开头的文本被跳过。
 *
 * @see icu.windea.pls.lang.injection.ParadoxLanguageInjectionService.acceptLocalisationTextInjection
 * @see icu.windea.pls.lang.util.ParadoxLocalisationManager.isRichLocalisationText
 * @see icu.windea.pls.lang.util.renderers.ParadoxLocalisationTextInlayRenderContext.truncatedSmallText
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class Issue418Test : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("issues/418")
        markConfigDirectory("issues/418/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris) // on demand
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testSemanticAnnotator() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        myFixture.configureByText("test.txt") {
            val text = inject() +
                "${info(Colors.TEXT)}Log: ${infoEnd()}" +
                "${info(Colors.MARKER)}[${infoEnd()}" +
                "${info(Colors.SYSTEM_COMMAND_SCOPE)}Root${infoEnd()}" +
                "${info(Colors.OPERATOR)}.${infoEnd()}" +
                "${info(Colors.COMMAND_FIELD)}GetName${infoEnd()}" +
                "${info(Colors.MARKER)}]${infoEnd()}" +
                injectEnd()
            """
            test = {
                log = "${text}"
            }
            """.trimIndent()
        }
    }

    @Test
    fun testSemanticAnnotator_notApplicableSinceNoSpecialCharacters() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        myFixture.configureByText("test.txt") {
            val text = "log: Root.GetName"
            """
            test = {
                log = "${text}"
            }
            """.trimIndent()
        }
    }
}
