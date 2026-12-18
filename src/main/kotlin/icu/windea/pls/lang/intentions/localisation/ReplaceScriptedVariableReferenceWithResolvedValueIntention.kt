package icu.windea.pls.lang.intentions.localisation

import com.intellij.modcommand.ActionContext
import com.intellij.modcommand.ModPsiUpdater
import com.intellij.modcommand.PsiUpdateModCommandAction
import com.intellij.psi.PsiElement
import com.intellij.psi.util.elementType
import icu.windea.pls.core.castOrNull
import icu.windea.pls.lang.intentions.ChronicleIntentionBundle
import icu.windea.pls.lang.psi.ParadoxScriptedVariableReference
import icu.windea.pls.lang.psi.resolved
import icu.windea.pls.localisation.psi.ParadoxLocalisationElementFactory
import icu.windea.pls.localisation.psi.ParadoxLocalisationElementTypes
import icu.windea.pls.localisation.psi.ParadoxLocalisationParameter
import icu.windea.pls.localisation.psi.ParadoxLocalisationRichTextContainer

/**
 * 将封装变量引用替换为其解析结果。
 */
class ReplaceScriptedVariableReferenceWithResolvedValueIntention : PsiUpdateModCommandAction<ParadoxScriptedVariableReference>(ParadoxScriptedVariableReference::class.java) {
    override fun getFamilyName() = ChronicleIntentionBundle.message("intention.replaceScriptedVariableReferenceWithResolvedValue")

    override fun invoke(context: ActionContext, element: ParadoxScriptedVariableReference, updater: ModPsiUpdater) {
        val target = element.parent?.castOrNull<ParadoxLocalisationParameter>() ?: return
        val result = getResult(element) ?: return
        if (result.isEmpty()) {
            target.delete()
            return
        }
        val newElement = ParadoxLocalisationElementFactory.createText(context.project, result)
        target.replace(newElement)
    }

    override fun isElementApplicable(element: ParadoxScriptedVariableReference, context: ActionContext): Boolean {
        val target = element.parent?.castOrNull<ParadoxLocalisationParameter>() ?: return false
        val parent = target.parent
        if (parent !is ParadoxLocalisationRichTextContainer && parent?.elementType != ParadoxLocalisationElementTypes.PROPERTY_VALUE_TOKEN) return false
        return getResult(element) != null
    }

    override fun stopSearchAt(element: PsiElement, context: ActionContext): Boolean {
        return element is ParadoxScriptedVariableReference
    }

    private fun getResult(element: ParadoxScriptedVariableReference): String? {
        val resolved = element.resolved() ?: return null
        return resolved.value
    }
}
