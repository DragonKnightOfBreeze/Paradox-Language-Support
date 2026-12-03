package icu.windea.pls.ai.localisation.intentions

import com.intellij.openapi.application.readAction
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.popup.JBPopup
import com.intellij.platform.ide.progress.withBackgroundProgress
import com.intellij.platform.util.progress.reportRawProgress
import com.intellij.psi.PsiFile
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.ai.ChronicleAiBundle
import icu.windea.pls.ai.localisation.LocalisationAiManager
import icu.windea.pls.ai.localisation.LocalisationAiPopupResult
import icu.windea.pls.ai.localisation.LocalisationAiUiSupport
import icu.windea.pls.ai.localisation.prompts.LocalisationAiOperation
import icu.windea.pls.ai.settings.AiSettings
import icu.windea.pls.core.withErrorRef
import icu.windea.pls.lang.intentions.localisation.ManipulateLocalisationIntentionBase
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationService
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * 【AI】替换为润色后的本地化（光标位置对应的本地化，或者光标选取范围涉及到的所有本地化）。
 */
class AiReplaceLocalisationWithPolishingIntention : ManipulateLocalisationIntentionBase.WithPopup<LocalisationAiPopupResult>(), DumbAware {
    override fun getFamilyName() = ChronicleAiBundle.message("intention.replaceLocalisationWithPolishing")

    override fun isAvailable(project: Project, editor: Editor, file: PsiFile): Boolean {
        return super.isAvailable(project, editor, file) && AiSettings.getInstance().isLocalisationPolishingEnabled()
    }

    override fun createPopup(project: Project, editor: Editor, file: PsiFile, callback: (LocalisationAiPopupResult) -> Unit): JBPopup {
        return LocalisationAiUiSupport.createPopup(LocalisationAiOperation.POLISH, project, callback)
    }

    @Suppress("UnstableApiUsage")
    override suspend fun doHandle(project: Project, file: PsiFile, context: Context<LocalisationAiPopupResult>) {
        val (elements, data) = context
        withBackgroundProgress(project, ChronicleAiBundle.message("intention.replaceLocalisationWithPolishing.progress.title")) action@{
            val contexts = readAction { elements.map { ParadoxLocalisationManipulationContext.create(it) }.toList() }
            val contextsToHandle = contexts.filter { it.needProcess }
            val total = contextsToHandle.size
            val processedRef = AtomicInteger()
            val errorRef = AtomicReference<Throwable>()
            val warningsFlag = AtomicBoolean(false)
            val runtime = withErrorRef(errorRef) { LocalisationAiUiSupport.resolveRuntime(data) }.getOrNull()

            if (runtime != null && contextsToHandle.isNotEmpty()) {
                reportRawProgress { rawReporter ->
                    val stepText = ChronicleBundle.message("manipulation.localisation.polish.replace.progress.step")
                    rawReporter.text(stepText)
                    rawReporter.details(LocalisationAiUiSupport.formatProgressDetails(contextsToHandle.first().key, 0, total))
                    rawReporter.fraction(0.0)

                    val request = LocalisationAiUiSupport.buildRequest(
                        operation = LocalisationAiOperation.POLISH,
                        project = project,
                        file = file,
                        contexts = contextsToHandle,
                        runtime = runtime,
                    )
                    val summary = withErrorRef(errorRef) {
                        LocalisationAiManager.execute(
                            request = request,
                            onProgress = { progressEvent ->
                                rawReporter.text(LocalisationAiUiSupport.formatProgressText(progressEvent, stepText))
                            },
                        ) { locContext, result ->
                            withErrorRef(errorRef) { replaceText(locContext, project) }.getOrNull()
                            val processed = processedRef.incrementAndGet()
                            rawReporter.details(LocalisationAiUiSupport.formatProgressDetails(result.key, processed, total))
                            rawReporter.fraction(processed / total.toDouble())
                        }
                    }.getOrNull()
                    if (summary != null && summary.hasWarnings()) warningsFlag.set(true)
                }
            }

            val notification = LocalisationAiUiSupport.createOutcomeNotification(
                project = project,
                error = errorRef.get(),
                withWarnings = warningsFlag.get(),
                runtime = runtime,
            ) { isSuccess, isPartial ->
                val status = when {
                    isSuccess -> Messages.success()
                    isPartial -> Messages.partialSuccess()
                    else -> Messages.failed()
                }
                ChronicleAiBundle.message("intention.replaceLocalisationWithPolishing.notification", status)
            }
            if (contextsToHandle.isNotEmpty()) {
                notification
                    .addAction(ParadoxLocalisationManipulationService.createRevertAction(contextsToHandle))
                    .addAction(ParadoxLocalisationManipulationService.createReapplyAction(contextsToHandle))
            }
            notification.notify(project)
        }
    }

    private suspend fun replaceText(context: ParadoxLocalisationManipulationContext, project: Project) {
        val commandName = ChronicleBundle.message("manipulation.localisation.command.ai.polish.replace")
        ParadoxLocalisationManipulationService.replaceText(context, project, commandName)
    }
}
