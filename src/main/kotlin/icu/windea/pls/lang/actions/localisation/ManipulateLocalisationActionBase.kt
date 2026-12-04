package icu.windea.pls.lang.actions.localisation

import com.intellij.notification.Notification
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.application.readAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.MessageDialogBuilder
import com.intellij.openapi.ui.popup.JBPopup
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.openapi.util.NlsContexts.ProgressTitle
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.isFile
import com.intellij.platform.ide.progress.withBackgroundProgress
import com.intellij.platform.util.coroutines.forEachConcurrent
import com.intellij.platform.util.progress.RawProgressReporter
import com.intellij.platform.util.progress.reportRawProgress
import com.intellij.psi.PsiFile
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.core.collections.synced
import icu.windea.pls.core.editor
import icu.windea.pls.core.sequences.WalkingSequence
import icu.windea.pls.core.toPsiFile
import icu.windea.pls.core.vfs.VirtualFileService
import icu.windea.pls.lang.fileInfo
import icu.windea.pls.lang.manipulation.ParadoxLocalisationFileManipulationService
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationService
import icu.windea.pls.lang.ui.ParadoxLocaleListPopup
import icu.windea.pls.lang.util.ParadoxLocaleManager
import icu.windea.pls.localisation.ParadoxLocalisationFileType
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * 用于处理本地化的一类动作。
 *
 * - 应当支持在多个级别批量处理。
 * - 应当在开始处理之前弹出对话框，以确认是否真的要处理。
 */
abstract class ManipulateLocalisationActionBase<C> : AnAction() {
    override fun getActionUpdateThread() = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        e.presentation.isEnabledAndVisible = false
        val project = e.project
        if (project == null) return
        if (!isAvailable(e, project)) return
        val files = findFiles(e, project)
        val hasFiles = files.any()
        e.presentation.isVisible = hasFiles
        if (!hasFiles) return
        val allElements = files.flatMap { findElements(e, it) }
        val hasElements = allElements.any()
        e.presentation.isEnabled = hasElements
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val files = findFiles(e, project).toList()
        if (!beforeInvokeAll(e, project, files)) return
        doInvokeAll(e, project, files)
    }

    protected open fun isAvailable(e: AnActionEvent, project: Project): Boolean {
        return true
    }

    protected open fun isValidFile(file: VirtualFile): Boolean {
        if (!file.isFile) return false
        if (file.fileType !== ParadoxLocalisationFileType) return false
        if (file.fileInfo == null) return false
        if (VirtualFileService.isLightFile(file)) return false
        return true
    }

    protected open fun findFiles(e: AnActionEvent, project: Project): Sequence<PsiFile> {
        return VirtualFileService.findFiles(e, deep = true).filter { isValidFile(it) }.mapNotNull { it.toPsiFile(project) }
    }

    protected open fun findElements(e: AnActionEvent, psiFile: PsiFile): WalkingSequence<ParadoxLocalisationProperty> {
        val editor = e.editor
        if (editor != null) return ParadoxLocalisationFileManipulationService.selectedLocalisations(editor, psiFile)
        return ParadoxLocalisationFileManipulationService.localisations(psiFile)
    }

    protected open fun beforeInvokeAll(e: AnActionEvent, project: Project, files: List<PsiFile>): Boolean {
        // 弹出对话框，以确认是否真的要处理本地化
        val actionName = e.presentation.text
        val toProcess = files.size
        val title = ChronicleBundle.message("manipulation.confirm.title")
        val message = ChronicleBundle.message("manipulation.confirm.message", actionName, toProcess)
        return MessageDialogBuilder.okCancel(title, message).ask(project)
    }

    protected abstract fun doInvokeAll(e: AnActionEvent, project: Project, files: List<PsiFile>)

    protected fun doHandleAllAsync(e: AnActionEvent, project: Project, context: C) {
        val coroutineScope = ChronicleFacade.getCoroutineScope(project)
        coroutineScope.launch {
            doHandleAll(e, project, context)
        }
    }

    protected abstract suspend fun doHandleAll(e: AnActionEvent, project: Project, context: C)

    protected class FileProgressHandle(
        private val rawReporter: RawProgressReporter,
        private val stepText: String,
        private val fileName: String,
        private val totalFiles: Int,
        private val entryTotal: Int,
    ) {
        private val entryProcessedRef = AtomicInteger()

        fun reportStart(firstKey: String) {
            if (totalFiles == 1) {
                rawReporter.details(ParadoxLocalisationManipulationService.formatEntryProgressDetails(fileName, firstKey, 0, entryTotal))
            }
        }

        fun reportStage(stageText: String) {
            rawReporter.text(ParadoxLocalisationManipulationService.formatProgressText(stageText, stepText))
        }

        fun reportEntryProcessed(key: String) {
            if (totalFiles == 1) {
                val entryProcessed = entryProcessedRef.incrementAndGet()
                rawReporter.details(ParadoxLocalisationManipulationService.formatEntryProgressDetails(fileName, key, entryProcessed, entryTotal))
                if (entryTotal > 0) rawReporter.fraction(entryProcessed / entryTotal.toDouble())
            }
        }
    }

    @Suppress("UnstableApiUsage")
    protected suspend fun runBatchWithProgress(
        e: AnActionEvent,
        project: Project,
        files: List<PsiFile>,
        progressTitle: @ProgressTitle String,
        stepText: String,
        prepare: suspend (errorRef: AtomicReference<Throwable>) -> Boolean = { true },
        block: suspend (
            file: PsiFile,
            contexts: List<ParadoxLocalisationManipulationContext>,
            progress: FileProgressHandle,
            errorRef: AtomicReference<Throwable>,
        ) -> Unit,
        onFinished: (
            processedFiles: Int,
            error: Throwable?,
            allContexts: List<ParadoxLocalisationManipulationContext>,
        ) -> Notification,
    ) {
        withBackgroundProgress(project, progressTitle) {
            val allContexts = mutableListOf<ParadoxLocalisationManipulationContext>().synced()
            val total = files.size
            val startedRef = AtomicInteger()
            val processedRef = AtomicInteger()
            val errorRef = AtomicReference<Throwable>()

            if (prepare(errorRef)) {
                reportRawProgress { rawReporter ->
                    rawReporter.text(stepText)
                    rawReporter.fraction(0.0)

                    files.forEachConcurrent { file ->
                        val started = startedRef.incrementAndGet()
                        rawReporter.details(ParadoxLocalisationManipulationService.formatProgressDetails(file.name, started, total))

                        val elements = findElements(e, file)
                        val contexts = readAction { elements.map { ParadoxLocalisationManipulationContext.create(it) }.toList() }
                        val contextsToHandle = contexts.filter { it.needProcess }
                        allContexts.addAll(contextsToHandle)

                        val handle = FileProgressHandle(
                            rawReporter = rawReporter,
                            stepText = stepText,
                            fileName = file.name,
                            totalFiles = total,
                            entryTotal = contextsToHandle.size,
                        )
                        if (contextsToHandle.isNotEmpty()) {
                            handle.reportStart(contextsToHandle.first().key)
                            block(file, contextsToHandle, handle, errorRef)
                        }

                        val processed = processedRef.incrementAndGet()
                        rawReporter.details(ParadoxLocalisationManipulationService.formatProgressDetails(file.name, processed, total))
                        if (total > 0) rawReporter.fraction(processed / total.toDouble())
                    }
                }
            }

            onFinished(processedRef.get(), errorRef.get(), allContexts).notify(project)
        }
    }

    abstract class Default : ManipulateLocalisationActionBase<Default.Context>() {
        final override fun doInvokeAll(e: AnActionEvent, project: Project, files: List<PsiFile>) {
            doHandleAllAsync(e, project, Context(files))
        }

        data class Context(
            val files: List<PsiFile>
        )
    }

    abstract class WithLocalePopup : ManipulateLocalisationActionBase<WithLocalePopup.Context>() {
        protected open fun createLocalePopup(e: AnActionEvent, project: Project): ParadoxLocaleListPopup {
            val configGroup = ChronicleFacade.getConfigGroup(e)
            val supportedLocales = ParadoxLocaleManager.getSupportedLocales(configGroup)
            return ParadoxLocaleListPopup(supportedLocales)
        }

        final override fun doInvokeAll(e: AnActionEvent, project: Project, files: List<PsiFile>) {
            val localePopup = createLocalePopup(e, project)
            localePopup.onSelected { selectedValue -> doHandleAllAsync(e, project, Context(files, selectedValue)) }
            JBPopupFactory.getInstance().createListPopup(localePopup).showInBestPositionFor(e.dataContext)
        }

        data class Context(
            val files: List<PsiFile>,
            val selectedLocale: CwtLocaleConfig
        )
    }

    abstract class WithPopup<T> : ManipulateLocalisationActionBase<WithPopup.Context<T>>() {
        protected abstract fun createPopup(e: AnActionEvent, project: Project, callback: (T) -> Unit): JBPopup?

        final override fun doInvokeAll(e: AnActionEvent, project: Project, files: List<PsiFile>) {
            val popup = createPopup(e, project) {
                doHandleAllAsync(e, project, Context(files, it))
            }
            if (popup != null) {
                popup.showInBestPositionFor(e.dataContext)
            } else {
                doHandleAllAsync(e, project, Context(files, null))
            }
        }

        data class Context<T>(
            val files: List<PsiFile>,
            val data: T?
        )
    }

    abstract class WithLocalePopupAndPopup<T> : ManipulateLocalisationActionBase<WithLocalePopupAndPopup.Context<T>>() {
        protected open fun createLocalePopup(e: AnActionEvent, project: Project): ParadoxLocaleListPopup {
            val configGroup = ChronicleFacade.getConfigGroup(e)
            val supportedLocales = ParadoxLocaleManager.getSupportedLocales(configGroup)
            return ParadoxLocaleListPopup(supportedLocales)
        }

        protected abstract fun createPopup(e: AnActionEvent, project: Project, callback: (T) -> Unit): JBPopup?

        final override fun doInvokeAll(e: AnActionEvent, project: Project, files: List<PsiFile>) {
            val localePopup = createLocalePopup(e, project)
            localePopup.onSelected { selectedValue ->
                val popup = createPopup(e, project) {
                    doHandleAllAsync(e, project, Context(files, selectedValue, it))
                }
                if (popup != null) {
                    popup.showInBestPositionFor(e.dataContext)
                } else {
                    doHandleAllAsync(e, project, Context(files, selectedValue, null))
                }
            }
            JBPopupFactory.getInstance().createListPopup(localePopup).showInBestPositionFor(e.dataContext)
        }

        data class Context<T>(
            val files: List<PsiFile>,
            val selectedLocale: CwtLocaleConfig,
            val data: T?
        )
    }

    object Messages {
        fun success(processed: Int) = ChronicleBundle.message("action.manipulateLocalisation.status.0", processed)
        fun failed(processed: Int) = ChronicleBundle.message("action.manipulateLocalisation.status.1", processed)
        fun partialSuccess(processed: Int) = ChronicleBundle.message("action.manipulateLocalisation.status.2", processed)
    }
}
