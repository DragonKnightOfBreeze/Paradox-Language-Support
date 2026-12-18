package icu.windea.pls.images

import com.intellij.openapi.fileTypes.PlainTextFileType
import com.intellij.openapi.util.UserDataHolderBase
import com.intellij.testFramework.ExtensionTestUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.core.util.io.deleteQuietly
import icu.windea.pls.images.dds.DdsFileType
import icu.windea.pls.images.supports.DefaultImageSupport
import icu.windea.pls.images.tga.TgaFileType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.intellij.images.fileTypes.impl.ImageFileType
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.io.path.createDirectories
import kotlin.io.path.notExists

/**
 * @see ImageService
 * @see DefaultImageSupport
 * @see ImageRenderContext
 */
@RunWith(Enclosed::class)
class ImageServiceOfflineEdgesTest {
    // region Pure Unit Tests

    @RunWith(JUnit4::class)
    class UnitTests {
        private val tempDir = Path.of("build", "tmp", "image-service-offline-unit-test").toAbsolutePath().normalize()

        @Before
        fun setUpDir() {
            tempDir.deleteQuietly(recursive = true)
            tempDir.createDirectories()
        }

        @After
        fun cleanUpDir() {
            tempDir.deleteQuietly(recursive = true)
        }

        @Test
        fun imageRenderContext_getAndSetSessionOnUserDataHolder() {
            val holder = UserDataHolderBase()
            Assert.assertNull(ImageRenderContext.getSession(holder))
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            try {
                val session = ImageRenderSession(scope)
                ImageRenderContext.setSession(holder, session)
                Assert.assertSame(session, ImageRenderContext.getSession(holder))
            } finally {
                scope.cancel()
            }
        }

        @Test
        fun imageRenderContext_getOrCreateSessionCachesInstance() {
            val holder = UserDataHolderBase()
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            try {
                val first = ImageRenderContext.getOrCreateSession(holder, scope)
                val second = ImageRenderContext.getOrCreateSession(holder, scope)
                Assert.assertSame(first, second)
            } finally {
                scope.cancel()
            }
        }

        private fun createPngBytes(): ByteArray {
            return ByteArrayOutputStream().also { out ->
                ImageIO.write(BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB), "png", out)
            }.toByteArray()
        }

        @Test
        fun defaultImageSupport_streamOverloadCopiesDirectlyForSameFormat() {
            ImageContext.init()
            val pngBytes = createPngBytes()
            val out = ByteArrayOutputStream()
            val ok = runBlocking { DefaultImageSupport().convertImageFormat(ByteArrayInputStream(pngBytes), out, "png", "png") }
            Assert.assertTrue(ok)
            Assert.assertArrayEquals(pngBytes, out.toByteArray())
        }

        @Test
        fun defaultImageSupport_streamOverloadConvertsPngToTga() {
            ImageContext.init()
            val out = ByteArrayOutputStream()
            val ok = runBlocking { DefaultImageSupport().convertImageFormat(ByteArrayInputStream(createPngBytes()), out, "png", "tga") }
            Assert.assertTrue(ok)
            Assert.assertTrue(out.size() > 0)
        }
    }

    // endregion

    // region Platform Fallback & Service Tests

    @Suppress("BlockingMethodInNonBlockingContext")
    @RunWith(JUnit4::class)
    class PlatformTests : BasePlatformTestCase() {
        private val tempDir = Path.of("build", "tmp", "image-service-offline-platform-test").toAbsolutePath().normalize()

        override fun setUp() {
            super.setUp()
            ImageContext.init()
            tempDir.deleteQuietly(recursive = true)
            tempDir.createDirectories()
        }

        override fun tearDown() {
            try {
                tempDir.deleteQuietly(recursive = true)
            } finally {
                super.tearDown()
            }
        }

        private fun createPngBytes(): ByteArray {
            return ByteArrayOutputStream().also { out ->
                ImageIO.write(BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB), "png", out)
            }.toByteArray()
        }

        @Test
        fun imageService_fileTypeChecksIdentifyBasicAndExtendedTypes() {
            val service = ImageService.getInstance()
            Assert.assertTrue(service.isBasicImageFileType(ImageFileType.INSTANCE))
            Assert.assertFalse(service.isExtendedImageFileType(ImageFileType.INSTANCE))
            Assert.assertTrue(service.isImageFileType(ImageFileType.INSTANCE))

            Assert.assertTrue(service.isExtendedImageFileType(DdsFileType))
            Assert.assertTrue(service.isExtendedImageFileType(TgaFileType))
            Assert.assertTrue(service.isImageFileType(DdsFileType))
            Assert.assertFalse(service.isImageFileType(PlainTextFileType.INSTANCE))
        }

        @Test
        fun imageService_epFallbackChainSkipsSupportProducingEmptyTarget() {
            val service = ImageService.getInstance()
            val src = tempDir.resolve("in.png").also { Files.writeString(it, "data") }
            val dst = tempDir.resolve("out.webp")

            val emptyWriterSupport = object : ImageSupport {
                override suspend fun convertImageFormat(inputStream: InputStream, outputStream: OutputStream, sourceFormat: String, targetFormat: String) = false
                override suspend fun convertImageFormat(path: Path, targetPath: Path, sourceFormat: String, targetFormat: String): Boolean {
                    Files.write(targetPath, ByteArray(0)) // invalid 0-byte output
                    return true
                }
            }
            val validWriterSupport = object : ImageSupport {
                override suspend fun convertImageFormat(inputStream: InputStream, outputStream: OutputStream, sourceFormat: String, targetFormat: String) = true
                override suspend fun convertImageFormat(path: Path, targetPath: Path, sourceFormat: String, targetFormat: String): Boolean {
                    Files.writeString(targetPath, "ok")
                    return true
                }
            }

            ExtensionTestUtil.maskExtensions(ImageSupport.EP_NAME, listOf(emptyWriterSupport, validWriterSupport), testRootDisposable)
            runBlocking { service.convertImageFormat(src, dst, "png", "webp") }
            Assert.assertEquals("ok", Files.readString(dst))
        }

        @Test
        fun imageService_epFallbackChainRethrowsUnsupportedOperationExceptionAsIs() {
            val service = ImageService.getInstance()
            val src = tempDir.resolve("in.png").also { Files.writeString(it, "data") }
            val customUoe = UnsupportedOperationException("custom-uoe")
            val failingSupport = object : ImageSupport {
                override suspend fun convertImageFormat(inputStream: InputStream, outputStream: OutputStream, sourceFormat: String, targetFormat: String) = throw customUoe
                override suspend fun convertImageFormat(path: Path, targetPath: Path, sourceFormat: String, targetFormat: String) = throw customUoe
            }
            ExtensionTestUtil.maskExtensions(ImageSupport.EP_NAME, listOf(failingSupport), testRootDisposable)
            val thrown = Assert.assertThrows(UnsupportedOperationException::class.java) {
                runBlocking { service.convertImageFormat(src, tempDir.resolve("fail.webp"), "png", "webp") }
            }
            // Coroutine stack-trace recovery may copy the exception, so compare type and message instead of identity.
            Assert.assertEquals("custom-uoe", thrown.message)
        }

        @Test
        fun imageService_unsupportedTargetFormatPreservesExistingTargetFile() {
            val service = ImageService.getInstance()
            val srcFile = tempDir.resolve("src.png").also { Files.write(it, createPngBytes()) }
            val dstFile = tempDir.resolve("dst.dds").also { Files.writeString(it, "stale") }
            ExtensionTestUtil.maskExtensions(ImageSupport.EP_NAME, listOf(DefaultImageSupport()), testRootDisposable)
            // The default support has no DDS writer; ImageService writes to a `.part` temp file first so the pre-existing target stays untouched.
            Assert.assertThrows(UnsupportedOperationException::class.java) {
                runBlocking { service.convertImageFormat(srcFile, dstFile, "png", "dds") }
            }
            Assert.assertTrue("预置的有效目标文件在转换失败后应保留", Files.exists(dstFile))
            Assert.assertEquals("stale", Files.readString(dstFile))
            Assert.assertTrue("转换失败后不应残留 .part 临时文件", Files.list(tempDir).use { s -> s.noneMatch { it.fileName.toString().contains(".part") } })
        }

        @Test
        fun imageService_unsupportedTargetFormatCleansUpTempFileAndLeavesTargetAbsent() {
            val service = ImageService.getInstance()
            val srcFile = tempDir.resolve("src2.png").also { Files.write(it, createPngBytes()) }
            val dstFile = tempDir.resolve("dst2.dds")
            ExtensionTestUtil.maskExtensions(ImageSupport.EP_NAME, listOf(DefaultImageSupport()), testRootDisposable)
            // When the target did not exist beforehand, the failed conversion must not create the target or leave `.part` leftovers.
            Assert.assertThrows(UnsupportedOperationException::class.java) {
                runBlocking { service.convertImageFormat(srcFile, dstFile, "png", "dds") }
            }
            Assert.assertTrue("目标文件未存在时转换失败不应创建目标文件", dstFile.notExists())
            Assert.assertTrue("转换失败后不应残留 .part 临时文件", Files.list(tempDir).use { s -> s.noneMatch { it.fileName.toString().contains(".part") } })
        }
    }

    // endregion
}
