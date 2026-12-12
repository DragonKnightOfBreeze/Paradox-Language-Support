package icu.windea.pls.config.configGroup

import com.intellij.openapi.util.Key
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import kotlinx.coroutines.runBlocking
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtConfigGroup
 */
@RunWith(JUnit4::class)
class CwtConfigGroupTest : BasePlatformTestCase() {
    @Test
    fun create_setsProjectAndGameTypeAndInitialState() {
        val group = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)

        assertEquals(project, group.project)
        assertEquals(ParadoxGameType.Stellaris, group.gameType)
        assertFalse(group.initialized)
        assertFalse(group.changed)
        assertEquals(0L, group.modificationTracker.modificationCount)
        assertNotNull(group.dataModel)
        assertNotNull(group.initializer)
    }

    @Test
    fun equalsAndHashCode_comparesByProjectAndGameType() {
        val first = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
        val second = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
        val otherGame = CwtConfigGroup.create(project, ParadoxGameType.Hoi4)

        assertEquals(first, second)
        assertEquals(first.hashCode(), second.hashCode())
        Assert.assertNotEquals(first, otherGame)
        assertEquals("CwtConfigGroupBase(gameType=stellaris, project=$project)", first.toString())
    }

    @Test
    fun init_initializesGroupAndIncrementsModificationTracker() {
        val group = CwtConfigGroup.create(project, ParadoxGameType.Core)
        val initialCount = group.modificationTracker.modificationCount

        runBlocking {
            group.init()
        }

        assertTrue(group.initialized)
        assertEquals(initialCount + 1, group.modificationTracker.modificationCount)
    }

    @Test
    fun clear_resetsDataModelAndUserData() {
        val group = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
        val key = Key.create<String>("pls.test.configGroup.key")
        group.putUserData(key, "cached")
        group.initializer.enums["test_enum"] = null

        group.clear()

        assertTrue(group.dataModel.enums.isEmpty())
        assertNull(group.getUserData(key))
    }
}
