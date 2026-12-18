package icu.windea.pls.core.highlighting

import com.google.common.collect.ImmutableMap
import com.intellij.lang.Language
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.psi.tree.IElementType
import com.intellij.psi.tree.TokenSet
import org.junit.Assert.*
import org.junit.Test

/**
 * @see TokenHighlightsBuilder
 */
class TokenHighlightsBuilderTest {
    private companion object {
        val KEY_A: TextAttributesKey = TextAttributesKey.createTextAttributesKey("TEST.TOKEN_HIGHLIGHTS.KEY_A")
        val KEY_B: TextAttributesKey = TextAttributesKey.createTextAttributesKey("TEST.TOKEN_HIGHLIGHTS.KEY_B")
        val KEY_C: TextAttributesKey = TextAttributesKey.createTextAttributesKey("TEST.TOKEN_HIGHLIGHTS.KEY_C")

        val TOKEN_1 = IElementType("TEST_TOKEN_1", Language.ANY)
        val TOKEN_2 = IElementType("TEST_TOKEN_2", Language.ANY)
        val TOKEN_3 = IElementType("TEST_TOKEN_3", Language.ANY)
        val TOKEN_4 = IElementType("TEST_TOKEN_4", Language.ANY)
        val TOKEN_SET_12 = TokenSet.create(TOKEN_1, TOKEN_2)
        val TOKEN_SET_23 = TokenSet.create(TOKEN_2, TOKEN_3)
    }

    // region put 重载

    @Test
    fun put_singleKey_singleToken() {
        val builder = TokenHighlightsBuilder()
        val returned = builder.put(KEY_A, TOKEN_1)
        assertSame(builder, returned)

        val map = builder.build()
        assertArrayEquals(arrayOf(KEY_A), map[TOKEN_1])
        assertNull(map[TOKEN_2])
    }

    @Test
    fun put_singleKey_varargTokens() {
        val map = TokenHighlightsBuilder()
            .put(KEY_A, TOKEN_1, TOKEN_2, TOKEN_3)
            .build()

        assertArrayEquals(arrayOf(KEY_A), map[TOKEN_1])
        assertArrayEquals(arrayOf(KEY_A), map[TOKEN_2])
        assertArrayEquals(arrayOf(KEY_A), map[TOKEN_3])
    }

    @Test
    fun put_singleKey_emptyVarargTokens_isNoOp() {
        val map = TokenHighlightsBuilder()
            .put(KEY_A)
            .build()

        assertTrue(map.isEmpty())
    }

    @Test
    fun put_singleKey_tokenSet() {
        val map = TokenHighlightsBuilder()
            .put(KEY_A, TOKEN_SET_12)
            .build()

        assertEquals(2, map.size)
        assertArrayEquals(arrayOf(KEY_A), map[TOKEN_1])
        assertArrayEquals(arrayOf(KEY_A), map[TOKEN_2])
    }

    @Test
    fun put_keysArray_singleToken() {
        val map = TokenHighlightsBuilder()
            .put(arrayOf(KEY_A, KEY_B), TOKEN_1)
            .build()

        assertArrayEquals(arrayOf(KEY_A, KEY_B), map[TOKEN_1])
    }

    @Test
    fun put_keysArray_varargTokens() {
        val map = TokenHighlightsBuilder()
            .put(arrayOf(KEY_A, KEY_B), TOKEN_1, TOKEN_2)
            .build()

        assertArrayEquals(arrayOf(KEY_A, KEY_B), map[TOKEN_1])
        assertArrayEquals(arrayOf(KEY_A, KEY_B), map[TOKEN_2])
    }

    @Test
    fun put_keysArray_tokenSet() {
        val map = TokenHighlightsBuilder()
            .put(arrayOf(KEY_A, KEY_B), TOKEN_SET_12)
            .build()

        assertEquals(2, map.size)
        assertArrayEquals(arrayOf(KEY_A, KEY_B), map[TOKEN_1])
        assertArrayEquals(arrayOf(KEY_A, KEY_B), map[TOKEN_2])
    }

    // endregion

    // region 数组复用与合并

    @Test
    fun put_sameKeyAcrossMultipleDeclarations_mergesAndReusesSingleKeyArray() {
        val map = TokenHighlightsBuilder()
            .put(KEY_A, TOKEN_1)
            .put(KEY_A, TOKEN_2, TOKEN_3)
            .put(arrayOf(KEY_A), TOKEN_4)
            .build()

        val arr1 = map[TOKEN_1]
        val arr2 = map[TOKEN_2]
        val arr3 = map[TOKEN_3]
        val arr4 = map[TOKEN_4]

        assertNotNull(arr1)
        assertArrayEquals(arrayOf(KEY_A), arr1)
        assertSame(arr1, arr2)
        assertSame(arr1, arr3)
        assertSame(arr1, arr4)
    }

    @Test
    fun put_equivalentMultiKeyArrays_reusesArrayAndIsolatesCallerMutation() {
        val callerArray = arrayOf(KEY_A, KEY_B)
        val map = TokenHighlightsBuilder()
            .put(callerArray, TOKEN_1)
            .put(arrayOf(KEY_A, KEY_B), TOKEN_2)
            .build()

        // 修改外部传入数组不应影响已构建映射中的内容
        callerArray[0] = KEY_C

        val arr1 = map[TOKEN_1]
        val arr2 = map[TOKEN_2]
        assertArrayEquals(arrayOf(KEY_A, KEY_B), arr1)
        assertSame(arr1, arr2)
    }

    // endregion

    // region 后写覆盖与空数组边界

    @Test
    fun put_sameTokenTypeMultipleTimes_lastWriteWins() {
        val map = TokenHighlightsBuilder()
            .put(KEY_A, TOKEN_1, TOKEN_2)
            .put(KEY_B, TOKEN_2)
            .put(arrayOf(KEY_B, KEY_C), TOKEN_3)
            .put(KEY_A, TOKEN_3)
            .build()

        assertArrayEquals(arrayOf(KEY_A), map[TOKEN_1])
        assertArrayEquals(arrayOf(KEY_B), map[TOKEN_2])
        assertArrayEquals(arrayOf(KEY_A), map[TOKEN_3])
    }

    @Test
    fun put_emptyKeysArray_skipsUnmappedAndRemovesExistingMappings() {
        val emptyKeys = emptyArray<TextAttributesKey>()
        val map = TokenHighlightsBuilder()
            .put(emptyKeys, TOKEN_4)
            .put(KEY_A, TOKEN_1, TOKEN_2, TOKEN_3)
            .put(emptyKeys, TOKEN_1)
            .put(emptyKeys, TOKEN_SET_23)
            .build()

        assertTrue(map.isEmpty())
    }

    @Test
    fun put_emptyKeysArrayVararg_removesExistingMappings() {
        val emptyKeys = emptyArray<TextAttributesKey>()
        val map = TokenHighlightsBuilder()
            .put(KEY_A, TOKEN_1, TOKEN_2, TOKEN_3)
            .put(emptyKeys, TOKEN_1, TOKEN_3)
            .build()

        assertEquals(1, map.size)
        assertNull(map[TOKEN_1])
        assertArrayEquals(arrayOf(KEY_A), map[TOKEN_2])
        assertNull(map[TOKEN_3])
    }

    // endregion

    // region build() 优化映射特性

    @Test
    fun build_emptyAndSingleAndMulti_returnsOptimizedImmutableMap() {
        val emptyMap = TokenHighlightsBuilder().build()
        val singleMap = TokenHighlightsBuilder().put(KEY_A, TOKEN_1).build()
        val multiMap = TokenHighlightsBuilder().put(KEY_A, TOKEN_1, TOKEN_2).build()

        assertTrue(emptyMap is ImmutableMap<*, *>)
        assertTrue(singleMap is ImmutableMap<*, *>)
        assertTrue(multiMap is ImmutableMap<*, *>)
    }

    @Test
    fun build_snapshotIsIsolatedFromSubsequentBuilderMutations() {
        val builder = TokenHighlightsBuilder().put(KEY_A, TOKEN_1)
        val firstSnapshot = builder.build()

        builder.put(KEY_B, TOKEN_1).put(KEY_C, TOKEN_2)
        val secondSnapshot = builder.build()

        assertEquals(1, firstSnapshot.size)
        assertArrayEquals(arrayOf(KEY_A), firstSnapshot[TOKEN_1])
        assertEquals(2, secondSnapshot.size)
        assertArrayEquals(arrayOf(KEY_B), secondSnapshot[TOKEN_1])
        assertArrayEquals(arrayOf(KEY_C), secondSnapshot[TOKEN_2])
    }

    // endregion
}
