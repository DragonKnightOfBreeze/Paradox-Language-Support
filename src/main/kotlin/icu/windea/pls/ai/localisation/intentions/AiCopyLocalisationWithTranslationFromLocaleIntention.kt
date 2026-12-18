package icu.windea.pls.ai.localisation.intentions

import com.intellij.openapi.application.readAction
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.popup.JBPopup
import com.intellij.platform.util.coroutines.forEachConcurrent
import com.intellij.psi.PsiFile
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
import icu.windea.pls.lang.intentions.localisation.ManipulateLocalisationIntentionBase
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationService
import icu.windea.pls.lang.selectLocale
import java.awt.datatransfer.StringSelection
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * 【AI】复制翻译后的来自指定语言环境的本地化（光标位置对应的本地化，或者光标选取范围涉及到的所有本地化）到剪贴板。
 *
 * 复制的文本格式为：`KEY:0 "TEXT"`
 */
class AiCopyLocalisationWithTranslationFromLocaleIntention : ManipulateLocalisationIntentionBase.WithLocalePopupAndPopup<LocalisationAiPopupResult>(), DumbAware {
    override fun getFamilyName() = ChronicleAiBundle.message("intention.copyLocalisationWithTranslationFromLocale")

    override fun isAvailable(project: Project, editor: Editor, file: PsiFile): Boolean {
        return super.isAvailable(project, editor, file) && AiSettingsService.getInstance().isLocalisationTranslationEnabled()
    }

    override fun createPopup(project: Project, editor: Editor, file: PsiFile, callback: (LocalisationAiPopupResult) -> Unit): JBPopup {
        return LocalisationAiUiSupport.createPopup(LocalisationAiOperation.TRANSLATE, project, callback)
    }

    override suspend fun doHandle(project: Project, file: PsiFile, context: Context<LocalisationAiPopupResult>) {
        val (elements, selectedLocale, data) = context
        val runtimeRef = AtomicReference<LocalisationAiResolvedRuntime>()
        val warningsFlag = AtomicBoolean(false)

        runEntriesWithProgress(
            project = project,
            elements = elements,
            progressTitle = ChronicleAiBundle.message("intention.copyLocalisationWithTranslationFromLocale.progress.title", selectedLocale.text),
            stepText = ChronicleBundle.message("manipulation.localisation.search.translate.progress.step"),
            prepare = { errorRef ->
                val resolved = withErrorRef(errorRef) { LocalisationAiUiSupport.resolveRuntime(data) }.getOrNull()
                runtimeRef.set(resolved)
                resolved != null
            },
            block = { _, contextsToHandle, progress, errorRef ->
                val runtime = runtimeRef.get() ?: return@runEntriesWithProgress
                @Suppress("UnstableApiUsage")
                contextsToHandle.forEachConcurrent { locContext ->
                    withErrorRef(errorRef) { searchText(locContext, project, selectedLocale) }.getOrNull()
                }
                val targetLocale = readAction { selectLocale(file) } ?: return@runEntriesWithProgress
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
                    ) { _, result ->
                        progress.reportEntryProcessed(result.key)
                    }
                }.getOrNull()
                if (summary != null && summary.hasWarnings()) warningsFlag.set(true)
            },
            onFinished = { contexts, _, error ->
                if (error == null) {
                    val textToCopy = ParadoxLocalisationManipulationService.joinText(contexts)
                    CopyPasteManager.getInstance().setContents(StringSelection(textToCopy))
                }
                LocalisationAiUiSupport.createOutcomeNotification(
                    project = project,
                    error = error,
                    withWarnings = warningsFlag.get(),
                    runtime = runtimeRef.get(),
                ) { isSuccess, isPartial ->
                    val status = when {
                        isSuccess -> LocalisationAiUiSupport.Messages.intentionSuccess()
                        isPartial -> LocalisationAiUiSupport.Messages.intentionPartialSuccess()
                        else -> LocalisationAiUiSupport.Messages.intentionFailed()
                    }
                    ChronicleAiBundle.message("intention.copyLocalisationWithTranslationFromLocale.notification", selectedLocale.text, status)
                }
            },
        )
    }

    private suspend fun searchText(context: ParadoxLocalisationManipulationContext, project: Project, selectedLocale: CwtLocaleConfig) {
        ParadoxLocalisationManipulationService.searchTextFromLocale(context, project, selectedLocale)
    }
}
