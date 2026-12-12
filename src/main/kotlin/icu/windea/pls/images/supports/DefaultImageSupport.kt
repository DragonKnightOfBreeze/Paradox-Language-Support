package icu.windea.pls.images.supports

import icu.windea.pls.core.util.io.ImageIoService
import icu.windea.pls.core.util.io.deleteQuietly
import icu.windea.pls.core.util.io.moveToAtomically
import icu.windea.pls.images.ImageSupport
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Path
import java.util.UUID
import javax.imageio.ImageIO

/**
 * 基于 [TwelveMonkeys ImageIO](https://github.com/haraldk/TwelveMonkeys) 实现的图片支持。
 *
 * 注意：存在一些限制。例如，不支持写入 DDS 图片，不支持转换为 DDS 图片，也不支持部分新版的 DDS 扩展格式（如 BC6H/BC7）。
 *
 * @see ImageIO
 * @see ImageIoService
 */
class DefaultImageSupport : ImageSupport {
    override suspend fun convertImageFormat(inputStream: InputStream, outputStream: OutputStream, sourceFormat: String, targetFormat: String): Boolean {
        // 3.0.5 fast return if necessary
        if (ImageIoService.copyIfSameFormat(inputStream, outputStream, sourceFormat, targetFormat)) return true
        // implementation
        ImageIoService.convertImageFormat(inputStream, outputStream, targetFormat)
        return true
    }

    override suspend fun convertImageFormat(path: Path, targetPath: Path, sourceFormat: String, targetFormat: String): Boolean {
        // 3.0.5 fast return if necessary
        if (ImageIoService.copyIfSameFormat(path, targetPath, sourceFormat, targetFormat)) return true
        // implementation
        // 先写入同目录临时文件，成功后再原子落位，避免转换失败时破坏已存在的有效目标文件
        val partPath = targetPath.resolveSibling("${targetPath.fileName}.${UUID.randomUUID()}.part")
        try {
            ImageIoService.convertImageFormat(path, partPath, targetFormat)
            partPath.moveToAtomically(targetPath)
            return true
        } finally {
            partPath.deleteQuietly()
        }
    }
}
