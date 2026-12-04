package icu.windea.pls.ai.localisation.actions

import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.application.readAction
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.popup.JBPopup
import com.intellij.platform.util.coroutines.forEachConcurrent
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.ai.ChronicleAiBundle
import icu.windea.pls.ai.localisation.LocalisationAiManager
import icu.windea.pls.ai.localisation.LocalisationAiPopupResult
import icu.windea.pls.ai.localisation.LocalisationAiResolvedRuntime
import icu.windea.pls.ai.localisation.LocalisationAiUiSupport
import icu.windea.pls.ai.localisation.prompt.LocalisationAiOperation
import icu.windea.pls.ai.settings.AiSettingsService
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.core.withErrorRef
import icu.windea.pls.lang.actions.localisation.ManipulateLocalisationActionBase
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationService
import icu.windea.pls.lang.selectLocale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

class AiReplaceLocalisationWithTranslationFromLocaleAction : ManipulateLocalisationActionBase.WithLocalePopupAndPopup<LocalisationAiPopupResult>(), DumbAware {
    override fun isAvailable(e: AnActionEvent, project: Project): Boolean {
        return super.isAvailable(e, project) && AiSettingsService.getInstance().isLocalisationTranslationEnabled()
    }

    override fun createPopup(e: AnActionEvent, project: Project, callback: (LocalisationAiPopupResult) -> Unit): JBPopup {
        return LocalisationAiUiSupport.createPopup(LocalisationAiOperation.TRANSLATE, project, callback)
    }

    override suspend fun doHandleAll(e: AnActionEvent, project: Project, context: Context<LocalisationAiPopupResult>) {
        val (files, selectedLocale, data) = context
        val total = files.size
        val stepText = if (total > 1) {
            ChronicleBundle.message("manipulation.localisation.search.translate.replace.progress.filesStep", total)
        } else {
            ChronicleBundle.message("manipulation.localisation.search.translate.replace.progress.step")
        }
        val runtimeRef = AtomicReference<LocalisationAiResolvedRuntime>()
        val warningsFlag = AtomicBoolean(false)

        runBatchWithProgress(
            e = e,
            project = project,
            files = files,
            progressTitle = ChronicleAiBundle.message("action.replaceLocalisationWithTranslationFromLocale.progress.title", selectedLocale.text),
            stepText = stepText,
            prepare = { errorRef ->
                val resolved = withErrorRef(errorRef) { LocalisationAiUiSupport.resolveRuntime(data) }.getOrNull()
                runtimeRef.set(resolved)
                resolved != null
            },
            block = { file, contextsToHandle, progress, errorRef ->
                val runtime = runtimeRef.get() ?: return@runBatchWithProgress
                @Suppress("UnstableApiUsage")
                contextsToHandle.forEachConcurrent { locContext ->
                    withErrorRef(errorRef) { searchText(locContext, project, selectedLocale) }.getOrNull()
                }
                val targetLocale = readAction { selectLocale(file) } ?: return@runBatchWithProgress
                val request = LocalisationAiUiSupport.buildRequest(
                    operation = LocalisationAiOperation.TRANSLATE,
                    project = project,
                    file = file,
                    contexts = contextsToHandle,
                    runtime = runtime,
                    targetLocale = targetLocale,
                )
                val summary = withErrorRef(errorRef) {
                    LocalisationAiManager.execute(
                        request = request,
                        onProgress = { progressEvent ->
                            progress.reportStage(LocalisationAiUiSupport.formatProgressText(progressEvent))
                        },
                    ) { locContext, result ->
                        withErrorRef(errorRef) { replaceText(locContext, project) }.getOrNull()
                        progress.reportEntryProcessed(result.key)
                    }
                }.getOrNull()
                if (summary != null && summary.hasWarnings()) warningsFlag.set(true)
            },
            onFinished = { processed, error, allContexts ->
                LocalisationAiUiSupport.createOutcomeNotification(
                    project = project,
                    error = error,
                    withWarnings = warningsFlag.get(),
                    runtime = runtimeRef.get(),
                    contextsToModify = allContexts,
                ) { isSuccess, isPartial ->
                    val status = when {
                        isSuccess -> LocalisationAiUiSupport.Messages.actionSuccess(processed)
                        isPartial || processed > 0 -> LocalisationAiUiSupport.Messages.actionPartialSuccess(processed)
                        else -> LocalisationAiUiSupport.Messages.actionFailed(processed)
                    }
                    ChronicleAiBundle.message("action.replaceLocalisationWithTranslationFromLocale.notification", selectedLocale.text, status)
                }
            },
        )
    }

    private suspend fun searchText(context: ParadoxLocalisationManipulationContext, project: Project, selectedLocale: CwtLocaleConfig) {
        ParadoxLocalisationManipulationService.searchTextFromLocale(context, project, selectedLocale)
    }

    private suspend fun replaceText(context: ParadoxLocalisationManipulationContext, project: Project) {
        val commandName = ChronicleBundle.message("manipulation.localisation.command.ai.translate.replace")
        ParadoxLocalisationManipulationService.replaceText(context, project, commandName)
    }
}
