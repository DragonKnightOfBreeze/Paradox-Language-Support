package icu.windea.pls.lang.analysis

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.core.toClasspathUrl
import icu.windea.pls.lang.analysis.util.ParadoxRootMetadataUtil
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import kotlin.io.path.toPath

/**
 * @see ParadoxRootMetadataUtil
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxRootMetadataUtilTest : BasePlatformTestCase() {
    // region Root Metadata Parsers

    @Test
    fun getLauncherSettingsJsonInfo() {
        val url = "/analysis/launcher-settings.test.json".toClasspathUrl()
        val path = url.toURI().toPath()
        val info = ParadoxRootMetadataUtil.getLauncherSettingsJsonInfo(path)
        Assert.assertNotNull(info)
        info!!
        Assert.assertEquals("stellaris", info.gameId)
        Assert.assertEquals("Cetus v4.3.2 (171a)", info.version)
        Assert.assertEquals("v4.3.2", info.rawVersion)
        Assert.assertEquals("steam", info.distPlatform)
        Assert.assertEquals("./stellaris.exe", info.exePath)
        Assert.assertEquals(listOf("-gdpr-compliant"), info.exeArgs)
    }

    @Test
    fun getMetadataJsonInfo() {
        val url = "/analysis/metadata.test.json".toClasspathUrl()
        val path = url.toURI().toPath()
        val info = ParadoxRootMetadataUtil.getMetadataJsonInfo(path)
        Assert.assertNotNull(info)
        info!!
        Assert.assertEquals("Chapters of the Chronicle", info.name)
        Assert.assertEquals("chronicle.chapters", info.id)
        Assert.assertEquals("1.0", info.version)
        Assert.assertEquals("victoria3", info.gameId)
        Assert.assertEquals("thumbnail.png", info.picture)
        Assert.assertEquals("*", info.supportedGameVersion)
    }

    @Test
    fun getDescriptorModInfo() {
        val url = "/analysis/descriptor.test.mod".toClasspathUrl()
        val path = url.toURI().toPath()
        val info = ParadoxRootMetadataUtil.getDescriptorModInfo(path)
        Assert.assertNotNull(info)
        info!!
        Assert.assertEquals("Chapters of the Chronicle", info.name)
        Assert.assertEquals("1.0", info.version)
        Assert.assertEquals("thumbnail.png", info.picture)
        Assert.assertEquals(setOf("narrative"), info.tags)
        Assert.assertEquals("*", info.supportedVersion)
    }

    // endregion
}
