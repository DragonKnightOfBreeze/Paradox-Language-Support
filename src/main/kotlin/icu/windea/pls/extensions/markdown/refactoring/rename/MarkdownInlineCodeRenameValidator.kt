@file:Suppress("UnstableApiUsage")

package icu.windea.pls.extensions.markdown.refactoring.rename

import com.intellij.psi.PsiElement
import com.intellij.refactoring.rename.api.RenameValidationResult
import com.intellij.refactoring.rename.api.RenameValidator
import icu.windea.pls.lang.psi.ParadoxDefinitionElement
import icu.windea.pls.lang.text.ParadoxTextValidator
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariable

class MarkdownInlineCodeRenameValidator(
    private val element: PsiElement,
) : RenameValidator {
    override fun validate(newName: String): RenameValidationResult {
        val valid = when {
            newName.isEmpty() -> false
            element is ParadoxScriptScriptedVariable -> ParadoxTextValidator.scriptedVariableName(newName)
            element is ParadoxLocalisationProperty -> ParadoxTextValidator.localisationPropertyName(newName)
            element is ParadoxDefinitionElement -> ParadoxTextValidator.definitionName(newName)
            else -> true
        }
        return if (valid) RenameValidationResult.ok() else RenameValidationResult.invalid()
    }
}
