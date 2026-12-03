package icu.windea.pls.ai.providers

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.net.URI

/**
 * 模型能力元数据推断与各协议安全思考参数解析工具。
 *
 * 保守原则：
 * - 对于未知模型或未显式确认支持的兼容渠道，不盲目开启或猜测注入思考参数；
 * - 默认 [AiThinkingLevel.AUTO] 下，优先关闭思考或降至模型版本实际允许的最低思考等级，避免无谓推理延迟与 HTTP 400 错误。
 */
internal object AiModelCapabilities {
    internal data class OpenAiThinkingParams(
        val reasoningEffort: String? = null,
        val thinking: JsonObject? = null,
    )

    internal data class AnthropicThinkingParams(
        val thinking: JsonObject? = null,
        val outputConfig: JsonObject? = null,
        val adjustedMaxTokens: Int,
    )

    private val gemini3Or4Regex = Regex("""gemini-(3|4)(?:\.(\d+))?(?:[-_.a-z0-9]*)""")
    private val anthropicAdaptiveRegex = Regex("""claude-(?:[a-z]+-)?(?:4[.-][6-9]|[5-9](?:[.-]\d+)?)(?:[-_.a-z0-9]*)""")
    private val anthropicThinkingRegex = Regex("""claude-(?:3[.-]7|(?:[a-z]+-)?4(?:[.-]\d+)?|[5-9](?:[.-]\d+)?)(?:[-_.a-z0-9]*)""")

    fun normalizeModalities(raw: Iterable<String>): Set<AiModality> {
        val result = linkedSetOf<AiModality>()
        for (item in raw) {
            when (item.trim().lowercase()) {
                "text", "completion" -> result += AiModality.TEXT
                "image", "vision" -> result += AiModality.IMAGE
                "audio", "speech" -> result += AiModality.AUDIO
                "video" -> result += AiModality.VIDEO
            }
        }
        return result.ifEmpty { AiModelDescriptor.DEFAULT_MODALITIES }
    }

    fun inferDescriptor(
        protocol: AiProtocol,
        id: String,
        displayName: String = id,
        explicitSupportsThinking: Boolean? = null,
        explicitSupportedLevels: Set<AiThinkingLevel> = emptySet(),
        explicitContextLength: Int? = null,
        explicitInputModalities: Set<AiModality> = emptySet(),
        explicitOutputModalities: Set<AiModality> = emptySet(),
    ): AiModelDescriptor {
        val inferred = inferByFamily(protocol, normalizeModelId(id))
        val explicitLevelsCleaned = explicitSupportedLevels.filterTo(linkedSetOf()) { it != AiThinkingLevel.AUTO }

        val supportsThinking = when {
            explicitLevelsCleaned.any { it != AiThinkingLevel.NONE } -> true
            inferred.supportsThinking -> true
            explicitSupportsThinking != null -> explicitSupportsThinking
            else -> false
        }

        val supportedLevels = when {
            !supportsThinking -> emptySet()
            explicitLevelsCleaned.isNotEmpty() -> explicitLevelsCleaned
            inferred.levels.isNotEmpty() -> inferred.levels
            else -> setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH)
        }

        val inputModalities = explicitInputModalities.ifEmpty { AiModelDescriptor.DEFAULT_MODALITIES }
        val outputModalities = explicitOutputModalities.ifEmpty { AiModelDescriptor.DEFAULT_MODALITIES }

        return AiModelDescriptor(
            id = id,
            displayName = displayName,
            supportsThinking = supportsThinking,
            supportedThinkingLevels = supportedLevels,
            contextLength = explicitContextLength?.takeIf { it > 0 },
            inputModalities = inputModalities,
            outputModalities = outputModalities,
        )
    }

    fun resolveGoogleThinkingConfig(modelOptions: AiModelOptions): JsonObject? {
        val normalizedId = normalizeModelId(modelOptions.id)
        val generationMatch = gemini3Or4Regex.find(normalizedId)
        if (generationMatch != null) {
            val major = generationMatch.groupValues[1].toIntOrNull() ?: 3
            val minor = generationMatch.groupValues[2].toIntOrNull() ?: 0
            val isPro = normalizedId.contains("pro")
            val requiresLowMinimum = major >= 4 || (major == 3 && minor >= 7) || isPro
            val supported = if (requiresLowMinimum) {
                setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH)
            } else {
                setOf(AiThinkingLevel.MINIMAL, AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH)
            }
            val chosen = when (modelOptions.thinkingLevel) {
                AiThinkingLevel.AUTO -> if (requiresLowMinimum) AiThinkingLevel.LOW else AiThinkingLevel.MINIMAL
                AiThinkingLevel.NONE -> if (requiresLowMinimum) AiThinkingLevel.LOW else AiThinkingLevel.MINIMAL
                AiThinkingLevel.MINIMAL -> if (requiresLowMinimum) AiThinkingLevel.LOW else AiThinkingLevel.MINIMAL
                else -> clampThinkingLevel(modelOptions.thinkingLevel, supported)
            }
            return buildJsonObject {
                put("thinkingLevel", chosen.name.lowercase())
            }
        }

        if (normalizedId.startsWith("gemini-2.5")) {
            val isPro = normalizedId.contains("pro")
            val budget = when (modelOptions.thinkingLevel) {
                AiThinkingLevel.AUTO -> if (isPro) 128 else 0
                AiThinkingLevel.NONE -> if (isPro) 128 else 0
                AiThinkingLevel.MINIMAL -> if (isPro) 128 else 256
                AiThinkingLevel.LOW -> 1024
                AiThinkingLevel.MEDIUM -> 4096
                AiThinkingLevel.HIGH -> 8192
            }
            return buildJsonObject {
                put("thinkingBudget", budget)
            }
        }

        val inferred = inferByFamily(AiProtocol.GOOGLE, normalizedId)
        val effectiveSupported = modelOptions.supportedThinkingLevels
            .filterTo(linkedSetOf()) { it != AiThinkingLevel.AUTO }
            .ifEmpty { inferred.levels }
        val effectiveSupportsThinking = modelOptions.supportsThinking || inferred.supportsThinking || effectiveSupported.isNotEmpty()
        if (!effectiveSupportsThinking) return null

        val chosen = if (modelOptions.thinkingLevel == AiThinkingLevel.AUTO) {
            lowestNonAutoLevel(effectiveSupported, allowNone = false)
        } else {
            clampThinkingLevel(modelOptions.thinkingLevel, effectiveSupported.ifEmpty { setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH) })
        }
        val wireLevel = if (chosen == AiThinkingLevel.NONE) AiThinkingLevel.MINIMAL else chosen
        return buildJsonObject {
            put("thinkingLevel", wireLevel.name.lowercase())
        }
    }

    fun resolveOpenAiThinking(
        providerOptions: AiProviderOptions,
        modelOptions: AiModelOptions,
    ): OpenAiThinkingParams {
        val host = extractHost(providerOptions.baseUrl)
        val isOfficialOpenAi = host == "openai.com" || host.endsWith(".openai.com")
        val isOpenRouter = host == "openrouter.ai" || host.endsWith(".openrouter.ai")
        val normalizedId = normalizeModelId(modelOptions.id)
        val isDeepSeekFamily = normalizedId.contains("deepseek") || host.contains("deepseek")

        val inferred = inferByFamily(AiProtocol.OPENAI, normalizedId)
        val effectiveSupportsThinking = modelOptions.supportsThinking || inferred.supportsThinking
        val effectiveSupported = modelOptions.supportedThinkingLevels
            .filterTo(linkedSetOf()) { it != AiThinkingLevel.AUTO }
            .ifEmpty { inferred.levels }

        if (isDeepSeekFamily) {
            if (!effectiveSupportsThinking) return OpenAiThinkingParams()
            val supported = effectiveSupported.ifEmpty { setOf(AiThinkingLevel.LOW, AiThinkingLevel.HIGH) }
            val effectiveLevel = if (modelOptions.thinkingLevel == AiThinkingLevel.AUTO) {
                lowestNonAutoLevel(supported, allowNone = true)
            } else {
                clampThinkingLevel(modelOptions.thinkingLevel, supported)
            }
            if (isOpenRouter) {
                val effort = when (effectiveLevel) {
                    AiThinkingLevel.NONE -> "none"
                    AiThinkingLevel.MINIMAL, AiThinkingLevel.LOW -> "low"
                    else -> "high"
                }
                return OpenAiThinkingParams(reasoningEffort = effort)
            }
            return when (effectiveLevel) {
                AiThinkingLevel.NONE -> OpenAiThinkingParams(
                    thinking = buildJsonObject { put("type", "disabled") },
                )
                AiThinkingLevel.MINIMAL, AiThinkingLevel.LOW -> OpenAiThinkingParams(
                    reasoningEffort = "low",
                    thinking = buildJsonObject { put("type", "enabled") },
                )
                AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH -> OpenAiThinkingParams(
                    reasoningEffort = "high",
                    thinking = buildJsonObject { put("type", "enabled") },
                )
                AiThinkingLevel.AUTO -> OpenAiThinkingParams()
            }
        }

        if (modelOptions.thinkingLevel == AiThinkingLevel.AUTO) {
            // 仅对明确接受 OpenAI `reasoning_effort` 的渠道与模型下发保守最低等级，绝不对未知兼容端点猜测注入
            if (!(isOfficialOpenAi || isOpenRouter)) return OpenAiThinkingParams()
            if (!effectiveSupportsThinking) return OpenAiThinkingParams()
            val chosen = if (AiThinkingLevel.NONE in effectiveSupported) {
                AiThinkingLevel.NONE
            } else if (AiThinkingLevel.MEDIUM in effectiveSupported && AiThinkingLevel.LOW !in effectiveSupported) {
                AiThinkingLevel.MEDIUM
            } else {
                AiThinkingLevel.LOW
            }
            return OpenAiThinkingParams(reasoningEffort = chosen.name.lowercase())
        }

        if (!effectiveSupportsThinking) return OpenAiThinkingParams()

        val chosen = clampThinkingLevel(
            modelOptions.thinkingLevel,
            effectiveSupported.ifEmpty { setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH) },
        )
        return OpenAiThinkingParams(reasoningEffort = chosen.name.lowercase())
    }

    fun resolveAnthropicThinking(modelOptions: AiModelOptions, maxTokens: Int): AnthropicThinkingParams {
        val normalizedId = normalizeModelId(modelOptions.id)
        val inferred = inferByFamily(AiProtocol.ANTHROPIC, normalizedId)
        val effectiveSupportsThinking = modelOptions.supportsThinking || inferred.supportsThinking
        if (!effectiveSupportsThinking) {
            return AnthropicThinkingParams(adjustedMaxTokens = maxTokens)
        }

        if (anthropicAdaptiveRegex.matches(normalizedId)) {
            val effort = when (modelOptions.thinkingLevel) {
                AiThinkingLevel.AUTO, AiThinkingLevel.NONE, AiThinkingLevel.MINIMAL, AiThinkingLevel.LOW -> "low"
                AiThinkingLevel.MEDIUM -> "medium"
                AiThinkingLevel.HIGH -> "high"
            }
            return AnthropicThinkingParams(
                thinking = buildJsonObject { put("type", "adaptive") },
                outputConfig = buildJsonObject { put("effort", effort) },
                adjustedMaxTokens = maxTokens,
            )
        }

        return when (modelOptions.thinkingLevel) {
            AiThinkingLevel.AUTO, AiThinkingLevel.NONE -> AnthropicThinkingParams(
                thinking = buildJsonObject { put("type", "disabled") },
                adjustedMaxTokens = maxTokens,
            )
            AiThinkingLevel.MINIMAL, AiThinkingLevel.LOW -> {
                val budget = 1024
                AnthropicThinkingParams(
                    thinking = buildJsonObject {
                        put("type", "enabled")
                        put("budget_tokens", budget)
                    },
                    adjustedMaxTokens = maxOf(maxTokens, budget + 1024),
                )
            }
            AiThinkingLevel.MEDIUM -> {
                val budget = 4096
                AnthropicThinkingParams(
                    thinking = buildJsonObject {
                        put("type", "enabled")
                        put("budget_tokens", budget)
                    },
                    adjustedMaxTokens = maxOf(maxTokens, budget + 2048),
                )
            }
            AiThinkingLevel.HIGH -> {
                val budget = 8192
                AnthropicThinkingParams(
                    thinking = buildJsonObject {
                        put("type", "enabled")
                        put("budget_tokens", budget)
                    },
                    adjustedMaxTokens = maxOf(maxTokens, budget + 2048),
                )
            }
        }
    }

    fun resolveOllamaThinkValue(modelOptions: AiModelOptions): JsonElement? {
        val normalizedId = normalizeModelId(modelOptions.id)
        val inferred = inferByFamily(AiProtocol.OLLAMA, normalizedId)
        val effectiveSupportsThinking = modelOptions.supportsThinking || inferred.supportsThinking
        if (!effectiveSupportsThinking) return null

        val isStringLevelModel = normalizedId.startsWith("gpt-oss") ||
            (AiThinkingLevel.NONE !in modelOptions.supportedThinkingLevels &&
                AiThinkingLevel.MEDIUM in modelOptions.supportedThinkingLevels &&
                AiThinkingLevel.LOW in modelOptions.supportedThinkingLevels)

        if (isStringLevelModel) {
            val chosen = when (modelOptions.thinkingLevel) {
                AiThinkingLevel.AUTO, AiThinkingLevel.NONE, AiThinkingLevel.MINIMAL, AiThinkingLevel.LOW -> "low"
                AiThinkingLevel.MEDIUM -> "medium"
                AiThinkingLevel.HIGH -> "high"
            }
            return JsonPrimitive(chosen)
        }

        val enabled = when (modelOptions.thinkingLevel) {
            AiThinkingLevel.AUTO, AiThinkingLevel.NONE -> false
            AiThinkingLevel.MINIMAL, AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH -> true
        }
        return JsonPrimitive(enabled)
    }

    private data class FamilyInference(
        val supportsThinking: Boolean = false,
        val levels: Set<AiThinkingLevel> = emptySet(),
    )

    private fun inferByFamily(protocol: AiProtocol, normalizedId: String): FamilyInference {
        if (normalizedId.isEmpty()) return FamilyInference()

        // Google Gemini 家族
        if (protocol == AiProtocol.GOOGLE || normalizedId.startsWith("gemini-")) {
            val match = gemini3Or4Regex.find(normalizedId)
            if (match != null) {
                val major = match.groupValues[1].toIntOrNull() ?: 3
                val minor = match.groupValues[2].toIntOrNull() ?: 0
                val isPro = normalizedId.contains("pro")
                val levels = if (major >= 4 || (major == 3 && minor >= 7) || isPro) {
                    setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH)
                } else {
                    setOf(AiThinkingLevel.MINIMAL, AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH)
                }
                return FamilyInference(supportsThinking = true, levels = levels)
            }
            if (normalizedId.startsWith("gemini-2.5")) {
                val isPro = normalizedId.contains("pro")
                val levels = if (isPro) {
                    setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH)
                } else {
                    setOf(AiThinkingLevel.NONE, AiThinkingLevel.MINIMAL, AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH)
                }
                return FamilyInference(supportsThinking = true, levels = levels)
            }
            if (normalizedId.contains("thinking")) {
                return FamilyInference(
                    supportsThinking = true,
                    levels = setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH),
                )
            }
            return FamilyInference()
        }

        // Anthropic Claude 家族
        if (protocol == AiProtocol.ANTHROPIC || normalizedId.startsWith("claude-")) {
            if (anthropicAdaptiveRegex.matches(normalizedId)) {
                return FamilyInference(
                    supportsThinking = true,
                    levels = setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH),
                )
            }
            if (anthropicThinkingRegex.matches(normalizedId)) {
                return FamilyInference(
                    supportsThinking = true,
                    levels = setOf(AiThinkingLevel.NONE, AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH),
                )
            }
            return FamilyInference()
        }

        // OpenAI o-series 与 GPT-5+ 推理家族
        if (normalizedId == "o1" || normalizedId.startsWith("o1-") ||
            normalizedId == "o3" || normalizedId.startsWith("o3-") ||
            normalizedId == "o4" || normalizedId.startsWith("o4-")
        ) {
            return FamilyInference(
                supportsThinking = true,
                levels = setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH),
            )
        }
        if ((normalizedId.startsWith("gpt-5") || normalizedId.startsWith("gpt-6")) && !normalizedId.contains("chat")) {
            val levels = if (normalizedId.contains("pro")) {
                setOf(AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH)
            } else {
                setOf(AiThinkingLevel.MINIMAL, AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH)
            }
            return FamilyInference(supportsThinking = true, levels = levels)
        }

        // Ollama / DeepSeek-R1 / Qwen3 / QwQ / GPT-OSS
        if (normalizedId.startsWith("gpt-oss")) {
            return FamilyInference(
                supportsThinking = true,
                levels = setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH),
            )
        }
        if (protocol == AiProtocol.OLLAMA && (normalizedId.startsWith("deepseek-r1") || normalizedId.startsWith("qwq"))) {
            return FamilyInference(
                supportsThinking = true,
                levels = setOf(AiThinkingLevel.NONE, AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH),
            )
        }
        if (normalizedId.startsWith("qwen3") && !normalizedId.contains("instruct") && !normalizedId.contains("embedding")) {
            return FamilyInference(
                supportsThinking = true,
                levels = setOf(AiThinkingLevel.NONE, AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH),
            )
        }
        if (normalizedId.startsWith("deepseek")) {
            // 纯推理模型（如 deepseek-reasoner / deepseek-r1）：支持 LOW..HIGH（不可关闭）
            if (normalizedId == "deepseek-reasoner" ||
                normalizedId.startsWith("deepseek-reasoner-") ||
                normalizedId.startsWith("deepseek-r1") ||
                normalizedId.contains("thinking")
            ) {
                return FamilyInference(
                    supportsThinking = true,
                    levels = setOf(AiThinkingLevel.LOW, AiThinkingLevel.HIGH),
                )
            }
            // 新代混合思考模型（如 deepseek-flash / deepseek-chat / deepseek-v3* / deepseek-v4*）：支持 NONE / LOW / HIGH，AUTO 默认取 NONE
            if (normalizedId == "deepseek-flash" ||
                normalizedId.startsWith("deepseek-flash-") ||
                normalizedId == "deepseek-chat" ||
                normalizedId.startsWith("deepseek-chat-") ||
                normalizedId.startsWith("deepseek-v3") ||
                normalizedId.startsWith("deepseek-v4")
            ) {
                return FamilyInference(
                    supportsThinking = true,
                    levels = setOf(AiThinkingLevel.NONE, AiThinkingLevel.LOW, AiThinkingLevel.HIGH),
                )
            }
        }

        return FamilyInference()
    }

    private fun clampThinkingLevel(
        desired: AiThinkingLevel,
        supported: Set<AiThinkingLevel>,
    ): AiThinkingLevel {
        val candidates = supported.filter { it != AiThinkingLevel.AUTO }.sortedBy { it.ordinal }
        if (candidates.isEmpty()) return desired
        if (desired in candidates) return desired
        val targetOrdinal = desired.ordinal
        return candidates.minBy { kotlin.math.abs(it.ordinal - targetOrdinal) }
    }

    private fun lowestNonAutoLevel(
        supported: Set<AiThinkingLevel>,
        allowNone: Boolean,
    ): AiThinkingLevel {
        val candidates = supported
            .filter { it != AiThinkingLevel.AUTO && (allowNone || it != AiThinkingLevel.NONE) }
            .sortedBy { it.ordinal }
        return candidates.firstOrNull() ?: AiThinkingLevel.LOW
    }

    private fun normalizeModelId(id: String): String {
        return id.trim().lowercase().removePrefix("models/").substringAfterLast('/')
    }

    private fun extractHost(baseUrl: String): String {
        return runCatching { URI.create(baseUrl.trim()).host?.lowercase().orEmpty() }.getOrDefault("")
    }
}
