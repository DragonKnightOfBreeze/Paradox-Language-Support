package icu.windea.pls.lang.codeInsight.hints.script

import com.intellij.codeInsight.hints.declarative.InlayTreeSink
import com.intellij.psi.PsiElement
import com.intellij.psi.util.endOffset
import icu.windea.pls.core.optimized
import icu.windea.pls.core.orUnresolved
import icu.windea.pls.core.runCatchingCancellable
import icu.windea.pls.lang.codeInsight.hints.ParadoxDeclarativeHintsProvider
import icu.windea.pls.lang.codeInsight.hints.ParadoxDeclarativeHintsSettings
import icu.windea.pls.lang.codeInsight.hints.addInlinePresentation
import icu.windea.pls.lang.psi.formattedValue
import icu.windea.pls.lang.psi.values
import icu.windea.pls.lang.util.evaluators.ParadoxArrayDefineReferenceExpressionEvaluator
import icu.windea.pls.lang.util.evaluators.ParadoxEvaluationService
import icu.windea.pls.script.psi.ParadoxScriptBlock
import icu.windea.pls.script.psi.ParadoxScriptStringExpressionElement
import icu.windea.pls.script.psi.ParadoxScriptValue

/**
 * 通过内嵌提示显示数组定值引用的评估结果。
 *
 * @see ParadoxArrayDefineReferenceExpressionEvaluator
 */
class ParadoxArrayDefineReferenceResultHintsProvider : ParadoxDeclarativeHintsProvider() {
    override fun collectFromElement(element: PsiElement, sink: InlayTreeSink) {
        if (element !is ParadoxScriptStringExpressionElement) return
        if (!ParadoxEvaluationService.isEvaluableForArrayDefineReference(element)) return

        val evaluator = ParadoxArrayDefineReferenceExpressionEvaluator()
        val result = runCatchingCancellable { evaluator.evaluate(element) }.getOrNull() ?: return
        val value = formatValue(result) ?: return
        sink.addInlinePresentation(element.endOffset) {
            text("=> $value".optimized())
        }
    }

    private fun formatValue(element: ParadoxScriptValue): String? {
        return when (element) {
            is ParadoxScriptBlock -> formatArrayValue(element)
            else -> element.formattedValue(detail = false)
        }
    }

    private fun formatArrayValue(element: ParadoxScriptBlock): String? {
        val settings = ParadoxDeclarativeHintsSettings.getInstance(element.project)
        if (!settings.showArrayValueForDefines) return null
        val limit = settings.truncateArrayValueForDefines
        val iterator = element.values().iterator()
        if (!iterator.hasNext()) return "{}"
        if (limit == 0) return "{ ... }"
        val parts = mutableListOf<String>()
        var truncated = false
        while (iterator.hasNext()) {
            if (limit >= 0 && parts.size >= limit) {
                truncated = true
                break
            }
            parts += iterator.next().formattedValue(detail = false).orUnresolved()
        }
        if (truncated) parts += "..."
        return parts.joinToString(" ", "{ ", " }")
    }
}
