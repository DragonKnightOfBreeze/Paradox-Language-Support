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
import icu.windea.pls.script.highlighting.ParadoxScriptHighlighterColors as Colors

/**
 * [#390](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/390) 的回归测试。
 *
 * 事件目标的语义高亮存在偏移错误：高亮范围被错误地负向偏移了前缀 `event_target:` 的长度，导致前缀与名称着色错位，尽管两者各自的长度仍正确。
 *
 * 原因：高亮逻辑在预期使用 `rangeInExpression` 之处误用了 `rangeInFile`（或 `rangeInElement`），导致偏移计算错误。必须正确转换不同坐标系下的区间。
 *
 * @see icu.windea.pls.lang.highlighting.ParadoxScriptSemanticHighlightingAnnotator
 * @see icu.windea.pls.ep.resolve.expression.ParadoxScriptExpressionSupport.annotate
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class Issue390Test : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("issues/390")
        markConfigDirectory("issues/390/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris) // on demand
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testSemanticAnnotator() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/test.txt")
        myFixture.configureByText("test.txt") {
            """
            ${info(Colors.DEFINITION)}test_effect_1${infoEnd()} = {
                ${info(Colors.SCOPE_PREFIX)}event_target:${infoEnd()}${info(Colors.DYNAMIC_VALUE)}test_target${infoEnd()} = {}
                ${info(Colors.SYSTEM_SCOPE)}root${infoEnd()}${info(Colors.SEMANTIC_OPERATOR)}.${infoEnd()}${info(Colors.SCOPE_PREFIX)}event_target:${infoEnd()}${info(Colors.DYNAMIC_VALUE)}test_target${infoEnd()} = {}
            }
            ${info(Colors.DEFINITION)}"test_effect_2"${infoEnd()} = {
                "${info(Colors.SCOPE_PREFIX)}event_target:${infoEnd()}${info(Colors.DYNAMIC_VALUE)}test_target${infoEnd()}" = {}
                "${info(Colors.SYSTEM_SCOPE)}root${infoEnd()}${info(Colors.SEMANTIC_OPERATOR)}.${infoEnd()}${info(Colors.SCOPE_PREFIX)}event_target:${infoEnd()}${info(Colors.DYNAMIC_VALUE)}test_target${infoEnd()}" = {}
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting(false, true, false)
    }
}
