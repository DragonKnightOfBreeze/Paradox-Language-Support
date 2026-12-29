package icu.windea.pls.inject.injectors.fix

import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiLanguageInjectionHost
import com.intellij.util.InjectionUtils
import icu.windea.pls.core.staticFunction
import icu.windea.pls.inject.CodeInjectorBase
import icu.windea.pls.inject.annotations.InjectMethod
import icu.windea.pls.inject.annotations.InjectionTarget
import icu.windea.pls.script.psi.ParadoxScriptFile

@InjectionTarget("org.intellij.plugins.intelliLang.inject.InjectLanguageAction", pluginId = "org.intellij.intelliLang")
class InjectLanguageActionCodeInjector : CodeInjectorBase() {
    // https://youtrack.jetbrains.com/issue/IJPL-226489/Unable-to-disable-inject-language-action-in-language-injector-Eps
    // https://github.com/JetBrains/intellij-community/pull/3366
    // NOTE 3.1.1 [compatibility] Was fixed after IDEA 2026.3.2, around 2026-12-22

    // see: org.intellij.plugins.intelliLang.inject.InjectLanguageAction
    // see: org.intellij.plugins.intelliLang.inject.InjectLanguageAction#findInjectionHost

    private fun findInjectionHost(editor: Editor, file: PsiFile): PsiLanguageInjectionHost? {
        val function = staticFunction("findInjectionHost", "org.intellij.plugins.intelliLang.inject.InjectLanguageAction")
        return function.execute(editor, file)
    }

    @Suppress("unused")
    @InjectMethod(pointer = InjectMethod.Pointer.BEFORE)
    fun isAvailable(project: Project, editor: Editor, psiFile: PsiFile): Boolean {
        execute("isAvailable") action@{
            if (psiFile !is ParadoxScriptFile) return@action
            val host = findInjectionHost(editor, psiFile) ?: return false
            if (!InjectionUtils.isInjectLanguageActionEnabled(host)) return false
        }
        continueInvocation()
    }
}
