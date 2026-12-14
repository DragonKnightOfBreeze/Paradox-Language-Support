package icu.windea.pls.localisation.psi

import com.intellij.psi.PsiElement
import com.intellij.psi.TokenType
import com.intellij.psi.util.elementType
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
        // TODO [review] 3.1.1 应该要全部用 `nextLeaf(false)` 来替换 `nextSibling`，以修复条件分支不可达的问题，同时完善行注释
        val elementType = element.elementType
        when {
            elementType == ParadoxLocalisationElementTypes.PROPERTY_KEY_TOKEN -> {
                // 后面只能是空白或冒号,接下来的后面只能是空白，接着前面只能是空白，并且要在一行的开头
                val prevElement = element.prevLeaf(false)
                if (prevElement != null) {
                    val prevElementType = prevElement.elementType
                    if (prevElementType != TokenType.WHITE_SPACE || !prevElement.text.last().isExactLineBreak()) return false
                }
                val nextElement = element.nextSibling
                if (nextElement != null) {
                    val nextElementType = nextElement.elementType
                    if (nextElementType != ParadoxLocalisationElementTypes.COLON && nextElementType != TokenType.WHITE_SPACE) return false
                    val nextNextElement = nextElement.nextSibling
                    if (nextNextElement != null) {
                        val nextNextElementType = nextNextElement.elementType
                        if (nextNextElementType != TokenType.WHITE_SPACE) return false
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
