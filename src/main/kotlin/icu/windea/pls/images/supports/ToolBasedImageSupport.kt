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
        // NOTE 3.1.1 `.part` 临时文件、原子移动落位及失败静默清理已统一上收到 `ImageService.doConvertImageFormat`，此处保持无状态纯转换实现
        return ImageToolService.getInstance().convertImageFormat(path, targetPath, sourceFormat, targetFormat)
    }
}
