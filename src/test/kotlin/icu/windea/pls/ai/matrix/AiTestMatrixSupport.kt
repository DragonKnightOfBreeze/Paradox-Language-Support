package icu.windea.pls.ai.matrix

import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiManager
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.fixtures.CodeInsightTestFixture
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import icu.windea.pls.ai.audit.AiAuditOptions
import icu.windea.pls.ai.audit.AiAuditSink
import icu.windea.pls.ai.audit.CompositeAiAuditSink
import icu.windea.pls.ai.audit.ConsoleAiAuditSink
import icu.windea.pls.ai.audit.FileAiAuditSink
import icu.windea.pls.ai.localisation.prompt.LocalisationAiOperation
import icu.windea.pls.ai.localisation.prompt.LocalisationAiRichTextFeature
import icu.windea.pls.ai.provider.AiModelDescriptor
import icu.windea.pls.ai.provider.AiModelSelector
import icu.windea.pls.ai.provider.AiProtocol
import icu.windea.pls.ai.provider.AiProviderOptions
import icu.windea.pls.ai.provider.AiProviderPreset
import icu.windea.pls.ai.provider.AiProviderRegistry
import icu.windea.pls.ai.provider.presets.AiProviderPresets
import icu.windea.pls.ai.settings.AiCredentialManager
import icu.windea.pls.ai.transport.AiHttpTransport
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.core.runSmartReadAction
import icu.windea.pls.lang.manipulation.ParadoxLocalisationFileManipulationService
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext
import icu.windea.pls.lang.util.ParadoxLocaleManager
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.ParadoxRootInfo
import icu.windea.pls.test.ChronicleTestScope
import java.net.InetSocketAddress
import java.nio.file.Path
import java.util.concurrent.Executors

/**
 * 矩阵测试数据集中的单个文件映射声明。
 *
 * @property sourceRelPath 相对于 `src/test/testData` 的源文件路径。
 * @property projectRelPath 复制进测试工程后的相对入口路径。
 */
data class DatasetFileSpec(
    val sourceRelPath: String,
    val projectRelPath: String,
)

/**
 * 与 AI 提供商完全解耦的本地化测试数据集描述符。
 *
 * 新增数据集只需追加此描述符并加入 [AiTestDatasets.all]，即可自动接入全部提供商与协议矩阵。
 */
data class LocalisationAiTestDataset(
    val id: String,
    val rootRelPath: String,
    val configRelPath: String?,
    val gameType: ParadoxGameType,
    val supportFiles: List<DatasetFileSpec>,
    val targetFile: DatasetFileSpec,
    val operation: LocalisationAiOperation,
    val targetLocaleId: String?,
    val sampleLimit: Int,
    val expectedRichTextFeatures: Set<LocalisationAiRichTextFeature>,
) {
    fun resolveTargetLocale(): CwtLocaleConfig? {
        val localeId = targetLocaleId ?: return null
        return runCatching { ParadoxLocaleManager.getLocaleConfig(localeId) }.getOrNull()
            ?: CwtLocaleConfig.resolveFallback()
    }
}

/**
 * 已装载至 IntelliJ 测试工程的数据集运行时快照。
 */
data class LocalisationAiLoadedDataset(
    val dataset: LocalisationAiTestDataset,
    val rootInfo: ParadoxRootInfo,
    val targetFile: ParadoxLocalisationFile,
    val allContexts: List<ParadoxLocalisationManipulationContext>,
) {
    fun sampleContexts(limit: Int = dataset.sampleLimit): List<ParadoxLocalisationManipulationContext> {
        return allContexts.filter { it.needProcess }.take(limit)
    }

    fun allProcessableContexts(): List<ParadoxLocalisationManipulationContext> {
        return allContexts.filter { it.needProcess }
    }
}

/**
 * 内置本地化测试数据集目录。
 */
object AiTestDatasets {
    val STELLARIS_LOCALISATION = LocalisationAiTestDataset(
        id = "stellaris-localisation",
        rootRelPath = "ai/stellaris_localisation",
        configRelPath = "ai/stellaris_localisation/.config",
        gameType = ParadoxGameType.Stellaris,
        supportFiles = listOf(
            DatasetFileSpec(
                sourceRelPath = "ai/stellaris_localisation/common/scripted_variables/coruscant_variables.txt",
                projectRelPath = "common/scripted_variables/coruscant_variables.txt",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/stellaris_localisation/common/game_concepts/coruscant_concepts.txt",
                projectRelPath = "common/game_concepts/coruscant_concepts.txt",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/stellaris_localisation/common/traits/coruscant_traits.txt",
                projectRelPath = "common/traits/coruscant_traits.txt",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/stellaris_localisation/common/edicts/coruscant_edicts.txt",
                projectRelPath = "common/edicts/coruscant_edicts.txt",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/stellaris_localisation/common/buildings/coruscant_buildings.txt",
                projectRelPath = "common/buildings/coruscant_buildings.txt",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/stellaris_localisation/common/pop_jobs/coruscant_jobs.txt",
                projectRelPath = "common/pop_jobs/coruscant_jobs.txt",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/stellaris_localisation/common/ascension_perks/coruscant_perks.txt",
                projectRelPath = "common/ascension_perks/coruscant_perks.txt",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/stellaris_localisation/events/outer_rim_events.txt",
                projectRelPath = "events/outer_rim_events.txt",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/stellaris_localisation/localisation/english/outer_rim_references_l_english.yml",
                projectRelPath = "localisation/english/outer_rim_references_l_english.yml",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/stellaris_localisation/localisation/simp_chinese/outer_rim_references_l_simp_chinese.yml",
                projectRelPath = "localisation/simp_chinese/outer_rim_references_l_simp_chinese.yml",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/stellaris_localisation/localisation/english/outer_rim_l_english.yml",
                projectRelPath = "localisation/english/outer_rim_l_english.yml",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/stellaris_localisation/localisation/japanese/outer_rim_l_japanese.yml",
                projectRelPath = "localisation/japanese/outer_rim_l_japanese.yml",
            ),
        ),
        targetFile = DatasetFileSpec(
            sourceRelPath = "ai/stellaris_localisation/localisation/simp_chinese/outer_rim_l_simp_chinese.yml",
            projectRelPath = "localisation/simp_chinese/outer_rim_l_simp_chinese.yml",
        ),
        operation = LocalisationAiOperation.TRANSLATE,
        targetLocaleId = ParadoxLocaleManager.ID_FALLBACK,
        sampleLimit = 4,
        expectedRichTextFeatures = setOf(
            LocalisationAiRichTextFeature.COLORFUL_TEXT,
            LocalisationAiRichTextFeature.PARAMETER,
            LocalisationAiRichTextFeature.COMMAND,
            LocalisationAiRichTextFeature.ICON,
            LocalisationAiRichTextFeature.CONCEPT_COMMAND,
        ),
    )

    val HOI4_LOCALISATION = LocalisationAiTestDataset(
        id = "hoi4-localisation",
        rootRelPath = "ai/hoi4_localisation",
        configRelPath = "ai/hoi4_localisation/.config",
        gameType = ParadoxGameType.Hoi4,
        supportFiles = listOf(
            DatasetFileSpec(
                sourceRelPath = "ai/hoi4_localisation/common/scripted_variables/empire_variables.txt",
                projectRelPath = "common/scripted_variables/empire_variables.txt",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/hoi4_localisation/common/national_focus/altdorf_focuses.txt",
                projectRelPath = "common/national_focus/altdorf_focuses.txt",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/hoi4_localisation/common/ideas/empire_ideas.txt",
                projectRelPath = "common/ideas/empire_ideas.txt",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/hoi4_localisation/common/decisions/empire_decisions.txt",
                projectRelPath = "common/decisions/empire_decisions.txt",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/hoi4_localisation/common/characters/empire_characters.txt",
                projectRelPath = "common/characters/empire_characters.txt",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/hoi4_localisation/common/country_leader/empire_traits.txt",
                projectRelPath = "common/country_leader/empire_traits.txt",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/hoi4_localisation/common/technologies/empire_techs.txt",
                projectRelPath = "common/technologies/empire_techs.txt",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/hoi4_localisation/events/old_world_events.txt",
                projectRelPath = "events/old_world_events.txt",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/hoi4_localisation/localisation/english/old_world_references_l_english.yml",
                projectRelPath = "localisation/english/old_world_references_l_english.yml",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/hoi4_localisation/localisation/simp_chinese/old_world_references_l_simp_chinese.yml",
                projectRelPath = "localisation/simp_chinese/old_world_references_l_simp_chinese.yml",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/hoi4_localisation/localisation/english/old_world_l_english.yml",
                projectRelPath = "localisation/english/old_world_l_english.yml",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/hoi4_localisation/localisation/japanese/old_world_l_japanese.yml",
                projectRelPath = "localisation/japanese/old_world_l_japanese.yml",
            ),
        ),
        targetFile = DatasetFileSpec(
            sourceRelPath = "ai/hoi4_localisation/localisation/simp_chinese/old_world_l_simp_chinese.yml",
            projectRelPath = "localisation/simp_chinese/old_world_l_simp_chinese.yml",
        ),
        operation = LocalisationAiOperation.TRANSLATE,
        targetLocaleId = ParadoxLocaleManager.ID_FALLBACK,
        sampleLimit = 4,
        expectedRichTextFeatures = setOf(
            LocalisationAiRichTextFeature.COLORFUL_TEXT,
            LocalisationAiRichTextFeature.PARAMETER,
            LocalisationAiRichTextFeature.COMMAND,
            LocalisationAiRichTextFeature.ICON,
        ),
    )

    val VIC3_LOCALISATION = LocalisationAiTestDataset(
        id = "vic3-localisation",
        rootRelPath = "ai/vic3_localisation",
        configRelPath = "ai/vic3_localisation/.config",
        gameType = ParadoxGameType.Vic3,
        supportFiles = listOf(
            DatasetFileSpec(
                sourceRelPath = "ai/vic3_localisation/common/scripted_variables/azeroth_variables.txt",
                projectRelPath = "common/scripted_variables/azeroth_variables.txt",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/vic3_localisation/common/game_concepts/azeroth_concepts.txt",
                projectRelPath = "common/game_concepts/azeroth_concepts.txt",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/vic3_localisation/common/decrees/azeroth_decrees.txt",
                projectRelPath = "common/decrees/azeroth_decrees.txt",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/vic3_localisation/common/laws/azeroth_laws.txt",
                projectRelPath = "common/laws/azeroth_laws.txt",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/vic3_localisation/common/buildings/azeroth_buildings.txt",
                projectRelPath = "common/buildings/azeroth_buildings.txt",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/vic3_localisation/common/institutions/azeroth_institutions.txt",
                projectRelPath = "common/institutions/azeroth_institutions.txt",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/vic3_localisation/common/journal_entries/azeroth_journal_entries.txt",
                projectRelPath = "common/journal_entries/azeroth_journal_entries.txt",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/vic3_localisation/events/azeroth_events.txt",
                projectRelPath = "events/azeroth_events.txt",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/vic3_localisation/localization/english/azeroth_references_l_english.yml",
                projectRelPath = "localization/english/azeroth_references_l_english.yml",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/vic3_localisation/localization/simp_chinese/azeroth_references_l_simp_chinese.yml",
                projectRelPath = "localization/simp_chinese/azeroth_references_l_simp_chinese.yml",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/vic3_localisation/localization/english/azeroth_l_english.yml",
                projectRelPath = "localization/english/azeroth_l_english.yml",
            ),
            DatasetFileSpec(
                sourceRelPath = "ai/vic3_localisation/localization/japanese/azeroth_l_japanese.yml",
                projectRelPath = "localization/japanese/azeroth_l_japanese.yml",
            ),
        ),
        targetFile = DatasetFileSpec(
            sourceRelPath = "ai/vic3_localisation/localization/simp_chinese/azeroth_l_simp_chinese.yml",
            projectRelPath = "localization/simp_chinese/azeroth_l_simp_chinese.yml",
        ),
        operation = LocalisationAiOperation.TRANSLATE,
        targetLocaleId = ParadoxLocaleManager.ID_FALLBACK,
        sampleLimit = 4,
        expectedRichTextFeatures = setOf(
            LocalisationAiRichTextFeature.PARAMETER,
            LocalisationAiRichTextFeature.COMMAND,
            LocalisationAiRichTextFeature.TEXT_FORMAT,
            LocalisationAiRichTextFeature.TEXT_ICON,
        ),
    )

    val all: List<LocalisationAiTestDataset> = listOf(
        STELLARIS_LOCALISATION,
        HOI4_LOCALISATION,
        VIC3_LOCALISATION,
    )
}

/**
 * 与数据集完全解耦的提供商测试矩阵目标描述。
 */
data class AiProviderMatrixTarget(
    val preset: AiProviderPreset,
    val baseUrlEnvNames: List<String> = emptyList(),
    val modelEnvNames: List<String> = emptyList(),
    val defaultOperation: LocalisationAiOperation = LocalisationAiOperation.TRANSLATE,
    val fallbackProbeModelId: String = "chronicle-probe-model",
) {
    val id: String get() = preset.id
    val displayName: String get() = preset.name
    val protocol: AiProtocol get() = preset.protocol

    fun resolveBaseUrl(environment: Map<String, String> = System.getenv()): String {
        for (envName in baseUrlEnvNames) {
            val raw = environment[envName]?.trim()?.takeIf { it.isNotEmpty() } ?: continue
            return normalizeBaseUrl(raw, preset.protocol)
        }
        return preset.defaultBaseUrl
    }

    fun resolveApiKey(environment: Map<String, String> = System.getenv()): String? {
        return AiCredentialManager.resolveEnvApiKey(preset.apiKeyEnvNames, environment)
    }

    fun resolveExplicitModel(environment: Map<String, String> = System.getenv()): String? {
        for (envName in modelEnvNames) {
            val value = environment[envName]?.trim()?.takeIf { it.isNotEmpty() }
            if (value != null) return value
        }
        return null
    }

    fun hasCustomEndpoint(environment: Map<String, String> = System.getenv()): Boolean {
        return baseUrlEnvNames.any { !environment[it]?.trim().isNullOrEmpty() }
    }

    fun toProviderOptions(
        apiKey: String?,
        baseUrl: String = resolveBaseUrl(),
        connectTimeoutMs: Long = 10_000L,
        requestTimeoutMs: Long = 60_000L,
        maxRetries: Int = 1,
    ): AiProviderOptions {
        return AiProviderOptions(
            id = preset.id,
            name = preset.name,
            protocol = preset.protocol,
            baseUrl = baseUrl,
            apiKey = apiKey,
            apiKeyEnvNames = preset.apiKeyEnvNames,
            isAggregator = preset.isAggregator,
            connectTimeoutMs = connectTimeoutMs,
            requestTimeoutMs = requestTimeoutMs,
            maxRetries = maxRetries,
        )
    }

    companion object {
        private fun normalizeBaseUrl(raw: String, protocol: AiProtocol): String {
            val trimmed = raw.trim().trimEnd('/')
            if (protocol == AiProtocol.OLLAMA && !trimmed.contains("://")) {
                return "http://$trimmed"
            }
            return trimmed
        }
    }
}

/**
 * 覆盖全部受支持预设提供商的矩阵目标目录。
 */
object AiProviderMatrixTargets {
    val DEEPSEEK = AiProviderMatrixTarget(
        preset = AiProviderPresets.DEEPSEEK,
        baseUrlEnvNames = listOf("DEEPSEEK_BASE_URL"),
        modelEnvNames = listOf("DEEPSEEK_MODEL"),
        fallbackProbeModelId = "deepseek-chat",
    )

    val GOOGLE = AiProviderMatrixTarget(
        preset = AiProviderPresets.GOOGLE,
        baseUrlEnvNames = listOf("GEMINI_BASE_URL", "GOOGLE_BASE_URL"),
        modelEnvNames = listOf("GEMINI_MODEL", "GOOGLE_MODEL"),
        fallbackProbeModelId = "gemini-2.5-flash",
    )

    val AIHUBMIX = AiProviderMatrixTarget(
        preset = AiProviderPresets.AIHUBMIX,
        baseUrlEnvNames = listOf("AIHUBMIX_BASE_URL"),
        modelEnvNames = listOf("AIHUBMIX_MODEL"),
        fallbackProbeModelId = "gpt-4o-mini",
    )

    val OLLAMA = AiProviderMatrixTarget(
        preset = AiProviderPresets.OLLAMA,
        baseUrlEnvNames = listOf("OLLAMA_BASE_URL", "OLLAMA_HOST"),
        modelEnvNames = listOf("OLLAMA_MODEL"),
        fallbackProbeModelId = "llama3.2:1b",
    )

    val OPENAI = AiProviderMatrixTarget(
        preset = AiProviderPresets.OPENAI,
        baseUrlEnvNames = listOf("OPENAI_BASE_URL"),
        modelEnvNames = listOf("OPENAI_MODEL"),
        fallbackProbeModelId = "gpt-4o-mini",
    )

    val ANTHROPIC = AiProviderMatrixTarget(
        preset = AiProviderPresets.ANTHROPIC,
        baseUrlEnvNames = listOf("ANTHROPIC_BASE_URL"),
        modelEnvNames = listOf("ANTHROPIC_MODEL"),
        defaultOperation = LocalisationAiOperation.POLISH,
        fallbackProbeModelId = "claude-3-5-haiku-latest",
    )

    val OPENROUTER = AiProviderMatrixTarget(
        preset = AiProviderPresets.OPENROUTER,
        baseUrlEnvNames = listOf("OPENROUTER_BASE_URL"),
        modelEnvNames = listOf("OPENROUTER_MODEL"),
        fallbackProbeModelId = "openai/gpt-4o-mini",
    )

    val KIMI = AiProviderMatrixTarget(
        preset = AiProviderPresets.KIMI,
        baseUrlEnvNames = listOf("MOONSHOT_BASE_URL", "KIMI_BASE_URL"),
        modelEnvNames = listOf("MOONSHOT_MODEL", "KIMI_MODEL"),
        fallbackProbeModelId = "moonshot-v1-8k",
    )

    val GLM = AiProviderMatrixTarget(
        preset = AiProviderPresets.GLM,
        baseUrlEnvNames = listOf("ZHIPU_BASE_URL", "GLM_BASE_URL"),
        modelEnvNames = listOf("ZHIPU_MODEL", "GLM_MODEL"),
        fallbackProbeModelId = "glm-4-flash",
    )

    val QWEN = AiProviderMatrixTarget(
        preset = AiProviderPresets.QWEN,
        baseUrlEnvNames = listOf("DASHSCOPE_BASE_URL", "QWEN_BASE_URL"),
        modelEnvNames = listOf("DASHSCOPE_MODEL", "QWEN_MODEL"),
        fallbackProbeModelId = "qwen-turbo",
    )

    val all: List<AiProviderMatrixTarget> = listOf(
        DEEPSEEK,
        GOOGLE,
        AIHUBMIX,
        OLLAMA,
        OPENAI,
        ANTHROPIC,
        OPENROUTER,
        KIMI,
        GLM,
        QWEN,
    )
}

/**
 * 矩阵测试装载与公共断言辅助工具。
 */
object AiTestMatrixSupport {
    const val INVALID_TEST_API_KEY: String = "invalid-chronicle-test-key"

    fun loadDataset(
        fixture: CodeInsightTestFixture,
        scope: ChronicleTestScope,
        dataset: LocalisationAiTestDataset,
    ): LocalisationAiLoadedDataset {
        with(scope) {
            markIntegrationTest()
            markRootDirectory(dataset.rootRelPath)
            val rootPath = Path.of("src/test/testData", dataset.rootRelPath).toAbsolutePath().normalize()
            addAdditionalAllowedRoots(rootPath)
            if (dataset.configRelPath != null) {
                markConfigDirectory(dataset.configRelPath)
            }
            initConfigGroups(fixture.project, dataset.gameType)

            val rootInfo = createRootInfo(dataset.gameType)

            for (support in dataset.supportFiles) {
                copyAndInject(fixture, this, rootInfo, support)
            }

            val targetVf = copyAndInject(fixture, this, rootInfo, dataset.targetFile)

            IndexingTestUtil.waitUntilIndexesAreReady(fixture.project)

            val psiFile = runSmartReadAction {
                PsiManager.getInstance(fixture.project).findFile(targetVf) as? ParadoxLocalisationFile
            } ?: error("Copied file is not a ParadoxLocalisationFile: ${dataset.targetFile.projectRelPath}")

            val allContexts = runSmartReadAction {
                ParadoxLocalisationFileManipulationService.localisations(psiFile)
                    .map { ParadoxLocalisationManipulationContext.create(it) }
                    .toList()
            }

            return LocalisationAiLoadedDataset(
                dataset = dataset,
                rootInfo = rootInfo,
                targetFile = psiFile,
                allContexts = allContexts,
            )
        }
    }

    private fun copyAndInject(
        fixture: CodeInsightTestFixture,
        scope: ChronicleTestScope,
        rootInfo: ParadoxRootInfo,
        spec: DatasetFileSpec,
    ): VirtualFile {
        with(scope) {
            markFileInfo(rootInfo, spec.projectRelPath)
            val vf = fixture.copyFileToProject(spec.sourceRelPath, spec.projectRelPath)
            vf.injectFileInfo(rootInfo, spec.projectRelPath)
            icu.windea.pls.lang.analysis.ParadoxAnalysisInjectionManager.clearMarkedFileInfo()
            return vf
        }
    }

    fun createAuditContext(subDir: String): Pair<AiAuditOptions, AiAuditSink> {
        val outputDir = Path.of("build", "test-results", "ai-audit", subDir).toAbsolutePath().normalize()
        val fileSink = FileAiAuditSink { outputDir }
        val consoleSink = ConsoleAiAuditSink(
            printer = ::println,
            sessionDirectoryResolver = fileSink::resolveSessionDirectory,
        )
        return AiAuditOptions(enabled = true, outputDirectory = outputDir) to CompositeAiAuditSink(listOf(fileSink, consoleSink))
    }

    suspend fun selectFastOrFirstModelId(
        target: AiProviderMatrixTarget,
        providerOptions: AiProviderOptions,
        transport: AiHttpTransport,
        environment: Map<String, String> = System.getenv(),
    ): String {
        target.resolveExplicitModel(environment)?.let { return it }
        val models = AiProviderRegistry.get(target.protocol).listModels(providerOptions, transport)
        return AiModelSelector.DEFAULT.selectFastModel(models, isAggregator = providerOptions.isAggregator)?.id
            ?: models.firstOrNull()?.id
            ?: error("Provider '${target.id}' returned an empty model list and no model override env var was set.")
    }

    fun selectCandidateModelsForOffline(
        models: List<AiModelDescriptor>,
        isAggregator: Boolean = false,
    ): AiModelDescriptor {
        return AiModelSelector.DEFAULT.selectFastModel(models, isAggregator = isAggregator)
            ?: models.firstOrNull()
            ?: error("Offline mock returned empty model list")
    }

    fun assertNoSecretLeaked(text: String?, secret: String, context: String) {
        if (text.isNullOrEmpty() || secret.length < 4) return
        if (text.contains(secret)) {
            throw AssertionError("Secret leaked in $context")
        }
    }

    inline fun <T> withMockServer(
        crossinline handler: (HttpExchange) -> Unit,
        block: (baseUrl: String) -> T,
    ): T {
        val executor = Executors.newCachedThreadPool()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = executor
        server.createContext("/") { exchange -> handler(exchange) }
        server.start()
        return try {
            val baseUrl = "http://127.0.0.1:${server.address.port}/v1"
            block(baseUrl)
        } finally {
            server.stop(0)
            executor.shutdownNow()
        }
    }

    fun respondJson(exchange: HttpExchange, statusCode: Int, jsonBody: String) {
        val bytes = jsonBody.toByteArray(Charsets.UTF_8)
        exchange.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
        exchange.sendResponseHeaders(statusCode, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    fun respondStream(exchange: HttpExchange, protocol: AiProtocol, text: String) {
        val escaped = escapeJson(text)
        when (protocol) {
            AiProtocol.OPENAI -> {
                val payload = buildString {
                    append("data: {\"choices\":[{\"delta\":{\"content\":\"").append(escaped).append("\"}}]}\n\n")
                    append("data: {\"choices\":[{\"delta\":{},\"finish_reason\":\"stop\"}],\"usage\":{\"prompt_tokens\":12,\"completion_tokens\":6,\"total_tokens\":18}}\n\n")
                    append("data: [DONE]\n\n")
                }.toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.add("Content-Type", "text/event-stream; charset=utf-8")
                exchange.sendResponseHeaders(200, payload.size.toLong())
                exchange.responseBody.use { it.write(payload) }
            }
            AiProtocol.ANTHROPIC -> {
                val payload = buildString {
                    append("event: message_start\n")
                    append("data: {\"type\":\"message_start\",\"message\":{\"usage\":{\"input_tokens\":12,\"cache_read_input_tokens\":4}}}\n\n")
                    append("event: content_block_delta\n")
                    append("data: {\"type\":\"content_block_delta\",\"index\":0,\"delta\":{\"type\":\"text_delta\",\"text\":\"").append(escaped).append("\"}}\n\n")
                    append("event: message_delta\n")
                    append("data: {\"type\":\"message_delta\",\"delta\":{\"stop_reason\":\"end_turn\"},\"usage\":{\"output_tokens\":6}}\n\n")
                    append("event: message_stop\n")
                    append("data: {\"type\":\"message_stop\"}\n\n")
                }.toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.add("Content-Type", "text/event-stream; charset=utf-8")
                exchange.sendResponseHeaders(200, payload.size.toLong())
                exchange.responseBody.use { it.write(payload) }
            }
            AiProtocol.GOOGLE -> {
                val payload = buildString {
                    append("data: {\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"").append(escaped)
                        .append("\"}]},\"finishReason\":\"STOP\"}],\"usageMetadata\":{\"promptTokenCount\":12,\"candidatesTokenCount\":6,\"totalTokenCount\":18}}\n\n")
                }.toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.add("Content-Type", "text/event-stream; charset=utf-8")
                exchange.sendResponseHeaders(200, payload.size.toLong())
                exchange.responseBody.use { it.write(payload) }
            }
            AiProtocol.OLLAMA -> {
                val payload = buildString {
                    append("{\"message\":{\"role\":\"assistant\",\"content\":\"").append(escaped).append("\"},\"done\":false}\n")
                    append("{\"message\":{\"role\":\"assistant\",\"content\":\"\"},\"done\":true,\"done_reason\":\"stop\",\"prompt_eval_count\":12,\"eval_count\":6}\n")
                }.toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.add("Content-Type", "application/x-ndjson; charset=utf-8")
                exchange.sendResponseHeaders(200, payload.size.toLong())
                exchange.responseBody.use { it.write(payload) }
            }
        }
    }

    fun modelsPayloadFor(protocol: AiProtocol, targetId: String): String {
        return when (protocol) {
            AiProtocol.OPENAI -> when (targetId) {
                "deepseek" -> """{"data":[{"id":"deepseek-reasoner"},{"id":"deepseek-chat"}]}"""
                "openrouter" -> """{"data":[{"id":"anthropic/claude-haiku-4-5"},{"id":"openai/gpt-4.1"},{"id":"openai/gpt-4o-mini"},{"id":"openai/gpt-5-nano"}]}"""
                "aihubmix" -> """{"data":[{"id":"claude-haiku-4-5"},{"id":"gpt-4o-mini"},{"id":"deepseek-reasoner"},{"id":"deepseek-chat"}]}"""
                else -> """{"data":[{"id":"$targetId-pro"},{"id":"$targetId-mini"}]}"""
            }
            AiProtocol.ANTHROPIC -> """{"data":[{"id":"claude-sonnet-4-5","display_name":"Claude Sonnet 4.5"},{"id":"claude-haiku-4-5","display_name":"Claude Haiku 4.5"}]}"""
            AiProtocol.GOOGLE -> """{"models":[{"name":"models/gemini-2.5-pro","displayName":"Gemini 2.5 Pro"},{"name":"models/gemini-2.5-flash","displayName":"Gemini 2.5 Flash"},{"name":"models/gemini-2.5-flash-image","displayName":"Gemini 2.5 Flash Image"}]}"""
            AiProtocol.OLLAMA -> """{"models":[{"name":"qwen3:8b"},{"name":"llama3.2:1b-mini"}]}"""
        }
    }

    fun escapeJson(text: String): String {
        return buildString(text.length + 8) {
            for (ch in text) {
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(ch)
                }
            }
        }
    }
}
