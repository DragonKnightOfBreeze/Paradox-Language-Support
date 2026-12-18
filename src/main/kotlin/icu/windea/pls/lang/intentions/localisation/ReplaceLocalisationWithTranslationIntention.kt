package icu.windea.pls.lang.intentions.localisation

import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.platform.util.coroutines.forEachConcurrent
import com.intellij.psi.PsiFile
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.core.runCatchingCancellable
import icu.windea.pls.core.withErrorRef
import icu.windea.pls.integrations.translation.TranslationToolService
import icu.windea.pls.lang.intentions.ChronicleIntentionBundle
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationService
import icu.windea.pls.lang.selectLocale

/**
 * 替换为翻译后的本地化（光标位置对应的本地化，或者光标选取范围涉及到的所有本地化）。
 */
class ReplaceLocalisationWithTranslationIntention : ManipulateLocalisationIntentionBase.WithLocalePopup(), DumbAware {
    override fun getFamilyName() = ChronicleIntentionBundle.message("intention.replaceLocalisationWithTranslation")

    override fun isAvailable(project: Project, editor: Editor, file: PsiFile): Boolean {
        return super.isAvailable(project, editor, file) && TranslationToolService.getInstance().findTool() != null
    }

    override suspend fun doHandle(project: Project, file: PsiFile, context: Context) {
        val (elements, selectedLocale) = context
        runEntriesWithProgress(
            project = project,
            elements = elements,
            progressTitle = ChronicleIntentionBundle.message("intention.replaceLocalisationWithTranslation.progress.title", selectedLocale.text),
            stepText = ChronicleBundle.message("manipulation.localisation.translate.replace.progress.step"),
            block = { _, contextsToHandle, progress, errorRef ->
                runCatchingCancellable {
                    @Suppress("UnstableApiUsage")
                    contextsToHandle.forEachConcurrent { locContext ->
                        withErrorRef(errorRef) { handleText(locContext, selectedLocale) }.getOrThrow()
                        withErrorRef(errorRef) { replaceText(locContext, project) }.getOrNull()
                        progress.reportEntryProcessed(locContext.key)
                    }
                }
            },
            onFinished = { contexts, _, error ->
                ParadoxLocalisationManipulationService.createStatusNotification(
                    error = error,
                    contextsToModify = contexts,
                ) { isSuccess, _ ->
                    val status = if (isSuccess) Messages.success() else Messages.failed()
                    ChronicleIntentionBundle.message("intention.replaceLocalisationWithTranslation.notification", selectedLocale.text, status)
                }
            },
        )
    }

    private suspend fun handleText(context: ParadoxLocalisationManipulationContext, selectedLocale: CwtLocaleConfig) {
        val locale = selectLocale(context.element) ?: return
        ParadoxLocalisationManipulationService.handleTextWithTranslation(context, locale, selectedLocale)
    }

    private suspend fun replaceText(context: ParadoxLocalisationManipulationContext, project: Project) {
        val commandName = ChronicleBundle.message("manipulation.localisation.command.translate.replace")
        ParadoxLocalisationManipulationService.replaceText(context, project, commandName)
    }
}
