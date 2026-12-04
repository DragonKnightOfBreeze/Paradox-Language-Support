package icu.windea.pls.lang.intentions.localisation

import com.intellij.openapi.ide.CopyPasteManager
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
import java.awt.datatransfer.StringSelection

/**
 * 复制来自特定语言环境的本地化（光标位置对应的本地化，或者光标选取范围涉及到的所有本地化）到剪贴板。
 *
 * 复制的文本格式为：`KEY:0 "TEXT"`
 */
class CopyLocalisationFromLocaleIntention : ManipulateLocalisationIntentionBase.WithLocalePopup() {
    override fun getFamilyName() = ChronicleIntentionBundle.message("intention.copyLocalisationFromLocale")

    override suspend fun doHandle(project: Project, file: PsiFile, context: Context) {
        val (elements, selectedLocale) = context
        runEntriesWithProgress(
            project = project,
            elements = elements,
            progressTitle = ChronicleIntentionBundle.message("intention.copyLocalisationFromLocale.progress.title", selectedLocale.text),
            stepText = ChronicleBundle.message("manipulation.localisation.search.progress.step"),
            block = { _, contextsToHandle, progress, errorRef ->
                runCatchingCancellable {
                    @Suppress("UnstableApiUsage")
                    contextsToHandle.forEachConcurrent { locContext ->
                        withErrorRef(errorRef) { handleText(locContext, project, selectedLocale) }.getOrThrow()
                        progress.reportEntryProcessed(locContext.key)
                    }
                }
            },
            onFinished = { contexts, _, error ->
                if (error == null) {
                    val textToCopy = ParadoxLocalisationManipulationService.joinText(contexts)
                    CopyPasteManager.getInstance().setContents(StringSelection(textToCopy))
                }
                ParadoxLocalisationManipulationService.createStatusNotification(error = error) { isSuccess, _ ->
                    val status = if (isSuccess) Messages.success() else Messages.failed()
                    ChronicleIntentionBundle.message("intention.copyLocalisationFromLocale.notification", selectedLocale.text, status)
                }
            },
        )
    }

    private suspend fun handleText(context: ParadoxLocalisationManipulationContext, project: Project, selectedLocale: CwtLocaleConfig) {
        ParadoxLocalisationManipulationService.searchTextFromLocale(context, project, selectedLocale)
    }
}
