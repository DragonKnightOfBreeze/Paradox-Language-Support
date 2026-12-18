package icu.windea.pls.lang.refactoring.inline

import com.intellij.codeInsight.TargetElementUtil
import com.intellij.lang.Language
import com.intellij.lang.refactoring.InlineActionHandler
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiReference
import com.intellij.refactoring.util.CommonRefactoringUtil
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.core.castOrNull
import icu.windea.pls.core.orNull
import icu.windea.pls.lang.definitionInfo
import icu.windea.pls.lang.psi.ParadoxPsiMatchService
import icu.windea.pls.lang.util.ParadoxRecursionManager
import icu.windea.pls.script.ParadoxScriptLanguage
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptPropertyKey

class ParadoxScriptedTriggerInlineActionHandler : InlineActionHandler() {
    override fun getActionName(element: PsiElement?) = ChronicleBundle.message("title.inline.scriptedTrigger")

    override fun isEnabledForLanguage(language: Language) = language === ParadoxScriptLanguage

    override fun canInlineElement(element: PsiElement): Boolean {
        if (element !is ParadoxScriptProperty) return false
        val definitionInfo = element.definitionInfo ?: return false
        if (definitionInfo.name.orNull() == null) return false
        if (definitionInfo.type != "scripted_trigger") return false
        return true
    }

    override fun canInlineElementInEditor(element: PsiElement, editor: Editor?): Boolean {
        val reference = if (editor != null) TargetElementUtil.findReference(editor, editor.caretModel.offset) else null
        if (reference != null && !ParadoxPsiMatchService.isDefinitionCall(element, reference.element)) return false
        return super.canInlineElementInEditor(element, editor)
    }

    override fun inlineElement(project: Project, editor: Editor?, element: PsiElement) {
        val reference = if (editor != null) TargetElementUtil.findReference(editor, editor.caretModel.offset) else null
        return performInline(project, editor, element.castOrNull() ?: return, reference)
    }

    private fun performInline(project: Project, editor: Editor?, element: ParadoxScriptProperty, reference: PsiReference?) {
        if (reference != null && !ParadoxPsiMatchService.isDefinitionCall(element, reference.element)) {
            val message = ChronicleBundle.message("refactoring.scriptedTrigger.invocation", getRefactoringName())
            CommonRefactoringUtil.showErrorHint(project, editor, message, getRefactoringName(), null)
            return
        }

        // NOTE 3.1.1 为了兼容间接递归检测，需要将 `ParadoxPsiMatchService.isDefinitionCall(element, re)` 改为 `re is ParadoxScriptPropertyKey`
        val isRecursive = ParadoxRecursionManager.checkDefinition(element) { _, re -> re is ParadoxScriptPropertyKey }
        if (isRecursive) {
            val message = ChronicleBundle.message("refactoring.scriptedTrigger.recursive", getRefactoringName())
            CommonRefactoringUtil.showErrorHint(project, editor, message, getRefactoringName(), null)
            return
        }

        val dialog = ParadoxScriptedTriggerInlineDialog(project, element, reference, editor)
        dialog.show()
    }

    private fun getRefactoringName() = ChronicleBundle.message("title.inline.scriptedTrigger")
}
