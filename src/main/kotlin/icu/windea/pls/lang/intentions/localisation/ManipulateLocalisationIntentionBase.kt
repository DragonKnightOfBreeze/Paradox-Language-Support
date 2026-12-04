package icu.windea.pls.lang.intentions.localisation

import com.intellij.codeInsight.intention.IntentionAction
import com.intellij.codeInsight.intention.preview.IntentionPreviewInfo
import com.intellij.notification.Notification
import com.intellij.openapi.application.readAction
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.popup.JBPopup
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.openapi.util.NlsContexts.ProgressTitle
import com.intellij.platform.ide.progress.withBackgroundProgress
import com.intellij.platform.util.progress.RawProgressReporter
import com.intellij.platform.util.progress.reportRawProgress
import com.intellij.psi.PsiFile
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.core.sequences.WalkingSequence
import icu.windea.pls.lang.intentions.ChronicleIntentionBundle
import icu.windea.pls.lang.manipulation.ParadoxLocalisationFileManipulationService
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationService
import icu.windea.pls.lang.selectGameType
import icu.windea.pls.lang.ui.ParadoxLocaleListPopup
import icu.windea.pls.lang.util.ParadoxLocaleManager
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.localisation.psi.ParadoxLocalisationLocale
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * 用于处理本地化的一类意图。
 *
 * 光标处于以下位置时，此类意图可用：
 * - 光标在语言环境 PSI（[ParadoxLocalisationLocale]）中：此时处理此语言环境下的所有本地化。
 * - 光标选择范围涉及到本地化属性 PSI（[ParadoxLocalisationProperty]）：此时处理涉及到的所有本地化。
 */
abstract class ManipulateLocalisationIntentionBase<C> : IntentionAction {
    override fun getText() = familyName

    override fun isAvailable(project: Project, editor: Editor, file: PsiFile): Boolean {
        if (file !is ParadoxLocalisationFile) return false
        val elements = findElements(editor, file)
        return elements.any()
    }

    override fun invoke(project: Project, editor: Editor, file: PsiFile) {
        if (file !is ParadoxLocalisationFile) return
        val elements = findElements(editor, file)
        if (elements.none()) return
        doInvoke(project, editor, file, elements)
    }

    // 默认不显示预览，因为可能涉及异步调用
    override fun generatePreview(project: Project, editor: Editor, file: PsiFile) = IntentionPreviewInfo.EMPTY

    override fun startInWriteAction() = false

    protected open fun findElements(editor: Editor, file: ParadoxLocalisationFile): WalkingSequence<ParadoxLocalisationProperty> {
        return ParadoxLocalisationFileManipulationService.selectedLocalisations(editor, file)
    }

    protected abstract fun doInvoke(project: Project, editor: Editor, file: PsiFile, elements: WalkingSequence<ParadoxLocalisationProperty>)

    protected fun doHandleAsync(project: Project, file: PsiFile, context: C) {
        val coroutineScope = ChronicleFacade.getCoroutineScope(project)
        coroutineScope.launch {
            doHandle(project, file, context)
        }
    }

    protected abstract suspend fun doHandle(project: Project, file: PsiFile, context: C)

    protected class EntryProgressHandle(
        private val rawReporter: RawProgressReporter,
        private val stepText: String,
        private val totalEntries: Int,
    ) {
        private val processedRef = AtomicInteger()

        fun reportStage(stageText: String) {
            rawReporter.text(ParadoxLocalisationManipulationService.formatProgressText(stageText, stepText))
        }

        fun reportEntryProcessed(key: String) {
            val processed = processedRef.incrementAndGet()
            rawReporter.details(ParadoxLocalisationManipulationService.formatProgressDetails(key, processed, totalEntries))
            if (totalEntries > 0) rawReporter.fraction(processed / totalEntries.toDouble())
        }
    }

    @Suppress("UnstableApiUsage")
    protected suspend fun runEntriesWithProgress(
        project: Project,
        elements: WalkingSequence<ParadoxLocalisationProperty>,
        progressTitle: @ProgressTitle String,
        stepText: String,
        prepare: suspend (errorRef: AtomicReference<Throwable>) -> Boolean = { true },
        block: suspend (
            contexts: List<ParadoxLocalisationManipulationContext>,
            contextsToHandle: List<ParadoxLocalisationManipulationContext>,
            progress: EntryProgressHandle,
            errorRef: AtomicReference<Throwable>,
        ) -> Unit,
        onFinished: (
            contexts: List<ParadoxLocalisationManipulationContext>,
            contextsToHandle: List<ParadoxLocalisationManipulationContext>,
            error: Throwable?,
        ) -> Notification,
    ) {
        withBackgroundProgress(project, progressTitle) {
            val contexts = readAction { elements.map { ParadoxLocalisationManipulationContext.create(it) }.toList() }
            val contextsToHandle = contexts.filter { it.needProcess }
            val errorRef = AtomicReference<Throwable>()

            if (prepare(errorRef) && contextsToHandle.isNotEmpty()) {
                reportRawProgress { rawReporter ->
                    val total = contextsToHandle.size
                    rawReporter.text(stepText)
                    rawReporter.details(ParadoxLocalisationManipulationService.formatProgressDetails(contextsToHandle.first().key, 0, total))
                    rawReporter.fraction(0.0)

                    val handle = EntryProgressHandle(rawReporter, stepText, total)
                    block(contexts, contextsToHandle, handle, errorRef)
                }
            }

            onFinished(contexts, contextsToHandle, errorRef.get()).notify(project)
        }
    }

    abstract class Default : ManipulateLocalisationIntentionBase<Default.Context>() {
        final override fun doInvoke(project: Project, editor: Editor, file: PsiFile, elements: WalkingSequence<ParadoxLocalisationProperty>) {
            doHandleAsync(project, file, Context(elements))
        }

        data class Context(
            val elements: WalkingSequence<ParadoxLocalisationProperty>
        )
    }

    abstract class WithLocalePopup : ManipulateLocalisationIntentionBase<WithLocalePopup.Context>() {
        protected open fun createLocalePopup(project: Project, editor: Editor, file: PsiFile): ParadoxLocaleListPopup {
            val configGroup = ChronicleFacade.getConfigGroup(project, selectGameType(file))
            val supportedLocales = ParadoxLocaleManager.getSupportedLocales(configGroup)
            return ParadoxLocaleListPopup(supportedLocales)
        }

        final override fun doInvoke(project: Project, editor: Editor, file: PsiFile, elements: WalkingSequence<ParadoxLocalisationProperty>) {
            val localePopup = createLocalePopup(project, editor, file)
            localePopup.onSelected { selectedValue -> doHandleAsync(project, file, Context(elements, selectedValue)) }
            JBPopupFactory.getInstance().createListPopup(localePopup).showInBestPositionFor(editor)
        }

        data class Context(
            val elements: WalkingSequence<ParadoxLocalisationProperty>,
            val selectedLocale: CwtLocaleConfig
        )
    }

    abstract class WithPopup<T> : ManipulateLocalisationIntentionBase<WithPopup.Context<T>>() {
        protected abstract fun createPopup(project: Project, editor: Editor, file: PsiFile, callback: (T) -> Unit): JBPopup?

        final override fun doInvoke(project: Project, editor: Editor, file: PsiFile, elements: WalkingSequence<ParadoxLocalisationProperty>) {
            val popup = createPopup(project, editor, file) {
                doHandleAsync(project, file, Context(elements, it))
            }
            if (popup != null) {
                popup.showInBestPositionFor(editor)
            } else {
                doHandleAsync(project, file, Context(elements, null))
            }
        }

        data class Context<T>(
            val elements: WalkingSequence<ParadoxLocalisationProperty>,
            val data: T?
        )
    }

    abstract class WithLocalePopupAndPopup<T> : ManipulateLocalisationIntentionBase<WithLocalePopupAndPopup.Context<T>>() {
        protected open fun createLocalePopup(project: Project, editor: Editor, file: PsiFile): ParadoxLocaleListPopup {
            val configGroup = ChronicleFacade.getConfigGroup(project, selectGameType(file))
            val supportedLocales = ParadoxLocaleManager.getSupportedLocales(configGroup)
            return ParadoxLocaleListPopup(supportedLocales)
        }

        protected abstract fun createPopup(project: Project, editor: Editor, file: PsiFile, callback: (T) -> Unit): JBPopup?

        final override fun doInvoke(project: Project, editor: Editor, file: PsiFile, elements: WalkingSequence<ParadoxLocalisationProperty>) {
            val localePopup = createLocalePopup(project, editor, file)
            localePopup.onSelected { selectedValue ->
                val popup = createPopup(project, editor, file) {
                    doHandleAsync(project, file, Context(elements, selectedValue, it))
                }
                if (popup != null) {
                    popup.showInBestPositionFor(editor)
                } else {
                    doHandleAsync(project, file, Context(elements, selectedValue, null))
                }
            }
            JBPopupFactory.getInstance().createListPopup(localePopup).showInBestPositionFor(editor)
        }

        data class Context<T>(
            val elements: WalkingSequence<ParadoxLocalisationProperty>,
            val selectedLocale: CwtLocaleConfig,
            val data: T?
        )
    }

    object Messages {
        fun success() = ChronicleIntentionBundle.message("intention.manipulateLocalisation.status.0")
        fun failed() = ChronicleIntentionBundle.message("intention.manipulateLocalisation.status.1")
        fun partialSuccess() = ChronicleIntentionBundle.message("intention.manipulateLocalisation.status.2")
    }
}
