package icu.windea.pls.lang.match

import icu.windea.pls.core.withState
import icu.windea.pls.lang.index.ParadoxMergedIndexThreadContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxMatchOptionsService
 * @see ParadoxMatchOptions
 */
@RunWith(JUnit4::class)
class ParadoxMatchOptionsServiceTest {
    // region Defaults & Normalization

    @Test
    fun normalized_nullReturnsDefault() {
        val options: ParadoxMatchOptions? = null
        assertSame(ParadoxMatchOptions.DEFAULT, options.normalized())
        assertTrue(ParadoxMatchOptionsService.lenient(null))
        assertFalse(ParadoxMatchOptionsService.forExpression(null))
        assertFalse(ParadoxMatchOptionsService.forDeclarationRoot(null))
        assertFalse(ParadoxMatchOptionsService.skipBlock(null))
        assertFalse(ParadoxMatchOptionsService.skipIndex(null))
        assertFalse(ParadoxMatchOptionsService.skipScope(null))
        assertFalse(ParadoxMatchOptionsService.isDumb(null))
    }

    @Test
    fun create_outsideIndexProcessingReturnsDefault() {
        assertFalse(ParadoxMatchOptions.isDumb())
        assertSame(ParadoxMatchOptions.DEFAULT, ParadoxMatchOptions.create())
    }

    @Test
    fun create_insideIndexProcessingReturnsDumb() {
        ParadoxMergedIndexThreadContext.isProcessing.withState {
            assertTrue(ParadoxMatchOptions.isDumb())
            assertSame(ParadoxMatchOptions.DUMB, ParadoxMatchOptions.create())
            assertTrue(ParadoxMatchOptionsService.isDumb(ParadoxMatchOptions.DEFAULT))
            assertTrue(ParadoxMatchOptionsService.skipIndex(ParadoxMatchOptions.DEFAULT))
            assertTrue(ParadoxMatchOptionsService.skipScope(ParadoxMatchOptions.DEFAULT))
            assertFalse(ParadoxMatchOptionsService.skipBlock(ParadoxMatchOptions.DEFAULT))
        }
        assertFalse(ParadoxMatchOptions.isDumb())
    }

    // endregion

    // region Option Flags & Hash

    @Test
    fun serviceQueries_reflectExplicitOptionFlags() {
        val exprOptions = ParadoxMatchOptions(
            lenient = false,
            forExpression = true,
            forDeclarationRoot = true,
            skipBlock = true,
            skipIndex = false,
            skipScope = false,
        )
        assertFalse(ParadoxMatchOptionsService.lenient(exprOptions))
        assertTrue(ParadoxMatchOptionsService.forExpression(exprOptions))
        assertTrue(ParadoxMatchOptionsService.forDeclarationRoot(exprOptions))
        assertTrue(ParadoxMatchOptionsService.skipBlock(exprOptions))
        assertFalse(ParadoxMatchOptionsService.skipIndex(exprOptions))
        assertFalse(ParadoxMatchOptionsService.skipScope(exprOptions))
        assertFalse(ParadoxMatchOptionsService.isDumb(exprOptions))

        val indexSkipOptions = ParadoxMatchOptions(skipIndex = true)
        val scopeSkipOptions = ParadoxMatchOptions(skipScope = true)
        assertTrue(ParadoxMatchOptionsService.skipIndex(indexSkipOptions))
        assertTrue(ParadoxMatchOptionsService.isDumb(indexSkipOptions))
        assertTrue(ParadoxMatchOptionsService.skipScope(scopeSkipOptions))
        assertTrue(ParadoxMatchOptionsService.isDumb(scopeSkipOptions))
    }

    @Test
    fun toHashString_distinguishesFlagsBasedOnForMatched() {
        val base = ParadoxMatchOptions(lenient = false, forExpression = false, forDeclarationRoot = false)
        val extraMatched = ParadoxMatchOptions(lenient = true, forExpression = true, forDeclarationRoot = true)
        assertNotEquals(base.toHashString(forMatched = true), extraMatched.toHashString(forMatched = true))
        assertEquals(base.toHashString(forMatched = false), extraMatched.toHashString(forMatched = false))

        val allSkip = ParadoxMatchOptions(skipBlock = true, skipIndex = true, skipScope = true)
        assertNotEquals(ParadoxMatchOptions.DEFAULT.toHashString(forMatched = false), allSkip.toHashString(forMatched = false))
        assertEquals(ParadoxMatchOptions.DEFAULT.toHashString(), (null as ParadoxMatchOptions?).toHashString())
    }

    // endregion
}
