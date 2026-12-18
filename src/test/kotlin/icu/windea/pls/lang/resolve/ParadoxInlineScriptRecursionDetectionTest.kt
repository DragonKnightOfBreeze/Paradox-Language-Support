package icu.windea.pls.lang.resolve

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.util.ParadoxConfigManager
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 验证 [CwtConfigContext.hasInlineScriptRecursion] 会在未运行任何代码检查时主动解析并识别递归。
 *
 * @see CwtConfigContext.hasInlineScriptRecursion
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxInlineScriptRecursionDetectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections")
        markConfigDirectory("features/inspections/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Recursion Detection Without Inspections

    @Test
    fun hasInlineScriptRecursion_detectsRecursiveUsageWithoutInspection() {
        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/test_rec.txt")
        val file = myFixture.configureByText("test_rec.txt", "inline_script = test_rec")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val configContext = ParadoxConfigManager.getConfigContext(file)!!
        assertTrue(ParadoxInlineScriptService.hasRecursion(configContext))
    }

    @Test
    fun hasInlineScriptRecursion_returnsFalseForNonRecursiveUsage() {
        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/leaf.txt")
        val file = myFixture.configureByText("leaf.txt", "pass = yes")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val configContext = ParadoxConfigManager.getConfigContext(file)!!
        assertFalse(ParadoxInlineScriptService.hasRecursion(configContext))
    }

    // endregion
}
