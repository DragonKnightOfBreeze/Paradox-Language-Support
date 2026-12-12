package icu.windea.pls.integrations.images

import com.intellij.openapi.util.SystemInfo
import com.intellij.testFramework.ExtensionTestUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleCapabilities
import icu.windea.pls.base.settings.ChronicleIntegrationSettings
import icu.windea.pls.core.util.io.deleteQuietly
import icu.windea.pls.integrations.images.providers.MagickToolProvider
import icu.windea.pls.integrations.images.providers.TexconvToolProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.awt.image.BufferedImage
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageReadParam
import javax.imageio.stream.ImageInputStream
import kotlin.io.path.absolutePathString
import kotlin.io.path.createDirectories

/**
 * @see ImageToolService
 * @see TexconvToolProvider
 * @see MagickToolProvider
 */
@RunWith(JUnit4::class)
class ImageToolServiceAndProvidersOfflineTest : BasePlatformTestCase() {
    private val tempDir = Path.of("build", "tmp", "image-tool-offline-test").toAbsolutePath().normalize()
    private val imageState get() = ChronicleIntegrationSettings.getInstance().state.image

    private var origEnableTexconv = false
    private var origTexconvPath: String? = null
    private var origEnableMagick = false
    private var origMagickPath: String? = null
    private var origStrictContext = false

    override fun setUp() {
        super.setUp()
        tempDir.deleteQuietly(recursive = true)
        tempDir.createDirectories()
        origEnableTexconv = imageState.enableTexconv
        origTexconvPath = imageState.texconvPath
        origEnableMagick = imageState.enableMagick
        origMagickPath = imageState.magickPath
        origStrictContext = ChronicleCapabilities.Test.strictContext
    }

    override fun tearDown() {
        try {
            ChronicleCapabilities.Test.strictContext = origStrictContext
            imageState.enableTexconv = origEnableTexconv
            imageState.texconvPath = origTexconvPath
            imageState.enableMagick = origEnableMagick
            imageState.magickPath = origMagickPath
            tempDir.deleteQuietly(recursive = true)
        } finally {
            super.tearDown()
        }
    }

    // region ImageToolService

    @Test
    fun imageToolService_findToolSelectsLastAvailableProvider() {
        val p1 = fakeProvider("p1", available = true)
        val p2 = fakeProvider("p2", available = true)
        val unavailable = fakeProvider("p3", available = false)
        ExtensionTestUtil.maskExtensions(ImageToolProvider.EP_NAME, listOf(p1, p2, unavailable), testRootDisposable)

        Assert.assertSame(p2, ImageToolService.getInstance().findTool())
    }

    @Test
    fun imageToolService_convertImageFormatOnEdtIsSkippedWhenStrictContextDisabled() {
        ExtensionTestUtil.maskExtensions(ImageToolProvider.EP_NAME, listOf(fakeProvider("p1", available = true)), testRootDisposable)
        val src = tempDir.resolve("a.png").also { Files.writeString(it, "x") }
        val dst = tempDir.resolve("b.dds")

        ChronicleCapabilities.Test.strictContext = false
        val skipped = runBlocking { ImageToolService.getInstance().convertImageFormat(src, dst, "png", "dds") }
        Assert.assertFalse(skipped)
    }

    @Test
    fun imageToolService_convertImageFormatOnEdtThrowsWhenStrictContextEnabled() {
        ExtensionTestUtil.maskExtensions(ImageToolProvider.EP_NAME, listOf(fakeProvider("p1", available = true)), testRootDisposable)
        val src = tempDir.resolve("a.png").also { Files.writeString(it, "x") }
        val dst = tempDir.resolve("b.dds")

        ChronicleCapabilities.Test.strictContext = true
        Assert.assertThrows(IllegalStateException::class.java) {
            runBlocking { ImageToolService.getInstance().convertImageFormat(src, dst, "png", "dds") }
        }
    }

    @Test
    fun imageToolService_rethrowsProviderFailureOnBackgroundThread() {
        val failing = fakeProvider("fail", available = true, onConvertPath = { _, _, _, _ -> throw IllegalStateException("conv-failed") })
        ExtensionTestUtil.maskExtensions(ImageToolProvider.EP_NAME, listOf(failing), testRootDisposable)
        val src = tempDir.resolve("a.png").also { Files.writeString(it, "x") }
        val dst = tempDir.resolve("b.dds")

        ChronicleCapabilities.Test.strictContext = false
        val thrown = Assert.assertThrows(IllegalStateException::class.java) {
            runBlocking(Dispatchers.Default) { ImageToolService.getInstance().convertImageFormat(src, dst, "png", "dds") }
        }
        Assert.assertEquals("conv-failed", thrown.message)
    }

    @Test
    fun imageToolService_propagatesCancellationOnBackgroundThread() {
        val cancelling = fakeProvider("cancel", available = true, onConvertPath = { _, _, _, _ -> throw CancellationException("stop") })
        ExtensionTestUtil.maskExtensions(ImageToolProvider.EP_NAME, listOf(cancelling), testRootDisposable)
        val src = tempDir.resolve("a.png").also { Files.writeString(it, "x") }
        val dst = tempDir.resolve("b.dds")

        ChronicleCapabilities.Test.strictContext = false
        Assert.assertThrows(CancellationException::class.java) {
            runBlocking(Dispatchers.Default) { ImageToolService.getInstance().convertImageFormat(src, dst, "png", "dds") }
        }
    }

    // endregion

    // region Texconv & Magick Providers

    @Test
    fun texconvProvider_reflectsSettingsAndPlatformSupport() {
        val texconv = TexconvToolProvider()
        imageState.enableTexconv = true
        Assert.assertTrue(texconv.isEnabled())
        Assert.assertEquals(SystemInfo.isWindows, texconv.isSupported())
    }

    @Test
    fun texconvProvider_validateExecutablePathRequiresTexconvFileName() {
        val texconv = TexconvToolProvider()
        val validTexconv = tempDir.resolve("TEXCONV.EXE").also { Files.writeString(it, "stub") }
        val wrongTexconv = tempDir.resolve("other.exe").also { Files.writeString(it, "stub") }
        Assert.assertTrue(texconv.validateExecutablePath(validTexconv))
        Assert.assertFalse(texconv.validateExecutablePath(wrongTexconv))
        Assert.assertFalse(texconv.validateExecutablePath(tempDir))
    }

    @Test
    fun magickProvider_unconfiguredPathThrowsOnConvert() {
        val magick = MagickToolProvider()
        imageState.enableMagick = true
        imageState.magickPath = null
        Assert.assertTrue(magick.isEnabled())
        Assert.assertTrue(magick.isSupported())
        Assert.assertNull(magick.getExecutablePath())
        Assert.assertThrows(IllegalStateException::class.java) {
            runBlocking { magick.convertImageFormat(tempDir.resolve("in.png"), tempDir.resolve("out.jpg"), "png", "jpg") }
        }
    }

    @Test
    fun magickProvider_configuredPathResolvesAndValidatesRegularFilesOnly() {
        val magick = MagickToolProvider()
        val customMagick = tempDir.resolve("magick-custom.bin").also { Files.writeString(it, "stub") }
        imageState.magickPath = customMagick.absolutePathString()
        Assert.assertEquals(customMagick, magick.getExecutablePath())
        Assert.assertTrue(magick.validateExecutablePath(customMagick))
        Assert.assertFalse(magick.validateExecutablePath(tempDir))
    }

    // endregion

    private fun fakeProvider(
        name: String,
        available: Boolean,
        onConvertPath: suspend (Path, Path, String, String) -> Unit = { _, _, _, _ -> },
    ): ImageToolProvider {
        return object : ImageToolProvider {
            override val name: String = name
            override fun isAvailable(): Boolean = available
            override fun read(imageIndex: Int, param: ImageReadParam?, stream: ImageInputStream, sourceFormat: String, targetFormat: String): BufferedImage {
                return BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)
            }

            override suspend fun convertImageFormat(inputStream: InputStream, outputStream: OutputStream, sourceFormat: String, targetFormat: String) {}
            override suspend fun convertImageFormat(path: Path, targetPath: Path, sourceFormat: String, targetFormat: String) =
                onConvertPath(path, targetPath, sourceFormat, targetFormat)
        }
    }
}
