package icu.windea.pls.ai.localisation.context.contributors

import icu.windea.pls.ai.context.AiContextItem
import icu.windea.pls.ai.localisation.context.LocalisationAiContextContributor
import icu.windea.pls.ai.localisation.context.LocalisationAiContextOptions
import icu.windea.pls.ai.localisation.context.LocalisationAiContextRequest
import icu.windea.pls.ai.localisation.context.LocalisationAiContextSections
import icu.windea.pls.core.castOrNull
import icu.windea.pls.lang.fileInfo
import icu.windea.pls.lang.selectFile
import icu.windea.pls.lang.selectGameType
import icu.windea.pls.lang.selectLocale
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.ParadoxRootInfo

/**
 * 注入游戏类型、模组名称、文件路径与源/目标语言环境等基础元信息。
 */
class LocalisationMetadataContextContributor : LocalisationAiContextContributor() {
    override val id: String = "localisation.metadata"
    override val defaultPriority: Int = 10

    override fun isEnabled(options: LocalisationAiContextOptions): Boolean = options.includeMetadata

    override fun contribute(request: LocalisationAiContextRequest): List<AiContextItem> {
        val file = request.file
        val gameType = selectGameType(file) ?: ParadoxGameType.getDefault()
        val fileInfo = selectFile(file)?.fileInfo
        val modName = fileInfo?.rootInfo?.castOrNull<ParadoxRootInfo.Mod>()?.name?.takeIf { it.isNotBlank() }
        val filePath = fileInfo?.path?.path?.takeIf { it.isNotBlank() } ?: file.virtualFile?.name ?: file.name
        val sourceLocale = selectLocale(file)

        val content = buildString {
            appendLine("File metadata:")
            appendLine("- Game: ${gameType.title} (${gameType.id})")
            if (modName != null) appendLine("- Mod: $modName")
            if (filePath.isNotBlank()) appendLine("- File path: $filePath")
            if (sourceLocale != null) appendLine("- Source locale: ${sourceLocale.presentableText}")
            if (request.targetLocale != null) appendLine("- Target locale: ${request.targetLocale.presentableText}")
        }.trimEnd()

        return listOf(
            AiContextItem(
                id = id,
                section = LocalisationAiContextSections.METADATA,
                content = content,
                priority = defaultPriority,
            ),
        )
    }

    companion object {
        @JvmField
        val DEFAULT: LocalisationMetadataContextContributor = LocalisationMetadataContextContributor()
    }
}
