package icu.windea.pls.lang.editor

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.base.settings.ChronicleProfilesSettings
import icu.windea.pls.base.settings.ParadoxModDescriptorSettingsState
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.ParadoxRootInfo
import icu.windea.pls.model.analysis.ParadoxDescriptorModBasedModMetadata
import icu.windea.pls.model.analysis.ParadoxDescriptorModInfo
import icu.windea.pls.model.analysis.ParadoxMetadataJsonBasedModMetadata
import icu.windea.pls.model.analysis.ParadoxMetadataJsonInfo
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.nio.file.Path

/**
 * @see ParadoxGameTypeMismatchedEditorNotificationProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxGameTypeMismatchedEditorNotificationProviderTest : BasePlatformTestCase(), ChronicleTestScope {
    private val provider = ParadoxGameTypeMismatchedEditorNotificationProvider()
    private val addedModDirs = mutableListOf<String>()

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() {
        val state = ChronicleProfilesSettings.getInstance().state
        addedModDirs.forEach { state.modDescriptorSettings.remove(it) }
        if (addedModDirs.isNotEmpty()) state.updateSettings()
        clearIntegrationTest()
    }

    @Test
    fun collectNotificationData_nonModRoot_returnsNull() {
        val psiFile = myFixture.configureByText("injected.txt", "a = 1")
        psiFile.virtualFile.injectFileInfo(ParadoxGameType.Stellaris, "common/a.txt")

        assertNull(provider.collectNotificationData(project, psiFile.virtualFile))
    }

    @Test
    fun collectNotificationData_descriptorMod_checksGameTypeConstraint() {
        val modDir = myFixture.tempDirFixture.findOrCreateDir("desc_mod")
        addedModDirs += modDir.path
        val rootPath = Path.of(modDir.path)
        val metadata = ParadoxDescriptorModBasedModMetadata(
            rootPath,
            rootPath.resolve("descriptor.mod"),
            ParadoxDescriptorModInfo(name = "DescMod")
        )
        val file = myFixture.addFileToProject("desc_mod/common/a.txt", "a = 1").virtualFile

        // 无法由目录推断游戏类型时，回退到模组描述符设置中的游戏类型
        val state = ChronicleProfilesSettings.getInstance().state
        state.modDescriptorSettings[modDir.path] = ParadoxModDescriptorSettingsState().apply {
            modDirectory = modDir.path
            gameType = ParadoxGameType.Stellaris
        }
        state.updateSettings()
        file.injectFileInfo(ParadoxRootInfo.Mod(modDir, metadata), "common/a.txt")
        assertNull(provider.collectNotificationData(project, file))

        // 使用 `metadata.json` 的游戏类型与 `descriptor.mod` 不匹配
        state.modDescriptorSettings[modDir.path]!!.gameType = ParadoxGameType.Vic3
        state.updateSettings()
        file.injectFileInfo(ParadoxRootInfo.Mod(modDir, metadata), "common/a.txt")
        assertNotNull(provider.collectNotificationData(project, file))
    }

    @Test
    fun collectNotificationData_metadataJsonMod_checksGameTypeConstraint() {
        val modDir = myFixture.tempDirFixture.findOrCreateDir("meta_mod")
        addedModDirs += modDir.path
        val rootPath = Path.of(modDir.path)
        val file = myFixture.addFileToProject("meta_mod/common/a.txt", "a = 1").virtualFile

        // `metadata.json` 声明了其适用的游戏类型时，直接使用之
        val declaredMetadata = ParadoxMetadataJsonBasedModMetadata(
            rootPath,
            rootPath.resolve(".metadata/metadata.json"),
            ParadoxMetadataJsonInfo(name = "MetaMod", id = "meta_mod", gameId = ParadoxGameType.Vic3.gameId)
        )
        file.injectFileInfo(ParadoxRootInfo.Mod(modDir, declaredMetadata), "common/a.txt")
        assertNull(provider.collectNotificationData(project, file))

        // 未声明时回退到设置中的游戏类型，而该游戏类型不使用 `metadata.json`
        val state = ChronicleProfilesSettings.getInstance().state
        state.modDescriptorSettings[modDir.path] = ParadoxModDescriptorSettingsState().apply {
            modDirectory = modDir.path
            gameType = ParadoxGameType.Stellaris
        }
        state.updateSettings()
        val undeclaredMetadata = ParadoxMetadataJsonBasedModMetadata(
            rootPath,
            rootPath.resolve(".metadata/metadata.json"),
            ParadoxMetadataJsonInfo(name = "MetaMod", id = "meta_mod")
        )
        file.injectFileInfo(ParadoxRootInfo.Mod(modDir, undeclaredMetadata), "common/a.txt")
        assertNotNull(provider.collectNotificationData(project, file))
    }
}