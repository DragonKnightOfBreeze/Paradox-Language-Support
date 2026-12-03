package icu.windea.pls.ai.providers

/**
 * 轻量级快速模型启发式选择器。
 *
 * 用于从在线拉取的模型列表或候选集合中优先挑选轻量（含 `flash` / `mini` / `nano` / `haiku` / `lite` / `luna`）
 * 且语义版本号最新的对话模型；对多模型聚合中转渠道支持按主流厂商家族优先级收敛选型。
 */
class AiModelSelector {
    private val fastKeywords = setOf(
        "flash",
        "mini",
        "nano",
        "haiku",
        "lite",
        "luna",
    )
    private val aggregatorFamilyRanks = mapOf(
        "deepseek" to 0,
        "gpt" to 1,
        "claude" to 2,
        "gemini" to 3,
    )
    private val nonChatKeywords = setOf(
        "embedding",
        "embed",
        "whisper",
        "tts",
        "dall-e",
        "moderation",
        "rerank",
        "imagen",
        "veo",
        "transcribe",
        "realtime",
        "audio",
        "image",
        "live",
        "robotics",
    )
    private val reasoningKeywords = setOf(
        "reasoner",
        "thinking",
        "r1",
        "o1",
        "o3",
        "o4",
    )
    private val unstableKeywords = setOf(
        "preview",
        "exp",
        "experimental",
        "alpha",
        "beta",
    )

    private val tokenSplitRegex = Regex("""[-_:/\s]+""")
    private val dottedVersionRegex = Regex("""^v?(\d{1,2}(?:\.\d{1,2})+)[a-z]?$""")
    private val singleVersionRegex = Regex("""^v?(\d{1,2})[a-z]?$""")
    private val sizeOrContextRegex = Regex("""^\d+(?:\.\d+)?[kmb]$""")
    private val dateStampRegex = Regex("""^(20\d{6})$""")
    private val isoYearRegex = Regex("""^(20\d{2})$""")
    private val twoDigitRegex = Regex("""^\d{2}$""")

    /**
     * 从描述符列表中挑选最符合快速且最新的模型，列表为空时返回 `null`。
     *
     * 当 [isAggregator] 为 `true` 时，优先保证非推理对话能力并按 `deepseek` → `gpt` → `claude` → `gemini` 家族优先级选型。
     */
    fun selectFastModel(models: List<AiModelDescriptor>, isAggregator: Boolean = false): AiModelDescriptor? {
        return models.minWithOrNull(comparatorFor(isAggregator))
    }

    /** 从模型 ID 集合中挑选最符合快速且最新的模型 ID，集合为空时返回 `null`。 */
    fun selectFastModelId(modelIds: Iterable<String>, isAggregator: Boolean = false): String? {
        return modelIds.map { AiModelDescriptor(id = it) }.minWithOrNull(comparatorFor(isAggregator))?.id
    }

    /** 判断模型 ID 是否命中轻量快速关键字。 */
    fun isFastModelId(modelId: String): Boolean {
        val tokens = tokenize(modelId)
        return tokens.any { it in fastKeywords }
    }

    private fun comparatorFor(isAggregator: Boolean): Comparator<AiModelDescriptor> {
        return Comparator { a, b ->
            compareScores(score(a.id), score(b.id), isAggregator = isAggregator)
        }
    }

    private fun score(modelId: String): ModelScore {
        val tokens = tokenize(modelId)
        val isChatCapable = tokens.none { it in nonChatKeywords }
        val isFast = tokens.any { it in fastKeywords }
        val isStable = tokens.none { it in unstableKeywords }
        val isNonReasoning = tokens.none { it in reasoningKeywords }
        val familyRank = resolveFamilyRank(tokens)
        val version = extractVersion(tokens)
        val dateStamp = extractDateStamp(tokens)
        return ModelScore(
            isChatCapable = isChatCapable,
            isFast = isFast,
            familyRank = familyRank,
            version = version,
            isStable = isStable,
            dateStamp = dateStamp,
            isNonReasoning = isNonReasoning,
            id = modelId,
        )
    }

    private fun resolveFamilyRank(tokens: List<String>): Int {
        var bestRank = Int.MAX_VALUE
        for (token in tokens) {
            val rank = aggregatorFamilyRanks[token] ?: continue
            if (rank < bestRank) bestRank = rank
        }
        return bestRank
    }

    private fun tokenize(modelId: String): List<String> {
        // 去掉组织前缀（如 openai/gpt-4o-mini）后按常见分隔符拆词
        val normalized = modelId.substringAfterLast('/').lowercase()
        return normalized.split(tokenSplitRegex).filter { it.isNotEmpty() }
    }

    private fun extractVersion(tokens: List<String>): List<Int> {
        val dateIndices = findHyphenatedDateTokenIndices(tokens)
        for (i in tokens.indices) {
            if (i in dateIndices) continue
            val token = tokens[i]
            // 排除 32k / 128k（上下文长度）与 7b / 70b（参数规模）等非版本号词元
            if (sizeOrContextRegex.matches(token)) continue
            val dotted = dottedVersionRegex.matchEntire(token)
            if (dotted != null) {
                return dotted.groupValues[1].split('.').mapNotNull { it.toIntOrNull() }
            }
            val single = singleVersionRegex.matchEntire(token)
            if (single != null) {
                val major = single.groupValues[1].toIntOrNull() ?: continue
                // 兼容 claude-3-5-haiku / claude-haiku-4-5 这类用短横线分隔的主次版本号
                val nextIndex = i + 1
                val nextToken = if (nextIndex !in dateIndices) tokens.getOrNull(nextIndex) else null
                val nextSingle = nextToken?.takeUnless { sizeOrContextRegex.matches(it) }?.let { singleVersionRegex.matchEntire(it) }
                val minor = nextSingle?.groupValues?.get(1)?.toIntOrNull()
                return if (minor != null) listOf(major, minor) else listOf(major)
            }
        }
        return emptyList()
    }

    private fun extractDateStamp(tokens: List<String>): Int {
        for (i in tokens.indices.reversed()) {
            val match = dateStampRegex.matchEntire(tokens[i])
            if (match != null) {
                return match.groupValues[1].toIntOrNull() ?: 0
            }
            if (isIsoDateStart(tokens, i)) {
                return "${tokens[i]}${tokens[i + 1]}${tokens[i + 2]}".toIntOrNull() ?: 0
            }
        }
        return 0
    }

    private fun findHyphenatedDateTokenIndices(tokens: List<String>): Set<Int> {
        if (tokens.size < 3) return emptySet()
        val indices = hashSetOf<Int>()
        for (i in 0..tokens.size - 3) {
            if (isIsoDateStart(tokens, i)) {
                indices += i
                indices += i + 1
                indices += i + 2
            }
        }
        return indices
    }

    private fun isIsoDateStart(tokens: List<String>, index: Int): Boolean {
        if (index + 2 >= tokens.size) return false
        if (!isoYearRegex.matches(tokens[index])) return false
        val month = tokens[index + 1].takeIf { twoDigitRegex.matches(it) }?.toIntOrNull() ?: return false
        val day = tokens[index + 2].takeIf { twoDigitRegex.matches(it) }?.toIntOrNull() ?: return false
        return month in 1..12 && day in 1..31
    }

    private fun compareScores(a: ModelScore, b: ModelScore, isAggregator: Boolean): Int {
        if (a.isChatCapable != b.isChatCapable) return if (a.isChatCapable) -1 else 1
        if (isAggregator) {
            if (a.isNonReasoning != b.isNonReasoning) return if (a.isNonReasoning) -1 else 1
            if (a.familyRank != b.familyRank) return a.familyRank.compareTo(b.familyRank)
            if (a.isFast != b.isFast) return if (a.isFast) -1 else 1
            val versionCmp = compareVersionsDesc(a.version, b.version)
            if (versionCmp != 0) return versionCmp
            if (a.isStable != b.isStable) return if (a.isStable) -1 else 1
            if (a.dateStamp != b.dateStamp) return b.dateStamp.compareTo(a.dateStamp)
            return a.id.compareTo(b.id)
        }
        if (a.isFast != b.isFast) return if (a.isFast) -1 else 1
        val versionCmp = compareVersionsDesc(a.version, b.version)
        if (versionCmp != 0) return versionCmp
        if (a.isStable != b.isStable) return if (a.isStable) -1 else 1
        if (a.dateStamp != b.dateStamp) return b.dateStamp.compareTo(a.dateStamp)
        if (a.isNonReasoning != b.isNonReasoning) return if (a.isNonReasoning) -1 else 1
        return a.id.compareTo(b.id)
    }

    private fun compareVersionsDesc(a: List<Int>, b: List<Int>): Int {
        if (a.isEmpty() && b.isEmpty()) return 0
        if (a.isEmpty()) return 1
        if (b.isEmpty()) return -1
        val maxLen = maxOf(a.size, b.size)
        for (i in 0 until maxLen) {
            val va = a.getOrElse(i) { 0 }
            val vb = b.getOrElse(i) { 0 }
            if (va != vb) return vb.compareTo(va)
        }
        return 0
    }

    private data class ModelScore(
        val isChatCapable: Boolean,
        val isFast: Boolean,
        val familyRank: Int,
        val version: List<Int>,
        val isStable: Boolean,
        val dateStamp: Int,
        val isNonReasoning: Boolean,
        val id: String,
    )

    companion object {
        @JvmField
        val DEFAULT: AiModelSelector = AiModelSelector()
    }
}
