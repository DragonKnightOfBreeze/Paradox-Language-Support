package icu.windea.pls.ai.prompts

import icu.windea.pls.ChronicleFacade
import icu.windea.pls.core.loadText
import icu.windea.pls.core.util.cache.CacheBuilder

/**
 * 轻量级静态提示词资源加载器与受控 `{{var}}` 占位符渲染器。
 *
 * 基于仓库既有的 [loadText] 加载类路径下的纯英文静态片段并加以缓存，
 * 不解析任何控制流或包含指令，并在渲染时严格校验缺失与多余变量。
 */
class AiPromptLoader(
    private val locationClass: Class<*> = ChronicleFacade::class.java,
) {
    private val cache = CacheBuilder("expireAfterAccess=1h").build<String, String> { path ->
        loadText(path, locationClass)
    }

    /** 加载并缓存指定类路径下的提示词片段原文。 */
    fun load(path: String): String {
        val normalized = normalizePath(path)
        return cache.get(normalized)
    }

    /** 提取模板文本中声明的全部 `{{var}}` 占位符名称（保持首次出现顺序）。 */
    fun extractPlaceholders(template: String): Set<String> {
        val keys = linkedSetOf<String>()
        for (match in PLACEHOLDER_REGEX.findAll(template)) {
            keys += match.groupValues[1]
        }
        return keys
    }

    /** 加载指定路径模板并用 [variables] 执行受控单趟替换，缺失或多余变量时抛出 [IllegalArgumentException]。 */
    fun render(path: String, variables: Map<String, String> = emptyMap()): String {
        val normalized = normalizePath(path)
        val template = cache.get(normalized)
        return renderTemplate(template, variables, sourceName = normalized)
    }

    /** 对给定模板文本用 [variables] 执行受控单趟替换，缺失或多余变量时抛出 [IllegalArgumentException]。 */
    fun renderTemplate(
        template: String,
        variables: Map<String, String> = emptyMap(),
        sourceName: String = "<inline>",
    ): String {
        val placeholders = extractPlaceholders(template)
        val missingKeys = placeholders - variables.keys
        if (missingKeys.isNotEmpty()) {
            throw IllegalArgumentException(
                "Missing prompt variable(s) for $sourceName: ${missingKeys.sorted().joinToString()}",
            )
        }
        val extraKeys = variables.keys - placeholders
        if (extraKeys.isNotEmpty()) {
            throw IllegalArgumentException(
                "Unused prompt variable(s) for $sourceName: ${extraKeys.sorted().joinToString()}",
            )
        }
        if (placeholders.isEmpty()) return template.trimEnd()
        return PLACEHOLDER_REGEX.replace(template) { match ->
            variables.getValue(match.groupValues[1])
        }.trimEnd()
    }

    private fun normalizePath(path: String): String {
        val clean = path.replace('\\', '/').trimStart('/')
        require(clean.isNotEmpty()) { "Prompt path must not be blank" }
        return "/$clean"
    }

    companion object {
        private val PLACEHOLDER_REGEX = Regex("\\{\\{([a-zA-Z0-9_]+)\\}\\}")

        val DEFAULT: AiPromptLoader = AiPromptLoader()
    }
}
