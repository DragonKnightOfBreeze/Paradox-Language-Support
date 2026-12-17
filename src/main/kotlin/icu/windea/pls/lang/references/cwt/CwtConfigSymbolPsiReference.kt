package icu.windea.pls.lang.references.cwt

import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiReferenceBase
import icu.windea.pls.config.CwtConfigType
import icu.windea.pls.core.unquote
import icu.windea.pls.cwt.psi.CwtStringExpressionElement
import icu.windea.pls.lang.codeInsight.completion.cwt.CwtCompletionProvider
import icu.windea.pls.lang.psi.light.CwtConfigSymbolLightElement
import icu.windea.pls.model.CwtConfigSymbolInfo

/**
 * @see CwtConfigSymbolPsiReferenceProvider
 * @see CwtCompletionProvider
 */
class CwtConfigSymbolPsiReference(
    element: CwtStringExpressionElement,
    rangeInElement: TextRange,
    val info: CwtConfigSymbolInfo,
) : PsiReferenceBase<CwtStringExpressionElement>(element, rangeInElement) {
    private val project get() = element.project

    override fun handleElementRename(newElementName: String): PsiElement {
        return element.setValue(rangeInElement.replace(element.text, newElementName).unquote())
    }

    override fun resolve(): PsiElement? {
        val configType = CwtConfigType.entries[info.type] ?: return null
        return CwtConfigSymbolLightElement(element, info.name, configType, info.readWriteAccess, info.gameType, project)
    }
}
