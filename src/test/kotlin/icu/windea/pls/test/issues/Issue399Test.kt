package icu.windea.pls.test.issues

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.select.selectScope
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptColor
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.dsl.expectScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * [#399](https://github.com/DragonKnightOfBreeze/Paradox-Language-Support/issues/399) 的回归测试。
 *
 * 颜色类型先前按大小写敏感匹配：`rgb { ... }` 可被识别为 `color_field`，但 `RGB { ... }` 等大写写法无法识别，同样影响 `hsv` 与 `hsv360`。
 *
 * 原因：词法/语法分析器按大小写敏感匹配颜色类型关键字，而实际上应忽略大小写（相关模式定义在颜色模式中）。
 *
 * @see icu.windea.pls.script.psi.ParadoxScriptColor
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class Issue399Test : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testSyntax_ColorTypes_ShouldIgnoreCase() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        myFixture.configureByText("test.txt", """
            color = rgb { 255 0 0 }
            color = Rgb { 255 0 0 }
            color = RGB { 255 0 0 }
            color = hsv { 0 1.0 1.0 }
            color = Hsv { 0 1.0 1.0 }
            color = HSV { 0 1.0 1.0 }
            color = hsv360 { 0 100 100 }
            color = Hsv360 { 0 100 100 }
            color = HSV360 { 0 100 100 }
        """.trimIndent())

        expectScope {
            val file = myFixture.file as ParadoxScriptFile
            val colors = selectScope { file.queryBy("color").asProperty() }.mapNotNull { it.propertyValue }.toList()
            colors.size.expectEquals(9)
            colors.all { it is ParadoxScriptColor }.expectTrue()
        }
    }
}
