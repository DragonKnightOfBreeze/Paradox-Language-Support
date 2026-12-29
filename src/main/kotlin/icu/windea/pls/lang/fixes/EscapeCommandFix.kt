package icu.windea.pls.lang.fixes

import com.intellij.codeInspection.LocalQuickFixAndIntentionActionOnPsiElement
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.startOffset
import icu.windea.pls.lang.inspections.ChronicleInspectionBundle
import icu.windea.pls.localisation.psi.ParadoxLocalisationCommand
import icu.windea.pls.localisation.psi.ParadoxLocalisationConceptCommand

class EscapeCommandFix(
    element: PsiElement
) : LocalQuickFixAndIntentionActionOnPsiElement(element), DumbAware {
    override fun getText() = familyName

    override fun getFamilyName() = ChronicleInspectionBundle.message("fix.escapeCommand.name")

    override fun invoke(project: Project, file: PsiFile, editor: Editor?, startElement: PsiElement, endElement: PsiElement) {
        val commandElement = when (val parent = startElement.parent) {
            is ParadoxLocalisationCommand -> parent
            is ParadoxLocalisationConceptCommand -> parent
            else -> return
        }
        val startOffset = commandElement.startOffset
        file.fileDocument.insertString(startOffset, "[")
    }
}
