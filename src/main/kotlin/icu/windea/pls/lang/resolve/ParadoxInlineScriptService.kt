package icu.windea.pls.lang.resolve

import com.intellij.lang.LighterAST
import com.intellij.lang.LighterASTNode
import com.intellij.openapi.util.Ref
import com.intellij.psi.PsiElement
import com.intellij.psi.util.parentOfType
import icu.windea.pls.config.CwtDataTypes
import icu.windea.pls.config.config.CwtMemberConfig
import icu.windea.pls.config.config.CwtValueConfig
import icu.windea.pls.config.manipulation.CwtConfigManipulationService
import icu.windea.pls.core.collections.orNull
import icu.windea.pls.core.mergeValue
import icu.windea.pls.core.orNull
import icu.windea.pls.core.processAsync
import icu.windea.pls.core.select.one
import icu.windea.pls.core.withRecursionGuard
import icu.windea.pls.lang.match.ParadoxMatchOptions
import icu.windea.pls.lang.match.findByPattern
import icu.windea.pls.lang.psi.properties
import icu.windea.pls.lang.psi.resolved
import icu.windea.pls.lang.search.ParadoxInlineScriptUsageSearch
import icu.windea.pls.lang.select.selectScope
import icu.windea.pls.lang.util.ParadoxConfigManager
import icu.windea.pls.lang.util.ParadoxInlineScriptManager
import icu.windea.pls.lang.util.ParadoxParameterContextManager
import icu.windea.pls.script.psi.ParadoxScriptLightTreeUtil
import icu.windea.pls.script.psi.ParadoxScriptMember
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariableReference
import icu.windea.pls.script.psi.ParadoxScriptString
import icu.windea.pls.script.psi.ParadoxScriptValue
import icu.windea.pls.script.psi.parentBlock
import icu.windea.pls.script.psi.parentProperty
import icu.windea.pls.script.psi.stringValue
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.contract

@Suppress("unused")
object ParadoxInlineScriptService {
    @OptIn(ExperimentalContracts::class)
    private fun canBeExpressionElement(element: PsiElement): Boolean {
        contract { returns(true) implies (element is ParadoxScriptValue) }
        return element is ParadoxScriptString || element is ParadoxScriptScriptedVariableReference
    }

    /**
     * 从内联脚本用法对应的 PSI，得到内联脚本表达式对应的 PSI。
     *
     * - `inline_script = "some/expression"` -> `"some/expression"`
     * - `inline_script = { script = "some/expression" }` -> `"some/expression"`
     */
    fun getExpressionElement(usageElement: ParadoxScriptProperty): ParadoxScriptValue? {
        // hardcoded
        if (!ParadoxInlineScriptManager.isMatched(usageElement.name)) return null // NOTE 2.1.0 这里目前不验证游戏类型
        val v1 = usageElement.propertyValue ?: return null
        if (canBeExpressionElement(v1)) return v1
        val v2 = selectScope { v1.properties().ofKey("script").one() }?.propertyValue ?: return null
        if (canBeExpressionElement(v2)) return v2
        return null
    }

    /**
     * 从内联脚本表达式对应的 PSI，得到内联脚本用法对应的 PSI。
     *
     * - `"some/expression"` -> `inline_script = "some/expression"`
     * - `"some/expression"` -> `inline_script = { script = "some/expression" }`
     */
    fun getUsageElement(expressionElement: PsiElement): ParadoxScriptProperty? {
        // hardcoded
        if (!canBeExpressionElement(expressionElement)) return null
        val p1 = expressionElement.parentProperty ?: return null
        if (ParadoxInlineScriptManager.isMatched(p1.name)) return p1 // NOTE 2.1.0 这里目前不验证游戏类型
        if (!p1.name.equals("script", true)) return null
        val p2 = p1.parentBlock?.parentProperty ?: return null
        if (ParadoxInlineScriptManager.isMatched(p2.name)) return p2 // NOTE 2.1.0 这里目前不验证游戏类型
        return null
    }

    /**
     * 从内联脚本用法对应的 PSI，得到对应的内联脚本表达式。
     *
     * @param resolve 如果内联脚本表达式对应的 PSI 是一个封装变量引用，是否尝试解析。
     */
    fun getInlineScriptExpressionFromUsageElement(usageElement: ParadoxScriptProperty, resolve: Boolean = false): String? {
        // hardcoded
        val expressionElement = getExpressionElement(usageElement)?.let { if (resolve) it.resolved() else it }
        if (expressionElement !is ParadoxScriptString) return null
        return expressionElement.stringValue.orNull()
    }

    /**
     * 从内联脚本用法对应的 Lighter AST，得到对应的内联脚本表达式。
     */
    fun getInlineScriptExpressionFromUsageElement(tree: LighterAST, node: LighterASTNode): String? {
        // hardcoded
        val v1 = ParadoxScriptLightTreeUtil.getStringValueFromPropertyNode(node, tree)
        if (v1 != null) return v1
        val v2 = ParadoxScriptLightTreeUtil.findPropertyFromPropertyNode(node, tree, "script")
            ?.let { ParadoxScriptLightTreeUtil.getStringValueFromPropertyNode(it, tree) }
        if (v2 != null) return v2
        return null
    }

    /**
     * 从内联脚本用法对应的 PSI，得到对应的传入参数的键值映射。
     *
     * @param resolve 如果传入参数的值对应的 PSI 是一个封装变量引用，是否尝试解析。
     */
    fun getInlineScriptArgumentMapFromUsageElement(usageElement: ParadoxScriptProperty, resolve: Boolean = false): Map<String, String> {
        // hardcoded
        val v = usageElement.block ?: return emptyMap()
        return ParadoxParameterContextManager.getArguments(v, "script").toMap()
    }

    /**
     * 是否是（可能存在）递归的内联脚本的规则上下文。
     *
     * 说明：递归状态仅会在解析上下文规则时被写入，因此这里会先确保得到上下文规则，避免调用方因未触发解析而发生误判。
     */
    fun hasRecursion(context: CwtConfigContext): Boolean {
        if (context.inlineScriptExpression == null) return false
        context.getConfigs()
        return context.inlineScriptHasRecursion == true
    }

    /**
     * 是否是存在冲突的内联脚本的规则上下文。
     *
     * 说明：冲突状态同样仅会在解析上下文规则时被写入，因此这里会先确保得到上下文规则，避免调用方因未触发解析而发生误判。
     */
    fun hasConflict(context: CwtConfigContext): Boolean {
        if (context.inlineScriptExpression == null) return false
        context.getConfigs()
        return context.inlineScriptHasConflict == true
    }

    fun getInferredContextConfigsFromConfig(expression: String, contextElement: ParadoxScriptMember, context: CwtConfigContext, options: ParadoxMatchOptions? = null, fast: Boolean = true): List<CwtMemberConfig<*>> {
        return doGetInferredContextConfigsFromConfig(expression, contextElement, context, options, fast)
    }

    private fun doGetInferredContextConfigsFromConfig(expression: String, contextElement: ParadoxScriptMember, context: CwtConfigContext, options: ParadoxMatchOptions?, fast: Boolean): List<CwtMemberConfig<*>> {
        val configGroup = context.configGroup
        val config = configGroup.extendedInlineScripts.findByPattern(expression, contextElement, configGroup, options)
        if (config == null) return emptyList()
        return ParadoxExtendedConfigService.getContextConfigs(config)
    }

    fun getInferredContextConfigsFromUsages(expression: String, contextElement: ParadoxScriptMember, context: CwtConfigContext, options: ParadoxMatchOptions? = null, fast: Boolean = true): List<CwtMemberConfig<*>> {
        return withRecursionGuard({}.javaClass.name) {
            withRecursionCheck(expression) {
                context.inlineScriptHasConflict = false
                context.inlineScriptHasRecursion = false
                doGetInferredContextConfigsFromUsages(expression, contextElement, context, options, fast)
            }
        } ?: run {
            context.inlineScriptHasRecursion = true
            emptyList()
        }
    }

    private fun doGetInferredContextConfigsFromUsages(expression: String, contextElement: ParadoxScriptMember, context: CwtConfigContext, options: ParadoxMatchOptions?, fast: Boolean): List<CwtMemberConfig<*>> {
        // infer & merge
        val result = Ref.create<List<CwtMemberConfig<*>>>()
        val project = context.project
        val selector = ParadoxInlineScriptUsageSearch.selector(project, contextElement)
        ParadoxInlineScriptUsageSearch.search(expression, selector).processAsync p@{ p ->
            if (!ParadoxInlineScriptManager.isMatched(p.name)) return@p true // 再次确认
            val containerMemberElement = p.parentOfType<ParadoxScriptMember>() ?: return@p true
            val usageContextConfigs = ParadoxConfigManager.getContextConfigs(containerMemberElement).orNull() ?: return@p true
            // merge
            val r = result.mergeValue(usageContextConfigs) { v1, v2 ->
                CwtConfigManipulationService.mergeConfigs(v1, v2).takeUnless { CwtConfigManipulationService.skipMergedConfigs(it) }
            }.also {
                if (it) return@also
                context.inlineScriptHasConflict = true
                result.set(null)
            }
            if (fast && isFastInferenceAvailable(result)) false else r
        }
        val merged = result.get().orEmpty()
        if (CwtConfigManipulationService.skipMergedConfigs(merged)) return emptyList()
        return merged
    }

    private fun isFastInferenceAvailable(result: Ref<List<CwtMemberConfig<*>>>): Boolean {
        val v = result.get()
        if (v.isNullOrEmpty()) return false // empty -> not available
        val c = v.singleOrNull()?.configs?.singleOrNull()
        if (c is CwtValueConfig) {
            val type = c.configExpression.type
            if (type == CwtDataTypes.Any) return false // fallback form -> not available
            if (type == CwtDataTypes.Literal) return false // wildcard form -> not available
        }
        return true
    }
}
