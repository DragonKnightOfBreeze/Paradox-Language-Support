package icu.windea.pls.lang.psi

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.definitionInfo
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxPsiFileService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxPsiFileServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markConfigDirectory("features/type/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region findScriptedVariable

    @Test
    fun findScriptedVariable_optionsAndBoundaries() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_vars.txt")
        val file = myFixture.configureByText(
            "00_vars.txt",
            "@my_var = 42\nval = @my_var"
        )
        val nameOffset = file.text.indexOf("my_var")
        val valueOffset = file.text.indexOf("42")
        val refOffset = file.text.lastIndexOf("@my_var") + 1

        // 负偏移与越界偏移均返回 `null`
        assertNull(ParadoxPsiFileService.findScriptedVariable(file, -1))
        assertNull(ParadoxPsiFileService.findScriptedVariable(file, file.textLength + 10))

        // `DEFAULT` 在声明任意位置命中
        assertEquals("my_var", ParadoxPsiFileService.findScriptedVariable(file, nameOffset)?.name)
        assertEquals("my_var", ParadoxPsiFileService.findScriptedVariable(file, valueOffset)?.name)

        // `BY_NAME` 仅命中变量名
        assertEquals("my_var", ParadoxPsiFileService.findScriptedVariable(file, nameOffset) { BY_NAME }?.name)
        assertNull(ParadoxPsiFileService.findScriptedVariable(file, valueOffset) { BY_NAME })

        // `BY_REFERENCE` 命中引用目标
        assertEquals("my_var", ParadoxPsiFileService.findScriptedVariable(file, refOffset) { BY_REFERENCE }?.name)

        // 组合标志与零标志
        assertEquals("my_var", ParadoxPsiFileService.findScriptedVariable(file, refOffset) { BY_NAME or BY_REFERENCE }?.name)
        assertNull(ParadoxPsiFileService.findScriptedVariable(file, nameOffset, 0))
    }

    @Test
    fun findScriptedVariable_wrongLanguage_returnsNull() {
        val locFile = myFixture.configureByText("test_l_english.yml", "l_english:\n k: \"v\"")
        assertNull(ParadoxPsiFileService.findScriptedVariable(locFile, 0))
        assertNull(ParadoxPsiFileService.findScriptedVariable(locFile, 0) { BY_NAME })
    }

    // endregion

    // region findDefinition & findDefinitionInjection

    @Test
    fun findDefinition_optionsAndBoundaries() {
        markFileInfo(ParadoxGameType.Stellaris, "common/named_items/00_named.txt")
        val file = myFixture.configureByText(
            "00_named.txt",
            """
            item_key = {
                title = "alpha"
                other = 1
            }
            """.trimIndent()
        )
        val typeKeyOffset = file.text.indexOf("item_key")
        val nameValueOffset = file.text.indexOf("alpha")
        val otherValueOffset = file.text.indexOf("1")

        // 负偏移与越界偏移
        assertNull(ParadoxPsiFileService.findDefinition(file, -1))
        assertNull(ParadoxPsiFileService.findDefinition(file, file.textLength + 10))

        // `DEFAULT` 在定义内部任意位置命中（PSI 名为属性键，`definitionInfo.name` 为 `name_field` 值）
        assertEquals("item_key", ParadoxPsiFileService.findDefinition(file, typeKeyOffset)?.name)
        assertEquals("alpha", ParadoxPsiFileService.findDefinition(file, typeKeyOffset)?.definitionInfo?.name)
        assertEquals("alpha", ParadoxPsiFileService.findDefinition(file, otherValueOffset)?.definitionInfo?.name)

        // `BY_TYPE_KEY` 仅命中类型键
        assertEquals("alpha", ParadoxPsiFileService.findDefinition(file, typeKeyOffset) { BY_TYPE_KEY }?.definitionInfo?.name)
        assertNull(ParadoxPsiFileService.findDefinition(file, nameValueOffset) { BY_TYPE_KEY })

        // `BY_NAME` 仅命中定义名字段值
        assertEquals("alpha", ParadoxPsiFileService.findDefinition(file, nameValueOffset) { BY_NAME }?.definitionInfo?.name)
        assertNull(ParadoxPsiFileService.findDefinition(file, typeKeyOffset) { BY_NAME })
        assertNull(ParadoxPsiFileService.findDefinition(file, otherValueOffset) { BY_NAME })

        // 错语言与零标志
        val csvFile = myFixture.configureByText("test.csv", "a;b")
        assertNull(ParadoxPsiFileService.findDefinition(csvFile, 0))
        assertNull(ParadoxPsiFileService.findDefinition(file, typeKeyOffset, 0))
    }

    @Test
    fun findDefinitionInjection_boundaries() {
        markFileInfo(ParadoxGameType.Stellaris, "common/simple_items/00_items.txt")
        val file = myFixture.configureByText(
            "00_items.txt",
            "simple_a = { flag = yes }"
        )
        assertNull(ParadoxPsiFileService.findDefinitionInjection(file, -1))
        assertNull(ParadoxPsiFileService.findDefinitionInjection(file, file.textLength + 10))
        // 非定义注入属性，默认模式返回 `null`
        assertNull(ParadoxPsiFileService.findDefinitionInjection(file, 0))
        // `BY_EXPRESSION` 命中定义候选属性键
        assertNotNull(ParadoxPsiFileService.findDefinitionInjection(file, 0) { BY_EXPRESSION })
        // 错语言返回 `null`
        val locFile = myFixture.configureByText("test_l_english.yml", "l_english:\n k: \"v\"")
        assertNull(ParadoxPsiFileService.findDefinitionInjection(locFile, 0))
    }

    // endregion

    // region findLocalisation & Localisation Sub-elements

    @Test
    fun findLocalisation_optionsAndBoundaries() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        val locFile = myFixture.configureByText(
            "test_l_english.yml",
            """
            l_english:
             greeting: "hello ${'$'}target${'$'}"
             target: "world"
            """.trimIndent()
        )
        val keyOffset = locFile.text.indexOf("greeting")
        val valueOffset = locFile.text.indexOf("hello")
        val refOffset = locFile.text.indexOf("\$target\$") + 1

        assertNull(ParadoxPsiFileService.findLocalisation(locFile, -1))
        assertNull(ParadoxPsiFileService.findLocalisation(locFile, locFile.textLength + 10))

        // `DEFAULT` 命中属性键和值
        assertEquals("greeting", ParadoxPsiFileService.findLocalisation(locFile, keyOffset)?.name)
        assertEquals("greeting", ParadoxPsiFileService.findLocalisation(locFile, valueOffset)?.name)

        // `BY_NAME` 仅命中键
        assertEquals("greeting", ParadoxPsiFileService.findLocalisation(locFile, keyOffset) { BY_NAME }?.name)
        assertNull(ParadoxPsiFileService.findLocalisation(locFile, valueOffset) { BY_NAME })

        // `BY_REFERENCE` 解析参数引用
        assertEquals("target", ParadoxPsiFileService.findLocalisation(locFile, refOffset) { BY_REFERENCE }?.name)

        // 错语言与零标志
        val scriptFile = myFixture.configureByText("test.txt", "a = 1")
        assertNull(ParadoxPsiFileService.findLocalisation(scriptFile, 0))
        assertNull(ParadoxPsiFileService.findLocalisation(locFile, keyOffset, 0))
    }

    @Test
    fun findLocalisationColorfulText_andLocale() {
        val locFile = myFixture.configureByText(
            "test_l_english.yml",
            """
            l_english:
             msg: "§Rred text§!"
            """.trimIndent()
        )
        val localeOffset = locFile.text.indexOf("l_english")
        val colorTokenOffset = locFile.text.indexOf("Rred")
        // 避开 `COLOR_TOKEN` 的紧邻右边界（`findElementAt` 在 `forward = null` 时会回退检查 `offset - 1`）
        val colorBodyOffset = locFile.text.indexOf("text")

        assertNull(ParadoxPsiFileService.findLocalisationLocale(locFile, -1))
        assertNull(ParadoxPsiFileService.findLocalisationLocale(locFile, localeOffset + 100))
        assertNotNull(ParadoxPsiFileService.findLocalisationLocale(locFile, localeOffset, fromNameToken = true))
        assertNotNull(ParadoxPsiFileService.findLocalisationLocale(locFile, localeOffset, fromNameToken = false))
        assertNull(ParadoxPsiFileService.findLocalisationLocale(locFile, colorBodyOffset, fromNameToken = true))

        assertNull(ParadoxPsiFileService.findLocalisationColorfulText(locFile, -1))
        assertNotNull(ParadoxPsiFileService.findLocalisationColorfulText(locFile, colorTokenOffset, fromNameToken = true))
        assertNull(ParadoxPsiFileService.findLocalisationColorfulText(locFile, colorBodyOffset, fromNameToken = true))
        assertNotNull(ParadoxPsiFileService.findLocalisationColorfulText(locFile, colorBodyOffset, fromNameToken = false))

        val scriptFile = myFixture.configureByText("test.txt", "a = 1")
        assertNull(ParadoxPsiFileService.findLocalisationLocale(scriptFile, 0))
        assertNull(ParadoxPsiFileService.findLocalisationColorfulText(scriptFile, 0))
    }

    // endregion

    // region Script, Localisation, CSV & Complex Expressions

    @Test
    fun findScriptProperty_andScriptExpression() {
        val file = myFixture.configureByText("test.txt", "foo = \"bar\"")
        val keyOffset = file.text.indexOf("foo")
        val valOffset = file.text.indexOf("bar")

        assertNull(ParadoxPsiFileService.findScriptProperty(file, -1))
        assertNull(ParadoxPsiFileService.findScriptProperty(file, file.textLength + 10))
        assertEquals("foo", ParadoxPsiFileService.findScriptProperty(file, keyOffset, fromToken = true)?.name)
        assertNull(ParadoxPsiFileService.findScriptProperty(file, valOffset, fromToken = true))
        assertEquals("foo", ParadoxPsiFileService.findScriptProperty(file, valOffset, fromToken = false)?.name)

        assertNull(ParadoxPsiFileService.findScriptExpression(file, -1))
        assertNull(ParadoxPsiFileService.findScriptExpression(file, file.textLength + 10))
        assertEquals("foo", ParadoxPsiFileService.findScriptExpression(file, keyOffset, fromToken = true)?.value)
        assertEquals("bar", ParadoxPsiFileService.findScriptExpression(file, valOffset, fromToken = true)?.value)

        val locFile = myFixture.configureByText("test_l_english.yml", "l_english:\n k: \"v\"")
        assertNull(ParadoxPsiFileService.findScriptProperty(locFile, 0))
        assertNull(ParadoxPsiFileService.findScriptExpression(locFile, 0))
    }

    @Test
    fun findLocalisationExpression_andCsvExpression_andComplexExpression() {
        val locFile = myFixture.configureByText(
            "test_l_english.yml",
            """
            l_english:
             msg: "[Root.GetName] ['civic:test'] ${'$'}param${'$'}"
            """.trimIndent()
        )
        val cmdOffset = locFile.text.indexOf("Root.GetName")
        val conceptOffset = locFile.text.indexOf("civic:test")
        val paramOffset = locFile.text.indexOf("param")

        assertNull(ParadoxPsiFileService.findLocalisationExpression(locFile, -1))
        assertNull(ParadoxPsiFileService.findLocalisationExpression(locFile, locFile.textLength + 10))
        assertEquals("Root.GetName", ParadoxPsiFileService.findLocalisationExpression(locFile, cmdOffset, fromToken = true)?.value)
        assertEquals("civic:test", ParadoxPsiFileService.findLocalisationExpression(locFile, conceptOffset, fromToken = true)?.value)
        // 普通参数不是复杂表达式
        assertNull(ParadoxPsiFileService.findLocalisationExpression(locFile, paramOffset))

        val csvFile = myFixture.configureByText("test.csv", "col1;col2")
        assertNull(ParadoxPsiFileService.findCsvExpression(csvFile, -1))
        assertNull(ParadoxPsiFileService.findCsvExpression(csvFile, csvFile.textLength + 10))
        assertEquals("col1", ParadoxPsiFileService.findCsvExpression(csvFile, 0, fromToken = true)?.value)

        val scriptFile = myFixture.configureByText("test.txt", "key = val")
        // `findExpressionForComplexExpression` 仅分派脚本与本地化语言
        assertNull(ParadoxPsiFileService.findExpressionForComplexExpression(scriptFile, -1))
        assertEquals("key", ParadoxPsiFileService.findExpressionForComplexExpression(scriptFile, 0)?.value)
        assertEquals("Root.GetName", ParadoxPsiFileService.findExpressionForComplexExpression(locFile, cmdOffset)?.value)
        assertNull(ParadoxPsiFileService.findExpressionForComplexExpression(csvFile, 0))
    }

    // endregion
}
