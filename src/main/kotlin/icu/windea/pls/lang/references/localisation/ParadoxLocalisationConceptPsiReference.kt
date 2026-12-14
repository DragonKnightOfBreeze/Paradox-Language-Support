package icu.windea.pls.lang.references.localisation

import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiReferenceBase
import com.intellij.psi.impl.source.resolve.ResolveCache
import com.intellij.util.IncorrectOperationException
import icu.windea.pls.lang.codeInsight.completion.localisation.ParadoxLocalisationConceptCompletionProvider
import icu.windea.pls.lang.psi.ParadoxDefinitionElement
import icu.windea.pls.lang.util.ParadoxGameConceptManager
import icu.windea.pls.localisation.psi.ParadoxLocalisationConceptCommand

/**
 * @see ParadoxLocalisationPsiReferenceProvider
 * @see ParadoxLocalisationConceptCompletionProvider
 */
class ParadoxLocalisationConceptPsiReference(
    element: ParadoxLocalisationConceptCommand,
    rangeInElement: TextRange
) : PsiReferenceBase<ParadoxLocalisationConceptCommand>(element, rangeInElement) {
    private val project get() = element.project

    override fun handleElementRename(newElementName: String): PsiElement {
        // cannot rename when use alias
        if (element.name != resolve()?.name) throw IncorrectOperationException()

        // TODO [review] 3.1.1 可能还是有问题？`newElementName` 可能只是 `databaseObjectExpression` 的一部分？
        return element.setName(newElementName)
    }

    // 缓存解析结果以优化性能

    private object Resolver : ResolveCache.AbstractResolver<ParadoxLocalisationConceptPsiReference, ParadoxDefinitionElement> {
        override fun resolve(ref: ParadoxLocalisationConceptPsiReference, incompleteCode: Boolean) = ref.doResolve()
    }

    override fun resolve(): ParadoxDefinitionElement? {
        return ResolveCache.getInstance(project).resolveWithCaching(this, Resolver, false, false)
    }

    private fun doResolve(): ParadoxDefinitionElement? {
        val element = element
        val nameOrAlias = element.name
        return ParadoxGameConceptManager.get(nameOrAlias, project, element)
    }
}
