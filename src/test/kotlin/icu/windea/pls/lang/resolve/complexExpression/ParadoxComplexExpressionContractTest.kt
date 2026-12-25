package icu.windea.pls.lang.resolve.complexExpression

import com.intellij.openapi.util.TextRange
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.TestDataPath
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.config.config.CwtValueConfig
import icu.windea.pls.lang.psi.ParadoxExpressionElement
import icu.windea.pls.lang.resolve.complexExpression.attributes.ParadoxComplexExpressionAttributesEvaluator
import icu.windea.pls.lang.resolve.complexExpression.util.ParadoxComplexExpressionErrors
import icu.windea.pls.csv.psi.ParadoxCsvColumn
import icu.windea.pls.csv.psi.ParadoxCsvFile
import icu.windea.pls.localisation.psi.ParadoxLocalisationCommandText
import icu.windea.pls.localisation.psi.ParadoxLocalisationConceptName
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptElementFactory
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 验证 [ParadoxComplexExpression] 统一分派入口、`getErrors` / `getAllErrors` / `getAllReferences` 契约以及真实表达式的综合属性评估。
 *
 * @see ParadoxComplexExpression
 * @see ParadoxComplexExpressionBase
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxComplexExpressionContractTest : ParadoxComplexExpressionTest() {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markConfigDirectory("features/complexExpression/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun scriptValueElement(text: String): ParadoxExpressionElement {
        return ParadoxScriptElementFactory.createValueFromText(project, text)
    }

    // region Unified Dispatch: resolveByConfig & resolve

    @Test
    fun resolveByConfig_dispatchesAllSupportedTypes() {
        val cg = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)

        assertTrue(ParadoxComplexExpression.resolveByConfig("root.owner", cg, CwtValueConfig.mock(cg, "scope_field")) is ParadoxScopeFieldExpression)
        assertTrue(ParadoxComplexExpression.resolveByConfig("root.var", cg, CwtValueConfig.mock(cg, "value_field")) is ParadoxValueFieldExpression)
        assertTrue(ParadoxComplexExpression.resolveByConfig("root.var", cg, CwtValueConfig.mock(cg, "variable_field")) is ParadoxVariableFieldExpression)
        assertTrue(ParadoxComplexExpression.resolveByConfig("Root.GetName", cg, CwtValueConfig.mock(cg, $$"$command")) is ParadoxCommandExpression)
        assertTrue(ParadoxComplexExpression.resolveByConfig("some_var@root", cg, CwtValueConfig.mock(cg, "value[variable]")) is ParadoxDynamicValueExpression)
        assertTrue(ParadoxComplexExpression.resolveByConfig("my_sv|PARAM|1|", cg, CwtValueConfig.mock(cg, $$"$script_value_reference")) is ParadoxScriptValueReferenceExpression)
        assertTrue(ParadoxComplexExpression.resolveByConfig("NS|VAR", cg, CwtValueConfig.mock(cg, $$"$define_reference")) is ParadoxDefineReferenceExpression)
        assertTrue(ParadoxComplexExpression.resolveByConfig("NS|ARR|0", cg, CwtValueConfig.mock(cg, $$"$array_define_reference")) is ParadoxArrayDefineReferenceExpression)
        assertTrue(ParadoxComplexExpression.resolveByConfig("tag1,tag2", cg, CwtValueConfig.mock(cg, $$"$tags[tag]")) is ParadoxTagsExpression)
        assertTrue(ParadoxComplexExpression.resolveByConfig("civic:some_civic", cg, CwtValueConfig.mock(cg, $$"$database_object")) is ParadoxDatabaseObjectExpression)
        assertTrue(ParadoxComplexExpression.resolveByConfig("{<adj> Noun}", cg, CwtValueConfig.mock(cg, "name_format[empire]")) is ParadoxNameFormatExpression)
        assertTrue(ParadoxComplexExpression.resolveByConfig("job_soldier_add", cg, CwtValueConfig.mock(cg, "job_<job>_add")) is ParadoxTemplateExpression)
    }

    @Test
    fun resolveByConfig_unsupportedAndEmptyAndRange() {
        val cg = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)

        // 不支持的数据类型返回 `null`
        assertNull(ParadoxComplexExpression.resolveByConfig("123", cg, CwtValueConfig.mock(cg, "int")))
        assertNull(ParadoxComplexExpression.resolveByConfig("yes", cg, CwtValueConfig.mock(cg, "bool")))
        assertNull(ParadoxComplexExpression.resolveByConfig("abc", cg, CwtValueConfig.mock(cg, "scalar")))

        // 完整模式下空字符串返回 `null`
        assertNull(ParadoxComplexExpression.resolveByConfig("", cg, CwtValueConfig.mock(cg, "scope_field")))

        // 非完整模式下空字符串返回空错误结构
        val incompleteEmpty = markIncomplete(true) {
            ParadoxComplexExpression.resolveByConfig("", cg, CwtValueConfig.mock(cg, "scope_field"))
        }
        assertTrue(incompleteEmpty is ParadoxScopeFieldExpression)

        // 自定义非零偏移 `TextRange` 保持在结果 `rangeInExpression` 中
        val customRange = TextRange.create(5, 11)
        val ranged = ParadoxComplexExpression.resolveByConfig("NS|VAR", customRange, cg, CwtValueConfig.mock(cg, $$"$define_reference"))
        assertEquals(customRange, ranged?.rangeInExpression)
    }

    @Test
    fun resolve_localisationElementDispatch() {
        val cg = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val locFile = myFixture.configureByText(
            "contract_l_english.yml",
            """
            l_english:
             msg: "[Root.GetName] ['civic:some_civic'] ['plain_concept'] ${'$'}param${'$'}"
            """.trimIndent()
        ) as ParadoxLocalisationFile

        val cmdEl = PsiTreeUtil.findChildOfType(locFile, ParadoxLocalisationCommandText::class.java)!!
        val concepts = PsiTreeUtil.findChildrenOfType(locFile, ParadoxLocalisationConceptName::class.java).toList()
        val strictConceptEl = concepts.first { it.value.contains(':') }
        val plainConceptEl = concepts.first { !it.value.contains(':') }
        val csvFile = myFixture.configureByText("other.csv", "col1;col2") as ParadoxCsvFile
        val csvColEl = PsiTreeUtil.findChildOfType(csvFile, ParadoxCsvColumn::class.java)!!

        assertTrue(ParadoxComplexExpression.resolve(cmdEl, cg) is ParadoxCommandExpression)
        assertTrue(ParadoxComplexExpression.resolve(strictConceptEl, cg) is ParadoxDatabaseObjectExpression)
        assertNull(ParadoxComplexExpression.resolve(plainConceptEl, cg))
        assertNull(ParadoxComplexExpression.resolve(csvColEl, cg))
    }

    @Test
    fun resolve_scriptElementWithoutMatchingConfig_returnsNull() {
        val cg = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val el = scriptValueElement("unconfigured_value")
        assertNull(ParadoxComplexExpression.resolve(el, cg))
    }

    // endregion

    // region Errors & References Contracts

    @Test
    fun defineReference_errorsAndReferences() {
        val cg = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)

        val valid = ParadoxDefineReferenceExpression.resolve("NS|VAR", null, cg)!!
        val el = scriptValueElement("\"NS|VAR\"")
        assertTrue(valid.getErrors(el).isEmpty())
        val refs = valid.getAllReferences(el)
        assertEquals(2, refs.size)
        assertTrue(refs.all { it.rangeInElement.startOffset >= 1 })

        // 参数化标识符视为合法语法
        val paramValid = ParadoxDefineReferenceExpression.resolve("NS|\$PARAM\$", null, cg)!!
        assertTrue(paramValid.getErrors().isEmpty())

        // 缺少变量名 -> `MALFORMED_DEFINE_REFERENCE_EXPRESSION`
        val malformed = ParadoxDefineReferenceExpression.resolve("NS|", null, cg)!!
        assertTrue(malformed.getErrors().any { it.code == ParadoxComplexExpressionErrors.MALFORMED_DEFINE_REFERENCE_EXPRESSION })
    }

    @Test
    fun arrayDefineReference_errorsAndReferences() {
        val cg = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)

        val valid = ParadoxArrayDefineReferenceExpression.resolve("NS|ARR|0", null, cg)!!
        assertTrue(valid.getErrors().isEmpty())
        val el = scriptValueElement("\"NS|ARR|0\"")
        assertEquals(2, valid.getAllReferences(el).size)

        // 参数化变量名 + 合法整数索引
        val paramValid = ParadoxArrayDefineReferenceExpression.resolve("NS|\$ARR\$|2", null, cg)!!
        assertTrue(paramValid.getErrors().isEmpty())

        // 非整数索引 -> `ARRAY_DEFINE_REFERENCE_INDEX`
        val nonInt = ParadoxArrayDefineReferenceExpression.resolve("NS|ARR|foo", null, cg)!!
        assertTrue(nonInt.getErrors().any { it.code == ParadoxComplexExpressionErrors.ARRAY_DEFINE_REFERENCE_INDEX })

        // 负索引 -> `ARRAY_DEFINE_REFERENCE_INDEX`
        val negIndex = ParadoxArrayDefineReferenceExpression.resolve("NS|ARR|-1", null, cg)!!
        assertTrue(negIndex.getErrors().any { it.code == ParadoxComplexExpressionErrors.ARRAY_DEFINE_REFERENCE_INDEX })

        // 残缺空索引 -> 同时包含格式错误与索引错误
        val trailingPipe = ParadoxArrayDefineReferenceExpression.resolve("NS|ARR|", null, cg)!!
        val trailingCodes = trailingPipe.getErrors().map { it.code }.toSet()
        assertTrue(ParadoxComplexExpressionErrors.MALFORMED_ARRAY_DEFINE_REFERENCE_EXPRESSION in trailingCodes)
        assertTrue(ParadoxComplexExpressionErrors.ARRAY_DEFINE_REFERENCE_INDEX in trailingCodes)
    }

    @Test
    fun databaseObject_errorsAndReferences() {
        val cg = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)

        val twoSeg = ParadoxDatabaseObjectExpression.resolve("civic:some_civic", null, cg)!!
        assertTrue(twoSeg.getErrors().isEmpty())
        val el2 = scriptValueElement("\"civic:some_civic\"")
        assertEquals(2, twoSeg.getAllReferences(el2).size)

        val threeSeg = ParadoxDatabaseObjectExpression.resolve("civic:some_civic:some_swapped", null, cg)!!
        assertTrue(threeSeg.getErrors().isEmpty())
        val el3 = scriptValueElement("\"civic:some_civic:some_swapped\"")
        assertEquals(3, threeSeg.getAllReferences(el3).size)

        // 参数化数据库对象
        val param = ParadoxDatabaseObjectExpression.resolve("civic:\$CIVIC\$", null, cg)!!
        assertTrue(param.getErrors().isEmpty())

        // 残缺对象 -> `MALFORMED_DATABASE_OBJECT_EXPRESSION`
        val malformed = ParadoxDatabaseObjectExpression.resolve("civic:", null, cg)!!
        assertTrue(malformed.getErrors().any { it.code == ParadoxComplexExpressionErrors.MALFORMED_DATABASE_OBJECT_EXPRESSION })
    }

    @Test
    fun tags_errorsForNegationAndQuotes() {
        val cg = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)

        val nonConditionConfig = CwtValueConfig.mock(cg, $$"$tags[tag]")
        val conditionConfig = CwtValueConfig.mock(cg, $$"$tags_condition[tag]")

        val unquotedEl = scriptValueElement("tag1,tag2")
        val quotedEl = scriptValueElement("\"tag1,tag2\"")

        val tagsUnquoted = ParadoxTagsExpression.resolve("tag1,tag2", null, cg, nonConditionConfig)!!
        assertTrue(tagsUnquoted.getErrors(unquotedEl).any { it.code == ParadoxComplexExpressionErrors.EXPRESSION_NOT_QUOTED })
        assertTrue(tagsUnquoted.getErrors(quotedEl).none { it.code == ParadoxComplexExpressionErrors.EXPRESSION_NOT_QUOTED })

        val negatedNonCond = ParadoxTagsExpression.resolve("tag1,not(tag2)", null, cg, nonConditionConfig)!!
        assertTrue(negatedNonCond.getErrors(quotedEl).any { it.code == ParadoxComplexExpressionErrors.NEGATED_TAG })

        val negatedCond = ParadoxTagsExpression.resolve("tag1,not(tag2)", null, cg, conditionConfig)!!
        assertTrue(negatedCond.getErrors(quotedEl).none { it.code == ParadoxComplexExpressionErrors.NEGATED_TAG })

        // 含非法 token -> `MALFORMED_TAGS_EXPRESSION`
        val malformed = ParadoxTagsExpression.resolve("bad!", null, cg, nonConditionConfig)!!
        assertTrue(malformed.getErrors().any { it.code == ParadoxComplexExpressionErrors.MALFORMED_TAGS_EXPRESSION })
    }

    @Test
    fun commandAndScope_getAllErrorsIncludesUnresolvedAndReferences() {
        val cg = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)

        val badScope = ParadoxScopeFieldExpression.resolve("root.unknown_scope_xyz", null, cg)!!
        val scopeAllErrors = badScope.getAllErrors()
        assertTrue(scopeAllErrors.isNotEmpty())
        assertTrue(scopeAllErrors.size >= badScope.getErrors().size)

        val cmd = ParadoxCommandExpression.resolve("Root.Owner.event_target:some_target.var", null, cg)!!
        val locFile = myFixture.configureByText("refs_l_english.yml", "l_english:\n k: \"[Root.Owner.event_target:some_target.var]\"") as ParadoxLocalisationFile
        val cmdEl = PsiTreeUtil.findChildOfType(locFile, ParadoxLocalisationCommandText::class.java)!!
        val refs = cmd.getAllReferences(cmdEl)
        assertTrue(refs.isNotEmpty())
        assertTrue(refs.all { it.rangeInElement.startOffset >= 0 && it.rangeInElement.endOffset <= cmdEl.textLength })
    }

    // endregion

    // region Attributes Integration Check

    @Test
    fun attributesEvaluator_onResolvedCommandExpressions() {
        val cg = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val evaluator = ParadoxComplexExpressionAttributesEvaluator.DEFAULT

        val staticCmd = ParadoxCommandExpression.resolve("Root.Owner.GetName", null, cg)!!
        val staticAttrs = evaluator.evaluate(staticCmd)
        assertFalse(staticAttrs.dynamicDataInvolved)
        assertFalse(staticAttrs.lenientDynamicDataInvolved)

        val strictDynamicCmd = ParadoxCommandExpression.resolve("Root.event_target:some_target.GetName", null, cg)!!
        val strictAttrs = evaluator.evaluate(strictDynamicCmd)
        assertTrue(strictAttrs.dynamicDataInvolved)
        assertFalse(strictAttrs.lenientDynamicDataInvolved)

        val lenientDynamicCmd = ParadoxCommandExpression.resolve("Root.Owner.event_target:some_target.var", null, cg)!!
        val lenientAttrs = evaluator.evaluate(lenientDynamicCmd)
        assertTrue(lenientAttrs.dynamicDataInvolved)
        assertTrue(lenientAttrs.lenientDynamicDataInvolved)
    }

    // endregion
}
