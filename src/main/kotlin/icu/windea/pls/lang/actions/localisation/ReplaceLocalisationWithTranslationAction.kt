package icu.windea.pls.lang.actions.localisation

import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.core.runCatchingCancellable
import icu.windea.pls.core.withErrorRef
import icu.windea.pls.integrations.translation.TranslationToolService
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationService
import icu.windea.pls.lang.selectLocale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.flow

class ReplaceLocalisationWithTranslationAction : ManipulateLocalisationActionBase.WithLocalePopup(), DumbAware {
    override fun isAvailable(e: AnActionEvent, project: Project): Boolean {
        return super.isAvailable(e, project) && TranslationToolService.getInstance().findTool() != null
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override suspend fun doHandleAll(e: AnActionEvent, project: Project, context: Context) {
        val (files, selectedLocale) = context
        val total = files.size
        val stepText = if (total > 1) {
            ChronicleBundle.message("manipulation.localisation.translate.replace.progress.filesStep", total)
        } else {
            ChronicleBundle.message("manipulation.localisation.translate.replace.progress.step")
        }
        runBatchWithProgress(
            e = e,
            project = project,
            files = files,
            progressTitle = ChronicleBundle.message("action.replaceLocalisationWithTranslation.progress.title", selectedLocale.text),
            stepText = stepText,
            block = { _, contextsToHandle, progress, errorRef ->
                runCatchingCancellable {
                    contextsToHandle.asFlow().flatMapMerge { locContext ->
                        flow {
                            withErrorRef(errorRef) { handleText(locContext, selectedLocale) }.getOrThrow()
                            withErrorRef(errorRef) { replaceText(locContext, project) }.getOrNull()
                            progress.reportEntryProcessed(locContext.key)
                            emit(locContext)
                        }
                    }.collect()
                }
            },
            onFinished = { processed, error, allContexts ->
                ParadoxLocalisationManipulationService.createStatusNotification(
                    error = error,
                    contextsToModify = allContexts,
                ) { isSuccess, _ ->
                    val status = if (isSuccess) Messages.success(processed) else Messages.failed(processed)
                    ChronicleBundle.message("action.replaceLocalisationWithTranslation.notification", selectedLocale.text, status)
                }
            },
        )
    }

    private suspend fun handleText(context: ParadoxLocalisationManipulationContext, selectedLocale: CwtLocaleConfig) {
        val sourceLocale = selectLocale(context.element) ?: return
        ParadoxLocalisationManipulationService.handleTextWithTranslation(context, sourceLocale, selectedLocale)
    }

    private suspend fun replaceText(context: ParadoxLocalisationManipulationContext, project: Project) {
        val commandName = ChronicleBundle.message("manipulation.localisation.command.translate.replace")
        ParadoxLocalisationManipulationService.replaceText(context, project, commandName)
    }
}
