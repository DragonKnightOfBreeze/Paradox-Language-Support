package icu.windea.pls.lang.psi

import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.core.sequences.forward
import icu.windea.pls.csv.psi.ParadoxCsvColumn
import icu.windea.pls.csv.psi.ParadoxCsvFile
import icu.windea.pls.localisation.psi.ParadoxLocalisationExpressionElement
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.constants.ChronicleStrings
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptValue
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.math.BigDecimal

/**
 * 覆盖 `icu.windea.pls.lang.psi.ParadoxPsiExtensions` 中的值求值、格式化、谓词与成员序列扩展方法。
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxPsiExtensionsTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun propertyValue(text: String, key: String): ParadoxScriptValue {
        val file = myFixture.configureByText("test.txt", text) as ParadoxScriptFile
        return PsiTreeUtil.findChildrenOfType(file, ParadoxScriptProperty::class.java)
            .first { it.name == key }
            .propertyValue!!
    }

    // region Value & Numeric & Boolean Evaluators

    @Test
    fun booleanValue_strictAndLenientAndResolved() {
        val text = """
            @flag = yes
            b_yes = yes
            b_no = no
            b_ref = @flag
            b_str = "yes"
            b_num = 1
        """.trimIndent()
        markFileInfo(ParadoxGameType.Stellaris, "common/test/00_bool.txt")
        val file = myFixture.configureByText("00_bool.txt", text) as ParadoxScriptFile
        val props = PsiTreeUtil.findChildrenOfType(file, ParadoxScriptProperty::class.java).associateBy { it.name }

        assertEquals(true, props["b_yes"]!!.propertyValue!!.booleanValue())
        assertEquals(false, props["b_no"]!!.propertyValue!!.booleanValue())
        assertEquals(true, props["b_ref"]!!.propertyValue!!.booleanValue(resolve = true, strict = true))
        // `resolve = false` 时变量引用本身不是 `ParadoxScriptBoolean`
        assertNull(props["b_ref"]!!.propertyValue!!.booleanValue(resolve = false, strict = true))
        assertEquals(true, props["b_ref"]!!.propertyValue!!.booleanValue(resolve = false, strict = false))
        // 非严格模式下非布尔元素返回 `true`
        assertEquals(true, props["b_str"]!!.propertyValue!!.booleanValue(strict = false))
        assertNull(props["b_str"]!!.propertyValue!!.booleanValue(strict = true))
        assertNull(props["b_num"]!!.propertyValue!!.booleanValue(strict = true))
    }

    @Test
    fun numberIntFloatStringValue_strictAndLenientAndInvalid() {
        val text = """
            @num = 12
            i_val = 7
            f_val = 3.75
            s_num = "42"
            s_bad = "abc"
            r_num = @num
            b_val = { k = 1 }
        """.trimIndent()
        markFileInfo(ParadoxGameType.Stellaris, "common/test/00_num.txt")
        val file = myFixture.configureByText("00_num.txt", text) as ParadoxScriptFile
        val props = PsiTreeUtil.findChildrenOfType(file, ParadoxScriptProperty::class.java).associateBy { it.name }

        // `numberValue`
        assertEquals(BigDecimal("7"), props["i_val"]!!.propertyValue!!.numberValue())
        assertEquals(BigDecimal("3.75"), props["f_val"]!!.propertyValue!!.numberValue())
        assertEquals(BigDecimal("42"), props["s_num"]!!.propertyValue!!.numberValue(strict = false))
        assertNull(props["s_num"]!!.propertyValue!!.numberValue(strict = true))
        assertNull(props["s_bad"]!!.propertyValue!!.numberValue())
        assertEquals(BigDecimal("12"), props["r_num"]!!.propertyValue!!.numberValue())
        assertNull(props["b_val"]!!.propertyValue!!.numberValue())

        // `intValue`
        assertEquals(7, props["i_val"]!!.propertyValue!!.intValue(strict = true))
        assertEquals(3, props["f_val"]!!.propertyValue!!.intValue(strict = false))
        assertNull(props["f_val"]!!.propertyValue!!.intValue(strict = true))
        assertEquals(42, props["s_num"]!!.propertyValue!!.intValue(strict = false))
        assertNull(props["s_bad"]!!.propertyValue!!.intValue())

        // `floatValue`
        assertEquals(3.75f, props["f_val"]!!.propertyValue!!.floatValue(strict = true))
        assertEquals(7.0f, props["i_val"]!!.propertyValue!!.floatValue(strict = false))
        assertNull(props["i_val"]!!.propertyValue!!.floatValue(strict = true))
        assertEquals(42.0f, props["s_num"]!!.propertyValue!!.floatValue(strict = false))
        assertNull(props["s_bad"]!!.propertyValue!!.floatValue())

        // `stringValue`
        assertEquals("42", props["s_num"]!!.propertyValue!!.stringValue(strict = true))
        assertEquals("7", props["i_val"]!!.propertyValue!!.stringValue(strict = false))
        assertNull(props["i_val"]!!.propertyValue!!.stringValue(strict = true))
        assertNull(props["b_val"]!!.propertyValue!!.stringValue())
    }

    @Test
    fun colorValue_andInlineMathValue() {
        val colorVal = propertyValue("c = rgb { 255 128 0 }\nnot_c = 1", "c")
        val color = colorVal.colorValue()
        assertNotNull(color)
        assertEquals(255, color!!.red)
        assertEquals(128, color.green)
        assertEquals(0, color.blue)
        assertNull(propertyValue("c = rgb { 255 128 0 }\nnot_c = 1", "not_c").colorValue())

        val mathOk = propertyValue("m = @[ 1 + 2 * 3 ]", "m")
        assertEquals("7", mathOk.inlineMathValue()?.formatted())

        // 除零或语法错误安全返回 `null`
        val mathDivZero = propertyValue("m = @[ 1 / 0 ]", "m")
        assertNull(mathDivZero.inlineMathValue())
        val mathInvalid = propertyValue("m = @[ 1 + ]", "m")
        assertNull(mathInvalid.inlineMathValue())
        assertNull(propertyValue("m = 5", "m").inlineMathValue())
    }

    @Test
    fun formattedValue_scriptAndCsv() {
        val text = """
            m = @[ 1 + 2 ]
            s_plain = hello
            s_space = "hello world"
        """.trimIndent()
        val file = myFixture.configureByText("test.txt", text) as ParadoxScriptFile
        val props = PsiTreeUtil.findChildrenOfType(file, ParadoxScriptProperty::class.java).associateBy { it.name }

        assertEquals("@[ 1 + 2 ]", props["m"]!!.propertyValue!!.formattedValue(detail = true))
        assertEquals(ChronicleStrings.inlineMathFolder, props["m"]!!.propertyValue!!.formattedValue(detail = false))
        assertEquals("hello", props["s_plain"]!!.propertyValue!!.formattedValue())
        assertEquals("\"hello world\"", props["s_space"]!!.propertyValue!!.formattedValue())

        val csvFile = myFixture.configureByText("test.csv", "a;;\"c;d\"") as ParadoxCsvFile
        val cols = PsiTreeUtil.findChildrenOfType(csvFile, ParadoxCsvColumn::class.java).toList()
        assertEquals("a", cols[0].formattedValue())
        assertEquals("", cols[1].formattedValue())
        assertEquals("\"c;d\"", cols[2].formattedValue())
    }

    @Test
    fun resolved_unresolvedVariableReturnsNull() {
        val v = propertyValue("k = @missing_var", "k")
        assertNull(v.resolved())
        assertNull(v.value(resolve = true))
        assertEquals("@missing_var", v.value(resolve = false))
    }

    // endregion

    // region Predicates

    @Test
    fun predicates_literalAndLocalisationComplexExpression() {
        assertTrue(propertyValue("k = foo", "k").isResolvableLiteralExpression())
        assertTrue(propertyValue("k = 42", "k").isResolvableLiteralExpression())
        assertFalse(propertyValue("k = yes", "k").isResolvableLiteralExpression())
        assertFalse(propertyValue("k = { a = 1 }", "k").isResolvableLiteralExpression())

        val locFile = myFixture.configureByText(
            "test_l_english.yml",
            """
            l_english:
             msg: "[Root.GetName] ['civic:test'] ['plain_concept'] ${'$'}param${'$'}"
            """.trimIndent()
        ) as ParadoxLocalisationFile
        val exprs = PsiTreeUtil.findChildrenOfType(locFile, ParadoxLocalisationExpressionElement::class.java).toList()
        val cmd = exprs.first { it.value == "Root.GetName" }
        val conceptStrict = exprs.first { it.value == "civic:test" }
        val conceptPlain = exprs.first { it.value == "plain_concept" }

        assertTrue(cmd.isCommandExpression())
        assertTrue(cmd.isComplexExpression())
        assertFalse(cmd.isDatabaseObjectExpression())

        assertTrue(conceptStrict.isDatabaseObjectExpression(strict = true))
        assertTrue(conceptStrict.isComplexExpression())
        assertTrue(conceptPlain.isDatabaseObjectExpression(strict = false))
        assertFalse(conceptPlain.isDatabaseObjectExpression(strict = true))
        assertTrue(conceptPlain.isComplexExpression())
    }

    // endregion

    // region Sequence Builders (members / properties / values)

    @Test
    fun membersPropertiesValues_defaultReverseAndEmpty() {
        val file = myFixture.configureByText(
            "test.txt",
            """
            a = 1
            val1
            b = 2
            val2
            """.trimIndent()
        ) as ParadoxScriptFile

        assertEquals(4, file.members().toList().size)
        assertEquals(listOf("a", "b"), file.properties().map { it.name }.toList())
        assertEquals(listOf("val1", "val2"), file.values().map { it.value }.toList())
        assertEquals(listOf("b", "a"), file.properties().apply { context.forward = false }.map { it.name }.toList())

        val emptyFile = myFixture.configureByText("empty.txt", "") as ParadoxScriptFile
        assertTrue(emptyFile.members().toList().isEmpty())
        assertTrue(emptyFile.properties().toList().isEmpty())
        assertTrue(emptyFile.values().toList().isEmpty())
    }

    @Test
    fun membersPropertiesValues_conditionalOption() {
        val file = myFixture.configureByText(
            "test.txt",
            """
            a = 1
            [[PARAM]
                b = 2
                nested_val
            ]
            """.trimIndent()
        ) as ParadoxScriptFile

        assertEquals(listOf("a"), file.properties(conditional = false).map { it.name }.toList())
        assertEquals(listOf("a", "b"), file.properties(conditional = true).map { it.name }.toList())
        assertEquals(listOf("nested_val"), file.values(conditional = true).map { it.value }.toList())
    }

    // endregion
}
