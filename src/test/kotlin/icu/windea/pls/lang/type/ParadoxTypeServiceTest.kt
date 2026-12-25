package icu.windea.pls.lang.type

import com.intellij.psi.PsiComment
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.csv.psi.ParadoxCsvColumn
import icu.windea.pls.localisation.psi.ParadoxLocalisationParameter
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.ParadoxLocalisationType
import icu.windea.pls.model.overrides.ParadoxOverrideStrategy
import icu.windea.pls.model.type.ParadoxType
import icu.windea.pls.script.psi.ParadoxScriptConditionParameter
import icu.windea.pls.script.psi.ParadoxScriptInlineMathNumber
import icu.windea.pls.script.psi.ParadoxScriptParameter
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptPropertyKey
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariable
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariableReference
import icu.windea.pls.script.psi.ParadoxScriptValue
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxTypeService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxTypeServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/type")
        markConfigDirectory("features/type/.config")
        initInjectedConfigGroups(project, gameType)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region isTypedElement & findTypedElements Tests

    @Test
    fun isTypedElement_nonParadoxAndIrrelevantElements_returnsFalseOrEmpty() {
        myFixture.configureByText("plain.cwt", "<caret>foo = bar")
        val cwtLeaf = myFixture.findElementAtCaret()!!
        Assert.assertFalse(ParadoxTypeService.isTypedElement(cwtLeaf))
        Assert.assertTrue(ParadoxTypeService.findTypedElements(cwtLeaf).isEmpty())

        markFileInfo(gameType, "common/simple_items/01_comment.txt")
        myFixture.configureByText("01_comment.txt", "# <caret>comment\na = 1")
        val comment = myFixture.findElementAtCaret()!!
        Assert.assertTrue(comment is PsiComment)
        Assert.assertTrue(ParadoxTypeService.findTypedElements(comment).isEmpty())

        markFileInfo(gameType, "common/simple_items/01_eq.txt")
        myFixture.configureByText("01_eq.txt", "a <caret>= 1")
        val eq = myFixture.findElementAtCaret()!!
        Assert.assertTrue(ParadoxTypeService.findTypedElements(eq).isEmpty())
    }

    @Test
    fun findTypedElements_scriptedVariableAndReferenceAndInlineMath_returnsTypedElement() {
        markFileInfo(gameType, "common/scripted_variables/01_vars.txt")
        myFixture.configureByText("01_vars.txt", "@<caret>my_var = 10")
        val svResults = ParadoxTypeService.findTypedElements(myFixture.findElementAtCaret()!!)
        Assert.assertEquals(1, svResults.size)
        Assert.assertTrue(svResults.single() is ParadoxScriptScriptedVariable)

        markFileInfo(gameType, "common/simple_items/01_ref.txt")
        myFixture.configureByText("01_ref.txt", "a = @<caret>my_var")
        val refResults = ParadoxTypeService.findTypedElements(myFixture.findElementAtCaret()!!)
        Assert.assertEquals(1, refResults.size)
        Assert.assertTrue(refResults.single() is ParadoxScriptScriptedVariableReference)

        markFileInfo(gameType, "common/simple_items/01_math.txt")
        myFixture.configureByText("01_math.txt", "a = @[ 1 + <caret>2 ]")
        val mathResults = ParadoxTypeService.findTypedElements(myFixture.findElementAtCaret()!!)
        Assert.assertEquals(1, mathResults.size)
        Assert.assertTrue(mathResults.single() is ParadoxScriptInlineMathNumber)
    }

    @Test
    fun findTypedElements_scriptParameter_distinguishesIdElementFromDollarBoundary() {
        markFileInfo(gameType, "common/simple_items/01_param.txt")
        myFixture.configureByText("01_param.txt", "a = prefix_\$PA<caret>RAM\$_suffix")
        val idLeaf = myFixture.findElementAtCaret()!!
        val parameter = idLeaf.parentOfType<ParadoxScriptParameter>()!!
        Assert.assertTrue(ParadoxTypeService.isTypedElement(parameter))
        Assert.assertTrue(ParadoxTypeService.isTypedElement(parameter, parameter.idElement))
        Assert.assertEquals(listOf(parameter), ParadoxTypeService.findTypedElements(idLeaf))

        // 光标位于 `$` 边界符时，不命中参数本身，而是回退到外层表达式节点
        markFileInfo(gameType, "common/simple_items/01_param_dollar.txt")
        myFixture.configureByText("01_param_dollar.txt", "a = prefix_<caret>\$PARAM\$_suffix")
        val dollarLeaf = myFixture.findElementAtCaret()!!
        val paramAtDollar = dollarLeaf.parentOfType<ParadoxScriptParameter>()!!
        Assert.assertFalse(ParadoxTypeService.isTypedElement(paramAtDollar, dollarLeaf))
        val dollarResults = ParadoxTypeService.findTypedElements(dollarLeaf)
        Assert.assertEquals(1, dollarResults.size)
        Assert.assertTrue(dollarResults.single() is ParadoxScriptValue)
    }

    @Test
    fun findTypedElements_scriptConditionParameter_distinguishesIdElementFromBoundary() {
        markFileInfo(gameType, "common/simple_items/01_cond_param.txt")
        myFixture.configureByText("01_cond_param.txt", "item = { [[CON<caret>D] flag = yes ] }")
        val idLeaf = myFixture.findElementAtCaret()!!
        val condParam = idLeaf.parentOfType<ParadoxScriptConditionParameter>()!!
        Assert.assertTrue(ParadoxTypeService.isTypedElement(condParam))
        Assert.assertTrue(ParadoxTypeService.isTypedElement(condParam, condParam.idElement))
        Assert.assertEquals(listOf(condParam), ParadoxTypeService.findTypedElements(idLeaf))

        // 光标位于 `[[` 边界符时，不应命中条件参数本身
        markFileInfo(gameType, "common/simple_items/01_cond_boundary.txt")
        myFixture.configureByText("01_cond_boundary.txt", "item = { <caret>[[COND] flag = yes ] }")
        val boundaryLeaf = myFixture.findElementAtCaret()!!
        Assert.assertFalse(ParadoxTypeService.isTypedElement(condParam, boundaryLeaf))
        Assert.assertFalse(ParadoxTypeService.findTypedElements(boundaryLeaf).contains(condParam))
    }

    @Test
    fun findTypedElements_localisationPropertyAndParameter_handlesBoundaries() {
        markFileInfo(gameType, "localisation/01_test_l_english.yml")
        myFixture.configureByText(
            "01_test_l_english.yml",
            $$"""
            l_english:
             <caret>my_key: "Hello $NAME$!"
            """.trimIndent(),
        )
        val propResults = ParadoxTypeService.findTypedElements(myFixture.findElementAtCaret()!!)
        Assert.assertEquals(1, propResults.size)
        Assert.assertTrue(propResults.single() is ParadoxLocalisationProperty)

        markFileInfo(gameType, "localisation/01_param_l_english.yml")
        myFixture.configureByText(
            "01_param_l_english.yml",
            $$"""
            l_english:
             my_key: "Hello $NA<caret>ME$!"
            """.trimIndent(),
        )
        val idLeaf = myFixture.findElementAtCaret()!!
        val locParam = idLeaf.parentOfType<ParadoxLocalisationParameter>()!!
        Assert.assertTrue(ParadoxTypeService.isTypedElement(locParam))
        Assert.assertEquals(listOf(locParam), ParadoxTypeService.findTypedElements(idLeaf))

        markFileInfo(gameType, "localisation/01_param_dollar_l_english.yml")
        myFixture.configureByText(
            "01_param_dollar_l_english.yml",
            $$"""
            l_english:
             my_key: "Hello <caret>$NAME$!"
            """.trimIndent(),
        )
        val dollarLeaf = myFixture.findElementAtCaret()!!
        val locParamAtDollar = dollarLeaf.parentOfType<ParadoxLocalisationParameter>()!!
        Assert.assertFalse(ParadoxTypeService.isTypedElement(locParamAtDollar, dollarLeaf))
        // 光标位于 `$` 边界符时，不命中参数本身，而是回退到外层本地化属性
        val dollarResults = ParadoxTypeService.findTypedElements(dollarLeaf)
        Assert.assertEquals(1, dollarResults.size)
        Assert.assertTrue(dollarResults.single() is ParadoxLocalisationProperty)
    }

    // endregion

    // region findTypeDeclarations Tests

    @Test
    fun findTypeDeclarations_singleTypeAndPropertyKey_returnsTypeConfigElement() {
        markFileInfo(gameType, "common/simple_items/01_single.txt")
        myFixture.configureByText("01_single.txt", "<caret>item_a = { flag = yes }")
        val key = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptPropertyKey>()!!
        val property = key.parentOfType<ParadoxScriptProperty>()!!

        val fromProperty = ParadoxTypeService.findTypeDeclarations(property)
        val fromKey = ParadoxTypeService.findTypeDeclarations(key)
        Assert.assertEquals(1, fromProperty.size)
        Assert.assertEquals(fromProperty, fromKey)
    }

    @Test
    fun findTypeDeclarations_withSubtype_returnsTypeAndSubtypeConfigElements() {
        markFileInfo(gameType, "common/typed_items/01_sub.txt")
        myFixture.configureByText(
            "01_sub.txt",
            """
            <caret>item_special = {
                is_special = yes
            }
            """.trimIndent(),
        )
        val property = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptProperty>()!!
        val declarations = ParadoxTypeService.findTypeDeclarations(property)

        Assert.assertEquals(2, declarations.size)
    }

    @Test
    fun findTypeDeclarations_definitionNameValue_backtracksToParentDefinition() {
        markFileInfo(gameType, "common/named_items/01_named.txt")
        myFixture.configureByText(
            "01_named.txt",
            """
            raw_key = {
                title = <caret>my_named_item
            }
            """.trimIndent(),
        )
        val value = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptValue>()!!
        val definition = value.parentOfType<ParadoxScriptProperty>()!!.parentOfType<ParadoxScriptProperty>()!!
        val fromValue = ParadoxTypeService.findTypeDeclarations(value)
        val fromDefinition = ParadoxTypeService.findTypeDeclarations(definition)

        Assert.assertEquals(1, fromValue.size)
        Assert.assertEquals(fromDefinition, fromValue)
    }

    @Test
    fun findTypeDeclarations_complexEnumInScriptAndCsv_returnsComplexEnumConfigElement() {
        markFileInfo(gameType, "common/ce_items/01_ce.txt")
        myFixture.configureByText(
            "01_ce.txt",
            """
            <caret>my_enum_val = {
                value = 1
            }
            """.trimIndent(),
        )
        val key = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptPropertyKey>()!!
        val fromScript = ParadoxTypeService.findTypeDeclarations(key)
        Assert.assertEquals(1, fromScript.size)

        markFileInfo(gameType, "common/csv_items/01_ce.csv")
        myFixture.configureByText(
            "01_ce.csv",
            """
            id;count;enum_col
            row_1;1;<caret>csv_enum_val
            """.trimIndent(),
        )
        val column = myFixture.findElementAtCaret()!!.parentOfType<ParadoxCsvColumn>()!!
        val fromCsv = ParadoxTypeService.findTypeDeclarations(column)
        Assert.assertEquals(1, fromCsv.size)
    }

    @Test
    fun findTypeDeclarations_unrelatedElements_returnsEmpty() {
        markFileInfo(gameType, "common/untyped/01_plain.txt")
        myFixture.configureByText("01_plain.txt", "<caret>foo = bar")
        val property = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptProperty>()!!
        Assert.assertTrue(ParadoxTypeService.findTypeDeclarations(property).isEmpty())

        markFileInfo(gameType, "localisation/01_untyped_l_english.yml")
        myFixture.configureByText("01_untyped_l_english.yml", "l_english:\n <caret>loc_key: \"text\"")
        val loc = myFixture.findElementAtCaret()!!.parentOfType<ParadoxLocalisationProperty>()!!
        Assert.assertTrue(ParadoxTypeService.findTypeDeclarations(loc).isEmpty())
    }

    // endregion

    // region getConfigExpression Tests

    @Test
    fun getConfigExpression_scriptKeyAndValue_joinsMatchedExpressions() {
        markFileInfo(gameType, "common/simple_items/01_cfg.txt")
        myFixture.configureByText(
            "01_cfg.txt",
            """
            item_a = {
                <caret>amount = 5
            }
            """.trimIndent(),
        )
        val key = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptPropertyKey>()!!
        val value = key.parentOfType<ParadoxScriptProperty>()!!.propertyValue!!

        Assert.assertEquals("amount | amount", ParadoxTypeService.getConfigExpression(key))
        Assert.assertEquals("int | float", ParadoxTypeService.getConfigExpression(value))
    }

    @Test
    fun getConfigExpression_unmatchedScriptAndCsv_returnsNullOrColumnExpression() {
        markFileInfo(gameType, "common/simple_items/01_unmatched.txt")
        myFixture.configureByText(
            "01_unmatched.txt",
            """
            item_a = {
                <caret>unknown_key = yes
            }
            """.trimIndent(),
        )
        val unknownKey = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptPropertyKey>()!!
        Assert.assertNull(ParadoxTypeService.getConfigExpression(unknownKey))

        markFileInfo(gameType, "common/csv_items/01_cfg.csv")
        myFixture.configureByText(
            "01_cfg.csv",
            """
            id;<caret>count;enum_col
            row_1;42;foo
            """.trimIndent(),
        )
        val headerCol = myFixture.findElementAtCaret()!!.parentOfType<ParadoxCsvColumn>()!!
        Assert.assertEquals("count", ParadoxTypeService.getConfigExpression(headerCol))

        markFileInfo(gameType, "common/csv_items/01_cfg_val.csv")
        myFixture.configureByText(
            "01_cfg_val.csv",
            """
            id;count;enum_col
            row_1;<caret>42;foo
            """.trimIndent(),
        )
        val matchedCol = myFixture.findElementAtCaret()!!.parentOfType<ParadoxCsvColumn>()!!
        Assert.assertEquals("int", ParadoxTypeService.getConfigExpression(matchedCol))

        markFileInfo(gameType, "common/csv_items/01_cfg_bad.csv")
        myFixture.configureByText(
            "01_cfg_bad.csv",
            """
            id;count;enum_col
            row_1;<caret>not_an_int;foo
            """.trimIndent(),
        )
        val unmatchedCol = myFixture.findElementAtCaret()!!.parentOfType<ParadoxCsvColumn>()!!
        Assert.assertNull(ParadoxTypeService.getConfigExpression(unmatchedCol))
    }

    // endregion

    // region getScopeContext Tests

    @Test
    fun getScopeContext_supportedAndUnsupportedElements_returnsExpectedResult() {
        markFileInfo(gameType, "common/simple_items/01_scope.txt")
        myFixture.configureByText(
            "01_scope.txt",
            """
            item_a = {
                effect_block = {
                    <caret>country_flag = yes
                }
            }
            """.trimIndent(),
        )
        val key = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptPropertyKey>()!!
        val effectBlockValue = key.parentOfType<ParadoxScriptProperty>()!!.parentOfType<ParadoxScriptValue>()!!

        val keyScopeContext = ParadoxTypeService.getScopeContext(key)
        Assert.assertNotNull(keyScopeContext)
        Assert.assertEquals("country", keyScopeContext!!.scope.id)

        val blockScopeContext = ParadoxTypeService.getScopeContext(effectBlockValue)
        Assert.assertNotNull(blockScopeContext)
        Assert.assertEquals("country", blockScopeContext!!.scope.id)

        // 不支持作用域上下文的普通字段应返回 null
        markFileInfo(gameType, "common/simple_items/01_no_scope.txt")
        myFixture.configureByText(
            "01_no_scope.txt",
            """
            item_a = {
                <caret>flag = yes
            }
            """.trimIndent(),
        )
        val plainKey = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptPropertyKey>()!!
        Assert.assertNull(ParadoxTypeService.getScopeContext(plainKey))

        // 非属性键/非值元素应返回 null
        markFileInfo(gameType, "common/scripted_variables/01_var_scope.txt")
        myFixture.configureByText("01_var_scope.txt", "<caret>@v = 1")
        val sv = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptScriptedVariable>()!!
        Assert.assertNull(ParadoxTypeService.getScopeContext(sv))
    }

    // endregion

    // region Other Metadata Methods Tests

    @Test
    fun metadataMethods_returnExpectedValues() {
        markFileInfo(gameType, "common/simple_items/01_meta.txt")
        myFixture.configureByText("01_meta.txt", "<caret>item_meta = { flag = yes }")
        val key = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptPropertyKey>()!!
        val property = key.parentOfType<ParadoxScriptProperty>()!!

        Assert.assertEquals("item_meta", ParadoxTypeService.getName(key))
        Assert.assertEquals("item_meta", ParadoxTypeService.getName(property))
        Assert.assertEquals("simple_item", ParadoxTypeService.getDefinitionType(key))
        Assert.assertEquals("simple_item", ParadoxTypeService.getDefinitionType(property))
        Assert.assertEquals("item_meta", ParadoxTypeService.getExpression(key))
        Assert.assertEquals(ParadoxOverrideStrategy.FIOS, ParadoxTypeService.getOverrideStrategy(key))
        Assert.assertEquals(ParadoxType.String, ParadoxTypeService.getType(key))

        markFileInfo(gameType, "localisation/01_meta_l_english.yml")
        myFixture.configureByText("01_meta_l_english.yml", "l_english:\n <caret>my_loc: \"hi\"")
        val loc = myFixture.findElementAtCaret()!!.parentOfType<ParadoxLocalisationProperty>()!!
        Assert.assertEquals("my_loc", ParadoxTypeService.getName(loc))
        Assert.assertEquals(ParadoxLocalisationType.Normal, ParadoxTypeService.getLocalisationType(loc))
        Assert.assertNull(ParadoxTypeService.getDefinitionType(loc))
    }

    // endregion
}
