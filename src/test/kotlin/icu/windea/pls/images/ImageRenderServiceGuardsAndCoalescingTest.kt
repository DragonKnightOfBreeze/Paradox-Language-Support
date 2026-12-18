package icu.windea.pls.images

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.core.util.ImageFrameInfo
import icu.windea.pls.core.util.io.deleteQuietly
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.awt.image.BufferedImage
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO
import kotlin.io.path.createDirectories
import kotlin.io.path.exists

/**
 * 离线覆盖 [ImageRenderService] 的 EDT 守卫、异步请求合并，以及 [ImageRenderSession] 与 [ImageDescriptor] 的边界行为。
 *
 * @see ImageRenderService
 * @see ImageRenderSession
 * @see ImageDescriptor
 */
@RunWith(JUnit4::class)
class ImageRenderServiceGuardsAndCoalescingTest : BasePlatformTestCase() {
    private val tempDir = Path.of("build", "tmp", "image-render-guards-test").toAbsolutePath().normalize()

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

    private fun writePng(path: Path, width: Int = 8, height: Int = 4): Path {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        ImageIO.write(image, "png", path.toFile())
        return path
    }

    // region ImageRenderService

    @Test
    fun requestImageRender_onEdtSkipsUncachedAndReturnsNull() {
        val source = writePng(tempDir.resolve("src_edt.png"))
        val target = tempDir.resolve("out_edt.png")
        val descriptor = ImageDescriptor(source, target, ImageFrameInfo.of(1, 2))

        // The test body runs on EDT, so uncached render requests must be skipped instead of blocking.
        val result = ImageRenderService.getInstance().requestImageRender(descriptor, project)
        Assert.assertNull(result)
        Assert.assertFalse(target.exists())
    }

    @Test
    fun requestImageRenderAsync_coalescesAndRendersDelegatedDescriptor() {
        val source = writePng(tempDir.resolve("src_async.png"))
        val target = tempDir.resolve("out_async.png")
        val descriptor = ImageDescriptor(source, target, ImageFrameInfo.of(1, 2))

        val service = ImageRenderService.getInstance()
        val f1 = service.requestImageRenderAsync(descriptor, project)
        val f2 = service.requestImageRenderAsync(descriptor, project)
        // 同键并发请求应复用同一个任务实例，而不是各自启动一次渲染
        Assert.assertSame("同键并发请求应复用同一个渲染任务", f1, f2)
        Assert.assertEquals(target, f1.get())
        Assert.assertEquals(target, f2.get())
        Assert.assertTrue(target.exists())
    }

    // endregion

    // region ImageDescriptor

    @Test
    fun imageDescriptor_handlesMissingExtensionSourceFormat() {
        val noExt = ImageDescriptor(tempDir.resolve("noextension"))
        Assert.assertEquals(ImageStrategy.Direct, noExt.strategy)
        Assert.assertFalse(noExt.renderRequired)
        Assert.assertEquals("", noExt.sourceFormat)
        Assert.assertEquals("", noExt.targetFormat)
    }

    // endregion

    // region ImageRenderSession

    @Test
    fun imageRenderSession_tracksFailedDescriptors() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val session = ImageRenderService.getInstance().newRenderSession(scope)
            val missing = ImageDescriptor(tempDir.resolve("missing.png"), tempDir.resolve("missing_out.png"))
            val valid = ImageDescriptor(writePng(tempDir.resolve("valid.png")), tempDir.resolve("valid_out.png"), ImageFrameInfo.of(1, 1))

            val launched = listOf(missing, valid).map { session.launch(it) }
            Assert.assertEquals(2, launched.size)
            val results = runBlocking { session.awaitAll() }
            Assert.assertEquals(listOf(null, valid.targetPath), results)
            Assert.assertEquals(listOf(missing, valid), session.descriptors())
            Assert.assertEquals(listOf(missing), session.failedDescriptors())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun imageRenderSession_cancellationPropagatesWithoutRecordingFailure() {
        val executor = Executors.newSingleThreadExecutor()
        val scope = CoroutineScope(SupervisorJob() + executor.asCoroutineDispatcher())
        val gateStarted = CountDownLatch(1)
        val gateRelease = CountDownLatch(1)
        try {
            val session = ImageRenderService.getInstance().newRenderSession(scope)
            // Occupy the only dispatcher thread so the launched task cannot start before being cancelled.
            scope.launch {
                gateStarted.countDown()
                gateRelease.await()
            }
            Assert.assertTrue("Gate task did not start in time", gateStarted.await(10, TimeUnit.SECONDS))

            val missing = ImageDescriptor(tempDir.resolve("missing2.png"), tempDir.resolve("missing_out2.png"))
            val job = session.launch(missing)
            job.cancel(CancellationException("cancelled"))
            gateRelease.countDown()

            // A cancelled task must surface as cancellation instead of being recorded as a failure.
            Assert.assertThrows(CancellationException::class.java) {
                runBlocking { session.awaitAll() }
            }
            Assert.assertTrue(session.failedDescriptors().isEmpty())
        } finally {
            gateRelease.countDown()
            scope.cancel()
            executor.shutdownNow()
        }
    }

    // endregion
}
