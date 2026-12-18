@file:Suppress("UnstableApiUsage")

package icu.windea.pls.lang.manipulation

import com.intellij.notification.Notification
import com.intellij.notification.NotificationType
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.application.readAction
import com.intellij.openapi.command.writeCommandAction
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.NlsContexts.*
import com.intellij.platform.ide.progress.withBackgroundProgress
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiRecursiveElementVisitor
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.base.notification.ChronicleNotificationGroups
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.core.annotations.Optimized
import icu.windea.pls.core.collections.forEachFast
import icu.windea.pls.core.isExactDigit
import icu.windea.pls.integrations.translation.TranslationToolService
import icu.windea.pls.lang.search.ParadoxLocalisationSearch
import icu.windea.pls.lang.search.util.contextSensitive
import icu.windea.pls.lang.search.util.locale
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.localisation.psi.ParadoxLocalisationText
import kotlinx.coroutines.launch

@Optimized
object ParadoxLocalisationManipulationService {
    /**
     * 是否需要处理 [element]。这意味着不需要时，操作通常无必要或无意义。
     */
    fun needProcess(element: ParadoxLocalisationProperty): Boolean {
        val pv = element.propertyValue ?: return false
        var r = false
        pv.acceptChildren(object : PsiRecursiveElementVisitor() {
            override fun visitElement(element: PsiElement) {
                if (element is ParadoxLocalisationText) return visitText(element)
                super.visitElement(element)
            }

            private fun visitText(element: ParadoxLocalisationText) {
                val s = element.text
                if (checkString(s)) {
                    r = true
                }
            }

            private fun checkString(s: String): Boolean {
                // 存在任意非空白、非数字的字符
                return s.any { !it.isWhitespace() || !it.isExactDigit() }
            }
        })
        return r
    }

    suspend fun searchTextFromLocale(context: ParadoxLocalisationManipulationContext, project: Project, locale: CwtLocaleConfig) {
        val newText = readAction {
            val type = context.element?.type ?: return@readAction null
            val selector = ParadoxLocalisationSearch.selector(project, context.element).contextSensitive().locale(locale)
            val e = ParadoxLocalisationSearch.search(context.key, selector, type).find()
            e?.value
        }
        if (newText == null) return
        context.newText = newText
    }

    suspend fun handleTextWithTranslation(context: ParadoxLocalisationManipulationContext, sourceLocale: CwtLocaleConfig, targetLocale: CwtLocaleConfig) {
        val newText = TranslationToolService.getInstance().translate(context.newText, sourceLocale, targetLocale)
        if (newText == null) return
        context.newText = newText
    }

    suspend fun replaceText(context: ParadoxLocalisationManipulationContext, project: Project, @Command commandName: String) {
        if (context.newText == context.text) return
        writeCommandAction(project, commandName) {
            // 注意这里 context.element 可能已经不合法
            context.element?.setValue(context.newText)
        }
    }

    fun joinText(contexts: List<ParadoxLocalisationManipulationContext>): String {
        return contexts.joinToString("\n") { context -> "${context.prefix}\"${context.newText}\"" }
    }

    /**
     * 格式化后台进度条主文本，可选前置总步骤前缀。
     */
    fun formatProgressText(stageText: String, prefix: String? = null): String {
        return if (prefix.isNullOrBlank()) stageText else "$prefix — $stageText"
    }

    /**
     * 格式化单层进度详情文本；当总数大于 1 时附加 `(index/total)`。
     */
    fun formatProgressDetails(name: String, index: Int, total: Int): String {
        return if (total > 1) "$name ($index/$total)" else name
    }

    /**
     * 格式化单文件模式下的条目进度详情文本；当条目总数大于 1 时附加 `(index/total)`。
     */
    fun formatEntryProgressDetails(fileName: String, key: String, index: Int, total: Int): String {
        return if (total > 1) "$fileName: $key ($index/$total)" else "$fileName: $key"
    }

    /**
     * 构建包含成功/部分成功/失败状态，以及可选回退/重新应用动作的本地化操纵通知。
     */
    fun createStatusNotification(
        error: Throwable?,
        withWarnings: Boolean = false,
        contextsToModify: List<ParadoxLocalisationManipulationContext> = emptyList(),
        errorMessageProvider: (Throwable) -> String? = { it.message },
        messageProvider: (isSuccess: Boolean, isPartial: Boolean) -> String,
    ): Notification {
        val notification = if (error == null) {
            val type = if (!withWarnings) NotificationType.INFORMATION else NotificationType.WARNING
            val content = messageProvider(!withWarnings, withWarnings)
            ChronicleNotificationGroups.manipulation().createNotification(content, type)
        } else {
            val errorMessage = errorMessageProvider(error)
            thisLogger().warn(errorMessage ?: error.message, error)
            val errorDetails = errorMessage?.let { ChronicleBundle.message("manipulation.localisation.error", it) }.orEmpty()
            val content = messageProvider(false, false) + errorDetails
            ChronicleNotificationGroups.manipulation().createNotification(content, NotificationType.WARNING)
        }
        if (contextsToModify.isNotEmpty()) {
            notification
                .addAction(createRevertAction(contextsToModify))
                .addAction(createReapplyAction(contextsToModify))
        }
        return notification
    }

    fun createRevertAction(contexts: List<ParadoxLocalisationManipulationContext>): AnAction {
        return object : AnAction(ChronicleBundle.message("manipulation.localisation.revert")) {
            override fun actionPerformed(e: AnActionEvent) {
                val project = e.project ?: return
                val coroutineScope = ChronicleFacade.getCoroutineScope(project)
                coroutineScope.launch {
                    withBackgroundProgress(project, ChronicleBundle.message("manipulation.localisation.revert.progress.title")) {
                        writeCommandAction(project, ChronicleBundle.message("manipulation.localisation.revert.command")) {
                            contexts.forEachFast f@{ context ->
                                if (context.text == context.newText) return@f
                                // 注意这里 context.element 可能已经不合法
                                context.element?.setValue(context.text)
                            }
                        }
                    }
                }
            }
        }
    }

    fun createReapplyAction(contexts: List<ParadoxLocalisationManipulationContext>): AnAction {
        return object : AnAction(ChronicleBundle.message("manipulation.localisation.reapply")) {
            override fun actionPerformed(e: AnActionEvent) {
                val project = e.project ?: return
                val coroutineScope = ChronicleFacade.getCoroutineScope(project)
                coroutineScope.launch {
                    withBackgroundProgress(project, ChronicleBundle.message("manipulation.localisation.reapply.progress.title")) {
                        writeCommandAction(project, ChronicleBundle.message("manipulation.localisation.reapply.command")) {
                            contexts.forEachFast f@{ context ->
                                if (context.text == context.newText) return@f
                                // 注意这里 context.element 可能已经不合法
                                context.element?.setValue(context.newText)
                            }
                        }
                    }
                }
            }
        }
    }
}
