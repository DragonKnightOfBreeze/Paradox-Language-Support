package icu.windea.pls.lang.match

import com.intellij.openapi.fileTypes.PlainTextLanguage
import com.intellij.psi.PsiFileFactory
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.core.withState
import icu.windea.pls.lang.index.ParadoxMergedIndexThreadContext
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.util.concurrent.atomic.AtomicInteger

/**
 * @see ParadoxMatchResultService
 * @see ParadoxMatchResult
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxMatchResultServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/match_service")
        markConfigDirectory("features/match_service/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region ParadoxMatchResult Contract

    @Test
    fun staticResults_returnExpectedBooleanRegardlessOfOptions() {
        val strict = ParadoxMatchOptions(lenient = false, forExpression = true, skipBlock = true, skipIndex = true, skipScope = true)
        assertFalse(ParadoxMatchResult.NotMatch.get())
        assertFalse(ParadoxMatchResult.NotMatch.get(strict))
        assertTrue(ParadoxMatchResult.ExactMatch.get())
        assertTrue(ParadoxMatchResult.LenientExactMatch.get())
        assertTrue(ParadoxMatchResult.WildcardMatch.get())
        assertTrue(ParadoxMatchResult.LenientWildcardMatch.get())
        assertTrue(ParadoxMatchResult.PartialMatch.get())
        assertTrue(ParadoxMatchResult.FallbackMatch.get())
        assertTrue(ParadoxMatchResult.ParameterizedMatch.get())
    }

    @Test
    fun lazyResults_memoizePredicateAndRespectSkipOptions() {
        val blockCalls = AtomicInteger(0)
        val lazyBlock = ParadoxMatchResult.LazyBlockAwareMatch { blockCalls.incrementAndGet() > 1 }
        // Skipped when skipBlock = true without evaluating predicate.
        assertTrue(lazyBlock.get(ParadoxMatchOptions(skipBlock = true)))
        assertEquals(0, blockCalls.get())
        // First evaluation returns false and caches the result.
        assertFalse(lazyBlock.get(ParadoxMatchOptions.DEFAULT))
        assertFalse(lazyBlock.get(ParadoxMatchOptions.DEFAULT))
        assertEquals(1, blockCalls.get())

        val indexCalls = AtomicInteger(0)
        val lazyIndex = ParadoxMatchResult.LazyIndexAwareMatch { indexCalls.incrementAndGet(); false }
        assertTrue(lazyIndex.get(ParadoxMatchOptions(skipIndex = true)))
        assertEquals(0, indexCalls.get())
        ParadoxMergedIndexThreadContext.isProcessing.withState {
            assertTrue(lazyIndex.get(ParadoxMatchOptions.DEFAULT))
        }
        assertEquals(0, indexCalls.get())

        val scopeCalls = AtomicInteger(0)
        val lazyScope = ParadoxMatchResult.LazyScopeAwareMatch { scopeCalls.incrementAndGet(); true }
        assertTrue(lazyScope.get(ParadoxMatchOptions(skipScope = true)))
        assertEquals(0, scopeCalls.get())
        assertTrue(lazyScope.get(ParadoxMatchOptions.DEFAULT))
        assertEquals(1, scopeCalls.get())
    }

    @Test
    fun lazyResult_suppressesNonCancellationExceptionAndCachesFalse() {
        val calls = AtomicInteger(0)
        val faulty = ParadoxMatchResult.LazyTemplateAwareMatch {
            calls.incrementAndGet()
            error("simulated exception")
        }
        assertFalse(faulty.get())
        assertFalse(faulty.get())
        assertEquals(1, calls.get())
    }

    // endregion

    // region Cache Lookup

    @Test
    fun getFromCache_cachesResultPerRootFileAndKey() {
        markFileInfo(ParadoxGameType.Stellaris, "common/match_block/00_cache.txt")
        myFixture.configureByText("00_cache.txt", "<caret>sample = { value = 1 }")
        val property = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>(withSelf = true)!!

        val invocations = AtomicInteger(0)
        val key = ParadoxMatchResultService.Keys.cacheForDefinitions
        val first = ParadoxMatchResultService.getFromCache(property, project, key, "cache_key_1") {
            invocations.incrementAndGet()
            ParadoxMatchResult.ExactMatch
        }
        val second = ParadoxMatchResultService.getFromCache(property, project, key, "cache_key_1") {
            invocations.incrementAndGet()
            ParadoxMatchResult.NotMatch
        }
        val otherKey = ParadoxMatchResultService.getFromCache(property, project, key, "cache_key_2") {
            invocations.incrementAndGet()
            ParadoxMatchResult.WildcardMatch
        }

        assertEquals(ParadoxMatchResult.ExactMatch, first)
        assertEquals(ParadoxMatchResult.ExactMatch, second)
        assertEquals(ParadoxMatchResult.WildcardMatch, otherKey)
        assertEquals(2, invocations.get())
    }

    @Test
    fun getFromCache_withoutRootFileReturnsNotMatch() {
        val plainPsiFile = PsiFileFactory.getInstance(project).createFileFromText("orphan.txt", PlainTextLanguage.INSTANCE, "a = b")
        val invocations = AtomicInteger(0)
        val result = ParadoxMatchResultService.getFromCache(
            plainPsiFile,
            project,
            ParadoxMatchResultService.Keys.cacheForDefinitions,
            "missing_root",
        ) {
            invocations.incrementAndGet()
            ParadoxMatchResult.ExactMatch
        }
        assertEquals(ParadoxMatchResult.NotMatch, result)
        assertEquals(0, invocations.get())
    }

    // endregion
}
