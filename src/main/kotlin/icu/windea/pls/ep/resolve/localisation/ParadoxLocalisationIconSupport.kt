package icu.windea.pls.ep.resolve.localisation

import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.openapi.extensions.ExtensionPointName
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import icu.windea.pls.lang.codeInsight.completion.ParadoxCompletionContext
import icu.windea.pls.localisation.psi.ParadoxLocalisationIcon
import icu.windea.pls.model.ParadoxGameType

/**
 * 提供对本地化图标的支持。
 */
interface ParadoxLocalisationIconSupport {
    fun supports(gameType: ParadoxGameType): Boolean = true

    fun resolve(name: String, element: ParadoxLocalisationIcon, project: Project): PsiElement?

    fun resolveAll(name: String, element: ParadoxLocalisationIcon, project: Project): Collection<PsiElement>

    fun complete(context: ParadoxCompletionContext, result: CompletionResultSet) {
        // by default nothing
    }

    companion object INSTANCE {
        val EP_NAME = ExtensionPointName<ParadoxLocalisationIconSupport>("icu.windea.pls.localisationIconSupport")
    }
}
