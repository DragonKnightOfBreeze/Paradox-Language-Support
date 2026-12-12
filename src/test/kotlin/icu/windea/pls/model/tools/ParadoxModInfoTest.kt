package icu.windea.pls.model.tools

import icu.windea.pls.base.settings.ParadoxModDescriptorSettingsState
import icu.windea.pls.model.ParadoxModSource
import org.junit.Assert
import org.junit.Test

/**
 * @see ParadoxModInfo
 * @see ParadoxModSetInfo
 */
class ParadoxModInfoTest {
    @Test
    fun toModInfo_fromModDescriptorSettingsState_checksEmptyDirectory() {
        val empty = ParadoxModDescriptorSettingsState().apply { modDirectory = "" }
        Assert.assertNull(empty.toModInfo(enabled = true))
        Assert.assertNull(ParadoxModDescriptorSettingsState().toModInfo(enabled = true))

        val state = ParadoxModDescriptorSettingsState().apply {
            modDirectory = "/mods/test_mod"
            name = "Test Mod"
            remoteId = "12345"
            source = ParadoxModSource.Steam
            version = "1.0"
            supportedVersion = "3.14.*"
        }
        val info = state.toModInfo(enabled = false)!!
        Assert.assertEquals("/mods/test_mod", info.modDirectory)
        Assert.assertFalse(info.enabled)
        Assert.assertEquals("Test Mod", info.name)
        Assert.assertEquals("12345", info.remoteId)
        Assert.assertEquals(ParadoxModSource.Steam, info.source)
        Assert.assertEquals("1.0", info.version)
        Assert.assertEquals("3.14.*", info.supportedVersion)
    }

    @Test
    fun toModDependency_returnsNullWhenModDirectoryBlank() {
        Assert.assertNull(ParadoxModInfo(modDirectory = null).toModDependency())
        Assert.assertNull(ParadoxModInfo(modDirectory = "").toModDependency())
    }
}
