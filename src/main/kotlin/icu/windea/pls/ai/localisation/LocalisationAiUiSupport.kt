package icu.windea.pls.ai.localisation

import com.intellij.ide.BrowserUtil
import com.intellij.notification.Notification
import com.intellij.notification.NotificationAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.popup.JBPopup
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.openapi.ui.popup.util.MinimizeButton
import com.intellij.psi.PsiFile
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.intellij.ui.dsl.builder.*
import com.intellij.ui.dsl.listCellRenderer.*
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.ai.ChronicleAiBundle
import icu.windea.pls.ai.localisation.model.LocalisationAiOptions
import icu.windea.pls.ai.localisation.model.LocalisationAiProgressEvent
import icu.windea.pls.ai.localisation.model.LocalisationAiProgressStage
import icu.windea.pls.ai.localisation.model.LocalisationAiRequest
import icu.windea.pls.ai.localisation.prompt.LocalisationAiOperation
import icu.windea.pls.ai.model.MissingAiConfigurationException
import icu.windea.pls.ai.provider.AiModelOptions
import icu.windea.pls.ai.provider.AiProviderOptions
import icu.windea.pls.ai.provider.AiProviderPreset
import icu.windea.pls.ai.provider.AiProviderRegistry
import icu.windea.pls.ai.settings.AiCredentialManager
import icu.windea.pls.ai.settings.AiModelSettings
import icu.windea.pls.ai.settings.AiProviderSettings
import icu.windea.pls.ai.settings.AiSettingsConfigurable
import icu.windea.pls.ai.settings.AiSettingsOperations
import icu.windea.pls.ai.settings.AiSettingsService
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.core.options.OptionsService
import icu.windea.pls.core.ui.smaller
import icu.windea.pls.core.ui.smallerFont
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationService
import java.awt.Dimension
import java.awt.event.ActionEvent
import java.awt.event.InputEvent
import java.awt.event.KeyEvent
import javax.swing.AbstractAction
import javax.swing.DefaultComboBoxModel
import javax.swing.JComponent
import javax.swing.KeyStroke

/**
 * 本地化 AI 快捷弹窗提交结果。
 */
data class LocalisationAiPopupResult(
    val extraInstructions: String = "",
    val providerId: String? = null,
    val modelId: String? = null,
)

/**
 * 已解析并脱敏的运行期调用上下文。
 */
data class LocalisationAiResolvedRuntime(
    val providerOptions: AiProviderOptions,
    val modelOptions: AiModelOptions,
    val aiOptions: LocalisationAiOptions,
    val extraInstructions: String?,
    val providerPreset: AiProviderPreset?,
    val resolvedApiKey: String?,
)

/**
 * 本地化 AI 动作与意向共享的弹窗、运行时配置解析与脱敏通知辅助工具。
 */
object LocalisationAiUiSupport {
    private const val popupMinWidth = 600
    private const val popupMinHeight = 300
    private const val popupTextAreaRows = 3
    private const val popupTextAreaColumns = 60

    /**
     * 创建支持多行附加说明输入与 `(Provider, Model)` 快捷切换的弹窗。
     */
    fun createPopup(operation: LocalisationAiOperation, project: Project, callback: (LocalisationAiPopupResult) -> Unit): JBPopup {
        val aiSettings = AiSettingsService.getInstance()
        val initialState = aiSettings.state
        val enabledProviders = initialState.providers.filter { it.enabled }

        val textArea = JBTextArea(popupTextAreaRows, popupTextAreaColumns).apply {
            lineWrap = true
            wrapStyleWord = true
        }

        val providerCombo = ComboBox<AiProviderSettings?>().apply {
            renderer = textListCellRenderer { provider ->
                provider?.let { "${it.name.ifBlank { it.id }} (${it.protocol.displayName})" }
                    ?: ChronicleAiBundle.message("settings.ai.general.noSelection")
            }
            val items: Array<AiProviderSettings?> = arrayOf<AiProviderSettings?>(null) + enabledProviders.toTypedArray()
            model = DefaultComboBoxModel(items)
            selectedItem = enabledProviders.firstOrNull { it.id == initialState.defaultProviderId }
        }

        val modelCombo = ComboBox<AiModelSettings?>().apply {
            renderer = textListCellRenderer { m ->
                m?.effectiveDisplayName() ?: ChronicleAiBundle.message("settings.ai.general.noSelection")
            }
        }

        fun refreshModelCombo(preferredModelId: String?) {
            val selectedProvider = providerCombo.selectedItem as? AiProviderSettings
            val enabledModels = selectedProvider?.models?.filter { it.enabled }.orEmpty()
            val items: Array<AiModelSettings?> = arrayOf<AiModelSettings?>(null) + enabledModels.toTypedArray()
            modelCombo.model = DefaultComboBoxModel(items)
            modelCombo.selectedItem = enabledModels.firstOrNull { it.id == preferredModelId }
                ?: enabledModels.firstOrNull()
        }

        refreshModelCombo(initialState.defaultModelId)

        providerCombo.addActionListener {
            val selectedProvider = providerCombo.selectedItem as? AiProviderSettings
            refreshModelCombo(selectedProvider?.models?.firstOrNull { it.enabled }?.id)
            val newProviderId = selectedProvider?.id
            val newModelId = (modelCombo.selectedItem as? AiModelSettings)?.id
            aiSettings.updateDefaultSelection(providerId = newProviderId, modelId = newModelId)
        }
        modelCombo.addActionListener {
            val newModelId = (modelCombo.selectedItem as? AiModelSettings)?.id
            aiSettings.updateDefaultSelection(modelId = newModelId)
        }

        lateinit var popup: JBPopup
        val submitAction = {
            val selectedProvider = providerCombo.selectedItem as? AiProviderSettings
            val selectedModel = modelCombo.selectedItem as? AiModelSettings
            callback(
                LocalisationAiPopupResult(
                    extraInstructions = textArea.text.trim(),
                    providerId = selectedProvider?.id,
                    modelId = selectedModel?.id,
                ),
            )
        }

        val submitKeyAction = object : AbstractAction() {
            override fun actionPerformed(e: ActionEvent) {
                popup.closeOk(null)
            }
        }
        textArea.getInputMap(JComponent.WHEN_FOCUSED).apply {
            put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.CTRL_DOWN_MASK), "submitPopup")
            put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.META_DOWN_MASK), "submitPopup")
        }
        textArea.actionMap.put("submitPopup", submitKeyAction)

        val panel = panel {
            row {
                cell(JBScrollPane(textArea)).align(Align.FILL).focused().smaller()
            }.resizableRow()
            row {
                comment(ChronicleAiBundle.message("localisation.popup.comment")).align(AlignX.LEFT).smaller()
                button(ChronicleAiBundle.message("localisation.popup.button.submit")) {
                    popup.closeOk(null)
                }.align(AlignX.RIGHT).smaller()
            }
            separator()
            row {
                text(ChronicleAiBundle.message("localisation.popup.tip")).align(AlignX.LEFT).smaller().smallerFont()
            }
            row {
                label(ChronicleAiBundle.message("popup.provider")).widthGroup("options").smaller()
                cell(providerCombo).smaller()
            }
            row {
                label(ChronicleAiBundle.message("popup.model")).widthGroup("options").smaller()
                cell(modelCombo).smaller()
            }
        }

        val popupTitle = getPopupTitle(operation)
        popup = JBPopupFactory.getInstance()
            .createComponentPopupBuilder(panel, textArea)
            .setTitle(popupTitle)
            .setProject(project)
            .setResizable(true)
            .setMovable(true)
            .setRequestFocus(true)
            .setCancelOnClickOutside(false)
            .setCancelOnWindowDeactivation(false)
            .setCancelButton(MinimizeButton(ChronicleBundle.message("tooltip.hide")))
            .setMinSize(Dimension(popupMinWidth, popupMinHeight))
            .setDimensionServiceKey(project, "PLS_LOCALISATION_AI_MANIPULATION_POPUP", false)
            .setOkHandler(submitAction)
            .createPopup()
        return popup
    }

    private fun getPopupTitle(operation: LocalisationAiOperation): String {
        return when (operation) {
            LocalisationAiOperation.TRANSLATE -> ChronicleAiBundle.message("localisation.popup.title.translate")
            LocalisationAiOperation.POLISH -> ChronicleAiBundle.message("localisation.popup.title.polish")
        }
    }

    /**
     * 基于当前 [AiSettingsService] 与弹窗选择解析运行期参数，按需异步读取 `PasswordSafe` 凭据。
     */
    suspend fun resolveRuntime(popupResult: LocalisationAiPopupResult?): LocalisationAiResolvedRuntime {
        val state = AiSettingsService.getInstance().state
        val selection = state.resolveSelection(
            providerId = popupResult?.providerId ?: state.defaultProviderId,
            modelId = popupResult?.modelId ?: state.defaultModelId,
        )
        if (selection == null) {
            val fallbackPreset = (popupResult?.providerId ?: state.defaultProviderId)
                ?.let { pid -> state.providers.firstOrNull { it.id == pid }?.findPreset() }
            throw MissingAiConfigurationException(
                message = ChronicleAiBundle.message("manipulation.localisation.error.missingSelection"),
                providerPreset = fallbackPreset,
            )
        }
        val (provider, model) = selection
        val preset = provider.findPreset()
        val apiKey = AiCredentialManager.resolveEffectiveApiKey(provider)
        val requiresApiKey = preset?.requiresApiKey ?: AiProviderRegistry.get(provider.protocol).requiresApiKeyByDefault
        if (requiresApiKey && apiKey.isNullOrBlank()) {
            throw MissingAiConfigurationException(
                message = "API key is missing for provider '${provider.name.ifBlank { provider.id }}'",
                providerPreset = preset,
            )
        }

        val mergedExtra = mergeExtraInstructions(state.features.extraInstructions, popupResult?.extraInstructions)
        return LocalisationAiResolvedRuntime(
            providerOptions = provider.toOptions(apiKey, state.behavior),
            modelOptions = model.toOptions(),
            aiOptions = state.toLocalisationAiOptions(),
            extraInstructions = mergedExtra,
            providerPreset = preset,
            resolvedApiKey = apiKey,
        )
    }

    /**
     * 构建 [LocalisationAiRequest] 供 [LocalisationAiManager] 执行。
     */
    fun buildRequest(
        operation: LocalisationAiOperation,
        project: Project,
        file: PsiFile,
        contexts: List<ParadoxLocalisationManipulationContext>,
        runtime: LocalisationAiResolvedRuntime,
        targetLocale: CwtLocaleConfig? = null,
    ): LocalisationAiRequest {
        return LocalisationAiRequest(
            operation = operation,
            project = project,
            file = file,
            contexts = contexts,
            providerOptions = runtime.providerOptions,
            modelOptions = runtime.modelOptions,
            presetId = runtime.providerPreset?.id,
            targetLocale = targetLocale,
            extraInstructions = runtime.extraInstructions,
            aiOptions = runtime.aiOptions,
        )
    }

    /**
     * 构建包含成功/部分成功/失败状态、脱敏错误信息及快捷动作的统一通知。
     */
    fun createOutcomeNotification(
        project: Project,
        error: Throwable?,
        withWarnings: Boolean,
        runtime: LocalisationAiResolvedRuntime?,
        contextsToModify: List<ParadoxLocalisationManipulationContext> = emptyList(),
        messageProvider: (isSuccess: Boolean, isPartial: Boolean) -> String,
    ): Notification {
        val notification = ParadoxLocalisationManipulationService.createStatusNotification(
            error = error,
            withWarnings = withWarnings,
            contextsToModify = contextsToModify,
            errorMessageProvider = { getSanitizedErrorMessage(it, runtime) },
            messageProvider = messageProvider,
        )
        return attachFailureActions(notification, project, error, runtime)
    }

    /**
     * 在失败或缺失配置通知上附加“打开 AI 设置”“打开控制台”“打开计费页面”等快捷动作。
     */
    fun attachFailureActions(
        notification: Notification,
        project: Project,
        error: Throwable?,
        runtime: LocalisationAiResolvedRuntime?,
    ): Notification {
        if (error == null) return notification
        val preset = runtime?.providerPreset ?: (error as? MissingAiConfigurationException)?.providerPreset
        notification.addAction(
            NotificationAction.createSimpleExpiring(ChronicleAiBundle.message("manipulation.localisation.action.openSettings")) {
                OptionsService.showSettingsDialog<AiSettingsConfigurable>(project)
            },
        )
        preset?.consoleUrl?.let { consoleUrl ->
            notification.addAction(
                NotificationAction.createSimpleExpiring(ChronicleAiBundle.message("manipulation.localisation.action.openConsole")) {
                    BrowserUtil.browse(consoleUrl)
                },
            )
        }
        preset?.billingUrl?.let { billingUrl ->
            notification.addAction(
                NotificationAction.createSimpleExpiring(ChronicleAiBundle.message("manipulation.localisation.action.openBilling")) {
                    BrowserUtil.browse(billingUrl)
                },
            )
        }
        return notification
    }

    fun mergeExtraInstructions(global: String?, local: String?): String? {
        val parts = listOfNotNull(
            global?.trim()?.takeIf { it.isNotEmpty() },
            local?.trim()?.takeIf { it.isNotEmpty() },
        )
        return if (parts.isEmpty()) null else parts.joinToString("\n\n")
    }

    /**
     * 格式化脱敏后的错误通知细节。
     */
    fun getSanitizedErrorMessage(error: Throwable?, runtime: LocalisationAiResolvedRuntime? = null): String? {
        if (error == null) return null
        return AiSettingsOperations.sanitizeErrorMessage(error, listOf(runtime?.resolvedApiKey))
    }

    /**
     * 将 [LocalisationAiProgressEvent] 格式化为后台进度条文本，可选前置总步骤前缀。
     * 仅在分块总数大于 1 时附加批次数，避免单批调用出现多余的 `(1/1)`。
     */
    fun formatProgressText(event: LocalisationAiProgressEvent, prefix: String? = null): String {
        val stageText = if (event.totalChunks > 1) {
            when (event.stage) {
                LocalisationAiProgressStage.STARTING -> ChronicleAiBundle.message("ai.progress.localisation.starting.chunked", event.chunkIndex, event.totalChunks)
                LocalisationAiProgressStage.THINKING -> ChronicleAiBundle.message("ai.progress.localisation.thinking.chunked", event.chunkIndex, event.totalChunks)
                LocalisationAiProgressStage.STREAMING -> ChronicleAiBundle.message("ai.progress.localisation.streaming.chunked", event.chunkIndex, event.totalChunks)
            }
        } else {
            when (event.stage) {
                LocalisationAiProgressStage.STARTING -> ChronicleAiBundle.message("ai.progress.localisation.starting")
                LocalisationAiProgressStage.THINKING -> ChronicleAiBundle.message("ai.progress.localisation.thinking")
                LocalisationAiProgressStage.STREAMING -> ChronicleAiBundle.message("ai.progress.localisation.streaming")
            }
        }
        return ParadoxLocalisationManipulationService.formatProgressText(stageText, prefix)
    }

    object Messages {
        fun actionSuccess(processed: Int) = ChronicleAiBundle.message("action.aiManipulateLocalisation.status.0", processed)
        fun actionFailed(processed: Int) = ChronicleAiBundle.message("action.aiManipulateLocalisation.status.1", processed)
        fun actionPartialSuccess(processed: Int) = ChronicleAiBundle.message("action.aiManipulateLocalisation.status.2", processed)
        fun intentionSuccess() = ChronicleAiBundle.message("intention.aiManipulateLocalisation.status.0")
        fun intentionFailed() = ChronicleAiBundle.message("intention.aiManipulateLocalisation.status.1")
        fun intentionPartialSuccess() = ChronicleAiBundle.message("intention.aiManipulateLocalisation.status.2")
    }
}
