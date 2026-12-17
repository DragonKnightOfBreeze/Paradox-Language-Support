package icu.windea.pls.lang.resolve

import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiReference
import icu.windea.pls.config.CwtDataTypes
import icu.windea.pls.config.config.CwtConfig
import icu.windea.pls.config.config.CwtMemberConfig
import icu.windea.pls.config.config.CwtValueConfig
import icu.windea.pls.config.config.resolved
import icu.windea.pls.config.configGroup.CwtConfigGroup
import icu.windea.pls.config.util.CwtConfigManager
import icu.windea.pls.core.annotations.Optimized
import icu.windea.pls.core.castOrNull
import icu.windea.pls.core.collectReferences
import icu.windea.pls.core.collections.anyFast
import icu.windea.pls.core.collections.forEachFast
import icu.windea.pls.core.collections.orNull
import icu.windea.pls.core.isEmpty
import icu.windea.pls.core.isLeftQuoted
import icu.windea.pls.core.isRightQuoted
import icu.windea.pls.core.processChild
import icu.windea.pls.core.util.values.singletonListOrEmpty
import icu.windea.pls.core.util.values.to
import icu.windea.pls.csv.psi.ParadoxCsvColumn
import icu.windea.pls.csv.psi.ParadoxCsvExpressionElement
import icu.windea.pls.ep.resolve.expression.ParadoxCsvExpressionSupport
import icu.windea.pls.ep.resolve.expression.ParadoxLocalisationExpressionSupport
import icu.windea.pls.ep.resolve.expression.ParadoxScriptExpressionSupport
import icu.windea.pls.lang.codeInsight.completion.ParadoxCompletionContext
import icu.windea.pls.lang.isParameterized
import icu.windea.pls.lang.match.ParadoxMatchOptions
import icu.windea.pls.lang.psi.ParadoxExpressionElement
import icu.windea.pls.lang.psi.light.CwtMemberConfigLightElement
import icu.windea.pls.lang.references.ParadoxComplexEnumValuePsiReference
import icu.windea.pls.lang.references.csv.ParadoxCsvExpressionPsiReference
import icu.windea.pls.lang.references.localisation.ParadoxLocalisationExpressionPsiReference
import icu.windea.pls.lang.references.script.ParadoxScriptExpressionPsiReference
import icu.windea.pls.lang.selectGameType
import icu.windea.pls.lang.util.ParadoxComplexEnumValueManager
import icu.windea.pls.lang.util.ParadoxConfigManager
import icu.windea.pls.localisation.psi.ParadoxLocalisationExpressionElement
import icu.windea.pls.localisation.psi.ParadoxLocalisationParameter
import icu.windea.pls.model.orSpecific
import icu.windea.pls.model.type.ParadoxExpressionRole
import icu.windea.pls.model.type.ParadoxTypeResolver
import icu.windea.pls.script.psi.ParadoxScriptBlock
import icu.windea.pls.script.psi.ParadoxScriptExpressionElement
import icu.windea.pls.script.psi.ParadoxScriptInlineConditionalBlock
import icu.windea.pls.script.psi.ParadoxScriptInlineMath
import icu.windea.pls.script.psi.ParadoxScriptParameter
import icu.windea.pls.script.psi.ParadoxScriptStringExpressionElement

@Optimized
object ParadoxExpressionService {
    // region Common Methods

    /**
     * 得到 [element] 的用于语义解析的表达式文本。相对于 [element]。
     */
    fun getExpressionText(element: ParadoxExpressionElement, rangeInElement: TextRange? = null): String {
        // TODO [review] 3.1.1+ 类似 `getExpressionOffset`，无法妥善处理表达式中存在 `\"` 等转义引号的场景，需要后续评估重构方案。
        return when (element) {
            is ParadoxScriptBlock -> "" // should not be used
            is ParadoxScriptInlineMath -> "" // should not be used
            is ParadoxScriptStringExpressionElement, is ParadoxCsvColumn -> rangeInElement?.substring(element.text) ?: element.value
            else -> rangeInElement?.substring(element.text) ?: element.text
        }
    }

    /**
     * 得到 [element] 的用于语义解析的表达式文本的开始偏移。相对于 [element]。
     */
    fun getExpressionOffset(element: ParadoxExpressionElement): Int {
        // TODO [review] 3.1.1+ 当前仅返回首引号导致的固定标量偏移（0 或 1），无法处理表达式中存在 `\"` 等转义引号的场景，需要后续评估重构方案。
        //  - `QuotePattern.Base.unquote` 会删除内部 `\"` 的反斜杠，使 `element.value` 相比原始 `element.text` 在每个 `\"` 处缩短 1 个字符；
        //  - 全仓约 55 处 `getExpressionOffset` 调用直接以 `rangeInExpression.shiftRight(offset)` 换算，遇到前置 `\"` 时区间会向左错位；
        //  - 同步需梳理 `getExpressionText(element, rangeInElement)` 的原始文本切片与 `handleElementRename` 对含转义串回写 `setValue` 时的二次转义边界，后续需引入类似 `LiteralTextEscaper` 的双向位置映射原语统一改造。
        return when (element) {
            is ParadoxScriptStringExpressionElement, is ParadoxCsvColumn -> if (element.text.isLeftQuoted()) 1 else 0
            else -> 0
        }
    }

    /**
     * 得到 [element] 的用于语义解析的表达式文本范围。相对于 [element]。
     */
    fun getExpressionRange(element: ParadoxExpressionElement): TextRange {
        // TODO [review] 3.1.1+ 类似 `getExpressionOffset`，无法妥善处理表达式中存在 `\"` 等转义引号的场景，需要后续评估重构方案。
        return when (element) {
            is ParadoxScriptBlock -> TextRange.create(0, 1) // `{`
            is ParadoxScriptInlineMath -> element.firstChild.textRangeInParent // `@[` or `@\[`
            is ParadoxScriptStringExpressionElement, is ParadoxCsvColumn -> {
                val text = element.text
                if (text.isEmpty()) return TextRange.EMPTY_RANGE
                val startOffset = if (text.isLeftQuoted()) 1 else 0
                val endOffset = if (text.isRightQuoted()) 1 else 0
                TextRange.create(startOffset, text.length - endOffset)
            }
            else -> TextRange.create(0, element.textLength)
        }
    }

    @Deprecated("", ReplaceWith("getExpressionRange(element)"))
    fun getExpressionRangeInElement(element: ParadoxExpressionElement): TextRange {
        return getExpressionRange(element)
    }

    /**
     * 得到 [element] 的用于语义解析的表达式文本范围。相对于完整的表达式文本，忽略并去除周围的双引号。
     */
    fun getExpressionRangeInExpression(element: ParadoxExpressionElement, rangeInElement: TextRange? = null): TextRange {
        // TODO [review] 3.1.1+ 类似 `getExpressionOffset`，无法妥善处理表达式中存在 `\"` 等转义引号的场景，需要后续评估重构方案。
        return when (element) {
            is ParadoxScriptBlock -> TextRange.EMPTY_RANGE // should not be used
            is ParadoxScriptInlineMath -> TextRange.EMPTY_RANGE // should not be used
            is ParadoxScriptStringExpressionElement, is ParadoxCsvColumn -> {
                if (rangeInElement == null) return TextRange.create(0, element.value.length)
                val text = element.text
                if (text.isEmpty()) return TextRange.EMPTY_RANGE
                val startOffset = if (text.isLeftQuoted()) 1 else 0
                val endOffset = if (text.isRightQuoted()) 1 else 0
                val start = maxOf(rangeInElement.startOffset, startOffset)
                val end = minOf(rangeInElement.endOffset, text.length - endOffset)
                if (start >= end) return TextRange.EMPTY_RANGE
                TextRange.create(start - startOffset, end - startOffset)
            }
            else -> rangeInElement ?: TextRange.create(0, element.textLength)
        }
    }

    fun getParameterRangesInExpression(element: ParadoxExpressionElement): List<TextRange> {
        // NOTE 3.0.1 不要缓存，因为自身的计算逻辑已经足够块
        var parameterRanges: MutableList<TextRange>? = null
        element.processChild { e ->
            if (isParameterElementInExpression(e)) {
                if (parameterRanges == null) parameterRanges = mutableListOf()
                parameterRanges.add(e.textRange)
            }
            true
        }
        return parameterRanges.orEmpty()
    }

    fun isParameterElementInExpression(element: PsiElement): Boolean {
        return element is ParadoxScriptParameter || element is ParadoxScriptInlineConditionalBlock || element is ParadoxLocalisationParameter
    }

    // endregion

    // region Resolve Methods

    /**
     * @see ParadoxScriptExpressionSupport.resolve
     */
    fun resolveScriptExpression(element: ParadoxExpressionElement, text: String, rangeInExpression: TextRange, config: CwtConfig<*>, role: ParadoxExpressionRole): PsiElement? {
        if (text.isEmpty()) return null // ignore if expression text is empty
        if (text.isParameterized()) return null // ignore if expression text is parameterized
        val configExpression = config.configExpression ?: return null
        val dataType = configExpression.type
        val gameType = config.configGroup.gameType
        val supports = ParadoxScriptExpressionSupport.get(dataType) // 3.0.1 optimize: use global cache (by data type)
        supports.forEachFast f@{ support ->
            if (gameType.orSpecific() != null && !support.supports(gameType)) return@f // check game type first
            ProgressManager.checkCanceled() // 3.0.1 optimize: check canceled immediately before applying logic
            support.resolve(element, text, rangeInExpression, config, role)?.let { return it }
        }
        if (configExpression.role.isKey()) {
            return getResolvedConfigElement(element, config, config.configGroup)
        }
        return null
    }

    /**
     * @see ParadoxScriptExpressionSupport.resolveAll
     */
    fun resolveAllScriptExpression(element: ParadoxExpressionElement, text: String, rangeInExpression: TextRange, config: CwtConfig<*>, role: ParadoxExpressionRole): List<PsiElement> {
        if (text.isEmpty()) return emptyList() // ignore if expression text is empty
        if (text.isParameterized()) return emptyList() // ignore if expression text is parameterized
        val configExpression = config.configExpression ?: return emptyList()
        val dataType = configExpression.type
        val gameType = config.configGroup.gameType
        val supports = ParadoxScriptExpressionSupport.get(dataType) // 3.0.1 optimize: use global cache (by data type)
        supports.forEachFast f@{ support ->
            if (gameType.orSpecific() != null && !support.supports(gameType)) return@f // check game type first
            ProgressManager.checkCanceled() // 3.0.1 optimize: check canceled immediately before applying logic
            support.resolveAll(element, text, rangeInExpression, config, role).orNull()?.let { return it }
        }
        if (configExpression.role.isKey()) {
            return getResolvedConfigElement(element, config, config.configGroup).to.singletonListOrEmpty()
        }
        return emptyList()
    }

    /**
     * @see ParadoxScriptExpressionSupport.getReferences
     */
    fun getScriptExpressionReferences(element: ParadoxExpressionElement, text: String, rangeInExpression: TextRange, config: CwtConfig<*>, role: ParadoxExpressionRole): List<PsiReference> {
        if (text.isEmpty()) return emptyList() // ignore if expression text is empty
        val configExpression = config.configExpression ?: return emptyList()
        val dataType = configExpression.type
        val gameType = config.configGroup.gameType
        val supports = ParadoxScriptExpressionSupport.get(dataType) // 3.0.1 optimize: use global cache (by data type)
        supports.forEachFast f@{ support ->
            if (gameType.orSpecific() != null && !support.supports(gameType)) return@f // check game type first
            ProgressManager.checkCanceled() // 3.0.1 optimize: check canceled immediately before applying logic
            support.getReferences(element, text, rangeInExpression, config, role).orNull()?.let { return it }
        }
        return emptyList()
    }

    /**
     * @see ParadoxLocalisationExpressionSupport.resolve
     */
    fun resolveLocalisationExpression(element: ParadoxExpressionElement, text: String, rangeInExpression: TextRange): PsiElement? {
        if (text.isEmpty()) return null // ignore if expression text is empty
        if (text.isParameterized()) return null // ignore if expression text is parameterized
        val gameType = selectGameType(element)
        val supports = ParadoxLocalisationExpressionSupport.getAll() // 3.0.1 use global cache (all supports)
        supports.forEachFast f@{ support ->
            if (gameType.orSpecific() != null && !support.supports(gameType)) return@f // check game type first
            if (!support.supports(element)) return@f // 3.0.1 still check here
            ProgressManager.checkCanceled() // 3.0.1 optimize: check canceled immediately before applying logic
            support.resolve(element, text, rangeInExpression)?.let { return it }
        }
        return null
    }

    /**
     * @see ParadoxLocalisationExpressionSupport.resolveAll
     */
    fun resolveAllLocalisationExpression(element: ParadoxExpressionElement, text: String, rangeInExpression: TextRange): List<PsiElement> {
        if (text.isEmpty()) return emptyList() // ignore if expression text is empty
        if (text.isParameterized()) return emptyList() // ignore if expression text is parameterized
        val gameType = selectGameType(element)
        val supports = ParadoxLocalisationExpressionSupport.getAll() // 3.0.1 use global cache (all supports)
        supports.forEachFast f@{ support ->
            if (gameType.orSpecific() != null && !support.supports(gameType)) return@f // check game type first
            if (!support.supports(element)) return@f // 3.0.1 still check here
            ProgressManager.checkCanceled() // 3.0.1 optimize: check canceled immediately before applying logic
            support.resolveAll(element, text, rangeInExpression).orNull()?.let { return it }
        }
        return emptyList()
    }

    /**
     * @see ParadoxLocalisationExpressionSupport.getReferences
     */
    fun getLocalisationExpressionReferences(element: ParadoxExpressionElement, text: String, rangeInExpression: TextRange): List<PsiReference> {
        if (text.isEmpty()) return emptyList() // ignore if expression text is empty
        val gameType = selectGameType(element)
        val supports = ParadoxLocalisationExpressionSupport.getAll() // 3.0.1 use global cache (all supports)
        supports.forEachFast f@{ support ->
            if (gameType.orSpecific() != null && !support.supports(gameType)) return@f // check game type first
            if (!support.supports(element)) return@f // 3.0.1 still check here
            ProgressManager.checkCanceled() // 3.0.1 optimize: check canceled immediately before applying logic
            support.getReferences(element, text, rangeInExpression).orNull()?.let { return it }
        }
        return emptyList()
    }

    /**
     * @see ParadoxCsvExpressionSupport.resolve
     */
    fun resolveCsvExpression(element: ParadoxCsvExpressionElement, text: String, rangeInExpression: TextRange, config: CwtValueConfig): PsiElement? {
        if (text.isEmpty()) return null // ignore if expression text is empty
        val configExpression = config.configExpression
        val dataType = configExpression.type
        val gameType = config.configGroup.gameType
        val supports = ParadoxCsvExpressionSupport.getAll(dataType) // 3.0.1 optimize: use global cache (by data type)
        supports.forEachFast f@{ support ->
            if (gameType.orSpecific() != null && !support.supports(gameType)) return@f // check game type first
            ProgressManager.checkCanceled() // 3.0.1 optimize: check canceled immediately before applying logic
            support.resolve(element, text, rangeInExpression, config)?.let { return it }
        }
        return null
    }

    /**
     * @see ParadoxCsvExpressionSupport.resolveAll
     */
    fun resolveAllCsvExpression(element: ParadoxCsvExpressionElement, text: String, rangeInExpression: TextRange, config: CwtValueConfig): List<PsiElement> {
        if (text.isEmpty()) return emptyList() // ignore if expression text is empty
        val configExpression = config.configExpression
        val dataType = configExpression.type
        val gameType = config.configGroup.gameType
        val supports = ParadoxCsvExpressionSupport.getAll(dataType) // 3.0.1 optimize: use global cache (by data type)
        supports.forEachFast f@{ support ->
            if (gameType.orSpecific() != null && !support.supports(gameType)) return@f // check game type first
            ProgressManager.checkCanceled() // 3.0.1 optimize: check canceled immediately before applying logic
            support.resolveAll(element, text, rangeInExpression, config).orNull()?.let { return it }
        }
        return emptyList()
    }

    fun getResolvedConfigElement(element: ParadoxExpressionElement, config: CwtConfig<*>, configGroup: CwtConfigGroup): PsiElement? {
        val resolvedConfig = config.resolved()
        if (resolvedConfig is CwtMemberConfig<*>) {
            // 3.0.2 排除非常量数据类型的规则
            if (resolvedConfig.configExpression.type != CwtDataTypes.Constant) return null
            // 特殊处理合成的规则
            if (resolvedConfig.pointer.isEmpty()) return CwtMemberConfigLightElement(element, resolvedConfig, configGroup.gameType, configGroup.project)
        }
        return resolvedConfig.pointer.element
    }

    // endregion

    // region PSI Reference Methods

    fun resolveScriptExpressionReferences(element: ParadoxScriptExpressionElement): Array<out PsiReference> {
        // 尝试解析为复杂枚举值声明
        run {
            if (element is ParadoxScriptBlock) return@run
            val complexEnumValueInfo = ParadoxComplexEnumValueManager.getInfo(element) ?: return@run
            val referenceRange = ParadoxExpressionService.getExpressionRange(element)
            if (referenceRange.isEmpty) return PsiReference.EMPTY_ARRAY
            val reference = ParadoxComplexEnumValuePsiReference(element, referenceRange, complexEnumValueInfo)
            return arrayOf(reference)
        }

        val matchOptions = ParadoxMatchOptions.create().copy(lenient = false, forExpression = true)
        val configs = ParadoxConfigManager.getConfigs(element, matchOptions)
        val config = CwtConfigManager.selectSinglePrioritizedConfig(configs) ?: return PsiReference.EMPTY_ARRAY
        val role = ParadoxTypeResolver.resolveExpressionRole(element)
        val referenceRange = getExpressionRange(element)
        if (referenceRange.isEmpty) return PsiReference.EMPTY_ARRAY
        val reference = ParadoxScriptExpressionPsiReference(element, referenceRange, config, role)
        return reference.collectReferences()
    }

    fun resolveLocalisationExpressionReferences(element: ParadoxLocalisationExpressionElement): Array<out PsiReference> {
        // 尝试解析为复杂表达式
        val referenceRange = getExpressionRange(element)
        if (referenceRange.isEmpty) return PsiReference.EMPTY_ARRAY
        val reference = ParadoxLocalisationExpressionPsiReference(element, referenceRange)
        return reference.collectReferences()
    }

    fun resolveCsvExpressionReferences(element: ParadoxCsvExpressionElement): Array<out PsiReference> {
        // 尝试解析为复杂枚举值声明
        run {
            val complexEnumValueInfo = ParadoxComplexEnumValueManager.getInfo(element) ?: return@run
            val referenceRange = ParadoxExpressionService.getExpressionRange(element)
            if (referenceRange.isEmpty) return PsiReference.EMPTY_ARRAY
            val reference = ParadoxComplexEnumValuePsiReference(element, referenceRange, complexEnumValueInfo)
            return arrayOf(reference)
        }

        // 尝试基于规则进行解析
        if (element !is ParadoxCsvColumn) return PsiReference.EMPTY_ARRAY
        val columnConfig = ParadoxConfigManager.getColumnConfig(element)
        if (columnConfig == null) return PsiReference.EMPTY_ARRAY
        val referenceRange = getExpressionRange(element)
        if (referenceRange.isEmpty) return PsiReference.EMPTY_ARRAY
        val reference = ParadoxCsvExpressionPsiReference(element, referenceRange, columnConfig)
        return arrayOf(reference)
    }

    // endregion

    // region Annotate Methods

    /**
     * @see ParadoxScriptExpressionSupport.annotate
     */
    fun annotateScriptExpression(element: ParadoxExpressionElement, text: String, rangeInExpression: TextRange, config: CwtConfig<*>, holder: AnnotationHolder): Boolean {
        if (text.isEmpty()) return false // skip if expression text is empty
        if (rangeInExpression.isEmpty) return false
        val configExpression = config.configExpression ?: return false
        val dataType = configExpression.type
        val gameType = config.configGroup.gameType
        val supports = ParadoxScriptExpressionSupport.get(dataType) // 3.0.1 optimize: use global cache (by data type)
        return supports.anyFast f@{ support ->
            if (gameType.orSpecific() != null && !support.supports(gameType)) return@f false // check game type first
            ProgressManager.checkCanceled() // 3.0.1 optimize: check canceled immediately before applying logic
            support.annotate(element, text, rangeInExpression, config, holder)
        }
    }

    /**
     * @see ParadoxLocalisationExpressionSupport.annotate
     */
    fun annotateLocalisationExpression(element: ParadoxExpressionElement, text: String, rangeInExpression: TextRange, holder: AnnotationHolder): Boolean {
        if (text.isEmpty()) return false // skip if expression text is empty
        if (rangeInExpression.isEmpty) return false
        val gameType = selectGameType(element)
        val supports = ParadoxLocalisationExpressionSupport.getAll() // 3.0.1 use global cache (all supports)
        return supports.anyFast f@{ support ->
            if (gameType.orSpecific() != null && !support.supports(gameType)) return@f false // check game type first
            ProgressManager.checkCanceled() // 3.0.1 optimize: check canceled immediately before applying logic
            support.annotate(element, text, rangeInExpression, holder)
        }
    }

    /**
     * @see ParadoxCsvExpressionSupport.annotate
     */
    fun annotateCsvExpression(element: ParadoxCsvExpressionElement, text: String, rangeInExpression: TextRange, config: CwtValueConfig, holder: AnnotationHolder): Boolean {
        if (text.isEmpty()) return false // skip if expression text is empty
        if (rangeInExpression.isEmpty) return false
        val configExpression = config.configExpression
        val dataType = configExpression.type
        val gameType = config.configGroup.gameType
        val supports = ParadoxCsvExpressionSupport.getAll(dataType) // 3.0.1 optimize: use global cache (by data type)
        return supports.anyFast f@{ support ->
            if (gameType.orSpecific() != null && !support.supports(gameType)) return@f false // check game type first
            ProgressManager.checkCanceled() // 3.0.1 optimize: check canceled immediately before applying logic
            support.annotate(element, text, rangeInExpression, config, holder)
        }
    }

    // endregion

    // region Complete Methods

    /**
     * @see ParadoxScriptExpressionSupport.complete
     */
    fun completeScriptExpression(context: ParadoxCompletionContext, result: CompletionResultSet) {
        val config = context.config ?: return
        val configExpression = config.configExpression ?: return
        val dataType = configExpression.type
        val gameType = config.configGroup.gameType
        val supports = ParadoxScriptExpressionSupport.get(dataType) // 3.0.1 optimize: use global cache (by data type)
        supports.forEachFast f@{ support ->
            if (gameType.orSpecific() != null && !support.supports(gameType)) return@f // check game type first
            ProgressManager.checkCanceled() // 3.0.1 optimize: check canceled immediately before applying logic
            support.complete(context, result)
        }
    }

    /**
     * @see ParadoxLocalisationExpressionSupport.complete
     */
    fun completeLocalisationExpression(context: ParadoxCompletionContext, result: CompletionResultSet) {
        val element = context.contextElement.castOrNull<ParadoxExpressionElement>() ?: return
        val configGroup = context.configGroup
        val gameType = configGroup.gameType
        val supports = ParadoxLocalisationExpressionSupport.getAll() // 3.0.1 use global cache (all supports)
        supports.forEachFast f@{ support ->
            if (gameType.orSpecific() != null && !support.supports(gameType)) return@f // check game type first
            if (!support.supports(element)) return@f // 3.0.1 still check here
            ProgressManager.checkCanceled() // 3.0.1 optimize: check canceled immediately before applying logic
            support.complete(context, result)
        }
    }

    /**
     * @see ParadoxCsvExpressionSupport.complete
     */
    fun completeCsvExpression(context: ParadoxCompletionContext, result: CompletionResultSet) {
        val config = context.config?.castOrNull<CwtValueConfig>() ?: return
        val configExpression = config.configExpression
        val dataType = configExpression.type
        val gameType = config.configGroup.gameType
        val supports = ParadoxCsvExpressionSupport.getAll(dataType) // 3.0.1 optimize: use global cache (by data type)
        supports.forEachFast f@{ support ->
            if (gameType.orSpecific() != null && !support.supports(gameType)) return@f // check game type first
            ProgressManager.checkCanceled() // 3.0.1 optimize: check canceled immediately before applying logic
            support.complete(context, result)
        }
    }

    // endregion
}
