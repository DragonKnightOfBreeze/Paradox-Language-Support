package icu.windea.pls.ai.localisation.model

import com.intellij.openapi.project.Project
import com.intellij.psi.PsiFile
import icu.windea.pls.ai.localisation.prompts.LocalisationAiOperation
import icu.windea.pls.ai.providers.AiModelOptions
import icu.windea.pls.ai.providers.AiProviderOptions
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext
import java.util.concurrent.atomic.AtomicInteger

/**
 * 本地化 AI 批量处理请求模型（协议中立且与持久化设置解耦）。
 */
data class LocalisationAiRequest(
    val operation: LocalisationAiOperation,
    val project: Project,
    val file: PsiFile,
    val contexts: List<ParadoxLocalisationManipulationContext>,
    val providerOptions: AiProviderOptions,
    val modelOptions: AiModelOptions,
    val presetId: String? = null,
    val targetLocale: CwtLocaleConfig? = null,
    val extraInstructions: String? = null,
    val aiOptions: LocalisationAiOptions = LocalisationAiOptions.DEFAULT,
    val requestId: String = nextRequestId(),
) {
    val logPrefix: String get() = "[AI LOC #$requestId]"

    init {
        if (operation == LocalisationAiOperation.TRANSLATE) {
            requireNotNull(targetLocale) { "targetLocale is required for TRANSLATE operation" }
        }
    }

    companion object {
        private val idGenerator = AtomicInteger()

        private fun nextRequestId(): String = idGenerator.incrementAndGet().toString()
    }
}
