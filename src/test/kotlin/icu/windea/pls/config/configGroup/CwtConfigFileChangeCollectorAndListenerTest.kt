package icu.windea.pls.config.configGroup

import com.intellij.openapi.application.runWriteAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.util.concurrent.atomic.AtomicInteger

/**
 * @see CwtConfigFileChangeCollector
 * @see CwtConfigFileListener
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtConfigFileChangeCollectorAndListenerTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() {
        val service = CwtConfigGroupService.getInstance(project)
        service.getConfigGroups().values.forEach { it.changed = false }
        clearIntegrationTest()
    }

    @Test
    fun vfsChange_ignoresNonCwtFiles() {
        markConfigDirectory("injected_vfs_ignore")
        val coreDir = myFixture.tempDirFixture.findOrCreateDir("injected_vfs_ignore/core")
        val service = CwtConfigGroupService.getInstance(project)
        service.getConfigGroups().values.forEach { it.changed = false }

        runWriteAction {
            val txt = coreDir.createChildData(this, "notes.txt")
            VfsUtil.saveText(txt, "not cwt")
            txt.rename(this, "notes_renamed.txt")
            txt.delete(this)
        }

        assertFalse(service.getConfigGroup(ParadoxGameType.Core).changed)
        assertFalse(service.getConfigGroup(ParadoxGameType.Stellaris).changed)
    }

    @Test
    fun vfsChange_marksCoreAndSpecificGroupsForInjectedCoreCwtEvents() {
        markConfigDirectory("injected_vfs_core")
        val coreDir = myFixture.tempDirFixture.findOrCreateDir("injected_vfs_core/core")
        val targetDir = myFixture.tempDirFixture.findOrCreateDir("injected_vfs_core/core/sub")
        val service = CwtConfigGroupService.getInstance(project)
        service.getConfigGroups().values.forEach { it.changed = false }

        val notifications = AtomicInteger(0)
        project.messageBus.connect(testRootDisposable).subscribe(
            CwtConfigGroupRefreshStatusListener.TOPIC,
            object : CwtConfigGroupRefreshStatusListener {
                override fun onChange(project: Project) {
                    notifications.incrementAndGet()
                }
            },
        )

        runWriteAction {
            val cwt = coreDir.createChildData(this, "sample.cwt")
            VfsUtil.saveText(cwt, "a = b\n")
            cwt.copy(this, targetDir, "copied.CWT")
            cwt.rename(this, "renamed.cwt")
            cwt.move(this, targetDir)
            cwt.delete(this)
        }

        assertTrue(service.getConfigGroup(ParadoxGameType.Core).changed)
        assertTrue(service.getConfigGroup(ParadoxGameType.Stellaris).changed)
        assertTrue(notifications.get() >= 1)
    }

    @Test
    fun afterVfsChange_doesNothingWhenNoEventsCollected() {
        val collector = CwtConfigFileChangeCollector()
        collector.collectChange(emptyList())

        assertFalse(collector.isChanged())
        collector.afterVfsChange()
    }
}
