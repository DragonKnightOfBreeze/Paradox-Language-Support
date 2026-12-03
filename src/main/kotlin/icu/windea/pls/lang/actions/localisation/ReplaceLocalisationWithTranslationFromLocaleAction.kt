package icu.windea.pls.lang.actions.localisation

import com.intellij.notification.Notification
import com.intellij.notification.NotificationType
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.application.readAction
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.project.Project
import com.intellij.platform.ide.progress.withBackgroundProgress
import com.intellij.platform.util.coroutines.forEachConcurrent
import com.intellij.platform.util.progress.reportRawProgress
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.base.notification.ChronicleNotificationGroups
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.core.collections.synced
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
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

class ReplaceLocalisationWithTranslationFromLocaleAction : ManipulateLocalisationActionBase.WithLocalePopup() {
    override fun isAvailable(e: AnActionEvent, project: Project): Boolean {
        return super.isAvailable(e, project) && TranslationToolService.getInstance().findTool() != null
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Suppress("UnstableApiUsage")
    override suspend fun doHandleAll(e: AnActionEvent, project: Project, context: Context) {
        // 进度条 - 显示的进度文本不会变化，按已处理的文件来显示当前进度
        // 并发性 - 文件级别+本地化级别

        val (files, selectedLocale) = context
        withBackgroundProgress(project, ChronicleBundle.message("action.replaceLocalisationWithTranslationFromLocale.progress.title", selectedLocale.text)) action@{
            val allContexts = mutableListOf<ParadoxLocalisationManipulationContext>().synced()
            val total = files.size
            val processedRef = AtomicInteger()
            val errorRef = AtomicReference<Throwable>()

            reportRawProgress { rawReporter ->
                val stepText = ChronicleBundle.message("manipulation.localisation.search.translate.replace.progress.filesStep", total)
                rawReporter.text(stepText)
                rawReporter.fraction(0.0)

                files.forEachConcurrent { file ->
                    val elements = findElements(e, file)
                    val contexts = readAction { elements.map { ParadoxLocalisationManipulationContext.create(it) }.toList() }
                    val contextsToHandle = contexts.filter { context -> context.needProcess }
                    allContexts.addAll(contextsToHandle)

                    runCatchingCancellable r@{
                        if (contextsToHandle.isEmpty()) return@r
                        contextsToHandle.asFlow().flatMapMerge { context ->
                            flow {
                                withErrorRef(errorRef) { handleText(context, project, selectedLocale) }.getOrThrow()
                                withErrorRef(errorRef) { replaceText(context, project) }.getOrNull()
                                emit(context)
                            }
                        }.collect()
                    }

                    val processed = processedRef.incrementAndGet()
                    rawReporter.details(file.name + " ($processed/$total)")
                    rawReporter.fraction(processed / total.toDouble())
                }
            }

            createNotification(selectedLocale, processedRef.get(), errorRef.get())
                .addAction(ParadoxLocalisationManipulationService.createRevertAction(allContexts))
                .addAction(ParadoxLocalisationManipulationService.createReapplyAction(allContexts))
                .notify(project)
        }
    }

    private suspend fun handleText(context: ParadoxLocalisationManipulationContext, project: Project, selectedLocale: CwtLocaleConfig) {
        ParadoxLocalisationManipulationService.searchTextFromLocale(context, project, selectedLocale)
        val locale = selectLocale(context.element) ?: return
        ParadoxLocalisationManipulationService.handleTextWithTranslation(context, selectedLocale, locale)
    }

    private suspend fun replaceText(context: ParadoxLocalisationManipulationContext, project: Project) {
        val commandName = ChronicleBundle.message("manipulation.localisation.command.ai.translate.replace")
        ParadoxLocalisationManipulationService.replaceText(context, project, commandName)
    }

    private fun createNotification(selectedLocale: CwtLocaleConfig, processed: Int, error: Throwable?): Notification {
        if (error == null) {
            val content = ChronicleBundle.message("action.replaceLocalisationWithTranslationFromLocale.notification", selectedLocale.text, Messages.success(processed))
            return ChronicleNotificationGroups.manipulation().createNotification(content, NotificationType.INFORMATION)
        }

        thisLogger().warn(error)
        val errorDetails = error.message?.let { ChronicleBundle.message("manipulation.localisation.error", it) }.orEmpty()
        val content = ChronicleBundle.message("action.replaceLocalisationWithTranslationFromLocale.notification", selectedLocale.text, Messages.failed(processed)) + errorDetails
        return ChronicleNotificationGroups.manipulation().createNotification(content, NotificationType.WARNING)
    }
}
