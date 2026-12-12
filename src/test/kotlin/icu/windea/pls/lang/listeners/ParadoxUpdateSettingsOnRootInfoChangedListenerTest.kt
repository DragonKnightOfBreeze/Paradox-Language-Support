package icu.windea.pls.lang.listeners

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.base.settings.ChronicleProfilesSettings
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.ParadoxRootInfo
import icu.windea.pls.model.analysis.ParadoxDescriptorModBasedModMetadata
import icu.windea.pls.model.analysis.ParadoxDescriptorModInfo
import icu.windea.pls.model.analysis.ParadoxLauncherSettingsJsonBasedGameMetadata
import icu.windea.pls.model.analysis.ParadoxLauncherSettingsJsonInfo
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.nio.file.Path

/**
 * @see ParadoxUpdateSettingsOnRootInfoChangedListener
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxUpdateSettingsOnRootInfoChangedListenerTest : BasePlatformTestCase() {
    private val listener = ParadoxUpdateSettingsOnRootInfoChangedListener()
    private val addedGameDirs = mutableListOf<String>()
    private val addedModDirs = mutableListOf<String>()

    override fun getTestDataPath() = "src/test/testData"

    @After
    fun doTearDown() {
        val state = ChronicleProfilesSettings.getInstance().state
        addedGameDirs.forEach {
            state.gameDescriptorSettings.remove(it)
            state.gameSettings.remove(it)
        }
        addedModDirs.forEach {
            state.modDescriptorSettings.remove(it)
            state.modSettings.remove(it)
        }
        if (addedGameDirs.isNotEmpty() || addedModDirs.isNotEmpty()) {
            state.updateSettings()
        }
    }

    @Test
    fun onAdd_gameRootInfo_populatesDescriptorAndGameSettings() {
        val gameDir = myFixture.tempDirFixture.findOrCreateDir("fake_game_dir")
        addedGameDirs += gameDir.path
        val rootPath = Path.of(gameDir.path)
        val info = ParadoxLauncherSettingsJsonInfo(
            gameId = ParadoxGameType.Stellaris.gameId,
            version = "3.14.0",
            exePath = "stellaris.exe",
        )
        val metadata = ParadoxLauncherSettingsJsonBasedGameMetadata(rootPath, rootPath.resolve("launcher-settings.json"), info)
        val rootInfo = ParadoxRootInfo.Game(gameDir, metadata)

        listener.onAdd(rootInfo)

        val state = ChronicleProfilesSettings.getInstance().state
        val descriptor = state.gameDescriptorSettings[gameDir.path]
        val gameSettings = state.gameSettings[gameDir.path]
        assertNotNull(descriptor)
        assertEquals(ParadoxGameType.Stellaris, descriptor!!.gameType)
        assertEquals("3.14.0", descriptor.gameVersion)
        assertNotNull(gameSettings)
        assertEquals(ParadoxGameType.Stellaris, gameSettings!!.gameType)
        assertEquals(gameDir.path, gameSettings.gameDirectory)
    }

    @Test
    fun onAdd_modRootInfo_populatesDescriptorAndModSettings() {
        val modDir = myFixture.tempDirFixture.findOrCreateDir("fake_mod_dir")
        addedModDirs += modDir.path
        val rootPath = Path.of(modDir.path)
        val info = ParadoxDescriptorModInfo(
            name = "Test Mod",
            version = "1.0.0",
            supportedVersion = "3.14.*",
        )
        val metadata = ParadoxDescriptorModBasedModMetadata(rootPath, rootPath.resolve("descriptor.mod"), info)
        val rootInfo = ParadoxRootInfo.Mod(modDir, metadata)

        listener.onAdd(rootInfo)

        val state = ChronicleProfilesSettings.getInstance().state
        val descriptor = state.modDescriptorSettings[modDir.path]
        val modSettings = state.modSettings[modDir.path]
        assertNotNull(descriptor)
        assertEquals("Test Mod", descriptor!!.name)
        assertEquals("1.0.0", descriptor.version)
        assertNotNull(modSettings)
        assertEquals(modDir.path, modSettings!!.modDirectory)
        assertEquals(descriptor.gameType, modSettings.gameType)
    }
}
