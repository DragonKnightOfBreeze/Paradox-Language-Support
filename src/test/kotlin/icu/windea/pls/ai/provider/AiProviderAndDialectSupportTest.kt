package icu.windea.pls.ai.provider

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import icu.windea.pls.ai.model.AiChatRequest
import icu.windea.pls.ai.model.AiMessage
import icu.windea.pls.ai.model.AiRole
import icu.windea.pls.ai.provider.dialects.OpenAiModelDialect
import icu.windea.pls.core.data.JsonService
import kotlinx.serialization.json.JsonObject

/**
 * @see AiProviderSupport
 * @see AiModelDialectSupport
 * @see AiModelSelector
 */
@RunWith(Enclosed::class)
class AiProviderAndDialectSupportTest {
    // region AiProviderSupport

    @RunWith(JUnit4::class)
    class ProviderSupportTests {
        @Test
        fun buildEndpointUri_normalizesSlashes() {
            Assert.assertEquals(
                "https://api.example.com/v1/chat/completions",
                AiProviderSupport.buildEndpointUri("  https://api.example.com/v1/  ", "/chat/completions").toString(),
            )
            Assert.assertEquals(
                "http://localhost:11434/api/tags",
                AiProviderSupport.buildEndpointUri("http://localhost:11434", "api/tags").toString(),
            )
        }

        @Test
        fun mergeHeaders_replacesCaseInsensitivelyAndSkipsBlankKeys() {
            val merged = AiProviderSupport.mergeHeaders(
                mapOf("Authorization" to "Bearer old", "Content-Type" to "application/json"),
                mapOf("   " to "ignored", "authorization" to "Bearer new", "X-Custom" to "v1"),
                mapOf("x-custom" to "v2"),
            )
            Assert.assertEquals(
                mapOf("Content-Type" to "application/json", "authorization" to "Bearer new", "X-Custom".let { "x-custom" } to "v2"),
                merged,
            )
            Assert.assertFalse("Authorization" in merged.keys)
            Assert.assertFalse("X-Custom" in merged.keys)
        }

        @Test
        fun buildMergedJsonBody_appliesThreeLayerDeepMergePriority() {
            val providerExtra = buildJsonObject {
                put("temperature", 0.5)
                put("nested", buildJsonObject {
                    put("fromProvider", "p")
                    put("overrideTarget", "provider")
                })
            }
            val modelExtra = buildJsonObject {
                put("nested", buildJsonObject {
                    put("fromModel", "m")
                    put("overrideTarget", "model")
                })
            }
            val requestExtra = buildJsonObject {
                put("nested", buildJsonObject {
                    put("overrideTarget", "request")
                })
            }
            val raw = AiProviderSupport.buildMergedJsonBody(providerExtra, modelExtra, requestExtra) {
                put("model", "gpt-5")
                put("temperature", 0.1)
            }
            val parsed = JsonService.read<JsonObject>(raw)
            Assert.assertEquals("gpt-5", parsed["model"]?.jsonPrimitive?.content)
            Assert.assertEquals("0.5", parsed["temperature"]?.jsonPrimitive?.content)
            val nested = parsed["nested"]!!.jsonObject
            Assert.assertEquals(JsonPrimitive("p"), nested["fromProvider"])
            Assert.assertEquals(JsonPrimitive("m"), nested["fromModel"])
            Assert.assertEquals(JsonPrimitive("request"), nested["overrideTarget"])
        }

        @Test
        fun collectSystemPrompt_filtersBlankPartsAndReturnsNullWhenEmpty() {
            val emptyReq = AiChatRequest(
                systemPrompt = "   ",
                messages = listOf(
                    AiMessage(AiRole.SYSTEM, ""),
                    AiMessage(AiRole.USER, "hello"),
                ),
            )
            Assert.assertNull(AiProviderSupport.collectSystemPrompt(emptyReq))

            val combinedReq = AiChatRequest(
                systemPrompt = "Primary",
                messages = listOf(
                    AiMessage(AiRole.SYSTEM, "Secondary"),
                    AiMessage(AiRole.USER, "hello"),
                ),
            )
            Assert.assertEquals("Primary\n\nSecondary", AiProviderSupport.collectSystemPrompt(combinedReq))
        }
    }

    // endregion

    // region AiModelDialectSupport

    @RunWith(JUnit4::class)
    class DialectSupportTests {
        @Test
        fun normalizeModelId_stripsModelsPrefixNamespaceAndCase() {
            Assert.assertEquals("gemini-2.5-flash", AiModelDialectSupport.normalizeModelId("  MODELS/Gemini-2.5-Flash "))
            Assert.assertEquals("deepseek-r1", AiModelDialectSupport.normalizeModelId("deepseek/deepseek-r1"))
            Assert.assertEquals("gpt-5", AiModelDialectSupport.normalizeModelId("  GPT-5  "))
        }

        @Test
        fun extractHost_handlesValidAndMalformedUrls() {
            Assert.assertEquals("openrouter.ai", AiModelDialectSupport.extractHost("  https://OpenRouter.ai/api/v1 "))
            Assert.assertEquals("", AiModelDialectSupport.extractHost("://invalid url"))
            Assert.assertEquals("", AiModelDialectSupport.extractHost("not-a-url"))
        }

        @Test
        fun normalizeModalities_mapsAliasesAndFallsBackToDefault() {
            Assert.assertEquals(
                setOf(AiModality.TEXT, AiModality.IMAGE, AiModality.AUDIO, AiModality.VIDEO),
                AiModelDialectSupport.normalizeModalities(listOf("completion", "VISION", "speech", "video")),
            )
            Assert.assertEquals(
                AiModelDescriptor.DEFAULT_MODALITIES,
                AiModelDialectSupport.normalizeModalities(listOf("unknown")),
            )
        }

        @Test
        fun clampThinkingLevel_andLowestNonAutoLevel_followOrdinalOrder() {
            val supported = setOf(AiThinkingLevel.NONE, AiThinkingLevel.LOW, AiThinkingLevel.HIGH)
            Assert.assertEquals(AiThinkingLevel.NONE, AiModelDialectSupport.clampThinkingLevel(AiThinkingLevel.MINIMAL, supported))
            Assert.assertEquals(AiThinkingLevel.LOW, AiModelDialectSupport.clampThinkingLevel(AiThinkingLevel.MEDIUM, supported))
            Assert.assertEquals(AiThinkingLevel.HIGH, AiModelDialectSupport.clampThinkingLevel(AiThinkingLevel.HIGH, supported))
            Assert.assertEquals(AiThinkingLevel.NONE, AiModelDialectSupport.lowestNonAutoLevel(supported, allowNone = true))
            Assert.assertEquals(AiThinkingLevel.LOW, AiModelDialectSupport.lowestNonAutoLevel(supported, allowNone = false))
        }

        @Test
        fun inferDescriptor_respectsExplicitOverridesAndFiltersAuto() {
            val desc = AiModelDialectSupport.inferDescriptor(
                id = "gpt-4o",
                dialects = listOf(OpenAiModelDialect.DEFAULT),
                explicitSupportsThinking = true,
                explicitSupportedLevels = setOf(AiThinkingLevel.AUTO, AiThinkingLevel.MEDIUM),
                explicitContextLength = 0,
            )
            Assert.assertTrue(desc.supportsThinking)
            Assert.assertEquals(setOf(AiThinkingLevel.MEDIUM), desc.supportedThinkingLevels)
            Assert.assertNull(desc.contextLength)
            Assert.assertEquals(AiModelDescriptor.DEFAULT_MODALITIES, desc.inputModalities)
        }
    }

    // endregion

    // region AiModelSelector Edges

    @RunWith(JUnit4::class)
    class ModelSelectorEdgeTests {
        private val selector = AiModelSelector.DEFAULT

        @Test
        fun selectFastModel_ignoresSizeAndDateTokensAndPrefersStableHigherVersion() {
            val models = listOf(
                AiModelDescriptor("qwen3-128k-flash-preview"),
                AiModelDescriptor("qwen3-flash-v2.2-2024-09-12"),
                AiModelDescriptor("qwen3-flash-v2.10-20241022"),
                AiModelDescriptor("qwen3-70b-flash-exp"),
            )
            val selected = selector.selectFastModel(models)
            Assert.assertEquals("qwen3-flash-v2.10-20241022", selected?.id)
        }
    }

    // endregion
}
