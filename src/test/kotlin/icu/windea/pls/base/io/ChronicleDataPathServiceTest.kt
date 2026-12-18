package icu.windea.pls.base.io

import icu.windea.pls.core.util.io.deleteQuietly
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import java.nio.file.Path
import kotlin.io.path.absolutePathString
import kotlin.io.path.isDirectory
import kotlin.io.path.name

/**
 * @see ChronicleDataPathService
 * @see ChronicleDataPathServiceImpl
 */
class ChronicleDataPathServiceTest {
    private val tempUserHome = Path.of("build", "tmp", "chronicle-data-path-service-test").toAbsolutePath().normalize()
    private lateinit var service: ChronicleDataPathServiceImpl

    @Before
    fun doSetUp() {
        tempUserHome.deleteQuietly(recursive = true)
        service = ChronicleDataPathServiceImpl(tempUserHome.absolutePathString())
    }

    @After
    fun doTearDown() {
        tempUserHome.deleteQuietly(recursive = true)
    }

    @Test
    fun checkDirectories() {
        Assert.assertTrue(service.path.isDirectory())
        Assert.assertTrue(service.imagesPath.isDirectory())
        Assert.assertTrue(service.imagesTempPath.isDirectory())
        Assert.assertTrue(service.imagesToolCachePath.isDirectory())
        Assert.assertEquals("_tool", service.imagesToolCachePath.fileName.toString())
        Assert.assertTrue(service.lintResultsPath.isDirectory())
        Assert.assertEquals("lint-results", service.lintResultsPath.fileName.toString())
        Assert.assertTrue(service.aiAuditPath.isDirectory())
        Assert.assertEquals("ai-audit", service.aiAuditPath.fileName.toString())
        Assert.assertTrue(service.externalToolsPath.isDirectory())
    }

    @Test
    fun checkFiles() {
        val texconvExePath = service.texconvExePath
        Assert.assertEquals("texconv.exe", texconvExePath.fileName.toString())
        Assert.assertEquals("external-tools", texconvExePath.parent?.name)
        Assert.assertTrue(texconvExePath.parent!!.isDirectory())
    }

    @Test
    fun ensureTexconvExePath_extractsBundledExecutable() {
        service.ensureTexconvExePath()
        val texconvExePath = service.texconvExePath
        Assert.assertTrue(java.nio.file.Files.isRegularFile(texconvExePath))
        Assert.assertTrue(java.nio.file.Files.size(texconvExePath) > 0)
    }
}
