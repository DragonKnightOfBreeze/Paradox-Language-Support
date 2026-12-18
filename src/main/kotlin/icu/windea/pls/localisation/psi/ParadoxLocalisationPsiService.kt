package icu.windea.pls.localisation.psi

import com.intellij.psi.PsiElement
import com.intellij.psi.TokenType
import com.intellij.psi.util.elementType
import com.intellij.psi.util.nextLeaf
import com.intellij.psi.util.prevLeaf
import icu.windea.pls.core.children
import icu.windea.pls.core.isExactLineBreak

object ParadoxLocalisationPsiService {
    fun canAttachComment(element: PsiElement): Boolean {
        return element is ParadoxLocalisationProperty
    }

    fun isIdElement(element: PsiElement): Boolean {
        if (element.nextSibling.elementType in ParadoxLocalisationTokenSets.INTERPOLATION_TOKENS) return false
        if (element.prevSibling.elementType in ParadoxLocalisationTokenSets.INTERPOLATION_TOKENS) return false
        return true
    }

    fun isStrictPropertyContext(element: PsiElement): Boolean {
        return element is ParadoxLocalisationFile || element is ParadoxLocalisationPropertyList
    }

    fun isStrictRichTextContext(element: PsiElement): Boolean {
        return element is ParadoxLocalisationFile || element.elementType in ParadoxLocalisationTokenSets.RICH_TEXT_CONTEXT_TOKENS
    }

    /**
     * 判断当前位置应当是一个语言区域（[ParadoxLocalisationLocale]），还是一个属性键（[ParadoxLocalisationPropertyKey]）。
     */
    fun isLocalisationLocaleLike(element: PsiElement): Boolean {
        // NOTE 3.1.1 使用 `nextLeaf(true)` 替换原有的 `nextSibling`：
        //  1. `property_key ::= PROPERTY_KEY_TOKEN` 仅含单个子节点导致 `element.nextSibling` 恒为 `null`，原尾随冒号与键值检查完全不可达；
        //  2. 必须传入 `skipEmptyElements = true`（`nextLeaf(true)` / `prevLeaf(true)`），以跳过 Grammar-Kit 在未写全语言区域/属性行时产生的零长度 `PsiErrorElement` 占位节点；
        //  3. 补充换行边界判断：若 `nextElement` 为包含 `isExactLineBreak()` 的 `WHITE_SPACE`，说明当前行已结束，直接返回 `true`，避免跨行误检下一行。
        val elementType = element.elementType
        when {
            elementType == ParadoxLocalisationElementTypes.PROPERTY_KEY_TOKEN -> {
                // 前面不能有非换行的非空内容（即当前 token 必须位于文件开头或行首）
                val prevElement = element.prevLeaf(true)
                if (prevElement != null) {
                    val prevElementType = prevElement.elementType
                    if (prevElementType != TokenType.WHITE_SPACE || !prevElement.text.last().isExactLineBreak()) return false
                }
                // 后面只能为空、冒号或空白；若为空白且已包含换行说明当前行已结束，否则紧随其后的叶子（或冒号之后）只能为空或空白
                val nextElement = element.nextLeaf(true)
                if (nextElement != null) {
                    val nextElementType = nextElement.elementType
                    if (nextElementType != ParadoxLocalisationElementTypes.COLON && nextElementType != TokenType.WHITE_SPACE) return false
                    if (nextElementType == TokenType.WHITE_SPACE && nextElement.text.any { it.isExactLineBreak() }) return true
                    val nextNextElement = nextElement.nextLeaf(true)
                    if (nextNextElement != null) {
                        val nextNextElementType = nextNextElement.elementType
                        if (nextNextElementType != TokenType.WHITE_SPACE) return false
                        if (!nextNextElement.text.any { it.isExactLineBreak() } && nextNextElement.nextLeaf(true) != null) return false
                    }
                }
                return true
            }
            elementType == ParadoxLocalisationElementTypes.LOCALE_TOKEN -> {
                return true
            }
            else -> {
                throw UnsupportedOperationException()
            }
        }
    }

    fun findStartElementToExtract(element: PsiElement): PsiElement? {
        // for extract/unwrap/inline operations
        return when (element) {
            is ParadoxLocalisationPropertyValue -> element.tokenElement?.firstChild
            is ParadoxLocalisationRichTextContainer -> element.children(forward = true).find { it is ParadoxLocalisationRichText }
            else -> element.firstChild
        }
    }

    fun findEndElementToExtract(element: PsiElement): PsiElement? {
        // for extract/unwrap/inline operations
        return when (element) {
            is ParadoxLocalisationPropertyValue -> element.tokenElement?.lastChild
            is ParadoxLocalisationRichTextContainer -> element.children(forward = false).find { it is ParadoxLocalisationRichText }
            else -> element.lastChild
        }
    }
}
