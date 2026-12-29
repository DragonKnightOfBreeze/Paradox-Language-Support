package icu.windea.pls.lang.codeInsight.hints

import com.intellij.codeInsight.hints.FactoryInlayHintsCollector
import com.intellij.codeInsight.hints.InlayHintsCollector
import com.intellij.codeInsight.hints.InlayHintsProvider
import com.intellij.codeInsight.hints.InlayHintsSink
import com.intellij.lang.Language
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.project.IndexNotReadyException
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import icu.windea.pls.core.checkCancellation
import icu.windea.pls.ep.codeInsight.hints.ParadoxHintTextProvider
import icu.windea.pls.lang.ParadoxLanguage
import icu.windea.pls.lang.psi.ParadoxFile

/**
 * @see ParadoxHintTextProvider
 */
@Suppress("UnstableApiUsage")
abstract class ParadoxHintsProvider : InlayHintsProvider<ParadoxHintsSettings> {
    private val logger = thisLogger()

    open val showScopeContextInfo: Boolean get() = false
    open val renderIcon: Boolean get() = false
    open val renderLocalisation: Boolean get() = false

    override val previewText: String? get() = null

    override fun createSettings() = ParadoxHintsSettings()

    override fun createConfigurable(settings: ParadoxHintsSettings) = ParadoxHintsSettingsConfigurable(this, settings)

    override fun isLanguageSupported(language: Language) = language is ParadoxLanguage

    override fun preparePreview(editor: Editor, file: PsiFile, settings: ParadoxHintsSettings) {
        if (file !is ParadoxFile) return
        ParadoxHintsService.markPreview(file)
    }

    override fun getCollectorFor(file: PsiFile, editor: Editor, settings: ParadoxHintsSettings, sink: InlayHintsSink): InlayHintsCollector? {
        val project = editor.project ?: file.project
        if (project.isDefault || file !is ParadoxFile) return null
        val isPreview = ParadoxHintsService.isPreview(file)
        if (!isPreview && !isAvailable(file, editor)) return null

        return object : FactoryInlayHintsCollector(editor) {
            private val context = ParadoxHintsContext(file, editor, settings, sink, factory)

            override fun collect(element: PsiElement, editor: Editor, sink: InlayHintsSink): Boolean {
                // NOTE 这里需要尽可能返回 `true`，并不是注释所说的“返回 `false` 的话就不遍历子节点”
                ProgressManager.checkCanceled()
                try {
                    context(context) {
                        if (isPreview) {
                            collectForPreview(element, sink)
                        } else {
                            collectFromElement(element, sink)
                        }
                    }
                } catch (e: IndexNotReadyException) {
                    throw e
                } catch (e: Exception) {
                    checkCancellation(e)
                    logger.warn(e)
                }
                return true
            }
        }
    }

    open fun isAvailable(file: PsiFile, editor: Editor): Boolean = true

    context(context: ParadoxHintsContext)
    abstract fun collectFromElement(element: PsiElement, sink: InlayHintsSink)

    context(context: ParadoxHintsContext)
    open fun collectForPreview(element: PsiElement, sink: InlayHintsSink) {
    }
}
