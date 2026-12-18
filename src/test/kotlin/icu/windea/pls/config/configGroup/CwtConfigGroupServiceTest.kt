package icu.windea.pls.config.configGroup

import com.intellij.openapi.project.Project
import com.intellij.openapi.project.ProjectManager
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.util.concurrent.atomic.AtomicInteger

/**
 * @see CwtConfigGroupService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtConfigGroupServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun getInstance_defaultProject_delegatesToApplicationService() {
        val appService = CwtConfigGroupService.getInstance()
        val defaultService = CwtConfigGroupService.getInstance(ProjectManager.getInstance().defaultProject)
        val nullService = CwtConfigGroupService.getInstance(null)

        Assert.assertSame(appService, defaultService)
        Assert.assertSame(appService, nullService)
    }

    @Test
    fun getConfigGroup_andGetConfigGroups_cachesPerGameType() {
        val service = CwtConfigGroupService.getInstance(project)
        val first = service.getConfigGroup(ParadoxGameType.Stellaris)
        val second = service.getConfigGroup(ParadoxGameType.Stellaris)
        val groups = service.getConfigGroups()

        Assert.assertSame(first, second)
        Assert.assertEquals(ParadoxGameType.entries.size, groups.size)
        Assert.assertTrue(groups.containsKey(ParadoxGameType.Core))
        Assert.assertTrue(groups.containsKey(ParadoxGameType.Stellaris))
    }

    @Test
    fun checkConfigGroupInitialized_requiresBothCoreAndTargetInitialized() {
        val service = CwtConfigGroupService.getInstance(project)
        val coreGroup = service.getConfigGroup(ParadoxGameType.Core)
        val vic3Group = service.getConfigGroup(ParadoxGameType.Vic3)
        val prevCore = coreGroup.initialized
        val prevVic3 = vic3Group.initialized
        try {
            coreGroup.initialized = true
            vic3Group.initialized = false
            Assert.assertFalse(service.checkConfigGroupInitialized(ParadoxGameType.Vic3))
            Assert.assertTrue(service.checkConfigGroupInitialized(ParadoxGameType.Core))

            coreGroup.initialized = false
            vic3Group.initialized = true
            Assert.assertFalse(service.checkConfigGroupInitialized(ParadoxGameType.Vic3))

            runBlocking {
                service.processConfigGroups(listOf(coreGroup, vic3Group), refresh = true)
            }
            Assert.assertTrue(service.checkConfigGroupInitialized(ParadoxGameType.Vic3))
        } finally {
            coreGroup.initialized = prevCore
            vic3Group.initialized = prevVic3
        }
    }

    @Test
    fun updateRefreshStatus_broadcastsTopicNotification() {
        val notifications = AtomicInteger(0)
        project.messageBus.connect(testRootDisposable).subscribe(
            CwtConfigGroupRefreshStatusListener.TOPIC,
            object : CwtConfigGroupRefreshStatusListener {
                override fun onChange(project: Project) {
                    notifications.incrementAndGet()
                }
            },
        )

        CwtConfigGroupService.getInstance(project).updateRefreshStatus()

        Assert.assertEquals(1, notifications.get())
    }
}
