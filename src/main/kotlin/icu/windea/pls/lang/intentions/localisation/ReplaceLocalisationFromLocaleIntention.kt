package icu.windea.pls.lang.intentions.localisation

import com.intellij.openapi.project.Project
import com.intellij.platform.util.coroutines.forEachConcurrent
import com.intellij.psi.PsiFile
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.core.runCatchingCancellable
import icu.windea.pls.core.withErrorRef
import icu.windea.pls.lang.intentions.ChronicleIntentionBundle
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationService

/**
 * 替换为来自特定语言环境的本地化（光标位置对应的本地化，或者光标选取范围涉及到的所有本地化）。
 */
class ReplaceLocalisationFromLocaleIntention : ManipulateLocalisationIntentionBase.WithLocalePopup() {
    override fun getFamilyName() = ChronicleIntentionBundle.message("intention.replaceLocalisationFromLocale")

    override suspend fun doHandle(project: Project, file: PsiFile, context: Context) {
        val (elements, selectedLocale) = context
        runEntriesWithProgress(
            project = project,
            elements = elements,
            progressTitle = ChronicleIntentionBundle.message("intention.replaceLocalisationFromLocale.progress.title", selectedLocale.text),
            stepText = ChronicleBundle.message("manipulation.localisation.search.replace.progress.step"),
            block = { _, contextsToHandle, progress, errorRef ->
                runCatchingCancellable {
                    @Suppress("UnstableApiUsage")
                    contextsToHandle.forEachConcurrent { locContext ->
                        withErrorRef(errorRef) { handleText(locContext, project, selectedLocale) }.getOrThrow()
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
                    ChronicleIntentionBundle.message("intention.replaceLocalisationFromLocale.notification", selectedLocale.text, status)
                }
            },
        )
    }

    private suspend fun handleText(context: ParadoxLocalisationManipulationContext, project: Project, selectedLocale: CwtLocaleConfig) {
        ParadoxLocalisationManipulationService.searchTextFromLocale(context, project, selectedLocale)
    }

    private suspend fun replaceText(context: ParadoxLocalisationManipulationContext, project: Project) {
        val commandName = ChronicleBundle.message("manipulation.localisation.command.replace")
        ParadoxLocalisationManipulationService.replaceText(context, project, commandName)
    }
}
