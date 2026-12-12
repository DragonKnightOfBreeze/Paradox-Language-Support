package icu.windea.pls.ai.provider.dialects

import icu.windea.pls.ai.provider.AiModelOptions
import icu.windea.pls.ai.provider.AiProtocol
import icu.windea.pls.ai.provider.AiProviderOptions
import icu.windea.pls.ai.provider.AiThinkingLevel
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see OpenAiModelDialect
 * @see QwenModelDialect
 * @see DeepSeekModelDialect
 * @see ClaudeModelDialect
 * @see GeminiModelDialect
 */
@RunWith(Enclosed::class)
class AiModelDialectsTest {
    // region OpenAI Dialect

    @RunWith(JUnit4::class)
    class OpenAiTests {
        private val dialect = OpenAiModelDialect.DEFAULT

        @Test
        fun inferThinking_coversOSeriesOssGpt5AndExcludesChat() {
            val o3 = dialect.inferThinking("o3-mini")
            Assert.assertTrue(o3?.supportsThinking == true)
            Assert.assertEquals(setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH), o3?.supportedLevels)

            val oss = dialect.inferThinking("gpt-oss-120b")
            Assert.assertTrue(oss?.supportsThinking == true)

            val gpt5 = dialect.inferThinking("gpt-5-mini")
            Assert.assertEquals(
                setOf(AiThinkingLevel.MINIMAL, AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH),
                gpt5?.supportedLevels,
            )

            val gpt5Pro = dialect.inferThinking("gpt-5-pro")
            Assert.assertEquals(setOf(AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH), gpt5Pro?.supportedLevels)

            Assert.assertNull(dialect.inferThinking("gpt-5-chat-latest"))
            Assert.assertNull(dialect.inferThinking("gpt-4o"))
        }
    }

    // endregion

    // region Qwen Dialect

    @RunWith(JUnit4::class)
    class QwenTests {
        private val dialect = QwenModelDialect.DEFAULT

        @Test
        fun inferThinking_handlesQwen3QwqAndExcludesInstructOrEmbedding() {
            Assert.assertTrue(dialect.matches("qwen3-32b", null))
            Assert.assertTrue(dialect.matches("qwq-32b", null))
            Assert.assertFalse(dialect.matches("qwen2.5-72b", null))

            val qwen3 = dialect.inferThinking("qwen3-32b")
            Assert.assertEquals(
                setOf(AiThinkingLevel.NONE, AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH),
                qwen3?.supportedLevels,
            )
            Assert.assertTrue(dialect.inferThinking("qwq-32b")?.supportsThinking == true)
            Assert.assertNull(dialect.inferThinking("qwen3-235b-a22b-instruct-2507"))
            Assert.assertNull(dialect.inferThinking("qwen3-embedding-8b"))
        }
    }

    // endregion

    // region DeepSeek Dialect

    @RunWith(JUnit4::class)
    class DeepSeekTests {
        private val dialect = DeepSeekModelDialect.DEFAULT

        @Test
        fun inferThinking_distinguishesReasonerAndHybridModels() {
            val r1 = dialect.inferThinking("deepseek-r1-0528")
            Assert.assertEquals(setOf(AiThinkingLevel.LOW, AiThinkingLevel.HIGH), r1?.supportedLevels)

            val v3 = dialect.inferThinking("deepseek-v3.2")
            Assert.assertEquals(setOf(AiThinkingLevel.NONE, AiThinkingLevel.LOW, AiThinkingLevel.HIGH), v3?.supportedLevels)

            val chat = dialect.inferThinking("deepseek-chat")
            Assert.assertEquals(setOf(AiThinkingLevel.NONE, AiThinkingLevel.LOW, AiThinkingLevel.HIGH), chat?.supportedLevels)
        }

        @Test
        fun buildOpenAiThinkingParams_routesOpenRouterToReasoningEffortOnly() {
            val openRouter = AiProviderOptions(id = "or", protocol = AiProtocol.OPENAI, baseUrl = "https://openrouter.ai/api/v1")
            val subRouter = AiProviderOptions(id = "or-sub", protocol = AiProtocol.OPENAI, baseUrl = "https://eu.openrouter.ai/api/v1")
            val supported = setOf(AiThinkingLevel.NONE, AiThinkingLevel.LOW, AiThinkingLevel.HIGH)

            val noneParams = dialect.buildOpenAiThinkingParams(
                openRouter,
                AiModelOptions(id = "deepseek/deepseek-chat", thinkingLevel = AiThinkingLevel.NONE),
                effectiveSupportsThinking = true,
                effectiveSupportedLevels = supported,
            )
            Assert.assertEquals("none", noneParams.reasoningEffort)
            Assert.assertNull(noneParams.thinking)

            val highParams = dialect.buildOpenAiThinkingParams(
                subRouter,
                AiModelOptions(id = "deepseek/deepseek-chat", thinkingLevel = AiThinkingLevel.HIGH),
                effectiveSupportsThinking = true,
                effectiveSupportedLevels = supported,
            )
            Assert.assertEquals("high", highParams.reasoningEffort)
            Assert.assertNull(highParams.thinking)
        }

        @Test
        fun buildOpenAiThinkingParams_officialEndpointUsesThinkingObject() {
            val official = AiProviderOptions(id = "ds", protocol = AiProtocol.OPENAI, baseUrl = "https://api.deepseek.com/v1")
            val supported = setOf(AiThinkingLevel.NONE, AiThinkingLevel.LOW, AiThinkingLevel.HIGH)

            val disabled = dialect.buildOpenAiThinkingParams(
                official,
                AiModelOptions(id = "deepseek-chat", thinkingLevel = AiThinkingLevel.NONE),
                effectiveSupportsThinking = true,
                effectiveSupportedLevels = supported,
            )
            Assert.assertEquals(JsonPrimitive("disabled"), disabled.thinking?.get("type"))
            Assert.assertNull(disabled.reasoningEffort)

            val enabled = dialect.buildOpenAiThinkingParams(
                official,
                AiModelOptions(id = "deepseek-reasoner", thinkingLevel = AiThinkingLevel.HIGH),
                effectiveSupportsThinking = true,
                effectiveSupportedLevels = setOf(AiThinkingLevel.LOW, AiThinkingLevel.HIGH),
            )
            Assert.assertEquals(JsonPrimitive("enabled"), enabled.thinking?.get("type"))
            Assert.assertEquals("high", enabled.reasoningEffort)
        }
    }

    // endregion

    // region Claude Dialect

    @RunWith(JUnit4::class)
    class ClaudeTests {
        private val dialect = ClaudeModelDialect.DEFAULT

        @Test
        fun inferThinking_distinguishesAdaptiveBudgetAndNonThinking() {
            Assert.assertTrue(dialect.isAdaptive("claude-sonnet-4-6"))
            Assert.assertFalse(dialect.isAdaptive("claude-3-7-sonnet-20250219"))

            val claude37 = dialect.inferThinking("claude-3-7-sonnet-20250219")
            Assert.assertEquals(
                setOf(AiThinkingLevel.NONE, AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH),
                claude37?.supportedLevels,
            )

            val claude40 = dialect.inferThinking("claude-sonnet-4-20250514")
            Assert.assertEquals(
                setOf(AiThinkingLevel.NONE, AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH),
                claude40?.supportedLevels,
            )

            val claude46 = dialect.inferThinking("claude-sonnet-4-6")
            Assert.assertEquals(setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH), claude46?.supportedLevels)

            Assert.assertNull(dialect.inferThinking("claude-3-haiku-20240307"))
        }
    }

    // endregion

    // region Gemini Dialect

    @RunWith(JUnit4::class)
    class GeminiTests {
        private val dialect = GeminiModelDialect.DEFAULT

        @Test
        fun inferThinking_coversGenerationsProAndThinkingFallback() {
            val g25Pro = dialect.inferThinking("gemini-2.5-pro")
            Assert.assertEquals(setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH), g25Pro?.supportedLevels)

            val g25Flash = dialect.inferThinking("gemini-2.5-flash")
            Assert.assertTrue(AiThinkingLevel.NONE in g25Flash!!.supportedLevels)

            val g4 = dialect.inferThinking("gemini-4.0-flash")
            Assert.assertEquals(setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH), g4?.supportedLevels)

            val gThinking = dialect.inferThinking("gemini-2.0-flash-thinking-exp")
            Assert.assertEquals(setOf(AiThinkingLevel.LOW, AiThinkingLevel.MEDIUM, AiThinkingLevel.HIGH), gThinking?.supportedLevels)

            Assert.assertNull(dialect.inferThinking("gemini-2.0-flash"))
        }
    }

    // endregion
}
