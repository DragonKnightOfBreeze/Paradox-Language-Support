package icu.windea.pls.images

import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.fileTypes.FileType
import icu.windea.pls.core.checkCancellation
import icu.windea.pls.core.convertPath
import icu.windea.pls.core.util.io.ImageIoService
import icu.windea.pls.core.util.io.deleteQuietly
import icu.windea.pls.core.util.io.moveToAtomically
import icu.windea.pls.images.dds.DdsFileType
import icu.windea.pls.images.tga.TgaFileType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.intellij.images.fileTypes.impl.ImageFileType
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Path
import java.util.*
import kotlin.io.path.createDirectories
import kotlin.io.path.fileSize
import kotlin.io.path.isRegularFile

/**
 * @see ImageSupport
 */
@Service
class ImageService {
    fun isImageFileType(fileType: FileType): Boolean {
        return isBasicImageFileType(fileType) || isExtendedImageFileType(fileType)
    }

    fun isBasicImageFileType(fileType: FileType): Boolean {
        return fileType is ImageFileType
    }

    fun isExtendedImageFileType(fileType: FileType): Boolean {
        return fileType is DdsFileType || fileType is TgaFileType
    }

    /**
     * 备注：调用方应确保不在 EDT/readAction 中等待该操作。
     *
     * @see ImageSupport.convertImageFormat
     */
    @Throws(UnsupportedOperationException::class)
    suspend fun convertImageFormat(inputStream: InputStream, outputStream: OutputStream, sourceFormat: String, targetFormat: String) {
        // 3.0.5 fast return if necessary
        if (ImageIoService.copyIfSameFormat(inputStream, outputStream, sourceFormat, targetFormat)) return
        // 3.0.5 try each implementation and apply fallback
        withContext(Dispatchers.IO) { doConvertImageFormat(inputStream, outputStream, sourceFormat, targetFormat) }
    }

    /**
     * 备注：调用方应确保不在 EDT/readAction 中等待该操作。
     *
     * @see ImageSupport.convertImageFormat
     */
    @Throws(UnsupportedOperationException::class)
    suspend fun convertImageFormat(path: Path, targetPath: Path, sourceFormat: String, targetFormat: String) {
        // 3.0.5 fast return if necessary
        if (ImageIoService.copyIfSameFormat(path, targetPath, sourceFormat, targetFormat)) return
        // 3.0.5 try each implementation and apply fallback
        withContext(Dispatchers.IO) { doConvertImageFormat(path, targetPath, sourceFormat, targetFormat) }
    }

    private suspend fun doConvertImageFormat(inputStream: InputStream, outputStream: OutputStream, sourceFormat: String, targetFormat: String) {
        var converted = false
        var lastError: Exception? = null
        for (support in ImageSupport.EP_NAME.extensionList) {
            converted = try {
                support.convertImageFormat(inputStream, outputStream, sourceFormat, targetFormat)
            } catch (e: Exception) {
                checkCancellation(e)
                lastError = e
                false
            }
            if (converted) break
        }
        if (!converted) throwException(lastError)
    }

    private suspend fun doConvertImageFormat(path: Path, targetPath: Path, sourceFormat: String, targetFormat: String) {
        // NOTE 3.1.1 采用方案 1：将 `.part` 临时文件（保留目标扩展名以兼容 texconv、magick 等外部工具）、
        // 原子移动落位（`moveToAtomically`）与失败静默清理（`deleteQuietly`）统一上收到 `ImageService.doConvertImageFormat`：
        // 1. 使 `DefaultImageSupport` 与 `ToolBasedImageSupport` 保持无状态纯转换实现，消除各 EP 实现中重复的临时文件与清理逻辑（含顶级扩展 `siblingTempPathWithExtension`）；
        // 2. 在公共 `@Service` 入口统一守护转换失败与无效空输出，避免破坏已存在的有效目标文件或残留半残产物。
        val partPath = resolvePartPath(targetPath)
        var converted = false
        var lastError: Exception? = null
        try {
            partPath.parent?.createDirectories()
            for (support in ImageSupport.EP_NAME.extensionList) {
                partPath.deleteQuietly()
                converted = try {
                    support.convertImageFormat(path, partPath, sourceFormat, targetFormat)
                } catch (e: Exception) {
                    checkCancellation(e)
                    lastError = e
                    false
                }
                converted = converted && checkTargetPath(partPath)
                if (converted) {
                    partPath.moveToAtomically(targetPath)
                    break
                }
            }
        } finally {
            partPath.deleteQuietly()
        }
        if (!converted) throwException(lastError)
    }

    private fun resolvePartPath(targetPath: Path): Path {
        val tempFileName = targetPath.fileName.toString().convertPath { b, e -> "$b.${UUID.randomUUID()}.part$e" }
        return targetPath.resolveSibling(tempFileName)
    }

    private fun checkTargetPath(targetPath: Path): Boolean {
        return targetPath.isRegularFile() && targetPath.fileSize() > 0
    }

    private fun throwException(lastError: Exception?): Nothing {
        if (lastError is UnsupportedOperationException) throw lastError
        throw UnsupportedOperationException(lastError)
    }

    companion object {
        @JvmStatic
        fun getInstance(): ImageService = service()
    }
}
