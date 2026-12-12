package icu.windea.pls.lang

import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.newvfs.events.VFileContentChangeEvent
import com.intellij.openapi.vfs.newvfs.events.VFileCopyEvent
import com.intellij.openapi.vfs.newvfs.events.VFileCreateEvent
import com.intellij.openapi.vfs.newvfs.events.VFileDeleteEvent
import com.intellij.openapi.vfs.newvfs.events.VFileMoveEvent
import com.intellij.openapi.vfs.newvfs.events.VFilePropertyChangeEvent
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.FileContentUtilCore
import icu.windea.pls.base.ChronicleModificationTrackers
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.core.getDefaultProject
import icu.windea.pls.core.util.values.LazyValue
import icu.windea.pls.lang.analysis.ParadoxAnalysisDataManager
import icu.windea.pls.lang.util.ParadoxLocaleManager
import icu.windea.pls.model.ParadoxFileGroup
import icu.windea.pls.model.ParadoxFileInfo
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.paths.ParadoxPath
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxFileChangeCollector
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxFileChangeCollectorTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        // `features/vfs` 仅用于建立虚拟根路径映射，不需要在磁盘上实际存在对应目录
        markRootDirectory("features/vfs")
        initConfigGroups(getDefaultProject(), ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Event Factories

    private fun createEvent(parent: VirtualFile, childName: String): VFileCreateEvent {
        // VFileCreateEvent 构造器及 ChildInfo 标注了 @ApiStatus.Internal，测试中通过反射构造以避免 DevKit 内部 API 检查报错
        val ctor = VFileCreateEvent::class.java.declaredConstructors.first { it.parameterCount == 7 }
        return ctor.newInstance(this, parent, childName, false, null, null, null) as VFileCreateEvent
    }

    private fun copyEvent(file: VirtualFile, newParent: VirtualFile): VFileCopyEvent {
        val ctor = VFileCopyEvent::class.java.getDeclaredConstructor(
            Any::class.java,
            VirtualFile::class.java,
            VirtualFile::class.java,
            String::class.java,
        )
        return ctor.newInstance(this, file, newParent, "metadata.json")
    }

    private fun deleteEvent(file: VirtualFile): VFileDeleteEvent {
        val ctor = VFileDeleteEvent::class.java.getDeclaredConstructor(Any::class.java, VirtualFile::class.java)
        return ctor.newInstance(this, file)
    }

    private fun moveEvent(file: VirtualFile, newParent: VirtualFile): VFileMoveEvent {
        val ctor = VFileMoveEvent::class.java.getDeclaredConstructor(
            Any::class.java,
            VirtualFile::class.java,
            VirtualFile::class.java,
        )
        return ctor.newInstance(this, file, newParent)
    }

    private fun propertyChangeEvent(
        requestor: Any,
        file: VirtualFile,
        propertyName: String,
        oldValue: Any?,
        newValue: Any?,
    ): VFilePropertyChangeEvent {
        val ctor = VFilePropertyChangeEvent::class.java.getDeclaredConstructor(
            Any::class.java,
            VirtualFile::class.java,
            String::class.java,
            Any::class.java,
            Any::class.java,
        )
        return ctor.newInstance(requestor, file, propertyName, oldValue, newValue)
    }

    private fun contentChangeEvent(file: VirtualFile): VFileContentChangeEvent {
        val ctor = VFileContentChangeEvent::class.java.getDeclaredConstructor(
            Any::class.java,
            VirtualFile::class.java,
            Long::class.javaPrimitiveType,
            Long::class.javaPrimitiveType,
        )
        return ctor.newInstance(this, file, 1L, 2L)
    }

    // endregion

    // region VFileCreateEvent & VFileCopyEvent

    @Test
    fun collectChange_createEvent_nonMetadataWithoutFileInfo_isNotChanged() {
        val dir = myFixture.tempDirFixture.findOrCreateDir("plain_dir")
        val collector = ParadoxFileChangeCollector()

        collector.collectChange(listOf(createEvent(dir, "plain.txt")))

        assertFalse(collector.isChanged())
    }

    @Test
    fun collectChange_createEvent_metadataFile_marksChanged() {
        val dir = myFixture.tempDirFixture.findOrCreateDir("mod_root")
        val collector = ParadoxFileChangeCollector()

        collector.collectChange(listOf(createEvent(dir, "descriptor.mod")))

        assertTrue(collector.isChanged())
    }

    @Test
    fun collectChange_createEvent_inTrackedDirectory_incrementsFilePathTracker() {
        val dir = myFixture.tempDirFixture.findOrCreateDir("tracked_dir")
        dir.injectFileInfo(ParadoxGameType.Stellaris, "common/traits")
        val collector = ParadoxFileChangeCollector()
        val beforeCount = ChronicleModificationTrackers.FilePath.modificationCount

        collector.collectChange(listOf(createEvent(dir, "new_trait.txt")))

        assertTrue(collector.isChanged())
        collector.afterVfsChange()
        assertEquals(beforeCount + 1, ChronicleModificationTrackers.FilePath.modificationCount)
    }

    @Test
    fun collectChange_copyEvent_metadataFile_marksChanged() {
        val source = myFixture.addFileToProject("src/descriptor.mod", "name = \"test\"").virtualFile
        val targetDir = myFixture.tempDirFixture.findOrCreateDir("copy_target")
        val collector = ParadoxFileChangeCollector()

        collector.collectChange(listOf(copyEvent(source, targetDir)))

        assertTrue(collector.isChanged())
    }

    // endregion

    // region VFileDeleteEvent & VFileMoveEvent

    @Test
    fun collectChange_deleteEvent_marksChangedAndClearsFileAndLocaleCaches() {
        val vFile = myFixture.configureByText("00_traits.txt", "trait_a = {}").virtualFile
        val fileInfo = ParadoxFileInfo.Default(
            ParadoxPath.resolve("common/traits/00_traits.txt"),
            "",
            ParadoxFileGroup.Script,
            createRootInfo(ParadoxGameType.Stellaris),
        )
        ParadoxAnalysisDataManager.setData(
            vFile,
            ParadoxAnalysisDataManager.Keys.cachedFileInfo,
            LazyValue<ParadoxFileInfo?>().apply { initialize { fileInfo } },
        )
        ParadoxAnalysisDataManager.setData(
            vFile,
            ParadoxAnalysisDataManager.Keys.cachedLocaleConfig,
            LazyValue<CwtLocaleConfig?>().apply { initialize { ParadoxLocaleManager.getLocaleConfig("l_english") } },
        )
        assertNotNull(ParadoxAnalysisDataManager.getData(vFile, ParadoxAnalysisDataManager.Keys.cachedFileInfo))
        assertNotNull(ParadoxAnalysisDataManager.getData(vFile, ParadoxAnalysisDataManager.Keys.cachedLocaleConfig))

        val collector = ParadoxFileChangeCollector()
        collector.collectChange(listOf(deleteEvent(vFile)))

        assertTrue(collector.isChanged())
        collector.afterVfsChange()
        assertNull(ParadoxAnalysisDataManager.getData(vFile, ParadoxAnalysisDataManager.Keys.cachedFileInfo))
        assertNull(ParadoxAnalysisDataManager.getData(vFile, ParadoxAnalysisDataManager.Keys.cachedLocaleConfig))
    }

    @Test
    fun collectChange_moveEvent_inlineScript_marksChangedAndIncrementsTrackers() {
        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/test_inline.txt")
        val vFile = myFixture.configureByText("test_inline.txt", "key = value").virtualFile
        val newParent = myFixture.tempDirFixture.findOrCreateDir("moved_inline")
        val collector = ParadoxFileChangeCollector()
        val beforeFilePath = ChronicleModificationTrackers.FilePath.modificationCount
        val beforeScriptFile = ChronicleModificationTrackers.ScriptFile.modificationCount
        val beforeInlineScripts = ChronicleModificationTrackers.InlineScripts.modificationCount

        collector.collectChange(listOf(moveEvent(vFile, newParent)))

        assertTrue(collector.isChanged())
        collector.afterVfsChange()
        assertEquals(beforeFilePath + 1, ChronicleModificationTrackers.FilePath.modificationCount)
        assertEquals(beforeScriptFile + 1, ChronicleModificationTrackers.ScriptFile.modificationCount)
        assertEquals(beforeInlineScripts + 1, ChronicleModificationTrackers.InlineScripts.modificationCount)
    }

    // endregion

    // region VFilePropertyChangeEvent & VFileContentChangeEvent

    @Test
    fun collectChange_propertyChangeEvent_nonNameProperty_ignored() {
        val vFile = myFixture.configureByText("plain.txt", "a = b").virtualFile
        val collector = ParadoxFileChangeCollector()

        collector.collectChange(listOf(propertyChangeEvent(this, vFile, VirtualFile.PROP_WRITABLE, true, false)))

        assertFalse(collector.isChanged())
    }

    @Test
    fun collectChange_propertyChangeEvent_sameNameForceReload_ignored() {
        val vFile = myFixture.configureByText("plain.txt", "a = b").virtualFile
        val collector = ParadoxFileChangeCollector()

        collector.collectChange(
            listOf(propertyChangeEvent(FileContentUtilCore.FORCE_RELOAD_REQUESTOR, vFile, VirtualFile.PROP_NAME, "plain.txt", "plain.txt"))
        )

        assertFalse(collector.isChanged())
    }

    @Test
    fun collectChange_propertyChangeEvent_renameToMetadata_marksChanged() {
        val vFile = myFixture.configureByText("plain.txt", "a = b").virtualFile
        val collector = ParadoxFileChangeCollector()

        collector.collectChange(listOf(propertyChangeEvent(this, vFile, VirtualFile.PROP_NAME, "plain.txt", "descriptor.mod")))

        assertTrue(collector.isChanged())
    }

    @Test
    fun collectChange_propertyChangeEvent_renameInlineScript_incrementsInlineScriptTracker() {
        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/old_name.txt")
        val vFile = myFixture.configureByText("old_name.txt", "a = b").virtualFile
        val collector = ParadoxFileChangeCollector()
        val beforeInlineScripts = ChronicleModificationTrackers.InlineScripts.modificationCount

        collector.collectChange(listOf(propertyChangeEvent(this, vFile, VirtualFile.PROP_NAME, "old_name.txt", "new_name.txt")))

        assertTrue(collector.isChanged())
        collector.afterVfsChange()
        assertEquals(beforeInlineScripts + 1, ChronicleModificationTrackers.InlineScripts.modificationCount)
    }

    @Test
    fun collectChange_contentChangeEvent_clearsLocaleCacheAndMarksChanged() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/test_l_english.yml")
        val vFile = myFixture.configureByText("test_l_english.yml", "l_english:\n KEY:0 \"val\"").virtualFile
        val collector = ParadoxFileChangeCollector()

        collector.collectChange(listOf(contentChangeEvent(vFile)))

        assertTrue(collector.isChanged())
        collector.afterVfsChange()
        assertNull(ParadoxAnalysisDataManager.getData(vFile, ParadoxAnalysisDataManager.Keys.cachedLocaleConfig))
    }

    @Test
    fun collectChange_contentChangeEvent_metadataFile_marksChanged() {
        val vFile = myFixture.configureByText("launcher-settings.json", "{}").virtualFile
        val collector = ParadoxFileChangeCollector()

        collector.collectChange(listOf(contentChangeEvent(vFile)))

        assertTrue(collector.isChanged())
    }

    // endregion
}
