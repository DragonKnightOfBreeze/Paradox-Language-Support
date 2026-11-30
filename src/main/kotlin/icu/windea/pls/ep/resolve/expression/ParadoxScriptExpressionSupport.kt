package icu.windea.pls.ep.resolve.expression

import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.openapi.extensions.ExtensionPointName
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiReference
import icu.windea.pls.config.CwtDataType
import icu.windea.pls.config.config.CwtConfig
import icu.windea.pls.core.addExtensionPointListener
import icu.windea.pls.core.collections.filterFast
import icu.windea.pls.core.collections.orNull
import icu.windea.pls.core.optimized
import icu.windea.pls.core.util.values.LazyValue
import icu.windea.pls.core.util.values.singletonListOrEmpty
import icu.windea.pls.core.util.values.to
import icu.windea.pls.lang.codeInsight.completion.ParadoxCompletionContext
import icu.windea.pls.lang.psi.ParadoxExpressionElement
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.type.ParadoxExpressionRole
import icu.windea.pls.script.psi.ParadoxScriptExpressionElement

/**
 * 提供对脚本表达式的支持。
 *
 * 用于实现引用解析、代码高亮、代码补全等语言功能。
 *
 * @see ParadoxExpressionElement
 * @see ParadoxScriptExpressionElement
 */
interface ParadoxScriptExpressionSupport {
    fun supports(gameType: ParadoxGameType): Boolean = true

    fun supports(dataType: CwtDataType): Boolean

    fun resolve(element: ParadoxExpressionElement, text: String, rangeInExpression: TextRange, config: CwtConfig<*>, role: ParadoxExpressionRole): PsiElement? {
        return null
    }

    fun resolveAll(element: ParadoxExpressionElement, text: String, rangeInExpression: TextRange, config: CwtConfig<*>, role: ParadoxExpressionRole): List<PsiElement> {
        return resolve(element, text, rangeInExpression, config, role).to.singletonListOrEmpty()
    }

    fun getReferences(element: ParadoxExpressionElement, text: String, rangeInExpression: TextRange, config: CwtConfig<*>, role: ParadoxExpressionRole): List<PsiReference> {
        return emptyList()
    }

    /**
     * 语义级别的代码高亮的语言功能入口。
     * 如果返回 `true`，则表示此 EP 适用，因而终止遍历 EP。
     */
    fun annotate(element: ParadoxExpressionElement, text: String, rangeInExpression: TextRange, config: CwtConfig<*>, holder: AnnotationHolder): Boolean {
        return false
    }

    fun complete(context: ParadoxCompletionContext, result: CompletionResultSet) {
        // by default nothing
    }

    companion object INSTANCE {
        val EP_NAME = ExtensionPointName<ParadoxScriptExpressionSupport>("icu.windea.pls.scriptExpressionSupport")

        fun get(dataType: CwtDataType): List<ParadoxScriptExpressionSupport> = getFromCache(dataType)

        // region Implementations

        private val CACHE = LazyValue<Map<CwtDataType, List<ParadoxScriptExpressionSupport>>>()

        init {
            EP_NAME.addExtensionPointListener { CACHE.reinitialize { computeCache() } }
        }

        private fun getFromCache(dataType: CwtDataType): List<ParadoxScriptExpressionSupport> {
            return CACHE.initialize { computeCache() }.get(dataType).orEmpty()
        }

        private fun computeCache(): Map<CwtDataType, List<ParadoxScriptExpressionSupport>> {
            val result = mutableMapOf<CwtDataType, List<ParadoxScriptExpressionSupport>>()
            val eps = EP_NAME.extensionList
            CwtDataType.entries.values.forEach { dataType -> eps.filterFast { ep -> ep.supports(dataType) }.orNull()?.let { result[dataType] = it.optimized() } }
            return result.optimized()
        }

        // endregion
    }
}
