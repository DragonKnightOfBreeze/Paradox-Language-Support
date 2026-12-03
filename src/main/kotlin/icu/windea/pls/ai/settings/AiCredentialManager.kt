package icu.windea.pls.ai.settings

import com.intellij.credentialStore.CredentialAttributes
import com.intellij.credentialStore.generateServiceName
import com.intellij.ide.passwordSafe.PasswordSafe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * AI 服务提供商凭据异步存储与环境变量解析管理器。
 *
 * 彻底替代旧版基于属性委托的同步 `PasswordSafe` 访问：
 * - 所有 `PasswordSafe` 读写均显式调度至 [Dispatchers.IO]，避免阻塞 EDT；
 * - 使用稳定的提供商 ID 构造凭据键，不随展示名称变更而失效；
 * - 提供日志与通知文本的密钥脱敏辅助，防止明文密钥或敏感请求头外泄。
 */
object AiCredentialManager {
    private const val SUBSYSTEM = "ParadoxChronicle.AI.Provider"

    private val sensitiveHeaderNames = setOf(
        "authorization",
        "x-api-key",
        "x-goog-api-key",
        "api-key",
        "cookie",
        "set-cookie",
        "x-auth-token",
    )

    private val bearerTokenRegex = Regex("""(?i)(Bearer\s+)([^\s,;]+)""")
    private val headerKeyRegex = Regex("""(?i)((?:x-api-key|x-goog-api-key|api-key)\s*[:=]\s*)([^\s,;]+)""")
    private val queryKeyRegex = Regex("""(?i)([?&]key=)([^&\s]+)""")

    private fun attributes(providerId: String): CredentialAttributes {
        val cleanId = providerId.trim()
        require(cleanId.isNotEmpty()) { "providerId must not be blank" }
        return CredentialAttributes(generateServiceName(SUBSYSTEM, cleanId))
    }

    /** 在 [Dispatchers.IO] 上异步读取指定 [providerId] 对应的 API Key。 */
    suspend fun getApiKey(providerId: String): String? {
        if (providerId.isBlank()) return null
        return withContext(Dispatchers.IO) {
            PasswordSafe.instance.getPassword(attributes(providerId))?.trim()?.takeIf { it.isNotEmpty() }
        }
    }

    /** 在 [Dispatchers.IO] 上异步保存或清除指定 [providerId] 对应的 API Key。 */
    suspend fun setApiKey(providerId: String, apiKey: String?) {
        if (providerId.isBlank()) return
        val normalized = apiKey?.trim()?.takeIf { it.isNotEmpty() }
        withContext(Dispatchers.IO) {
            PasswordSafe.instance.setPassword(attributes(providerId), normalized)
        }
    }

    /** 检查指定 [providerId] 是否已在 `PasswordSafe` 中保存非空 API Key。 */
    suspend fun hasApiKey(providerId: String): Boolean {
        return getApiKey(providerId) != null
    }

    /** 在 [Dispatchers.IO] 上异步删除指定 [providerId] 的 API Key。 */
    suspend fun removeApiKey(providerId: String) {
        setApiKey(providerId, null)
    }

    /** 按优先级从 [environment] 读取候选环境变量 [envNames] 中的首个非空值。 */
    fun resolveEnvApiKey(
        envNames: List<String>,
        environment: Map<String, String> = System.getenv(),
    ): String? {
        for (rawName in envNames) {
            val name = rawName.trim()
            if (name.isEmpty()) continue
            val value = environment[name]?.trim()
            if (!value.isNullOrEmpty()) return value
        }
        return null
    }

    /**
     * 解析指定 [provider] 最终生效的 API Key。
     *
     * 当 `preferEnvApiKey == true` 时优先使用环境变量并回退至 `PasswordSafe`；否则优先使用 `PasswordSafe` 并回退至环境变量。
     */
    suspend fun resolveEffectiveApiKey(
        provider: AiProviderSettings,
        environment: Map<String, String> = System.getenv(),
    ): String? {
        val envKey = resolveEnvApiKey(provider.apiKeyEnvNames, environment)
        if (provider.preferEnvApiKey && envKey != null) return envKey
        val storedKey = getApiKey(provider.id)
        return if (provider.preferEnvApiKey) {
            envKey ?: storedKey
        } else {
            storedKey ?: envKey
        }
    }

    /**
     * 解析设置页/弹窗草稿中待测试连接或拉取模型的有效 API Key。
     *
     * 若 [draftApiKey] 非空则优先于持久化凭据使用（仍遵循 `preferEnvApiKey` 优先级）。
     */
    suspend fun resolveDraftApiKey(
        provider: AiProviderSettings,
        draftApiKey: String?,
        environment: Map<String, String> = System.getenv(),
    ): String? {
        val explicitDraft = draftApiKey?.trim()?.takeIf { it.isNotEmpty() }
        val envKey = resolveEnvApiKey(provider.apiKeyEnvNames, environment)
        if (provider.preferEnvApiKey && envKey != null) return envKey
        if (explicitDraft != null) return explicitDraft
        val storedKey = getApiKey(provider.id)
        return if (provider.preferEnvApiKey) {
            envKey ?: storedKey
        } else {
            storedKey ?: envKey
        }
    }

    /**
     * 对面向日志或通知展示的文本执行密钥与鉴权头脱敏。
     */
    fun redactSecrets(text: String, secrets: Iterable<String?> = emptyList()): String {
        if (text.isEmpty()) return text
        var result = text
        for (rawSecret in secrets) {
            val secret = rawSecret?.trim() ?: continue
            if (secret.length >= 4) {
                result = result.replace(secret, "***")
            }
        }
        result = bearerTokenRegex.replace(result) { "${it.groupValues[1]}***" }
        result = headerKeyRegex.replace(result) { "${it.groupValues[1]}***" }
        result = queryKeyRegex.replace(result) { "${it.groupValues[1]}***" }
        return result
    }

    /**
     * 对 HTTP 请求头映射执行脱敏，确保敏感凭据值不会被写入日志。
     */
    fun sanitizeHeadersForLog(headers: Map<String, String>): Map<String, String> {
        if (headers.isEmpty()) return emptyMap()
        return headers.mapValues { (name, value) ->
            if (name.trim().lowercase() in sensitiveHeaderNames) "***" else value
        }
    }
}
