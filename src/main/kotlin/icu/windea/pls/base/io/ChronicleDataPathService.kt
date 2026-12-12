package icu.windea.pls.base.io

import com.intellij.openapi.components.serviceOrNull
import java.nio.file.Path

/**
 * 备注：这些路径会在访问时确保创建对应的目录或文件。
 */
interface ChronicleDataPathService {
    /** `~/.windea/chronicle` */
    val path: Path

    /** `~/.windea/chronicle/ai-audit` */
    val aiAuditPath: Path
    /** `~/.windea/chronicle/images` */
    val imagesPath: Path
    /** `~/.windea/chronicle/images/_tmp` */
    val imagesTempPath: Path
    /** `~/.windea/chronicle/images/_tool` */
    val imagesToolCachePath: Path
    /** `~/.windea/chronicle/lint-results` */
    val lintResultsPath: Path
    /** `~/.windea/chronicle/external-tools` */
    val externalToolsPath: Path
    /** `~/.windea/chronicle/external-tools/texconv.exe` */
    val texconvExePath: Path

    fun ensureTexconvExePath()

    companion object {
        @JvmStatic
        fun getInstance(): ChronicleDataPathService = serviceOrNull() ?: ChronicleDataPathServiceImpl()
    }
}
