package icu.windea.pls.ai.context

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
object LocalisationMetadataContextContributor : AiContextContributor {
    override val id: String = "localisation.metadata"
    override val defaultPriority: Int = 10

    override fun isEnabled(options: AiContextOptions): Boolean = options.includeMetadata

    override fun contribute(request: AiContextRequest): List<AiContextItem> {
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
            if (sourceLocale != null) appendLine("- Source locale: ${sourceLocale.idWithText}")
            if (request.targetLocale != null) appendLine("- Target locale: ${request.targetLocale.idWithText}")
        }.trimEnd()

        return listOf(
            AiContextItem(
                id = id,
                section = AiContextSection.METADATA,
                content = content,
                priority = defaultPriority,
            ),
        )
    }
}
