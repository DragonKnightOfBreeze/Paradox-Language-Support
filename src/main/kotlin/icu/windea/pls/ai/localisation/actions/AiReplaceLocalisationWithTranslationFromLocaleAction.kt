package icu.windea.pls.ai.localisation.actions

import com.intellij.notification.Notification
import com.intellij.notification.NotificationType
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.application.readAction
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.popup.JBPopup
import com.intellij.platform.ide.progress.withBackgroundProgress
import com.intellij.platform.util.coroutines.forEachConcurrent
import com.intellij.platform.util.progress.reportRawProgress
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.ai.ChronicleAiBundle
import icu.windea.pls.ai.localisation.LocalisationAiManager
import icu.windea.pls.ai.localisation.LocalisationAiPopupResult
import icu.windea.pls.ai.localisation.LocalisationAiUiSupport
import icu.windea.pls.ai.localisation.ResolvedLocalisationAiRuntime
import icu.windea.pls.ai.localisation.prompts.LocalisationAiOperation
import icu.windea.pls.ai.settings.AiSettings
import icu.windea.pls.base.notification.ChronicleNotificationGroups
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.core.collections.synced
import icu.windea.pls.core.withErrorRef
import icu.windea.pls.lang.actions.localisation.ManipulateLocalisationActionBase
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationService
import icu.windea.pls.lang.selectLocale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

class AiReplaceLocalisationWithTranslationFromLocaleAction : ManipulateLocalisationActionBase.WithLocalePopupAndPopup<LocalisationAiPopupResult>(), DumbAware {
    override fun isAvailable(e: AnActionEvent, project: Project): Boolean {
        return super.isAvailable(e, project) && AiSettings.getInstance().isLocalisationTranslationEnabled()
    }

    override fun createPopup(e: AnActionEvent, project: Project, callback: (LocalisationAiPopupResult) -> Unit): JBPopup {
        return LocalisationAiUiSupport.createPopup(LocalisationAiOperation.TRANSLATE, project, callback)
    }

    @Suppress("UnstableApiUsage")
    override suspend fun doHandleAll(e: AnActionEvent, project: Project, context: Context<LocalisationAiPopupResult>) {
        // 进度条 - 显示的进度文本不会变化，按已处理的文件来显示当前进度
        // 并发性 - 文件级别

        val (files, selectedLocale, data) = context
        withBackgroundProgress(project, ChronicleAiBundle.message("action.replaceLocalisationWithTranslationFromLocale.progress.title", selectedLocale.text)) action@{
            val allContexts = mutableListOf<ParadoxLocalisationManipulationContext>().synced()
            val total = files.size
            val startedRef = AtomicInteger()
            val processedRef = AtomicInteger()
            val errorRef = AtomicReference<Throwable>()
            val warningsFlag = AtomicBoolean(false)
            val runtime = withErrorRef(errorRef) { LocalisationAiUiSupport.resolveRuntime(data) }.getOrNull()

            if (runtime != null) {
                reportRawProgress { rawReporter ->
                    val stepText = if (total > 1) {
                        ChronicleBundle.message("manipulation.localisation.search.translate.replace.progress.filesStep", total)
                    } else {
                        ChronicleAiBundle.message("ai.progress.localisation.searchTranslate.replace.step")
                    }
                    rawReporter.text(stepText)
                    rawReporter.fraction(0.0)

                    files.forEachConcurrent { file ->
                        val started = startedRef.incrementAndGet()
                        rawReporter.details(LocalisationAiUiSupport.formatProgressDetails(file.name, started, total))

                        val elements = findElements(e, file)
                        val contexts = readAction { elements.map { ParadoxLocalisationManipulationContext.create(it) }.toList() }
                        val contextsToHandle = contexts.filter { it.needProcess }
                        allContexts.addAll(contextsToHandle)

                        run {
                            if (contextsToHandle.isEmpty()) return@run
                            contextsToHandle.forEachConcurrent { locContext ->
                                withErrorRef(errorRef) { searchText(locContext, project, selectedLocale) }.getOrNull()
                            }
                            val targetLocale = readAction { selectLocale(file) } ?: return@run
                            val entryTotal = contextsToHandle.size
                            val entryProcessedRef = AtomicInteger()
                            if (total == 1) {
                                rawReporter.details(LocalisationAiUiSupport.formatEntryProgressDetails(file.name, contextsToHandle.first().key, 0, entryTotal))
                            }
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
                                        rawReporter.text(LocalisationAiUiSupport.formatProgressText(progressEvent, stepText))
                                    },
                                ) { locContext, result ->
                                    withErrorRef(errorRef) { replaceText(locContext, project) }.getOrNull()
                                    if (total == 1) {
                                        val entryProcessed = entryProcessedRef.incrementAndGet()
                                        rawReporter.details(LocalisationAiUiSupport.formatEntryProgressDetails(file.name, result.key, entryProcessed, entryTotal))
                                        rawReporter.fraction(entryProcessed / entryTotal.toDouble())
                                    }
                                }
                            }.getOrNull()
                            if (summary != null && summary.hasWarnings()) warningsFlag.set(true)
                        }

                        val processed = processedRef.incrementAndGet()
                        rawReporter.details(LocalisationAiUiSupport.formatProgressDetails(file.name, processed, total))
                        rawReporter.fraction(processed / total.toDouble())
                    }
                }
            }

            val error = errorRef.get()
            val notification = createNotification(selectedLocale, processedRef.get(), error, warningsFlag.get(), runtime)
            if (allContexts.isNotEmpty()) {
                notification
                    .addAction(ParadoxLocalisationManipulationService.createRevertAction(allContexts))
                    .addAction(ParadoxLocalisationManipulationService.createReapplyAction(allContexts))
            }
            LocalisationAiUiSupport.attachFailureActions(notification, project, error, runtime)
            notification.notify(project)
        }
    }

    private suspend fun searchText(context: ParadoxLocalisationManipulationContext, project: Project, selectedLocale: CwtLocaleConfig) {
        ParadoxLocalisationManipulationService.searchTextFromLocale(context, project, selectedLocale)
    }

    private suspend fun replaceText(context: ParadoxLocalisationManipulationContext, project: Project) {
        val commandName = ChronicleBundle.message("manipulation.localisation.command.ai.translate.replace")
        ParadoxLocalisationManipulationService.replaceText(context, project, commandName)
    }

    private fun createNotification(
        selectedLocale: CwtLocaleConfig,
        processed: Int,
        error: Throwable?,
        withWarnings: Boolean,
        runtime: ResolvedLocalisationAiRuntime?,
    ): Notification {
        if (error == null) {
            if (!withWarnings) {
                val content = ChronicleAiBundle.message("action.replaceLocalisationWithTranslationFromLocale.notification", selectedLocale.text, Messages.success(processed))
                return ChronicleNotificationGroups.manipulation().createNotification(content, NotificationType.INFORMATION)
            }
            val content = ChronicleAiBundle.message("action.replaceLocalisationWithTranslationFromLocale.notification", selectedLocale.text, Messages.partialSuccess(processed))
            return ChronicleNotificationGroups.manipulation().createNotification(content, NotificationType.WARNING)
        }

        val errorMessage = LocalisationAiUiSupport.getSanitizedErrorMessage(error, runtime)
        thisLogger().warn(errorMessage ?: error.message, error)
        val errorDetails = errorMessage?.let { ChronicleBundle.message("manipulation.localisation.error", it) }.orEmpty()
        val status = if (processed == 0) Messages.failed(processed) else Messages.partialSuccess(processed)
        val content = ChronicleAiBundle.message("action.replaceLocalisationWithTranslationFromLocale.notification", selectedLocale.text, status) + errorDetails
        return ChronicleNotificationGroups.manipulation().createNotification(content, NotificationType.WARNING)
    }
}
