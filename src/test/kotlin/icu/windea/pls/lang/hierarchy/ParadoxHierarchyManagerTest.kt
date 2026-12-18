package icu.windea.pls.lang.hierarchy

import com.intellij.ide.hierarchy.HierarchyBrowserManager
import com.intellij.ide.util.treeView.AlphaComparator
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxHierarchyManager
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxHierarchyManagerTest : BasePlatformTestCase() {
    private var oldSortAlphabetically = false

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        val state = HierarchyBrowserManager.getInstance(project).state
        oldSortAlphabetically = state?.SORT_ALPHABETICALLY ?: false
    }

    @After
    fun doTearDown() {
        HierarchyBrowserManager.getInstance(project).state?.SORT_ALPHABETICALLY = oldSortAlphabetically
    }

    @Test
    fun getComparator_reflectsSortAlphabeticallySetting() {
        val state = HierarchyBrowserManager.getInstance(project).state!!
        state.SORT_ALPHABETICALLY = true
        assertSame(AlphaComparator.getInstance(), ParadoxHierarchyManager.getComparator(project))

        state.SORT_ALPHABETICALLY = false
        assertNull(ParadoxHierarchyManager.getComparator(project))
    }
}
