package icu.windea.pls.images.supports

import icu.windea.pls.core.util.io.ImageIoService
import icu.windea.pls.core.util.io.deleteQuietly
import icu.windea.pls.core.util.io.moveToAtomically
import icu.windea.pls.images.ImageSupport
import icu.windea.pls.integrations.images.ImageToolProvider
import icu.windea.pls.integrations.images.ImageToolService
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Path
import java.util.*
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
        // 临时文件保留原扩展名以便外部工具识别目标格式；成功后再原子落位，避免失败时破坏已存在的有效目标文件
        val partPath = targetPath.siblingTempPathWithExtension()
        try {
            val converted = ImageToolService.getInstance().convertImageFormat(path, partPath, sourceFormat, targetFormat)
            if (!converted) return false
            partPath.moveToAtomically(targetPath)
            return true
        } finally {
            partPath.deleteQuietly()
        }
    }
}

// TODO [review] 3.1.1 这处顶级扩展方法不符合偏好，最好保留到实现类中，也许可以复用或新增通用的扩展方法（如 `String.convertPath()`）
private fun Path.siblingTempPathWithExtension(): Path {
    val name = fileName.toString()
    val dotIndex = name.lastIndexOf('.')
    val tempName = if (dotIndex > 0) {
        "${name.substring(0, dotIndex)}.${UUID.randomUUID()}.part${name.substring(dotIndex)}"
    } else {
        "$name.${UUID.randomUUID()}.part"
    }
    return resolveSibling(tempName)
}
