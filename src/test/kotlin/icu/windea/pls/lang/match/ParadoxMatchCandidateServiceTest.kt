package icu.windea.pls.lang.match

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleCapabilities
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.config.CwtDataTypes
import icu.windea.pls.config.config.CwtPropertyConfig
import icu.windea.pls.config.config.CwtValueConfig
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.expressions.ParadoxExpression
import icu.windea.pls.script.psi.ParadoxScriptPropertyKey
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxMatchCandidateService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxMatchCandidateServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private var oldMaxCandidates: Int = 64
    private var oldMaxProcessed: Int = 64

    @Before
    fun doSetUp() {
        oldMaxCandidates = ChronicleCapabilities.General.maxMatchCandidateSize
        oldMaxProcessed = ChronicleCapabilities.General.maxProcessedMatchCandidateSize
        markIntegrationTest()
        markRootDirectory("features/match_service")
        markConfigDirectory("features/match_service/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() {
        ChronicleCapabilities.General.maxMatchCandidateSize = oldMaxCandidates
        ChronicleCapabilities.General.maxProcessedMatchCandidateSize = oldMaxProcessed
        clearIntegrationTest()
    }

    private fun sampleContext(relPath: String = "common/composite_items/00_items.txt", text: String = "<caret>rule_flag = yes"): ParadoxExpressionMatchContext {
        markFileInfo(ParadoxGameType.Stellaris, relPath)
        myFixture.configureByText(relPath.substringAfterLast('/'), text)
        val key = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptPropertyKey>(withSelf = true)!!
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        return ParadoxExpressionMatchContext(key, ParadoxExpression.resolve(key), configGroup)
    }

    private fun mockVal(value: String): CwtValueConfig {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        return CwtValueConfig.mock(configGroup, value)
    }

    private fun mockProp(key: String, value: String = "scalar"): CwtPropertyConfig {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        return CwtPropertyConfig.mock(configGroup, key, value)
    }

    // region Priority Chain & Lazy Arbitration

    @Test
    fun process_exactMatchShortCircuitsAllLowerAndParameterizedCandidates() {
        val context = sampleContext()
        val exact = ParadoxMatchCandidate(mockVal("exact_k"), ParadoxMatchResult.ExactMatch)
        val lenientExact = ParadoxMatchCandidate(mockVal("lenient_k"), ParadoxMatchResult.LenientExactMatch)
        val lazyBlock = ParadoxMatchCandidate(mockVal("block_k"), ParadoxMatchResult.LazyBlockAwareMatch { true })
        val wildcard = ParadoxMatchCandidate(mockVal("wildcard_k"), ParadoxMatchResult.WildcardMatch)
        val parameterized = ParadoxMatchCandidate(mockVal("param_k"), ParadoxMatchResult.ParameterizedMatch)

        val processed = ParadoxMatchCandidateService.process(context, listOf(lazyBlock, wildcard, parameterized, exact, lenientExact))
        assertEquals(listOf("exact_k", "lenient_k"), processed.map { it.value.configExpression.expressionString })
    }

    @Test
    fun process_lazyBlockAndScopePassingCollectsPassingItemsWithParameterized() {
        val context = sampleContext()
        val blockFail = ParadoxMatchCandidate(mockVal("block_fail"), ParadoxMatchResult.LazyBlockAwareMatch { false })
        val blockPass = ParadoxMatchCandidate(mockVal("block_pass"), ParadoxMatchResult.LazyBlockAwareMatch { true })
        val scopePass = ParadoxMatchCandidate(mockVal("scope_pass"), ParadoxMatchResult.LazyScopeAwareMatch { true })
        val directPass = ParadoxMatchCandidate(mockVal("direct_pass"), ParadoxMatchResult.LazyIndexAwareMatch { true })
        val wildcard = ParadoxMatchCandidate(mockVal("wildcard_ignored"), ParadoxMatchResult.WildcardMatch)
        val parameterized = ParadoxMatchCandidate(mockVal("param_kept"), ParadoxMatchResult.ParameterizedMatch)

        val processed = ParadoxMatchCandidateService.process(
            context,
            listOf(blockFail, blockPass, scopePass, directPass, wildcard, parameterized),
        )
        assertEquals(listOf("block_pass", "scope_pass", "direct_pass", "param_kept"), processed.map { it.value.configExpression.expressionString })
    }

    @Test
    fun process_multipleLazyBlockAllFailingFallsBackToFirstCandidate() {
        val context = sampleContext()
        val firstBlock = ParadoxMatchCandidate(mockVal("block_first"), ParadoxMatchResult.LazyBlockAwareMatch { false })
        val secondBlock = ParadoxMatchCandidate(mockVal("block_second"), ParadoxMatchResult.LazyBlockAwareMatch { false })
        val wildcard = ParadoxMatchCandidate(mockVal("wildcard_after"), ParadoxMatchResult.WildcardMatch)

        val processed = ParadoxMatchCandidateService.process(context, listOf(firstBlock, secondBlock, wildcard))
        // When all LazyBlockAwareMatch candidates fail, processLenient collects the first lazy candidate,
        // and DirectMatch phase skips remaining processed candidates, then stops before WildcardMatch.
        assertEquals(listOf("block_first"), processed.map { it.value.configExpression.expressionString })
    }

    @Test
    fun process_multipleLazyScopeAllFailingFallsBackToFirstCandidate() {
        val context = sampleContext()
        val firstScope = ParadoxMatchCandidate(mockVal("scope_first"), ParadoxMatchResult.LazyScopeAwareMatch { false })
        val secondScope = ParadoxMatchCandidate(mockVal("scope_second"), ParadoxMatchResult.LazyScopeAwareMatch { false })
        val fallback = ParadoxMatchCandidate(mockVal("\$any"), ParadoxMatchResult.FallbackMatch)

        val processed = ParadoxMatchCandidateService.process(context, listOf(firstScope, secondScope, fallback))
        assertEquals(listOf("scope_first"), processed.map { it.value.configExpression.expressionString })
    }

    @Test
    fun process_wildcardWinsOverLowerDeferredTiers() {
        val context = sampleContext()
        val fallback = ParadoxMatchCandidate(mockVal("\$any"), ParadoxMatchResult.FallbackMatch)
        val partial = ParadoxMatchCandidate(mockVal("partial_k"), ParadoxMatchResult.PartialMatch)
        val lenientWildcard = ParadoxMatchCandidate(mockVal("lw_k"), ParadoxMatchResult.LenientWildcardMatch)
        val wildcard = ParadoxMatchCandidate(mockVal("w_k"), ParadoxMatchResult.WildcardMatch)
        val param = ParadoxMatchCandidate(mockVal("param_k"), ParadoxMatchResult.ParameterizedMatch)

        assertEquals(
            listOf("w_k", "param_k"),
            ParadoxMatchCandidateService.process(context, listOf(fallback, partial, lenientWildcard, wildcard, param)).map { it.value.configExpression.expressionString },
        )
    }

    @Test
    fun process_lenientWildcardWinsOverPartialAndFallback() {
        val context = sampleContext()
        val fallback = ParadoxMatchCandidate(mockVal("\$any"), ParadoxMatchResult.FallbackMatch)
        val partial = ParadoxMatchCandidate(mockVal("partial_k"), ParadoxMatchResult.PartialMatch)
        val lenientWildcard = ParadoxMatchCandidate(mockVal("lw_k"), ParadoxMatchResult.LenientWildcardMatch)

        assertEquals(
            listOf("lw_k"),
            ParadoxMatchCandidateService.process(context, listOf(fallback, partial, lenientWildcard)).map { it.value.configExpression.expressionString },
        )
    }

    @Test
    fun process_partialWinsOverFallback() {
        val context = sampleContext()
        val fallback = ParadoxMatchCandidate(mockVal("\$any"), ParadoxMatchResult.FallbackMatch)
        val partial = ParadoxMatchCandidate(mockVal("partial_k"), ParadoxMatchResult.PartialMatch)

        assertEquals(
            listOf("partial_k"),
            ParadoxMatchCandidateService.process(context, listOf(fallback, partial)).map { it.value.configExpression.expressionString },
        )
    }

    @Test
    fun process_failingSingleDirectLazyMatchFallsThroughToFallback() {
        val context = sampleContext()
        val failingIndex = ParadoxMatchCandidate(mockVal("idx_fail"), ParadoxMatchResult.LazyIndexAwareMatch { false })
        val fallback = ParadoxMatchCandidate(mockVal("\$any"), ParadoxMatchResult.FallbackMatch)
        val param = ParadoxMatchCandidate(mockVal("param_k"), ParadoxMatchResult.ParameterizedMatch)

        assertEquals(
            listOf("\$any", "param_k"),
            ParadoxMatchCandidateService.process(context, listOf(failingIndex, fallback, param)).map { it.value.configExpression.expressionString },
        )
    }

    // endregion

    // region Overflow Fallbacks & Prioritization

    @Test
    fun collectCandidate_overflowForValueReplacesWithWildcardAnyAndStops() {
        ChronicleCapabilities.General.maxMatchCandidateSize = 2
        val result = mutableListOf<ParadoxMatchCandidate>()
        assertTrue(ParadoxMatchCandidateService.collectCandidate(ParadoxMatchCandidate(mockVal("a"), ParadoxMatchResult.ExactMatch), result))
        assertTrue(ParadoxMatchCandidateService.collectCandidate(ParadoxMatchCandidate(mockVal("b"), ParadoxMatchResult.ExactMatch), result))
        assertFalse(ParadoxMatchCandidateService.collectCandidate(ParadoxMatchCandidate(mockVal("c"), ParadoxMatchResult.ExactMatch), result))

        assertEquals(1, result.size)
        assertEquals(CwtDataTypes.WildcardAny, result.single().value.configExpression.type)
        assertEquals(ParadoxMatchResult.FallbackMatch, result.single().result)
    }

    @Test
    fun collectCandidate_overflowForPropertyReplacesWithWildcardAnyPropertyAndStops() {
        ChronicleCapabilities.General.maxMatchCandidateSize = 2
        val result = mutableListOf<ParadoxMatchCandidate>()
        assertTrue(ParadoxMatchCandidateService.collectCandidate(ParadoxMatchCandidate(mockProp("k1"), ParadoxMatchResult.ExactMatch), result))
        assertTrue(ParadoxMatchCandidateService.collectCandidate(ParadoxMatchCandidate(mockProp("k2"), ParadoxMatchResult.ExactMatch), result))
        assertFalse(ParadoxMatchCandidateService.collectCandidate(ParadoxMatchCandidate(mockProp("k3"), ParadoxMatchResult.ExactMatch), result))

        assertEquals(1, result.size)
        val fallbackProp = result.single().value as CwtPropertyConfig
        assertEquals(CwtDataTypes.WildcardAny, fallbackProp.keyExpression.type)
        assertEquals(ParadoxMatchResult.FallbackMatch, result.single().result)
    }

    @Test
    fun collectProcessedCandidate_overflowReplacesWithWildcardFallback() {
        ChronicleCapabilities.General.maxProcessedMatchCandidateSize = 1
        val result = mutableListOf<ParadoxMatchCandidate>()
        assertTrue(ParadoxMatchCandidateService.collectProcessedCandidate(ParadoxMatchCandidate(mockVal("v1"), ParadoxMatchResult.ExactMatch), result))
        assertFalse(ParadoxMatchCandidateService.collectProcessedCandidate(ParadoxMatchCandidate(mockVal("v2"), ParadoxMatchResult.ExactMatch), result))

        assertEquals(1, result.size)
        assertEquals(CwtDataTypes.WildcardAny, result.single().value.configExpression.type)
        assertEquals(ParadoxMatchResult.FallbackMatch, result.single().result)
    }

    @Test
    fun collectOnlyPrioritizedCandidate_selectsHighestDataTypePriorityAmongFallbacks() {
        val context = sampleContext()
        val anyCandidate = ParadoxMatchCandidate(mockVal("\$any"), ParadoxMatchResult.FallbackMatch)
        val wildcardAnyCandidate = ParadoxMatchCandidate(mockVal("\$\$any"), ParadoxMatchResult.FallbackMatch)
        val scalarCandidate = ParadoxMatchCandidate(mockVal("scalar"), ParadoxMatchResult.FallbackMatch)

        val processed = ParadoxMatchCandidateService.process(
            context,
            listOf(anyCandidate, wildcardAnyCandidate, scalarCandidate),
        )
        assertEquals(1, processed.size)
        assertEquals("scalar", processed.single().value.configExpression.expressionString)
    }

    // endregion

    // region Collect With Alias Expansion

    @Test
    fun collect_expandsAliasEntryAndCollectsInlinedCandidate() {
        val context = sampleContext(
            "common/composite_items/00_alias_collect.txt",
            """
            item_1 = {
                <caret>rule_flag = yes
            }
            """.trimIndent(),
        )
        val configGroup = context.configGroup
        val decl = configGroup.declarations["composite_item"]!!
        val configs = decl.rootConfig.properties.orEmpty()

        val collected = ParadoxMatchCandidateService.collect(context, configs, forValue = false)
        assertTrue(collected.any { it.value.configExpression.expressionString == "rule_flag" && it.result == ParadoxMatchResult.ExactMatch })
    }

    // endregion
}
