package icu.windea.pls.ai.settings

import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.application.asContextElement
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.ui.ValidationInfo
import com.intellij.ui.CheckBoxList
import com.intellij.ui.CollectionListModel
import com.intellij.ui.ColoredListCellRenderer
import com.intellij.ui.DocumentAdapter
import com.intellij.ui.SearchTextField
import com.intellij.ui.SimpleTextAttributes
import com.intellij.ui.ToolbarDecorator
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBList
import com.intellij.ui.components.JBPasswordField
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.intellij.ui.components.JBTextField
import com.intellij.ui.dsl.builder.*
import com.intellij.ui.dsl.listCellRenderer.*
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.ai.ChronicleAiBundle
import icu.windea.pls.ai.providers.AiModelDescriptor
import icu.windea.pls.ai.providers.AiModelSelector
import icu.windea.pls.ai.providers.AiProtocol
import icu.windea.pls.ai.providers.AiProviderPreset
import icu.windea.pls.ai.providers.AiProviderPresetRegistry
import icu.windea.pls.ai.providers.AiProviderRegistry
import icu.windea.pls.ai.providers.AiThinkingLevel
import icu.windea.pls.core.data.JsonService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Dimension
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.JList
import javax.swing.event.DocumentEvent

/**
 * 新建或编辑单个 AI 服务提供商的对话框。
 *
 * 支持内置预设模板导入、自定义协议配置、异步 `PasswordSafe` 密钥加载、
 * 内联异步“测试连接”与“拉取模型”以及模型与高级参数编辑。
 */
class AiProviderDialog(
    initialProvider: AiProviderSettings,
    initialDraftApiKey: String?,
    private val existingIds: Set<String>,
    private val isNew: Boolean,
) : DialogWrapper(null) {
    private var currentPresetId: String? = initialProvider.presetId
    private var currentIsAggregator: Boolean = initialProvider.effectiveIsAggregator()
    private val idField = JBTextField(initialProvider.id)
    private val nameField = JBTextField(initialProvider.name)
    private val enabledCheckBox = JBCheckBox(ChronicleAiBundle.message("settings.ai.provider.dialog.enabled"), initialProvider.enabled)
    private val protocolCombo = ComboBox(AiProtocol.entries.toTypedArray()).apply {
        selectedItem = initialProvider.protocol
    }
    private val baseUrlField = JBTextField(initialProvider.baseUrl)
    private val apiKeyField = JBPasswordField().apply {
        emptyText.text = ChronicleAiBundle.message("settings.ai.provider.dialog.apiKey.placeholder")
        if (!initialDraftApiKey.isNullOrEmpty()) {
            text = initialDraftApiKey
        }
    }
    private val preferEnvCheckBox = JBCheckBox(
        ChronicleAiBundle.message("settings.ai.provider.dialog.preferEnv"),
        initialProvider.preferEnvApiKey,
    )
    private val envNamesField = JBTextField(initialProvider.apiKeyEnvNames.joinToString(", "))
    private val headersArea = JBTextArea(formatHeaders(initialProvider.customHeaders), 3, 40)
    private val extraBodyArea = JBTextArea(initialProvider.extraBodyJson.orEmpty(), 3, 40)
    private val connectTimeoutField = JBTextField(initialProvider.connectTimeoutMs?.toString().orEmpty())
    private val requestTimeoutField = JBTextField(initialProvider.requestTimeoutMs?.toString().orEmpty())
    private val maxRetriesField = JBTextField(initialProvider.maxRetries?.toString().orEmpty())

    private val modelListModel = CollectionListModel(initialProvider.models.toMutableList())
    private val modelList = JBList(modelListModel).apply {
        cellRenderer = object : ColoredListCellRenderer<AiModelSettings>() {
            override fun customizeCellRenderer(
                list: JList<out AiModelSettings>,
                value: AiModelSettings?,
                index: Int,
                selected: Boolean,
                hasFocus: Boolean,
            ) {
                if (value == null) return
                append(value.effectiveDisplayName())
                if (value.displayName.isNotBlank() && value.displayName != value.id) {
                    append(" (${value.id})", SimpleTextAttributes.GRAYED_ATTRIBUTES)
                }
                if (!value.enabled) {
                    append(" [disabled]", SimpleTextAttributes.GRAYED_ITALIC_ATTRIBUTES)
                }
                if (value.supportsThinking || value.thinkingLevel != AiThinkingLevel.AUTO) {
                    val levelTag = value.thinkingLevel.takeIf { it != AiThinkingLevel.AUTO }?.name?.lowercase()
                    val label = if (levelTag != null) " [thinking: $levelTag]" else " [thinking]"
                    append(label, SimpleTextAttributes.GRAYED_ATTRIBUTES)
                }
            }
        }
        emptyText.text = ChronicleAiBundle.message("settings.ai.provider.dialog.models.empty")
        addMouseListener(
            object : MouseAdapter() {
                override fun mouseClicked(e: MouseEvent) {
                    if (e.clickCount == 2) editSelectedModel()
                }
            },
        )
    }

    private val statusLabel = JBLabel("")
    private lateinit var testButton: JButton
    private lateinit var fetchButton: JButton
    private var activeAsyncJob: Job? = null
    private var apiKeyLoadedFromSafe: String? = null
    private var apiKeyTouched: Boolean = !initialDraftApiKey.isNullOrEmpty()

    var resultProvider: AiProviderSettings = initialProvider
        private set
    var resultApiKey: String? = initialDraftApiKey
        private set
    var apiKeyModified: Boolean = false
        private set

    init {
        title = ChronicleAiBundle.message(
            if (isNew) "settings.ai.provider.dialog.addTitle" else "settings.ai.provider.dialog.editTitle",
        )
        init()
        if (!isNew && initialDraftApiKey == null && initialProvider.id.isNotBlank()) {
            loadExistingApiKeyAsync(initialProvider.id)
        }
    }

    override fun createCenterPanel(): JComponent {
        val panel = panel {
            if (isNew) {
                row(ChronicleAiBundle.message("settings.ai.provider.dialog.preset")) {
                    val items: List<AiProviderPreset?> = listOf(null) + AiProviderPresetRegistry.entries
                    val initialPreset = currentPresetId?.let { AiProviderPresetRegistry.findById(it) }
                    comboBox(
                        items,
                        textListCellRenderer { preset ->
                            preset?.name ?: ChronicleAiBundle.message("settings.ai.provider.dialog.preset.custom")
                        },
                    ).applyToComponent {
                        selectedItem = initialPreset
                        addActionListener {
                            val selected = selectedItem as? AiProviderPreset
                            applyPresetTemplate(selected)
                        }
                    }.align(AlignX.FILL)
                }
            }

            row(ChronicleAiBundle.message("settings.ai.provider.dialog.id")) {
                cell(idField).columns(COLUMNS_MEDIUM).align(AlignX.FILL).applyToComponent {
                    isEditable = isNew
                }
                cell(enabledCheckBox)
            }
            row(ChronicleAiBundle.message("settings.ai.provider.dialog.name")) {
                cell(nameField).columns(COLUMNS_LARGE).align(AlignX.FILL)
            }
            row(ChronicleAiBundle.message("settings.ai.provider.dialog.protocol")) {
                cell(protocolCombo).align(AlignX.FILL)
            }
            row(ChronicleAiBundle.message("settings.ai.provider.dialog.baseUrl")) {
                cell(baseUrlField).columns(COLUMNS_LARGE).align(AlignX.FILL)
            }
            row(ChronicleAiBundle.message("settings.ai.provider.dialog.apiKey")) {
                cell(apiKeyField).columns(COLUMNS_LARGE).align(AlignX.FILL).applyToComponent {
                    document.addDocumentListener(
                        object : DocumentAdapter() {
                            override fun textChanged(e: DocumentEvent) {
                                apiKeyTouched = true
                            }
                        },
                    )
                }
            }
            row {
                cell(preferEnvCheckBox)
            }
            row(ChronicleAiBundle.message("settings.ai.provider.dialog.envNames")) {
                cell(envNamesField).columns(COLUMNS_LARGE).align(AlignX.FILL)
                    .comment(ChronicleAiBundle.message("settings.ai.provider.dialog.envNames.comment"))
            }

            group(ChronicleAiBundle.message("settings.ai.provider.dialog.models")) {
                row {
                    val decorator = ToolbarDecorator.createDecorator(modelList)
                        .setAddAction { addManualModel() }
                        .setEditAction { editSelectedModel() }
                        .setRemoveAction { removeSelectedModel() }
                    val decorated = decorator.createPanel().apply {
                        preferredSize = Dimension(520, 140)
                    }
                    cell(decorated).align(Align.FILL)
                }.resizableRow()

                row {
                    fetchButton = button(ChronicleAiBundle.message("settings.ai.providers.fetchModels")) {
                        triggerFetchModels()
                    }.component
                    testButton = button(ChronicleAiBundle.message("settings.ai.providers.testConnection")) {
                        triggerTestConnection()
                    }.component
                    cell(statusLabel).align(AlignX.FILL)
                }
            }

            collapsibleGroup(ChronicleAiBundle.message("settings.ai.provider.dialog.advanced")) {
                row(ChronicleAiBundle.message("settings.ai.provider.dialog.customHeaders")) {
                    cell(JBScrollPane(headersArea)).align(AlignX.FILL)
                        .comment(ChronicleAiBundle.message("settings.ai.provider.dialog.customHeaders.comment"))
                }
                row(ChronicleAiBundle.message("settings.ai.provider.dialog.extraBody")) {
                    cell(JBScrollPane(extraBodyArea)).align(AlignX.FILL)
                        .comment(ChronicleAiBundle.message("settings.ai.provider.dialog.extraBody.comment"))
                }
                row(ChronicleAiBundle.message("settings.ai.provider.dialog.connectTimeout")) {
                    cell(connectTimeoutField).columns(COLUMNS_SHORT)
                }
                row(ChronicleAiBundle.message("settings.ai.provider.dialog.requestTimeout")) {
                    cell(requestTimeoutField).columns(COLUMNS_SHORT)
                }
                row(ChronicleAiBundle.message("settings.ai.provider.dialog.maxRetries")) {
                    cell(maxRetriesField).columns(COLUMNS_SHORT)
                }
            }.apply { expanded = false }
        }
        panel.preferredSize = Dimension(620, 620)
        return panel
    }

    override fun doValidate(): ValidationInfo? {
        val id = idField.text.trim()
        if (id.isEmpty()) {
            return ValidationInfo(ChronicleAiBundle.message("settings.ai.provider.dialog.validation.idEmpty"), idField)
        }
        if (isNew && id in existingIds) {
            return ValidationInfo(ChronicleAiBundle.message("settings.ai.provider.dialog.validation.idDuplicate"), idField)
        }
        val baseUrl = baseUrlField.text.trim()
        if (!baseUrl.startsWith("http://") && !baseUrl.startsWith("https://")) {
            return ValidationInfo(ChronicleAiBundle.message("settings.ai.provider.dialog.validation.baseUrlInvalid"), baseUrlField)
        }
        val extraBody = extraBodyArea.text.trim()
        if (extraBody.isNotEmpty() && JsonService.readObjectOrNull(extraBody) == null) {
            return ValidationInfo(ChronicleAiBundle.message("settings.ai.provider.dialog.validation.extraBodyInvalid"), extraBodyArea)
        }
        return null
    }

    override fun doOKAction() {
        activeAsyncJob?.cancel()
        val provider = buildDraftProvider()
        val currentKey = String(apiKeyField.password).trim().takeIf { it.isNotEmpty() }
        apiKeyModified = if (isNew) {
            currentKey != null
        } else {
            apiKeyTouched && currentKey != apiKeyLoadedFromSafe
        }
        resultProvider = provider
        resultApiKey = currentKey
        super.doOKAction()
    }

    override fun dispose() {
        activeAsyncJob?.cancel()
        super.dispose()
    }

    override fun getDimensionServiceKey(): String = "Chronicle.AiProviderDialog"

    private fun applyPresetTemplate(preset: AiProviderPreset?) {
        if (preset == null) {
            currentPresetId = null
            currentIsAggregator = false
            return
        }
        currentPresetId = preset.id
        currentIsAggregator = preset.isAggregator
        idField.text = generateUniqueId(preset.id, existingIds)
        nameField.text = preset.name
        protocolCombo.selectedItem = preset.protocol
        baseUrlField.text = preset.defaultBaseUrl
        envNamesField.text = preset.apiKeyEnvNames.joinToString(", ")
    }

    private fun loadExistingApiKeyAsync(providerId: String) {
        ChronicleFacade.getCoroutineScope().launch {
            val loaded = AiCredentialManager.getApiKey(providerId)
            val modality = ModalityState.stateForComponent(rootPane)
            withContext(Dispatchers.EDT + modality.asContextElement()) {
                if (isDisposed) return@withContext
                apiKeyLoadedFromSafe = loaded
                if (!apiKeyTouched && !loaded.isNullOrEmpty()) {
                    apiKeyField.text = loaded
                    apiKeyTouched = false
                }
            }
        }
    }

    private fun triggerFetchModels() {
        val draft = buildDraftProvider()
        val draftKey = String(apiKeyField.password).trim().takeIf { it.isNotEmpty() }
        activeAsyncJob?.cancel()
        setAsyncBusy(true, ChronicleAiBundle.message("settings.ai.providers.fetching"))

        activeAsyncJob = ChronicleFacade.getCoroutineScope().launch {
            val outcome = runCatching {
                AiSettingsOperations.fetchModels(draft, draftKey)
            }
            val modality = ModalityState.stateForComponent(rootPane)
            withContext(Dispatchers.EDT + modality.asContextElement()) {
                if (isDisposed) return@withContext
                setAsyncBusy(false)
                outcome.onSuccess { fetched ->
                    statusLabel.text = ChronicleAiBundle.message("settings.ai.providers.fetchSuccess", fetched.size)
                    if (fetched.isNotEmpty()) {
                        val existingIdsSet = modelListModel.items.mapTo(hashSetOf()) { it.id }
                        val picker = AiFetchModelsDialog(fetched, existingIdsSet, isAggregator = draft.effectiveIsAggregator())
                        if (picker.showAndGet()) {
                            for (chosen in picker.selectedModels) {
                                if (chosen.id !in existingIdsSet) {
                                    modelListModel.add(AiModelSettings.fromDescriptor(chosen, enabled = true))
                                    existingIdsSet += chosen.id
                                }
                            }
                        }
                    }
                }.onFailure { err ->
                    statusLabel.text = AiSettingsOperations.sanitizeErrorMessage(err, listOf(draftKey))
                }
            }
        }
    }

    private fun triggerTestConnection() {
        val draft = buildDraftProvider()
        val draftKey = String(apiKeyField.password).trim().takeIf { it.isNotEmpty() }
        val selectedModelId = modelList.selectedValue?.id
        activeAsyncJob?.cancel()
        setAsyncBusy(true, ChronicleAiBundle.message("settings.ai.providers.testing"))

        activeAsyncJob = ChronicleFacade.getCoroutineScope().launch {
            val result = AiSettingsOperations.testConnection(draft, draftKey, selectedModelId)
            val modality = ModalityState.stateForComponent(rootPane)
            withContext(Dispatchers.EDT + modality.asContextElement()) {
                if (isDisposed) return@withContext
                setAsyncBusy(false)
                statusLabel.text = result.message
            }
        }
    }

    private fun setAsyncBusy(busy: Boolean, message: String? = null) {
        fetchButton.isEnabled = !busy
        testButton.isEnabled = !busy
        if (message != null) {
            statusLabel.text = message
        }
    }

    private fun addManualModel() {
        val id = Messages.showInputDialog(
            rootPane,
            ChronicleAiBundle.message("settings.ai.provider.dialog.models.manualPrompt"),
            ChronicleAiBundle.message("settings.ai.provider.dialog.models.manualTitle"),
            null,
        )?.trim()
        if (id.isNullOrEmpty()) return
        if (modelListModel.items.none { it.id == id }) {
            val protocol = (protocolCombo.selectedItem as? AiProtocol) ?: AiProtocol.OPENAI
            val inferred = AiProviderRegistry.get(protocol).inferModelDescriptor(id = id)
            modelListModel.add(AiModelSettings.fromDescriptor(inferred, enabled = true))
        }
    }

    private fun editSelectedModel() {
        val index = modelList.selectedIndex
        if (index < 0) return
        val current = modelListModel.getElementAt(index)
        val dialog = AiModelDialog(current)
        if (dialog.showAndGet()) {
            modelListModel.setElementAt(dialog.resultModel, index)
        }
    }

    private fun removeSelectedModel() {
        val index = modelList.selectedIndex
        if (index >= 0) {
            modelListModel.remove(index)
        }
    }

    private fun buildDraftProvider(): AiProviderSettings {
        val id = idField.text.trim()
        val name = nameField.text.trim().ifEmpty { id }
        val protocol = (protocolCombo.selectedItem as? AiProtocol) ?: AiProtocol.OPENAI
        val envNames = envNamesField.text.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        return AiProviderSettings(
            id = id,
            name = name,
            enabled = enabledCheckBox.isSelected,
            protocol = protocol,
            baseUrl = baseUrlField.text.trim(),
            presetId = currentPresetId,
            isAggregator = currentIsAggregator,
            preferEnvApiKey = preferEnvCheckBox.isSelected,
            apiKeyEnvNames = envNames,
            customHeaders = parseHeaders(headersArea.text),
            extraBodyJson = extraBodyArea.text.trim().takeIf { it.isNotEmpty() },
            connectTimeoutMs = connectTimeoutField.text.trim().toLongOrNull(),
            requestTimeoutMs = requestTimeoutField.text.trim().toLongOrNull(),
            maxRetries = maxRetriesField.text.trim().toIntOrNull(),
            models = modelListModel.items.toList(),
        )
    }

    companion object {
        fun generateUniqueId(baseId: String, existingIds: Set<String>): String {
            if (baseId !in existingIds) return baseId
            var index = 2
            while ("$baseId-$index" in existingIds) {
                index++
            }
            return "$baseId-$index"
        }

        internal fun formatHeaders(headers: Map<String, String>): String {
            return headers.entries.joinToString("\n") { "${it.key}: ${it.value}" }
        }

        internal fun parseHeaders(text: String): Map<String, String> {
            val result = linkedMapOf<String, String>()
            for (line in text.lines()) {
                val trimmed = line.trim()
                if (trimmed.isEmpty()) continue
                val idx = trimmed.indexOf(':')
                if (idx <= 0) continue
                val k = trimmed.substring(0, idx).trim()
                val v = trimmed.substring(idx + 1).trim()
                if (k.isNotEmpty()) result[k] = v
            }
            return result
        }
    }
}

/**
 * 单个模型参数编辑对话框。
 */
class AiModelDialog(private val initialModel: AiModelSettings) : DialogWrapper(null) {
    private val idField = JBTextField(initialModel.id)
    private val displayNameField = JBTextField(initialModel.displayName)
    private val enabledCheckBox = JBCheckBox(ChronicleAiBundle.message("settings.ai.model.dialog.enabled"), initialModel.enabled)
    private val thinkingCheckBox = JBCheckBox(ChronicleAiBundle.message("settings.ai.model.dialog.supportsThinking"), initialModel.supportsThinking)
    private val thinkingLevelCombo = ComboBox(AiThinkingLevel.entries.toTypedArray()).apply {
        selectedItem = initialModel.thinkingLevel
        renderer = textListCellRenderer { it?.displayName ?: "" }
    }
    private val temperatureField = JBTextField(initialModel.temperature?.toString().orEmpty())
    private val maxTokensField = JBTextField(initialModel.maxTokens?.toString().orEmpty())
    private val headersArea = JBTextArea(AiProviderDialog.formatHeaders(initialModel.customHeaders), 3, 36)
    private val extraBodyArea = JBTextArea(initialModel.extraBodyJson.orEmpty(), 3, 36)

    var resultModel: AiModelSettings = initialModel
        private set

    init {
        title = ChronicleAiBundle.message("settings.ai.model.dialog.title")
        init()
    }

    override fun createCenterPanel(): JComponent {
        val panel = panel {
            row(ChronicleAiBundle.message("settings.ai.model.dialog.id")) {
                cell(idField).columns(COLUMNS_LARGE).align(AlignX.FILL)
            }
            row(ChronicleAiBundle.message("settings.ai.model.dialog.displayName")) {
                cell(displayNameField).columns(COLUMNS_LARGE).align(AlignX.FILL)
            }
            row {
                cell(enabledCheckBox)
                cell(thinkingCheckBox)
            }
            row(ChronicleAiBundle.message("settings.ai.model.dialog.thinkingLevel")) {
                cell(thinkingLevelCombo)
            }
            row(ChronicleAiBundle.message("settings.ai.model.dialog.temperature")) {
                cell(temperatureField).columns(COLUMNS_SHORT)
            }
            row(ChronicleAiBundle.message("settings.ai.model.dialog.maxTokens")) {
                cell(maxTokensField).columns(COLUMNS_SHORT)
            }
            row(ChronicleAiBundle.message("settings.ai.model.dialog.customHeaders")) {
                cell(JBScrollPane(headersArea)).align(AlignX.FILL)
            }
            row(ChronicleAiBundle.message("settings.ai.model.dialog.extraBody")) {
                cell(JBScrollPane(extraBodyArea)).align(AlignX.FILL)
            }
        }
        panel.preferredSize = Dimension(460, 380)
        return panel
    }

    override fun doValidate(): ValidationInfo? {
        if (idField.text.trim().isEmpty()) {
            return ValidationInfo("Model ID must not be empty", idField)
        }
        val extraBody = extraBodyArea.text.trim()
        if (extraBody.isNotEmpty() && JsonService.readObjectOrNull(extraBody) == null) {
            return ValidationInfo(ChronicleAiBundle.message("settings.ai.provider.dialog.validation.extraBodyInvalid"), extraBodyArea)
        }
        return null
    }

    override fun doOKAction() {
        resultModel = initialModel.copy(
            id = idField.text.trim(),
            displayName = displayNameField.text.trim(),
            enabled = enabledCheckBox.isSelected,
            supportsThinking = thinkingCheckBox.isSelected,
            thinkingLevel = (thinkingLevelCombo.selectedItem as? AiThinkingLevel) ?: AiThinkingLevel.AUTO,
            temperature = temperatureField.text.trim().toDoubleOrNull(),
            maxTokens = maxTokensField.text.trim().toIntOrNull(),
            customHeaders = AiProviderDialog.parseHeaders(headersArea.text),
            extraBodyJson = extraBodyArea.text.trim().takeIf { it.isNotEmpty() },
        )
        super.doOKAction()
    }
}

/**
 * 远端模型列表搜索筛选与批量勾选添加对话框。
 */
@Suppress("CanBeParameter")
class AiFetchModelsDialog(
    private val allModels: List<AiModelDescriptor>,
    private val alreadyConfiguredIds: Set<String>,
    private val isAggregator: Boolean = false,
) : DialogWrapper(null) {
    private val searchField = SearchTextField(false)
    private val checkBoxList = CheckBoxList<AiModelDescriptor>()
    private val selectedMap = linkedMapOf<String, AiModelDescriptor>()

    val selectedModels: List<AiModelDescriptor>
        get() = selectedMap.values.toList()

    init {
        title = ChronicleAiBundle.message("settings.ai.provider.dialog.models.pickerTitle")
        for (descriptor in allModels) {
            if (descriptor.id in alreadyConfiguredIds) {
                selectedMap[descriptor.id] = descriptor
            }
        }
        checkBoxList.setCheckBoxListListener { index, value ->
            val item = checkBoxList.getItemAt(index) ?: return@setCheckBoxListListener
            if (value) {
                selectedMap[item.id] = item
            } else {
                selectedMap.remove(item.id)
            }
        }
        searchField.addDocumentListener(
            object : DocumentAdapter() {
                override fun textChanged(e: DocumentEvent) {
                    refreshList(searchField.text)
                }
            },
        )
        refreshList("")
        init()
    }

    override fun createCenterPanel(): JComponent {
        val fastModel = AiModelSelector.DEFAULT.selectFastModel(allModels, isAggregator = isAggregator)
        val panel = panel {
            if (fastModel != null) {
                row {
                    comment(ChronicleAiBundle.message("settings.ai.provider.dialog.models.fastHint", fastModel.id))
                }
            }
            row(ChronicleAiBundle.message("settings.ai.provider.dialog.models.filter")) {
                cell(searchField).align(AlignX.FILL)
            }
            row {
                cell(JBScrollPane(checkBoxList)).align(Align.FILL)
            }.resizableRow()
        }
        panel.preferredSize = Dimension(480, 380)
        return panel
    }

    private fun refreshList(query: String) {
        val filter = query.trim().lowercase()
        checkBoxList.clear()
        val filtered = if (filter.isEmpty()) {
            allModels
        } else {
            allModels.filter {
                it.id.lowercase().contains(filter) || it.displayName.lowercase().contains(filter)
            }
        }
        for (item in filtered) {
            val label = if (item.displayName != item.id && item.displayName.isNotBlank()) {
                "${item.displayName} (${item.id})"
            } else {
                item.id
            }
            checkBoxList.addItem(item, label, item.id in selectedMap)
        }
    }
}
