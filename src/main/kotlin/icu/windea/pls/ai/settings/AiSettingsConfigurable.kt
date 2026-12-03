package icu.windea.pls.ai.settings

import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.application.asContextElement
import com.intellij.openapi.options.BoundConfigurable
import com.intellij.openapi.options.SearchableConfigurable
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.DialogPanel
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.openapi.ui.popup.PopupStep
import com.intellij.openapi.ui.popup.util.BaseListPopupStep
import com.intellij.ui.CollectionListModel
import com.intellij.ui.ColoredListCellRenderer
import com.intellij.ui.SimpleTextAttributes
import com.intellij.ui.ToolbarDecorator
import com.intellij.ui.awt.RelativePoint
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBList
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.intellij.ui.dsl.builder.*
import com.intellij.ui.dsl.listCellRenderer.*
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.ai.ChronicleAiBundle
import icu.windea.pls.ai.context.AiContextOptions
import icu.windea.pls.ai.localisation.context.LocalisationAiContextOptions
import icu.windea.pls.ai.localisation.model.LocalisationAiOptions
import icu.windea.pls.ai.providers.AiProviderPreset
import icu.windea.pls.ai.providers.AiProviderPresets
import icu.windea.pls.ai.transport.AiHttpTransport
import icu.windea.pls.base.help.ChronicleHelpTopics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Dimension
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.DefaultComboBoxModel
import javax.swing.JButton
import javax.swing.JList

/**
 * AI 模块独立设置页（垂直自包含于 `icu.windea.pls.ai.settings`）。
 *
 * 顶部保留总开关、默认 `(Provider, Model)` 快捷选择与 MVP 范围/排障说明，
 * 下方采用默认折叠的分组承载功能开关、上下文注入、提供商管理与行为细节配置。
 */
class AiSettingsConfigurable : BoundConfigurable(ChronicleAiBundle.message("settings.ai")), SearchableConfigurable {
    override fun getId(): String = "chronicle.ai"

    override fun getHelpTopic(): String = ChronicleHelpTopics.aiSettings

    private class DraftModel {
        var enabled: Boolean = false
        var defaultProviderId: String? = null
        var defaultModelId: String? = null
        var providers: MutableList<AiProviderSettings> = mutableListOf()

        var enableLocalisationTranslation: Boolean = true
        var enableLocalisationPolishing: Boolean = true
        var extraInstructions: String = ""

        var contextEnabled: Boolean = true
        var includeMetadata: Boolean = true
        var includeKeyNamespaceHints: Boolean = true
        var includeNeighborEntries: Boolean = true
        var neighborWindowSize: Int = LocalisationAiContextOptions.DEFAULT_NEIGHBOR_WINDOW_SIZE
        var includeOtherLocaleReferences: Boolean = true
        var referenceLocalesText: String = LocalisationAiContextOptions.DEFAULT_REFERENCE_LOCALES.joinToString(", ")
        var maxReferenceEntries: Int = LocalisationAiContextOptions.DEFAULT_MAX_REFERENCE_ENTRIES
        var includeRichTextSyntaxNotes: Boolean = true
        var includeSyntheticMemory: Boolean = true
        var maxMemoryAnchors: Int = LocalisationAiContextOptions.DEFAULT_MAX_MEMORY_ANCHORS
        var includeParameterResolutions: Boolean = true
        var includeConceptResolutions: Boolean = true
        var maxResolutionDepth: Int = LocalisationAiContextOptions.DEFAULT_MAX_RESOLUTION_DEPTH
        var maxResolvedReferences: Int = LocalisationAiContextOptions.DEFAULT_MAX_RESOLVED_REFERENCES
        var preferPreferredLocaleForReferences: Boolean = true
        var maxContextChars: Int = AiContextOptions.DEFAULT_MAX_CONTEXT_CHARS
        var maxEstimatedTokens: Int = AiContextOptions.DEFAULT_MAX_ESTIMATED_TOKENS

        var chunkMaxEntries: Int = LocalisationAiOptions.DEFAULT_CHUNK_MAX_ENTRIES
        var chunkMaxChars: Int = LocalisationAiOptions.DEFAULT_CHUNK_MAX_CHARS
        var chunkMaxEstimatedTokens: Int = LocalisationAiOptions.DEFAULT_CHUNK_MAX_ESTIMATED_TOKENS
        var connectTimeoutMs: Long = AiHttpTransport.DEFAULT_CONNECT_TIMEOUT_MS
        var requestTimeoutMs: Long = AiHttpTransport.DEFAULT_REQUEST_TIMEOUT_MS
        var maxRetries: Int = AiHttpTransport.DEFAULT_MAX_RETRIES
        var validateRichTextDelimiters: Boolean = true
        var failOnKeyMismatch: Boolean = true
        var enableAudit: Boolean = false

        fun loadFrom(state: AiSettings.State) {
            enabled = state.enabled
            defaultProviderId = state.defaultProviderId
            defaultModelId = state.defaultModelId
            providers = state.providers.toMutableList()

            enableLocalisationTranslation = state.features.enableLocalisationTranslation
            enableLocalisationPolishing = state.features.enableLocalisationPolishing
            extraInstructions = state.features.extraInstructions

            contextEnabled = state.context.enabled
            includeMetadata = state.context.includeMetadata
            includeKeyNamespaceHints = state.context.includeKeyNamespaceHints
            includeNeighborEntries = state.context.includeNeighborEntries
            neighborWindowSize = state.context.neighborWindowSize
            includeOtherLocaleReferences = state.context.includeOtherLocaleReferences
            referenceLocalesText = state.context.referenceLocales.joinToString(", ")
            maxReferenceEntries = state.context.maxReferenceEntries
            includeRichTextSyntaxNotes = state.context.includeRichTextSyntaxNotes
            includeSyntheticMemory = state.context.includeSyntheticMemory
            maxMemoryAnchors = state.context.maxMemoryAnchors
            includeParameterResolutions = state.context.includeParameterResolutions
            includeConceptResolutions = state.context.includeConceptResolutions
            maxResolutionDepth = state.context.maxResolutionDepth
            maxResolvedReferences = state.context.maxResolvedReferences
            preferPreferredLocaleForReferences = state.context.preferPreferredLocaleForReferences
            maxContextChars = state.context.maxContextChars
            maxEstimatedTokens = state.context.maxEstimatedTokens

            chunkMaxEntries = state.behavior.chunkMaxEntries
            chunkMaxChars = state.behavior.chunkMaxChars
            chunkMaxEstimatedTokens = state.behavior.chunkMaxEstimatedTokens
            connectTimeoutMs = state.behavior.connectTimeoutMs
            requestTimeoutMs = state.behavior.requestTimeoutMs
            maxRetries = state.behavior.maxRetries
            validateRichTextDelimiters = state.behavior.validateRichTextDelimiters
            failOnKeyMismatch = state.behavior.failOnKeyMismatch
            enableAudit = state.behavior.enableAudit
        }

        fun toState(): AiSettings.State {
            val locales = referenceLocalesText.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            return AiSettings.State(
                enabled = enabled,
                defaultProviderId = defaultProviderId?.takeIf { it.isNotBlank() },
                defaultModelId = defaultModelId?.takeIf { it.isNotBlank() },
                providers = providers.toList(),
                features = AiFeatureSettings(
                    enableLocalisationTranslation = enableLocalisationTranslation,
                    enableLocalisationPolishing = enableLocalisationPolishing,
                    extraInstructions = extraInstructions,
                ),
                context = AiContextSettings(
                    enabled = contextEnabled,
                    includeMetadata = includeMetadata,
                    includeKeyNamespaceHints = includeKeyNamespaceHints,
                    includeNeighborEntries = includeNeighborEntries,
                    neighborWindowSize = neighborWindowSize.coerceAtLeast(0),
                    includeOtherLocaleReferences = includeOtherLocaleReferences,
                    referenceLocales = locales,
                    maxReferenceEntries = maxReferenceEntries.coerceAtLeast(0),
                    includeRichTextSyntaxNotes = includeRichTextSyntaxNotes,
                    includeSyntheticMemory = includeSyntheticMemory,
                    maxMemoryAnchors = maxMemoryAnchors.coerceAtLeast(0),
                    includeParameterResolutions = includeParameterResolutions,
                    includeConceptResolutions = includeConceptResolutions,
                    maxResolutionDepth = maxResolutionDepth.coerceAtLeast(0),
                    maxResolvedReferences = maxResolvedReferences.coerceAtLeast(0),
                    preferPreferredLocaleForReferences = preferPreferredLocaleForReferences,
                    maxContextChars = maxContextChars.coerceAtLeast(0),
                    maxEstimatedTokens = maxEstimatedTokens.coerceAtLeast(0),
                ),
                behavior = AiBehaviorSettings(
                    chunkMaxEntries = chunkMaxEntries.coerceAtLeast(1),
                    chunkMaxChars = chunkMaxChars.coerceAtLeast(1),
                    chunkMaxEstimatedTokens = chunkMaxEstimatedTokens.coerceAtLeast(1),
                    connectTimeoutMs = connectTimeoutMs.coerceAtLeast(100L),
                    requestTimeoutMs = requestTimeoutMs.coerceAtLeast(500L),
                    maxRetries = maxRetries.coerceAtLeast(0),
                    validateRichTextDelimiters = validateRichTextDelimiters,
                    failOnKeyMismatch = failOnKeyMismatch,
                    enableAudit = enableAudit,
                ),
            )
        }
    }

    private val draft = DraftModel()
    private val pendingApiKeys = linkedMapOf<String, String?>()
    private val providerListModel = CollectionListModel<AiProviderSettings>()
    private val providerList = JBList(providerListModel).apply {
        cellRenderer = object : ColoredListCellRenderer<AiProviderSettings>() {
            override fun customizeCellRenderer(
                list: JList<out AiProviderSettings>,
                value: AiProviderSettings?,
                index: Int,
                selected: Boolean,
                hasFocus: Boolean,
            ) {
                if (value == null) return
                append(value.name.ifBlank { value.id })
                append("  [${value.protocol.displayName}]", SimpleTextAttributes.GRAYED_ATTRIBUTES)
                val modelCount = value.models.count { it.enabled }
                append("  ($modelCount models)", SimpleTextAttributes.GRAYED_ATTRIBUTES)
                if (!value.enabled) {
                    append("  [disabled]", SimpleTextAttributes.GRAYED_ITALIC_ATTRIBUTES)
                }
            }
        }
        emptyText.text = ChronicleAiBundle.message("settings.ai.providers.empty")
        addMouseListener(
            object : MouseAdapter() {
                override fun mouseClicked(e: MouseEvent) {
                    if (e.clickCount == 2) editSelectedProvider()
                }
            },
        )
    }

    private val defaultProviderCombo = ComboBox<AiProviderSettings?>().apply {
        renderer = textListCellRenderer { provider ->
            provider?.let { "${it.name.ifBlank { it.id }} (${it.protocol.displayName})" }
                ?: ChronicleAiBundle.message("settings.ai.general.noSelection")
        }
    }
    private val defaultModelCombo = ComboBox<AiModelSettings?>().apply {
        renderer = textListCellRenderer { model ->
            model?.effectiveDisplayName() ?: ChronicleAiBundle.message("settings.ai.general.noSelection")
        }
    }
    private val extraInstructionsArea = JBTextArea(4, 48)
    private val providerStatusLabel = JBLabel("")
    private var testButton: JButton? = null
    private var fetchButton: JButton? = null
    private var activeAsyncJob: Job? = null
    private var updatingCombos: Boolean = false

    override fun createPanel(): DialogPanel {
        draft.loadFrom(AiSettings.getInstance().state)
        pendingApiKeys.clear()
        syncProvidersUiFromDraft()

        defaultProviderCombo.addActionListener {
            if (updatingCombos) return@addActionListener
            val selected = defaultProviderCombo.selectedItem as? AiProviderSettings
            draft.defaultProviderId = selected?.id
            refreshDefaultModelCombo()
        }
        defaultModelCombo.addActionListener {
            if (updatingCombos) return@addActionListener
            val selected = defaultModelCombo.selectedItem as? AiModelSettings
            draft.defaultModelId = selected?.id
        }

        return panel {
            group(ChronicleAiBundle.message("settings.ai.general")) { configureGeneralGroup() }
            collapsibleGroup(ChronicleAiBundle.message("settings.ai.features")) { configureFeaturesGroup() }.apply { expanded = false }
            collapsibleGroup(ChronicleAiBundle.message("settings.ai.context")) { configureContextGroup() }.apply { expanded = false }
            collapsibleGroup(ChronicleAiBundle.message("settings.ai.providers")) { configureProvidersGroup() }.apply { expanded = false }
            collapsibleGroup(ChronicleAiBundle.message("settings.ai.behavior")) { configureBehaviorGroup() }.apply { expanded = false }
        }
    }

    private fun Panel.configureGeneralGroup() {
        // enabled
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.general.enable")).bindSelected(draft::enabled)
            contextHelp(ChronicleAiBundle.message("settings.ai.general.enable.tip"))
        }
        // defaultProviderId
        row(ChronicleAiBundle.message("settings.ai.general.defaultProvider")) {
            cell(defaultProviderCombo).columns(COLUMNS_LARGE)
        }
        // defaultModelId
        row(ChronicleAiBundle.message("settings.ai.general.defaultModel")) {
            cell(defaultModelCombo).columns(COLUMNS_LARGE)
        }
        // comments
        row {
            comment(ChronicleAiBundle.message("settings.ai.general.comment.scope"), MAX_LINE_LENGTH_WORD_WRAP)
        }
        row {
            comment(ChronicleAiBundle.message("settings.ai.general.comment.troubleshooting"), MAX_LINE_LENGTH_WORD_WRAP)
        }
    }

    private fun Panel.configureFeaturesGroup() {
        // enableTranslation
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.features.translation")).bindSelected(draft::enableLocalisationTranslation)
            contextHelp(ChronicleAiBundle.message("settings.ai.features.translation.tip"))
        }
        // enablePolishing
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.features.polishing")).bindSelected(draft::enableLocalisationPolishing)
            contextHelp(ChronicleAiBundle.message("settings.ai.features.polishing.tip"))
        }
        // extraInstructions
        row(ChronicleAiBundle.message("settings.ai.features.extraInstructions")) {
            cell(JBScrollPane(extraInstructionsArea)).align(AlignX.FILL)
                .bind(
                    componentGet = { extraInstructionsArea.text },
                    componentSet = { _, value -> extraInstructionsArea.text = value },
                    prop = draft::extraInstructions.toMutableProperty(),
                )
                .comment(ChronicleAiBundle.message("settings.ai.features.extraInstructions.comment"), MAX_LINE_LENGTH_WORD_WRAP)
            contextHelp(ChronicleAiBundle.message("settings.ai.features.extraInstructions.tip"))
        }
    }

    private fun Panel.configureContextGroup() {
        // contextEnabled
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.context.enabled")).bindSelected(draft::contextEnabled)
            contextHelp(ChronicleAiBundle.message("settings.ai.context.enabled.tip"))
        }
        // includeMetadata
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.context.metadata")).bindSelected(draft::includeMetadata)
        }
        // includeKeyNamespaceHints
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.context.keyNamespace")).bindSelected(draft::includeKeyNamespaceHints)
        }
        // includeNeighborEntries
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.context.neighbors")).bindSelected(draft::includeNeighborEntries)
        }
        // neighborWindowSize
        indent {
            row(ChronicleAiBundle.message("settings.ai.context.neighborWindowSize")) {
                intTextField(0..50, 1).bindIntText(draft::neighborWindowSize)
            }
        }
        // includeOtherLocaleReferences
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.context.otherLocales")).bindSelected(draft::includeOtherLocaleReferences)
        }
        indent {
            // referenceLocalesText
            row(ChronicleAiBundle.message("settings.ai.context.referenceLocales")) {
                textField().columns(COLUMNS_MEDIUM).bindText(draft::referenceLocalesText)
                    .comment(ChronicleAiBundle.message("settings.ai.context.referenceLocales.comment"), MAX_LINE_LENGTH_WORD_WRAP)
            }
            // maxReferenceEntries
            row(ChronicleAiBundle.message("settings.ai.context.maxReferenceEntries")) {
                intTextField(0..50, 1).bindIntText(draft::maxReferenceEntries)
            }
        }
        // includeRichTextSyntaxNotes
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.context.richTextSyntax")).bindSelected(draft::includeRichTextSyntaxNotes)
        }
        // includeParameterResolutions
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.context.parameterResolutions")).bindSelected(draft::includeParameterResolutions)
            contextHelp(ChronicleAiBundle.message("settings.ai.context.parameterResolutions.tip"))
        }
        // includeConceptResolutions
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.context.conceptResolutions")).bindSelected(draft::includeConceptResolutions)
            contextHelp(ChronicleAiBundle.message("settings.ai.context.conceptResolutions.tip"))
        }
        indent {
            // maxResolutionDepth
            row(ChronicleAiBundle.message("settings.ai.context.maxResolutionDepth")) {
                intTextField(0..10, 1).bindIntText(draft::maxResolutionDepth)
            }
            // maxResolvedReferences
            row(ChronicleAiBundle.message("settings.ai.context.maxResolvedReferences")) {
                intTextField(0..50, 1).bindIntText(draft::maxResolvedReferences)
            }
            // preferPreferredLocaleForReferences
            row {
                checkBox(ChronicleAiBundle.message("settings.ai.context.preferPreferredLocale"))
                    .bindSelected(draft::preferPreferredLocaleForReferences)
            }
        }
        // includeSyntheticMemory
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.context.syntheticMemory")).bindSelected(draft::includeSyntheticMemory)
        }
        indent {
            // maxMemoryAnchors
            row(ChronicleAiBundle.message("settings.ai.context.maxMemoryAnchors")) {
                intTextField(0..20, 1).bindIntText(draft::maxMemoryAnchors)
            }
            // maxContextChars
            row(ChronicleAiBundle.message("settings.ai.context.maxChars")) {
                intTextField(0..100_000, 100).bindIntText(draft::maxContextChars)
            }
            // maxEstimatedTokens
            row(ChronicleAiBundle.message("settings.ai.context.maxTokens")) {
                intTextField(0..50_000, 50).bindIntText(draft::maxEstimatedTokens)
            }
        }
    }

    private fun Panel.configureProvidersGroup() {
        row {
            val decorator = ToolbarDecorator.createDecorator(providerList)
                .setAddAction { button ->
                    val targetPoint = button.preferredPopupPoint.takeIf { it.component.isShowing }
                        ?: JBPopupFactory.getInstance().guessBestPopupLocation(providerList)
                    showAddProviderPopup(targetPoint)
                }
                .setEditAction { editSelectedProvider() }
                .setRemoveAction { removeSelectedProvider() }
            val panel = decorator.createPanel().apply {
                preferredSize = Dimension(560, 160)
            }
            cell(panel).align(Align.FILL)
        }.resizableRow()

        row {
            testButton = button(ChronicleAiBundle.message("settings.ai.providers.testConnection")) {
                testSelectedProviderConnection()
            }.component
            fetchButton = button(ChronicleAiBundle.message("settings.ai.providers.fetchModels")) {
                fetchSelectedProviderModels()
            }.component
            cell(providerStatusLabel).align(AlignX.FILL)
        }
    }

    private fun Panel.configureBehaviorGroup() {
        // chunkMaxEntries
        row(ChronicleAiBundle.message("settings.ai.behavior.chunkMaxEntries")) {
            intTextField(1..2_000, 1).bindIntText(draft::chunkMaxEntries)
        }
        // chunkMaxChars
        row(ChronicleAiBundle.message("settings.ai.behavior.chunkMaxChars")) {
            intTextField(100..1_000_000, 100).bindIntText(draft::chunkMaxChars)
        }
        // chunkMaxEstimatedTokens
        row(ChronicleAiBundle.message("settings.ai.behavior.chunkMaxTokens")) {
            intTextField(50..500_000, 50).bindIntText(draft::chunkMaxEstimatedTokens)
        }
        // connectTimeoutMs
        row(ChronicleAiBundle.message("settings.ai.behavior.connectTimeout")) {
            textField().columns(COLUMNS_SHORT)
                .bindText(
                    getter = { draft.connectTimeoutMs.toString() },
                    setter = { value -> draft.connectTimeoutMs = value.trim().toLongOrNull() ?: draft.connectTimeoutMs },
                )
        }
        // requestTimeoutMs
        row(ChronicleAiBundle.message("settings.ai.behavior.requestTimeout")) {
            textField().columns(COLUMNS_SHORT)
                .bindText(
                    getter = { draft.requestTimeoutMs.toString() },
                    setter = { value -> draft.requestTimeoutMs = value.trim().toLongOrNull() ?: draft.requestTimeoutMs },
                )
        }
        // maxRetries
        row(ChronicleAiBundle.message("settings.ai.behavior.maxRetries")) {
            intTextField(0..10, 1).bindIntText(draft::maxRetries)
        }
        // validateRichTextDelimiters
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.behavior.validateRichText")).bindSelected(draft::validateRichTextDelimiters)
        }
        // failOnKeyMismatch
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.behavior.failOnKeyMismatch")).bindSelected(draft::failOnKeyMismatch)
        }
        // enableAudit
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.behavior.enableAudit"))
                .bindSelected(draft::enableAudit)
                .comment(ChronicleAiBundle.message("settings.ai.behavior.enableAudit.comment"), MAX_LINE_LENGTH_WORD_WRAP)
            contextHelp(ChronicleAiBundle.message("settings.ai.behavior.enableAudit.tip"))
        }
    }

    override fun isModified(): Boolean {
        if (super<BoundConfigurable>.isModified()) return true
        val persisted = AiSettings.getInstance().state
        if (pendingApiKeys.isNotEmpty()) return true
        return draft.toState() != persisted
    }

    override fun apply() {
        super.apply()
        val newState = draft.toState()
        AiSettings.getInstance().update { newState }
        val keysToSave = pendingApiKeys.toMap()
        pendingApiKeys.clear()
        if (keysToSave.isNotEmpty()) {
            ChronicleFacade.getCoroutineScope().launch {
                for ((providerId, apiKey) in keysToSave) {
                    AiCredentialManager.setApiKey(providerId, apiKey)
                }
            }
        }
    }

    override fun reset() {
        activeAsyncJob?.cancel()
        val persisted = AiSettings.getInstance().state
        draft.loadFrom(persisted)
        pendingApiKeys.clear()
        providerStatusLabel.text = ""
        super<BoundConfigurable>.reset()
        syncProvidersUiFromDraft()
    }

    override fun disposeUIResources() {
        activeAsyncJob?.cancel()
        super<BoundConfigurable>.disposeUIResources()
    }

    private fun showAddProviderPopup(targetPoint: RelativePoint) {
        val items: List<AiProviderPreset?> = listOf(null) + AiProviderPresets.all
        val step = object : BaseListPopupStep<AiProviderPreset?>(
            ChronicleAiBundle.message("settings.ai.providers.addPreset"),
            items,
        ) {
            override fun getTextFor(value: AiProviderPreset?): String {
                return value?.let { "${it.name} (${it.protocol.displayName})" }
                    ?: ChronicleAiBundle.message("settings.ai.providers.addCustom")
            }

            override fun onChosen(selectedValue: AiProviderPreset?, finalChoice: Boolean): PopupStep<*>? {
                return doFinalStep {
                    val existingIds = draft.providers.mapTo(hashSetOf()) { it.id }
                    val initial = if (selectedValue != null) {
                        val uniqueId = AiProviderDialog.generateUniqueId(selectedValue.id, existingIds)
                        AiProviderSettings.fromPreset(selectedValue, id = uniqueId)
                    } else {
                        AiProviderSettings(
                            id = AiProviderDialog.generateUniqueId("custom", existingIds),
                            name = "Custom Provider",
                        )
                    }
                    val dialog = AiProviderDialog(
                        initialProvider = initial,
                        initialDraftApiKey = null,
                        existingIds = existingIds,
                        isNew = true,
                    )
                    if (dialog.showAndGet()) {
                        draft.providers += dialog.resultProvider
                        if (dialog.apiKeyModified) {
                            pendingApiKeys[dialog.resultProvider.id] = dialog.resultApiKey
                        }
                        if (draft.defaultProviderId == null && dialog.resultProvider.enabled) {
                            draft.defaultProviderId = dialog.resultProvider.id
                            draft.defaultModelId = dialog.resultProvider.models.firstOrNull { it.enabled }?.id
                        }
                        syncProvidersUiFromDraft()
                    }
                }
            }
        }
        JBPopupFactory.getInstance().createListPopup(step).show(targetPoint)
    }

    private fun editSelectedProvider() {
        val index = providerList.selectedIndex
        if (index < 0) return
        val current = draft.providers[index]
        val existingIds = draft.providers.mapTo(hashSetOf()) { it.id } - current.id
        val initialDraftKey = if (current.id in pendingApiKeys) pendingApiKeys[current.id] else null
        val dialog = AiProviderDialog(
            initialProvider = current,
            initialDraftApiKey = initialDraftKey,
            existingIds = existingIds,
            isNew = false,
        )
        if (dialog.showAndGet()) {
            draft.providers[index] = dialog.resultProvider
            if (dialog.apiKeyModified) {
                pendingApiKeys[dialog.resultProvider.id] = dialog.resultApiKey
            }
            if (draft.defaultProviderId == dialog.resultProvider.id) {
                val enabledIds = dialog.resultProvider.models.filter { it.enabled }.mapTo(hashSetOf()) { it.id }
                if (draft.defaultModelId !in enabledIds) {
                    draft.defaultModelId = dialog.resultProvider.models.firstOrNull { it.enabled }?.id
                }
            }
            syncProvidersUiFromDraft()
        }
    }

    private fun removeSelectedProvider() {
        val index = providerList.selectedIndex
        if (index < 0) return
        val removed = draft.providers.removeAt(index)
        pendingApiKeys[removed.id] = null
        if (draft.defaultProviderId == removed.id) {
            draft.defaultProviderId = draft.providers.firstOrNull { it.enabled }?.id
            draft.defaultModelId = draft.providers.firstOrNull { it.id == draft.defaultProviderId }
                ?.models?.firstOrNull { it.enabled }?.id
        }
        syncProvidersUiFromDraft()
    }

    private fun testSelectedProviderConnection() {
        val provider = providerList.selectedValue
            ?: draft.providers.firstOrNull { it.id == draft.defaultProviderId }
            ?: draft.providers.firstOrNull()
            ?: return
        val draftKey = if (provider.id in pendingApiKeys) pendingApiKeys[provider.id] else null
        val modelId = if (provider.id == draft.defaultProviderId) draft.defaultModelId else null

        activeAsyncJob?.cancel()
        setAsyncButtonsEnabled(false, ChronicleAiBundle.message("settings.ai.providers.testing"))
        activeAsyncJob = ChronicleFacade.getCoroutineScope().launch {
            val result = AiSettingsOperations.testConnection(provider, draftKey, modelId)
            val component = testButton ?: providerList
            val modality = ModalityState.stateForComponent(component)
            withContext(Dispatchers.EDT + modality.asContextElement()) {
                setAsyncButtonsEnabled(true)
                providerStatusLabel.text = result.message
            }
        }
    }

    private fun fetchSelectedProviderModels() {
        val index = providerList.selectedIndex.takeIf { it >= 0 }
            ?: draft.providers.indexOfFirst { it.id == draft.defaultProviderId }.takeIf { it >= 0 }
            ?: 0
        val provider = draft.providers.getOrNull(index) ?: return
        val draftKey = if (provider.id in pendingApiKeys) pendingApiKeys[provider.id] else null

        activeAsyncJob?.cancel()
        setAsyncButtonsEnabled(false, ChronicleAiBundle.message("settings.ai.providers.fetching"))
        activeAsyncJob = ChronicleFacade.getCoroutineScope().launch {
            val outcome = runCatching { AiSettingsOperations.fetchModels(provider, draftKey) }
            val component = fetchButton ?: providerList
            val modality = ModalityState.stateForComponent(component)
            withContext(Dispatchers.EDT + modality.asContextElement()) {
                setAsyncButtonsEnabled(true)
                outcome.onSuccess { fetched ->
                    providerStatusLabel.text = ChronicleAiBundle.message("settings.ai.providers.fetchSuccess", fetched.size)
                    if (fetched.isNotEmpty()) {
                        val existingIds = provider.models.mapTo(hashSetOf()) { it.id }
                        val picker = AiFetchModelsDialog(fetched, existingIds, isAggregator = provider.effectiveIsAggregator())
                        if (picker.showAndGet()) {
                            val mergedModels = provider.models.toMutableList()
                            for (chosen in picker.selectedModels) {
                                if (chosen.id !in existingIds) {
                                    mergedModels += AiModelSettings.fromDescriptor(chosen, enabled = true)
                                    existingIds += chosen.id
                                }
                            }
                            draft.providers[index] = provider.copy(models = mergedModels)
                            if (draft.defaultProviderId == provider.id && draft.defaultModelId == null) {
                                draft.defaultModelId = mergedModels.firstOrNull { it.enabled }?.id
                            }
                            syncProvidersUiFromDraft()
                        }
                    }
                }.onFailure { err ->
                    providerStatusLabel.text = AiSettingsOperations.sanitizeErrorMessage(err, listOf(draftKey))
                }
            }
        }
    }

    private fun setAsyncButtonsEnabled(enabled: Boolean, status: String? = null) {
        testButton?.isEnabled = enabled
        fetchButton?.isEnabled = enabled
        if (status != null) {
            providerStatusLabel.text = status
        }
    }

    private fun syncProvidersUiFromDraft() {
        val selectedIndex = providerList.selectedIndex
        providerListModel.replaceAll(draft.providers)
        if (selectedIndex in 0 until providerListModel.size) {
            providerList.selectedIndex = selectedIndex
        }
        refreshDefaultProviderCombo()
    }

    private fun refreshDefaultProviderCombo() {
        updatingCombos = true
        try {
            val enabledProviders = draft.providers.filter { it.enabled }
            val items: Array<AiProviderSettings?> = arrayOf<AiProviderSettings?>(null) + enabledProviders.toTypedArray()
            defaultProviderCombo.model = DefaultComboBoxModel(items)
            val matched = enabledProviders.firstOrNull { it.id == draft.defaultProviderId }
            draft.defaultProviderId = matched?.id
            defaultProviderCombo.selectedItem = matched
        } finally {
            updatingCombos = false
        }
        refreshDefaultModelCombo()
    }

    private fun refreshDefaultModelCombo() {
        updatingCombos = true
        try {
            val selectedProvider = draft.providers.firstOrNull { it.enabled && it.id == draft.defaultProviderId }
            val enabledModels = selectedProvider?.models?.filter { it.enabled }.orEmpty()
            val items: Array<AiModelSettings?> = arrayOf<AiModelSettings?>(null) + enabledModels.toTypedArray()
            defaultModelCombo.model = DefaultComboBoxModel(items)
            val matched = enabledModels.firstOrNull { it.id == draft.defaultModelId }
            draft.defaultModelId = matched?.id
            defaultModelCombo.selectedItem = matched
        } finally {
            updatingCombos = false
        }
    }
}
