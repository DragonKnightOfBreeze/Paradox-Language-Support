package icu.windea.pls.ai.model

/**
 * 轻量级文本 Token 估算器。
 *
 * 在不引入重型外部分词器依赖的前提下，按 CJK 字符与非 CJK 字符混合比例进行保守估算，
 * 用于上下文预算控制与分块双阈值裁剪。
 */
class AiTokenEstimator {
    /**
     * 估算单段文本的大致 Token 数量。
     *
     * - 空文本返回 `0`；
     * - 中日韩表意文字、假名、谚文等按约 `1` Token/字估算；
     * - 其余 ASCII/拉丁字符按约 `4` 字符/`1` Token 向上取整估算。
     */
    fun estimateTokens(text: String): Int {
        if (text.isEmpty()) return 0
        var cjkCount = 0
        var otherCount = 0
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            i += Character.charCount(cp)
            if (isCjkCodePoint(cp)) {
                cjkCount++
            } else {
                otherCount++
            }
        }
        val otherTokens = if (otherCount == 0) 0 else (otherCount + 3) / 4
        return (cjkCount + otherTokens).coerceAtLeast(1)
    }

    /** 估算多段文本的总 Token 数量。 */
    @Suppress("unused")
    fun estimateTokens(texts: Iterable<String>): Int {
        var total = 0
        for (text in texts) {
            total += estimateTokens(text)
        }
        return total
    }

    private fun isCjkCodePoint(cp: Int): Boolean {
        return when (Character.UnicodeScript.of(cp)) {
            Character.UnicodeScript.HAN,
            Character.UnicodeScript.HIRAGANA,
            Character.UnicodeScript.KATAKANA,
            Character.UnicodeScript.HANGUL,
            Character.UnicodeScript.BOPOMOFO -> true
            else -> false
        }
    }

    companion object {
        @JvmField
        val DEFAULT: AiTokenEstimator = AiTokenEstimator()
    }
}
