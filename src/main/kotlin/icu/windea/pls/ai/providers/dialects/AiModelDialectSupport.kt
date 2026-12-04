package icu.windea.pls.ai.providers.dialects

import icu.windea.pls.ai.providers.AiModality
import icu.windea.pls.ai.providers.AiModelDescriptor
import icu.windea.pls.ai.providers.AiModelOptions
import icu.windea.pls.ai.providers.AiThinkingLevel
import java.net.URI
import kotlin.collections.plusAssign
import kotlin.math.abs

/**
 * 协议与方言共享的无状态模型能力与思考等级辅助工具。
 */
object AiModelDialectSupport {
    fun normalizeModelId(id: String): String {
        return id.trim().lowercase().removePrefix("models/").substringAfterLast('/')
    }

    fun extractHost(baseUrl: String): String {
        return runCatching { URI.create(baseUrl.trim()).host?.lowercase().orEmpty() }.getOrDefault("")
    }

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

    fun inferByDialects(normalizedModelId: String, dialects: List<AiModelDialect>): AiModelThinkingCapability {
        if (normalizedModelId.isEmpty()) return AiModelThinkingCapability()
        for (dialect in dialects) {
            if (!dialect.matches(normalizedModelId, providerHost = null)) continue
            dialect.inferThinking(normalizedModelId)?.let { return it }
        }
        return AiModelThinkingCapability()
    }

    fun inferDescriptor(
        id: String,
        displayName: String = id,
        dialects: List<AiModelDialect>,
        explicitSupportsThinking: Boolean? = null,
        explicitSupportedLevels: Set<AiThinkingLevel> = emptySet(),
        explicitContextLength: Int? = null,
        explicitInputModalities: Set<AiModality> = emptySet(),
        explicitOutputModalities: Set<AiModality> = emptySet(),
    ): AiModelDescriptor {
        val inferred = inferByDialects(normalizeModelId(id), dialects)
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
            inferred.supportedLevels.isNotEmpty() -> inferred.supportedLevels
            else -> setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH)
        }

        return AiModelDescriptor(
            id = id,
            displayName = displayName,
            supportsThinking = supportsThinking,
            supportedThinkingLevels = supportedLevels,
            contextLength = explicitContextLength?.takeIf { it > 0 },
            inputModalities = explicitInputModalities.ifEmpty { AiModelDescriptor.DEFAULT_MODALITIES },
            outputModalities = explicitOutputModalities.ifEmpty { AiModelDescriptor.DEFAULT_MODALITIES },
        )
    }

    fun resolveThinkingCapability(
        modelOptions: AiModelOptions,
        dialects: List<AiModelDialect>,
    ): AiModelThinkingCapability {
        val inferred = inferByDialects(normalizeModelId(modelOptions.id), dialects)
        val supported = modelOptions.supportedThinkingLevels
            .filterTo(linkedSetOf()) { it != AiThinkingLevel.AUTO }
            .ifEmpty { inferred.supportedLevels }
        val supports = modelOptions.supportsThinking || inferred.supportsThinking || supported.isNotEmpty()
        return AiModelThinkingCapability(supportsThinking = supports, supportedLevels = supported)
    }

    fun clampThinkingLevel(desired: AiThinkingLevel, supported: Set<AiThinkingLevel>): AiThinkingLevel {
        val candidates = supported.filter { it != AiThinkingLevel.AUTO }.sortedBy { it.ordinal }
        if (candidates.isEmpty()) return desired
        if (desired in candidates) return desired
        val targetOrdinal = desired.ordinal
        return candidates.minBy { abs(it.ordinal - targetOrdinal) }
    }

    fun lowestNonAutoLevel(supported: Set<AiThinkingLevel>, allowNone: Boolean): AiThinkingLevel {
        val candidates = supported
            .filter { it != AiThinkingLevel.AUTO && (allowNone || it != AiThinkingLevel.NONE) }
            .sortedBy { it.ordinal }
        return candidates.firstOrNull() ?: AiThinkingLevel.LOW
    }
}
