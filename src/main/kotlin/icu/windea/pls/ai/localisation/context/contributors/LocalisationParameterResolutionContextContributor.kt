package icu.windea.pls.ai.localisation.context.contributors

import com.intellij.openapi.progress.ProgressManager
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiRecursiveElementVisitor
import icu.windea.pls.ai.context.AiContextItem
import icu.windea.pls.ai.localisation.context.LocalisationAiContextContributor
import icu.windea.pls.ai.localisation.context.LocalisationAiContextOptions
import icu.windea.pls.ai.localisation.context.LocalisationAiContextRequest
import icu.windea.pls.ai.localisation.context.LocalisationAiContextResolutionSupport
import icu.windea.pls.ai.localisation.context.LocalisationAiContextSections
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.lang.psi.resolveScriptedVariable
import icu.windea.pls.lang.selectLocale
import icu.windea.pls.lang.util.ParadoxLocalisationManager
import icu.windea.pls.localisation.psi.ParadoxLocalisationParameter
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty

/**
 * 解析当前批次条目中引用的本地化参数（`$PARAM$`、`$PARAM|G$`）与封装变量（`$@sv$`），
 * 并在有界防环控制下支持多跳级联展开。
 */
class LocalisationParameterResolutionContextContributor : LocalisationAiContextContributor() {
    override val id: String = "localisation.parameter_resolutions"
    override val defaultPriority: Int = 34

    override fun isEnabled(options: LocalisationAiContextOptions): Boolean {
        return options.includeParameterResolutions &&
            options.maxResolvedReferences > 0 &&
            options.maxResolutionDepth > 0
    }

    override fun contribute(request: LocalisationAiContextRequest): List<AiContextItem> {
        val maxItems = request.options.maxResolvedReferences
        val maxDepth = request.options.maxResolutionDepth
        if (maxItems <= 0 || maxDepth <= 0 || request.batchContexts.isEmpty()) return emptyList()

        val candidateLocales = LocalisationAiContextResolutionSupport.resolveCandidateLocales(request)
        val lines = mutableListOf<String>()
        val emittedKeys = hashSetOf<String>()
        val guardStack = ArrayDeque<String>()

        for (context in request.batchContexts) {
            if (lines.size >= maxItems) break
            val element = context.element?.takeIf { it.isValid } ?: continue
            val rootKey = element.name.takeIf { it.isNotEmpty() } ?: context.key
            val pushedExtraKey = context.key.isNotEmpty() && context.key != rootKey
            guardStack.addLast(rootKey)
            if (pushedExtraKey) guardStack.addLast(context.key)
            try {
                collectFromProperty(
                    property = element,
                    depth = 1,
                    maxDepth = maxDepth,
                    maxItems = maxItems,
                    candidateLocales = candidateLocales,
                    emittedKeys = emittedKeys,
                    guardStack = guardStack,
                    lines = lines,
                )
            } finally {
                if (pushedExtraKey) guardStack.removeLast()
                guardStack.removeLast()
            }
        }

        if (lines.isEmpty()) return emptyList()

        val content = buildString {
            appendLine("Resolved parameter and scripted variable references:")
            for (line in lines) {
                appendLine(line)
            }
        }.trimEnd()

        return listOf(
            AiContextItem(
                id = id,
                section = LocalisationAiContextSections.CONTEXT,
                content = content,
                priority = defaultPriority,
            ),
        )
    }

    private fun collectFromProperty(
        property: ParadoxLocalisationProperty,
        depth: Int,
        maxDepth: Int,
        maxItems: Int,
        candidateLocales: List<CwtLocaleConfig>,
        emittedKeys: MutableSet<String>,
        guardStack: ArrayDeque<String>,
        lines: MutableList<String>,
    ) {
        if (depth > maxDepth || lines.size >= maxItems) return
        val propertyValue = property.propertyValue ?: return
        val parameters = mutableListOf<ParadoxLocalisationParameter>()
        propertyValue.accept(
            object : PsiRecursiveElementVisitor() {
                override fun visitElement(element: PsiElement) {
                    ProgressManager.checkCanceled()
                    if (element is ParadoxLocalisationParameter) {
                        parameters += element
                    }
                    super.visitElement(element)
                }
            },
        )

        for (param in parameters) {
            if (lines.size >= maxItems) break
            ProgressManager.checkCanceled()

            if (param.scriptedVariableReference != null) {
                val scriptedVar = param.resolveScriptedVariable() ?: continue
                val varName = scriptedVar.name?.takeIf { it.isNotBlank() } ?: continue
                val varValue = scriptedVar.value?.takeIf { it.isNotBlank() } ?: continue
                val dedupKey = "sv:$varName"
                if (!emittedKeys.add(dedupKey)) continue
                lines += "- @$varName = ${LocalisationAiContextResolutionSupport.formatPreview(varValue)}"
                continue
            }

            val paramName = param.name.trim().takeIf { it.isNotEmpty() } ?: continue
            if (paramName in guardStack) continue

            val dedupKey = "loc:$paramName"
            if (dedupKey in emittedKeys) continue

            val resolvedProp = LocalisationAiContextResolutionSupport.resolveLocalisationProperty(
                name = paramName,
                contextElement = param,
                candidateLocales = candidateLocales,
            ) ?: continue
            if (resolvedProp == property || resolvedProp.name in guardStack) continue
            if (ParadoxLocalisationManager.isSpecialLocalisation(resolvedProp)) continue

            val resolvedText = resolvedProp.value?.takeIf { it.isNotBlank() } ?: continue
            emittedKeys += dedupKey
            val localeTag = selectLocale(resolvedProp)?.name ?: candidateLocales.firstOrNull()?.name ?: "unknown"
            lines += "- [$localeTag] $paramName: \"${LocalisationAiContextResolutionSupport.formatPreview(resolvedText)}\""

            if (depth < maxDepth && lines.size < maxItems) {
                guardStack.addLast(paramName)
                try {
                    collectFromProperty(
                        property = resolvedProp,
                        depth = depth + 1,
                        maxDepth = maxDepth,
                        maxItems = maxItems,
                        candidateLocales = candidateLocales,
                        emittedKeys = emittedKeys,
                        guardStack = guardStack,
                        lines = lines,
                    )
                } finally {
                    guardStack.removeLast()
                }
            }
        }
    }

    companion object {
        @JvmField
        val DEFAULT: LocalisationParameterResolutionContextContributor = LocalisationParameterResolutionContextContributor()
    }
}
