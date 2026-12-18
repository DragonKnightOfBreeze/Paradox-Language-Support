package icu.windea.pls.ai.model

import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see AiTokenEstimator
 */
@RunWith(JUnit4::class)
class AiTokenEstimatorTest {
    private val estimator = AiTokenEstimator.DEFAULT

    @Test
    fun estimateTokens_emptyReturnsZero() {
        Assert.assertEquals(0, estimator.estimateTokens(""))
    }

    @Test
    fun estimateTokens_asciiRoundsUpByFourChars() {
        Assert.assertEquals(1, estimator.estimateTokens("a"))
        Assert.assertEquals(1, estimator.estimateTokens("abcd"))
        Assert.assertEquals(2, estimator.estimateTokens("abcde"))
        Assert.assertEquals(2, estimator.estimateTokens("abcdefgh"))
    }

    @Test
    fun estimateTokens_cjkScriptsCountOneTokenPerCodePoint() {
        // Han, Hiragana, Katakana, Hangul, Bopomofo
        val sample = "汉字あア한ㄅ"
        Assert.assertEquals(6, estimator.estimateTokens(sample))
    }

    @Test
    fun estimateTokens_mixedCjkAsciiAndSupplementaryCodePoint() {
        // "你好" = 2 CJK tokens; " world!" = 7 chars -> (7 + 3) / 4 = 2 tokens -> total 4
        Assert.assertEquals(4, estimator.estimateTokens("你好 world!"))
        // Surrogate pair (1 code point) + "hi" = 3 non-CJK code points -> (3 + 3) / 4 = 1 token
        Assert.assertEquals(1, estimator.estimateTokens("\uD83D\uDE00hi"))
    }

    @Test
    fun estimateTokens_iterableSumsEachEntry() {
        val texts = listOf("", "abcd", "abcde", "你好")
        Assert.assertEquals(0 + 1 + 2 + 2, estimator.estimateTokens(texts))
    }
}
