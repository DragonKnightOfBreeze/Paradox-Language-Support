package icu.windea.pls.ai.localisation.context.contributors

import com.intellij.openapi.progress.ProgressManager
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiRecursiveElementVisitor
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.ai.context.AiContextItem
import icu.windea.pls.ai.localisation.context.LocalisationAiContextContributor
import icu.windea.pls.ai.localisation.context.LocalisationAiContextOptions
import icu.windea.pls.ai.localisation.context.LocalisationAiContextRequest
import icu.windea.pls.ai.localisation.context.LocalisationAiContextResolutionSupport
import icu.windea.pls.ai.localisation.context.LocalisationAiContextSections
import icu.windea.pls.config.CwtDataTypes
import icu.windea.pls.config.config.delegated.CwtLinkConfig
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.core.collections.anyFast
import icu.windea.pls.core.select.one
import icu.windea.pls.core.text.QuotePatterns
import icu.windea.pls.core.unquote
import icu.windea.pls.expression.text.ParadoxLiteralNode
import icu.windea.pls.lang.definitionInfo
import icu.windea.pls.lang.isParameterized
import icu.windea.pls.lang.psi.ParadoxDefinitionElement
import icu.windea.pls.lang.psi.properties
import icu.windea.pls.lang.resolve.complexExpression.ParadoxCommandExpression
import icu.windea.pls.lang.resolve.complexExpression.nodes.*
import icu.windea.pls.lang.search.ParadoxDefinitionSearch
import icu.windea.pls.lang.search.util.contextSensitive
import icu.windea.pls.lang.select.selectScope
import icu.windea.pls.lang.selectGameType
import icu.windea.pls.lang.selectLocale
import icu.windea.pls.lang.util.ParadoxGameConceptManager
import icu.windea.pls.localisation.psi.ParadoxLocalisationCommandText
import icu.windea.pls.localisation.psi.ParadoxLocalisationConceptCommand
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.model.constants.ParadoxDefinitionTypes
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptString
import icu.windea.pls.script.psi.propertyValue

/**
 * 解析当前批次本地化条目中引用的游戏概念（`game_concept`），兼容 Stellaris `['concept']` 与通用 `[Concept(...)]` 命令双路径，
 * 提取概念关联本地化及 `tooltip_override` 作为术语参考上下文。
 */
class LocalisationConceptResolutionContextContributor : LocalisationAiContextContributor() {
    override val id: String = "localisation.concept_resolutions"
    override val defaultPriority: Int = 36

    override fun isEnabled(options: LocalisationAiContextOptions): Boolean {
        return options.includeConceptResolutions && options.maxResolvedReferences > 0
    }

    override fun contribute(request: LocalisationAiContextRequest): List<AiContextItem> {
        val maxItems = request.options.maxResolvedReferences
        if (maxItems <= 0 || request.batchContexts.isEmpty()) return emptyList()

        val candidateLocales = LocalisationAiContextResolutionSupport.resolveCandidateLocales(request)
        val lines = mutableListOf<String>()
        val emittedKeys = hashSetOf<String>()

        for (context in request.batchContexts) {
            if (lines.size >= maxItems) break
            val element = context.element?.takeIf { it.isValid } ?: continue
            val propertyValue = element.propertyValue ?: continue

            propertyValue.accept(
                object : PsiRecursiveElementVisitor() {
                    override fun visitElement(node: PsiElement) {
                        if (lines.size >= maxItems) return
                        ProgressManager.checkCanceled()
                        when (node) {
                            is ParadoxLocalisationConceptCommand -> {
                                resolveConceptCommand(node, request, candidateLocales, emittedKeys, maxItems, lines)
                            }
                            is ParadoxLocalisationCommandText -> {
                                resolveCommandTextConcept(node, candidateLocales, emittedKeys, maxItems, lines)
                            }
                        }
                        super.visitElement(node)
                    }
                },
            )
        }

        if (lines.isEmpty()) return emptyList()

        val content = buildString {
            appendLine("Resolved game concept references:")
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

    private fun resolveConceptCommand(
        element: ParadoxLocalisationConceptCommand,
        request: LocalisationAiContextRequest,
        candidateLocales: List<CwtLocaleConfig>,
        emittedKeys: MutableSet<String>,
        maxItems: Int,
        lines: MutableList<String>,
    ) {
        val resolved = element.reference?.resolve()
            ?: element.conceptName?.references?.lastOrNull()?.resolve()
            ?: ParadoxGameConceptManager.get(element.name, request.project, element)
        val definition = resolved as? ParadoxDefinitionElement ?: return
        val conceptId = definition.definitionInfo?.name?.takeIf { it.isNotBlank() } ?: element.name.takeIf { it.isNotBlank() } ?: return
        emitDefinitionLocalisations(conceptId, definition, candidateLocales, emittedKeys, maxItems, lines)
    }

    private fun resolveCommandTextConcept(
        element: ParadoxLocalisationCommandText,
        candidateLocales: List<CwtLocaleConfig>,
        emittedKeys: MutableSet<String>,
        maxItems: Int,
        lines: MutableList<String>,
    ) {
        for (reference in element.references) {
            if (lines.size >= maxItems) break
            ProgressManager.checkCanceled()
            val target = reference.resolve() as? ParadoxDefinitionElement ?: continue
            val defInfo = target.definitionInfo ?: continue
            if (defInfo.type != ParadoxDefinitionTypes.gameConcept) continue
            val conceptId = defInfo.name.takeIf { it.isNotBlank() } ?: continue
            emitDefinitionLocalisations(conceptId, target, candidateLocales, emittedKeys, maxItems, lines)
        }
        if (lines.size >= maxItems) return

        // 处理带单引号参数的概念命令（如 `[Concept('concept_foo', 'Display')]`），其字面量参数解析为 ParadoxStringLiteralNode 而非 PsiReference
        val gameType = selectGameType(element)
        val configGroup = ChronicleFacade.getConfigGroup(element.project, gameType)
        val commandExpression = ParadoxCommandExpression.resolve(element.text, null, configGroup) ?: return
        resolveQuotedConceptArguments(element, commandExpression, candidateLocales, emittedKeys, maxItems, lines)
    }

    private fun resolveQuotedConceptArguments(
        element: ParadoxLocalisationCommandText,
        expression: ParadoxCommandExpression,
        candidateLocales: List<CwtLocaleConfig>,
        emittedKeys: MutableSet<String>,
        maxItems: Int,
        lines: MutableList<String>,
    ) {
        val valueNodes = buildList<ParadoxLinkValueNode> {
            for (scopeNode in expression.scopeNodes) {
                if (scopeNode is ParadoxDynamicCommandScopeNode) add(scopeNode.valueNode)
            }
            val fieldNode = expression.fieldNode
            if (fieldNode is ParadoxDynamicCommandFieldNode) add(fieldNode.valueNode)
        }
        if (valueNodes.isEmpty()) return

        for (valueNode in valueNodes) {
            if (lines.size >= maxItems) break
            var argIndex = 0
            for (child in valueNode.nodes) {
                if (lines.size >= maxItems) break
                if (child is ParadoxMarkerNode && (child.text == "," || child.text == "|")) {
                    argIndex++
                    continue
                }
                if (child !is ParadoxStringLiteralNode) continue
                val targetsGameConcept = valueNode.linkConfigs.anyFast { linkConfig ->
                    val argConfig = CwtLinkConfig.delegatedWith(linkConfig, argIndex) ?: return@anyFast false
                    val expr = argConfig.configExpression ?: return@anyFast false
                    expr.type == CwtDataTypes.Definition &&
                        expr.metadata.value?.substringBefore('.') == ParadoxDefinitionTypes.gameConcept
                }
                if (!targetsGameConcept) continue
                val conceptId = child.text.unquote(QuotePatterns.ParadoxLiteralNode).trim()
                if (conceptId.isEmpty() || conceptId.isParameterized()) continue
                ProgressManager.checkCanceled()
                val selector = ParadoxDefinitionSearch.selector(element.project, element).contextSensitive()
                val target = ParadoxDefinitionSearch.searchProperty(conceptId, ParadoxDefinitionTypes.gameConcept, selector).find()
                    ?: ParadoxGameConceptManager.get(conceptId, element.project, element) as? ParadoxDefinitionElement
                    ?: continue
                emitDefinitionLocalisations(conceptId, target, candidateLocales, emittedKeys, maxItems, lines)
            }
        }
    }

    private fun emitDefinitionLocalisations(
        conceptId: String,
        definition: ParadoxDefinitionElement,
        candidateLocales: List<CwtLocaleConfig>,
        emittedKeys: MutableSet<String>,
        maxItems: Int,
        lines: MutableList<String>,
    ) {
        val collectedProps = linkedMapOf<String, ParadoxLocalisationProperty>()

        // 优先提取 tooltip_override 指向的定义或本地化条目
        if (definition is ParadoxScriptProperty) {
            val overrideProp = selectScope { definition.properties(inline = true).ofKey("tooltip_override").one() }
            val overrideValue = overrideProp?.propertyValue<ParadoxScriptString>()
            val overrideTarget = overrideValue?.references?.lastOrNull()?.resolve()
            when (overrideTarget) {
                is ParadoxDefinitionElement -> {
                    for (prop in LocalisationAiContextResolutionSupport.resolveRelatedLocalisationsWithFallback(overrideTarget, candidateLocales)) {
                        collectedProps.putIfAbsent(prop.name, prop)
                    }
                }
                is ParadoxLocalisationProperty -> {
                    val localized = LocalisationAiContextResolutionSupport.resolveLocalisationProperty(
                        name = overrideTarget.name,
                        contextElement = definition,
                        candidateLocales = candidateLocales,
                    ) ?: overrideTarget
                    collectedProps.putIfAbsent(localized.name, localized)
                }
            }
        }

        // 再提取定义自身关联的全部本地化（如 name = "$" / "game_concept_$"、desc = "$_desc" 等）
        for (prop in LocalisationAiContextResolutionSupport.resolveRelatedLocalisationsWithFallback(definition, candidateLocales)) {
            collectedProps.putIfAbsent(prop.name, prop)
        }

        for ((locKey, prop) in collectedProps) {
            if (lines.size >= maxItems) break
            val text = prop.value?.takeIf { it.isNotBlank() } ?: continue
            val dedupKey = "$conceptId::$locKey"
            if (!emittedKeys.add(dedupKey)) continue
            val localeTag = selectLocale(prop)?.name ?: candidateLocales.firstOrNull()?.name ?: "unknown"
            lines += "- [$conceptId | $localeTag] $locKey: \"${LocalisationAiContextResolutionSupport.formatPreview(text)}\""
        }
    }

    companion object {
        @JvmField
        val DEFAULT: LocalisationConceptResolutionContextContributor = LocalisationConceptResolutionContextContributor()
    }
}
