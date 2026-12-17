package icu.windea.pls.images.supports

import icu.windea.pls.core.util.io.ImageIoService
import icu.windea.pls.images.ImageSupport
import icu.windea.pls.integrations.images.ImageToolProvider
import icu.windea.pls.integrations.images.ImageToolService
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Path
import javax.imageio.ImageIO

/**
 * 基于外部工具实现的图片支持。
 *
 * @see ImageIO
 * @see ImageIoService
 * @see ImageToolProvider
 * @see ImageToolService
 */
class ToolBasedImageSupport : ImageSupport {
    /** @see ImageToolService.convertImageFormat */
    override suspend fun convertImageFormat(inputStream: InputStream, outputStream: OutputStream, sourceFormat: String, targetFormat: String): Boolean {
        // 3.0.5 fast return if necessary
        if (ImageIoService.copyIfSameFormat(inputStream, outputStream, sourceFormat, targetFormat)) return true
        // implementation
        return ImageToolService.getInstance().convertImageFormat(inputStream, outputStream, sourceFormat, targetFormat)
    }

    /** @see ImageToolService.convertImageFormat */
    override suspend fun convertImageFormat(path: Path, targetPath: Path, sourceFormat: String, targetFormat: String): Boolean {
        // 3.0.5 fast return if necessary
        if (ImageIoService.copyIfSameFormat(path, targetPath, sourceFormat, targetFormat)) return true
        // implementation
        // NOTE 3.1.1 保留扩展名的 `.part` 临时文件构造（已复用 `String.convertPath`）与原子移动/失败清理已统一上收到 `ImageService.doConvertImageFormat`，
        // 此处同步移除文件末顶级扩展 `siblingTempPathWithExtension`，使 EP 实现保持无状态纯转换职责
        return ImageToolService.getInstance().convertImageFormat(path, targetPath, sourceFormat, targetFormat)
    }
}
