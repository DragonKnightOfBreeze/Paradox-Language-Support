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
import icu.windea.pls.ai.provider.AiProviderPreset
import icu.windea.pls.ai.provider.AiProviderPresetRegistry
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
 * AI 模块独立设置页。
 *
 * 顶部保留总开关、默认 `(Provider, Model)` 快捷选择与 MVP 范围/排障说明，
 * 下方采用默认折叠的分组承载功能开关、上下文注入、提供商管理与行为细节配置。
 *
 * @see AiSettings
 */
class AiSettingsConfigurable : BoundConfigurable(ChronicleAiBundle.message("settings.ai")), SearchableConfigurable {
    override fun getId(): String = "chronicle.ai"

    override fun getHelpTopic(): String = ChronicleHelpTopics.aiSettings

    private var state: AiSettings = AiSettingsService.getInstance().state
    private val pendingApiKeys = linkedMapOf<String, String?>()

    private inline fun updateState(transform: AiSettings.() -> AiSettings) {
        state = state.transform()
    }

    private inline fun updateFeatures(transform: AiFeatureSettings.() -> AiFeatureSettings) {
        state = state.copy(features = state.features.transform())
    }

    private inline fun updateContext(transform: AiContextSettings.() -> AiContextSettings) {
        state = state.copy(context = state.context.transform())
    }

    private inline fun updateBehavior(transform: AiBehaviorSettings.() -> AiBehaviorSettings) {
        state = state.copy(behavior = state.behavior.transform())
    }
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
        state = AiSettingsService.getInstance().state
        pendingApiKeys.clear()
        syncProvidersUiFromState()

        defaultProviderCombo.addActionListener {
            if (updatingCombos) return@addActionListener
            val selected = defaultProviderCombo.selectedItem as? AiProviderSettings
            updateState { copy(defaultProviderId = selected?.id) }
            refreshDefaultModelCombo()
        }
        defaultModelCombo.addActionListener {
            if (updatingCombos) return@addActionListener
            val selected = defaultModelCombo.selectedItem as? AiModelSettings
            updateState { copy(defaultModelId = selected?.id) }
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
            checkBox(ChronicleAiBundle.message("settings.ai.general.enable"))
                .bindSelected({ state.enabled }, { updateState { copy(enabled = it) } })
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
            checkBox(ChronicleAiBundle.message("settings.ai.features.translation"))
                .bindSelected({ state.features.enableLocalisationTranslation }, { updateFeatures { copy(enableLocalisationTranslation = it) } })
            contextHelp(ChronicleAiBundle.message("settings.ai.features.translation.tip"))
        }
        // enablePolishing
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.features.polishing"))
                .bindSelected({ state.features.enableLocalisationPolishing }, { updateFeatures { copy(enableLocalisationPolishing = it) } })
            contextHelp(ChronicleAiBundle.message("settings.ai.features.polishing.tip"))
        }
        // extraInstructions
        row(ChronicleAiBundle.message("settings.ai.features.extraInstructions")) {
            cell(JBScrollPane(extraInstructionsArea)).align(AlignX.FILL)
                .bind(
                    componentGet = { extraInstructionsArea.text },
                    componentSet = { _, value -> extraInstructionsArea.text = value },
                    prop = MutableProperty(
                        getter = { state.features.extraInstructions },
                        setter = { updateFeatures { copy(extraInstructions = it) } },
                    ),
                )
                .comment(ChronicleAiBundle.message("settings.ai.features.extraInstructions.comment"), MAX_LINE_LENGTH_WORD_WRAP)
        }
    }

    private fun Panel.configureContextGroup() {
        // contextEnabled
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.context.enabled"))
                .bindSelected({ state.context.enabled }, { updateContext { copy(enabled = it) } })
            contextHelp(ChronicleAiBundle.message("settings.ai.context.enabled.tip"))
        }
        // includeMetadata
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.context.metadata"))
                .bindSelected({ state.context.includeMetadata }, { updateContext { copy(includeMetadata = it) } })
        }
        // includeKeyNamespaceHints
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.context.keyNamespace"))
                .bindSelected({ state.context.includeKeyNamespaceHints }, { updateContext { copy(includeKeyNamespaceHints = it) } })
        }
        // includeNeighborEntries
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.context.neighbors"))
                .bindSelected({ state.context.includeNeighborEntries }, { updateContext { copy(includeNeighborEntries = it) } })
        }
        // neighborWindowSize
        indent {
            row(ChronicleAiBundle.message("settings.ai.context.neighborWindowSize")) {
                intTextField(0..50, 1)
                    .bindIntText({ state.context.neighborWindowSize }, { updateContext { copy(neighborWindowSize = it.coerceAtLeast(0)) } })
            }
        }
        // includeOtherLocaleReferences
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.context.otherLocales"))
                .bindSelected({ state.context.includeOtherLocaleReferences }, { updateContext { copy(includeOtherLocaleReferences = it) } })
        }
        indent {
            // referenceLocales
            row(ChronicleAiBundle.message("settings.ai.context.referenceLocales")) {
                textField().columns(COLUMNS_MEDIUM)
                    .bindText(
                        getter = { state.context.referenceLocales.joinToString(", ") },
                        setter = { raw ->
                            val locales = raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                            updateContext { copy(referenceLocales = locales) }
                        },
                    )
                    .comment(ChronicleAiBundle.message("settings.ai.context.referenceLocales.comment"), MAX_LINE_LENGTH_WORD_WRAP)
            }
            // maxReferenceEntries
            row(ChronicleAiBundle.message("settings.ai.context.maxReferenceEntries")) {
                intTextField(0..50, 1)
                    .bindIntText({ state.context.maxReferenceEntries }, { updateContext { copy(maxReferenceEntries = it.coerceAtLeast(0)) } })
            }
        }
        // includeRichTextSyntaxNotes
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.context.richTextSyntax"))
                .bindSelected({ state.context.includeRichTextSyntaxNotes }, { updateContext { copy(includeRichTextSyntaxNotes = it) } })
        }
        // includeParameterResolutions
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.context.parameterResolutions"))
                .bindSelected({ state.context.includeParameterResolutions }, { updateContext { copy(includeParameterResolutions = it) } })
            contextHelp(ChronicleAiBundle.message("settings.ai.context.parameterResolutions.tip"))
        }
        // includeConceptResolutions
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.context.conceptResolutions"))
                .bindSelected({ state.context.includeConceptResolutions }, { updateContext { copy(includeConceptResolutions = it) } })
            contextHelp(ChronicleAiBundle.message("settings.ai.context.conceptResolutions.tip"))
        }
        indent {
            // maxResolutionDepth
            row(ChronicleAiBundle.message("settings.ai.context.maxResolutionDepth")) {
                intTextField(0..10, 1)
                    .bindIntText({ state.context.maxResolutionDepth }, { updateContext { copy(maxResolutionDepth = it.coerceAtLeast(0)) } })
            }
            // maxResolvedReferences
            row(ChronicleAiBundle.message("settings.ai.context.maxResolvedReferences")) {
                intTextField(0..50, 1)
                    .bindIntText({ state.context.maxResolvedReferences }, { updateContext { copy(maxResolvedReferences = it.coerceAtLeast(0)) } })
            }
            // preferPreferredLocaleForReferences
            row {
                checkBox(ChronicleAiBundle.message("settings.ai.context.preferPreferredLocale"))
                    .bindSelected({ state.context.preferPreferredLocaleForReferences }, { updateContext { copy(preferPreferredLocaleForReferences = it) } })
            }
        }
        // includeSyntheticMemory
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.context.syntheticMemory"))
                .bindSelected({ state.context.includeSyntheticMemory }, { updateContext { copy(includeSyntheticMemory = it) } })
        }
        indent {
            // maxMemoryAnchors
            row(ChronicleAiBundle.message("settings.ai.context.maxMemoryAnchors")) {
                intTextField(0..20, 1)
                    .bindIntText({ state.context.maxMemoryAnchors }, { updateContext { copy(maxMemoryAnchors = it.coerceAtLeast(0)) } })
            }
            // maxContextChars
            row(ChronicleAiBundle.message("settings.ai.context.maxChars")) {
                intTextField(0..100_000, 100)
                    .bindIntText({ state.context.maxContextChars }, { updateContext { copy(maxContextChars = it.coerceAtLeast(0)) } })
            }
            // maxEstimatedTokens
            row(ChronicleAiBundle.message("settings.ai.context.maxTokens")) {
                intTextField(0..50_000, 50)
                    .bindIntText({ state.context.maxEstimatedTokens }, { updateContext { copy(maxEstimatedTokens = it.coerceAtLeast(0)) } })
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
            intTextField(1..2_000, 1)
                .bindIntText({ state.behavior.chunkMaxEntries }, { updateBehavior { copy(chunkMaxEntries = it.coerceAtLeast(1)) } })
        }
        // chunkMaxChars
        row(ChronicleAiBundle.message("settings.ai.behavior.chunkMaxChars")) {
            intTextField(100..1_000_000, 100)
                .bindIntText({ state.behavior.chunkMaxChars }, { updateBehavior { copy(chunkMaxChars = it.coerceAtLeast(1)) } })
        }
        // chunkMaxEstimatedTokens
        row(ChronicleAiBundle.message("settings.ai.behavior.chunkMaxTokens")) {
            intTextField(50..500_000, 50)
                .bindIntText({ state.behavior.chunkMaxEstimatedTokens }, { updateBehavior { copy(chunkMaxEstimatedTokens = it.coerceAtLeast(1)) } })
        }
        // validateRichTextDelimiters
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.behavior.validateRichText"))
                .bindSelected({ state.behavior.validateRichTextDelimiters }, { updateBehavior { copy(validateRichTextDelimiters = it) } })
        }
        // failOnKeyMismatch
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.behavior.failOnKeyMismatch"))
                .bindSelected({ state.behavior.failOnKeyMismatch }, { updateBehavior { copy(failOnKeyMismatch = it) } })
        }
        // enableAudit
        row {
            checkBox(ChronicleAiBundle.message("settings.ai.behavior.enableAudit"))
                .bindSelected({ state.behavior.enableAudit }, { updateBehavior { copy(enableAudit = it) } })
                .comment(ChronicleAiBundle.message("settings.ai.behavior.enableAudit.comment"), MAX_LINE_LENGTH_WORD_WRAP)
        }
        // connectTimeoutMs
        row(ChronicleAiBundle.message("settings.ai.behavior.connectTimeout")) {
            textField().columns(COLUMNS_SHORT)
                .bindText(
                    getter = { state.behavior.connectTimeoutMs.toString() },
                    setter = { value ->
                        value.trim().toLongOrNull()?.let { ms ->
                            updateBehavior { copy(connectTimeoutMs = ms.coerceAtLeast(100L)) }
                        }
                    },
                )
        }
        // requestTimeoutMs
        row(ChronicleAiBundle.message("settings.ai.behavior.requestTimeout")) {
            textField().columns(COLUMNS_SHORT)
                .bindText(
                    getter = { state.behavior.requestTimeoutMs.toString() },
                    setter = { value ->
                        value.trim().toLongOrNull()?.let { ms ->
                            updateBehavior { copy(requestTimeoutMs = ms.coerceAtLeast(500L)) }
                        }
                    },
                )
        }
        // maxRetries
        row(ChronicleAiBundle.message("settings.ai.behavior.maxRetries")) {
            intTextField(0..10, 1)
                .bindIntText({ state.behavior.maxRetries }, { updateBehavior { copy(maxRetries = it.coerceAtLeast(0)) } })
        }
    }

    override fun isModified(): Boolean {
        if (super<BoundConfigurable>.isModified()) return true
        if (pendingApiKeys.isNotEmpty()) return true
        return state != AiSettingsService.getInstance().state
    }

    override fun apply() {
        super.apply()
        val appliedState = state.copy(
            defaultProviderId = state.defaultProviderId?.takeIf { it.isNotBlank() },
            defaultModelId = state.defaultModelId?.takeIf { it.isNotBlank() },
        )
        state = appliedState
        AiSettingsService.getInstance().save(appliedState)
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
        state = AiSettingsService.getInstance().state
        pendingApiKeys.clear()
        providerStatusLabel.text = ""
        super<BoundConfigurable>.reset()
        syncProvidersUiFromState()
    }

    override fun disposeUIResources() {
        activeAsyncJob?.cancel()
        super<BoundConfigurable>.disposeUIResources()
    }

    private fun showAddProviderPopup(targetPoint: RelativePoint) {
        val items: List<AiProviderPreset?> = listOf(null) + AiProviderPresetRegistry.entries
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
                    val existingIds = state.providers.mapTo(hashSetOf()) { it.id }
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
                        val updatedProviders = state.providers + dialog.resultProvider
                        val defaultProviderId = if (state.defaultProviderId == null && dialog.resultProvider.enabled) {
                            dialog.resultProvider.id
                        } else {
                            state.defaultProviderId
                        }
                        val defaultModelId = if (state.defaultProviderId == null && dialog.resultProvider.enabled) {
                            dialog.resultProvider.models.firstOrNull { it.enabled }?.id
                        } else {
                            state.defaultModelId
                        }
                        updateState {
                            copy(
                                providers = updatedProviders,
                                defaultProviderId = defaultProviderId,
                                defaultModelId = defaultModelId,
                            )
                        }
                        if (dialog.apiKeyModified) {
                            pendingApiKeys[dialog.resultProvider.id] = dialog.resultApiKey
                        }
                        syncProvidersUiFromState()
                    }
                }
            }
        }
        JBPopupFactory.getInstance().createListPopup(step).show(targetPoint)
    }

    private fun editSelectedProvider() {
        val index = providerList.selectedIndex
        if (index < 0) return
        val current = state.providers[index]
        val existingIds = state.providers.mapTo(hashSetOf()) { it.id } - current.id
        val initialDraftKey = if (current.id in pendingApiKeys) pendingApiKeys[current.id] else null
        val dialog = AiProviderDialog(
            initialProvider = current,
            initialDraftApiKey = initialDraftKey,
            existingIds = existingIds,
            isNew = false,
        )
        if (dialog.showAndGet()) {
            val updatedProviders = state.providers.toMutableList().apply { set(index, dialog.resultProvider) }
            val updatedDefaultModelId = if (state.defaultProviderId == dialog.resultProvider.id) {
                val enabledIds = dialog.resultProvider.models.filter { it.enabled }.mapTo(hashSetOf()) { it.id }
                if (state.defaultModelId in enabledIds) {
                    state.defaultModelId
                } else {
                    dialog.resultProvider.models.firstOrNull { it.enabled }?.id
                }
            } else {
                state.defaultModelId
            }
            updateState { copy(providers = updatedProviders, defaultModelId = updatedDefaultModelId) }
            if (dialog.apiKeyModified) {
                pendingApiKeys[dialog.resultProvider.id] = dialog.resultApiKey
            }
            syncProvidersUiFromState()
        }
    }

    private fun removeSelectedProvider() {
        val index = providerList.selectedIndex
        if (index < 0) return
        val updatedProviders = state.providers.toMutableList()
        val removed = updatedProviders.removeAt(index)
        pendingApiKeys[removed.id] = null
        val (defaultProviderId, defaultModelId) = if (state.defaultProviderId == removed.id) {
            val nextProvider = updatedProviders.firstOrNull { it.enabled }
            nextProvider?.id to nextProvider?.models?.firstOrNull { it.enabled }?.id
        } else {
            state.defaultProviderId to state.defaultModelId
        }
        updateState { copy(providers = updatedProviders, defaultProviderId = defaultProviderId, defaultModelId = defaultModelId) }
        syncProvidersUiFromState()
    }

    private fun testSelectedProviderConnection() {
        val provider = providerList.selectedValue
            ?: state.providers.firstOrNull { it.id == state.defaultProviderId }
            ?: state.providers.firstOrNull()
            ?: return
        val draftKey = if (provider.id in pendingApiKeys) pendingApiKeys[provider.id] else null
        val modelId = if (provider.id == state.defaultProviderId) state.defaultModelId else null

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
            ?: state.providers.indexOfFirst { it.id == state.defaultProviderId }.takeIf { it >= 0 }
            ?: 0
        val provider = state.providers.getOrNull(index) ?: return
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
                            val currentIndex = state.providers.indexOfFirst { it.id == provider.id }.takeIf { it >= 0 } ?: return@onSuccess
                            val updatedProviders = state.providers.toMutableList().apply {
                                set(currentIndex, state.providers[currentIndex].copy(models = mergedModels))
                            }
                            val defaultModelId = if (state.defaultProviderId == provider.id && state.defaultModelId == null) {
                                mergedModels.firstOrNull { it.enabled }?.id
                            } else {
                                state.defaultModelId
                            }
                            updateState { copy(providers = updatedProviders, defaultModelId = defaultModelId) }
                            syncProvidersUiFromState()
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

    private fun syncProvidersUiFromState() {
        val selectedIndex = providerList.selectedIndex
        providerListModel.replaceAll(state.providers)
        if (selectedIndex in 0 until providerListModel.size) {
            providerList.selectedIndex = selectedIndex
        }
        refreshDefaultProviderCombo()
    }

    private fun refreshDefaultProviderCombo() {
        updatingCombos = true
        try {
            val enabledProviders = state.providers.filter { it.enabled }
            val items: Array<AiProviderSettings?> = arrayOf<AiProviderSettings?>(null) + enabledProviders.toTypedArray()
            defaultProviderCombo.model = DefaultComboBoxModel(items)
            val matched = enabledProviders.firstOrNull { it.id == state.defaultProviderId }
            updateState { copy(defaultProviderId = matched?.id) }
            defaultProviderCombo.selectedItem = matched
        } finally {
            updatingCombos = false
        }
        refreshDefaultModelCombo()
    }

    private fun refreshDefaultModelCombo() {
        updatingCombos = true
        try {
            val selectedProvider = state.providers.firstOrNull { it.enabled && it.id == state.defaultProviderId }
            val enabledModels = selectedProvider?.models?.filter { it.enabled }.orEmpty()
            val items: Array<AiModelSettings?> = arrayOf<AiModelSettings?>(null) + enabledModels.toTypedArray()
            defaultModelCombo.model = DefaultComboBoxModel(items)
            val matched = enabledModels.firstOrNull { it.id == state.defaultModelId }
            updateState { copy(defaultModelId = matched?.id) }
            defaultModelCombo.selectedItem = matched
        } finally {
            updatingCombos = false
        }
    }
}
