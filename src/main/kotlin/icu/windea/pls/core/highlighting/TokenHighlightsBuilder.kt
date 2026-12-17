package icu.windea.pls.core.highlighting

import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.psi.tree.IElementType
import com.intellij.psi.tree.TokenSet
import icu.windea.pls.core.optimized

/**
 * 词法高亮属性映射表的构建器。
 *
 * 用于以链式风格声明 [IElementType] 到 [TextAttributesKey] 数组的映射，并在构建期缓存单键数组与复用传入的键数组，
 * 最终通过 [optimized] 产出不可变映射表，供 `SyntaxHighlighter.getTokenHighlights` 高频查表使用。
 */
class TokenHighlightsBuilder {
    private val map = mutableMapOf<IElementType, Array<TextAttributesKey>>()
    private val singleKeyArrays = mutableMapOf<TextAttributesKey, Array<TextAttributesKey>>()
    private val multiKeyArrays = mutableMapOf<List<TextAttributesKey>, Array<TextAttributesKey>>()

    /**
     * 将单个 [tokenType] 映射到单个 [key]。
     */
    fun put(key: TextAttributesKey, tokenType: IElementType): TokenHighlightsBuilder {
        map[tokenType] = normalize(key)
        return this
    }

    /**
     * 将一组 [tokenTypes] 映射到单个 [key]。
     */
    fun put(key: TextAttributesKey, vararg tokenTypes: IElementType): TokenHighlightsBuilder {
        if (tokenTypes.isEmpty()) return this
        return putTokens(normalize(key), tokenTypes)
    }

    /**
     * 将 [tokenSet] 中的全部词元类型映射到单个 [key]。
     */
    fun put(key: TextAttributesKey, tokenSet: TokenSet): TokenHighlightsBuilder {
        val tokenTypes = tokenSet.types
        if (tokenTypes.isEmpty()) return this
        return putTokens(normalize(key), tokenTypes)
    }

    /**
     * 将单个 [tokenType] 映射到一组 [keys]；若 [keys] 为空，则移除已有映射以保持后写覆盖与内存精简语义。
     */
    fun put(keys: Array<out TextAttributesKey>, tokenType: IElementType): TokenHighlightsBuilder {
        val normalized = normalize(keys)
        if (normalized == null) {
            map.remove(tokenType)
        } else {
            map[tokenType] = normalized
        }
        return this
    }

    /**
     * 将一组 [tokenTypes] 映射到一组 [keys]；若 [keys] 为空，则移除已有映射。
     */
    fun put(keys: Array<out TextAttributesKey>, vararg tokenTypes: IElementType): TokenHighlightsBuilder {
        if (tokenTypes.isEmpty()) return this
        return putTokens(normalize(keys), tokenTypes)
    }

    /**
     * 将 [tokenSet] 中的全部词元类型映射到一组 [keys]；若 [keys] 为空，则移除已有映射。
     */
    fun put(keys: Array<out TextAttributesKey>, tokenSet: TokenSet): TokenHighlightsBuilder {
        val tokenTypes = tokenSet.types
        if (tokenTypes.isEmpty()) return this
        return putTokens(normalize(keys), tokenTypes)
    }

    /**
     * 构建并返回经过 [optimized] 优化的不可变映射表。
     */
    fun build(): Map<IElementType, Array<TextAttributesKey>> {
        return map.optimized()
    }

    private fun putTokens(normalized: Array<TextAttributesKey>?, tokenTypes: Array<out IElementType>): TokenHighlightsBuilder {
        if (normalized == null) {
            for (tokenType in tokenTypes) {
                map.remove(tokenType)
            }
        } else {
            for (tokenType in tokenTypes) {
                map[tokenType] = normalized
            }
        }
        return this
    }

    private fun normalize(key: TextAttributesKey): Array<TextAttributesKey> {
        return singleKeyArrays.getOrPut(key) { arrayOf(key) }
    }

    private fun normalize(keys: Array<out TextAttributesKey>): Array<TextAttributesKey>? {
        return when (keys.size) {
            0 -> null
            1 -> normalize(keys[0])
            else -> multiKeyArrays.getOrPut(keys.toList()) { Array(keys.size) { keys[it] } }
        }
    }
}
