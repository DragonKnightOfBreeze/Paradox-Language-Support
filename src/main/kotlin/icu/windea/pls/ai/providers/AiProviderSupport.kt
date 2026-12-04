package icu.windea.pls.ai.providers

import icu.windea.pls.ai.model.AiChatRequest
import icu.windea.pls.ai.model.AiRole
import icu.windea.pls.core.data.JsonOptions
import icu.windea.pls.core.data.JsonService
import icu.windea.pls.core.data.deepMerge
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import java.net.URI
import kotlin.collections.iterator

object AiProviderSupport {
    private val compactJsonOptions = JsonOptions(
        prettyPrint = false,
        prettyPrintIndent = "    ",
        encodeDefaults = true,
        explicitNulls = false,
    )

    fun buildEndpointUri(baseUrl: String, relativePath: String): URI {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val cleanPath = relativePath.trimStart('/')
        return URI.create("$cleanBase/$cleanPath")
    }

    fun mergeHeaders(
        defaults: Map<String, String>,
        vararg overrides: Map<String, String>,
    ): Map<String, String> {
        val result = linkedMapOf<String, String>()
        putHeaders(result, defaults)
        for (override in overrides) {
            putHeaders(result, override)
        }
        return result
    }

    private fun putHeaders(target: MutableMap<String, String>, source: Map<String, String>) {
        for ((k, v) in source) {
            val key = k.trim()
            if (key.isEmpty()) continue
            // 按大小写无关替换同名 header，避免重复发送冲突请求头
            val existingKey = target.keys.firstOrNull { it.equals(key, ignoreCase = true) }
            if (existingKey != null && existingKey != key) {
                target.remove(existingKey)
            }
            target[key] = v
        }
    }

    fun buildMergedJsonBody(
        providerExtra: JsonObject?,
        modelExtra: JsonObject?,
        requestExtra: JsonObject?,
        builderAction: JsonObjectBuilder.() -> Unit,
    ): String {
        var merged = buildJsonObject(builderAction)
        for (extra in listOf(providerExtra, modelExtra, requestExtra)) {
            if (!extra.isNullOrEmpty()) {
                merged = merged.deepMerge(extra)
            }
        }
        return JsonService.write(merged, compactJsonOptions)
    }

    fun collectSystemPrompt(request: AiChatRequest): String? {
        val parts = buildList {
            request.systemPrompt?.takeIf { it.isNotBlank() }?.let { add(it) }
            for (msg in request.messages) {
                if (msg.role == AiRole.SYSTEM && msg.content.isNotBlank()) {
                    add(msg.content)
                }
            }
        }
        return if (parts.isEmpty()) null else parts.joinToString("\n\n")
    }
}
