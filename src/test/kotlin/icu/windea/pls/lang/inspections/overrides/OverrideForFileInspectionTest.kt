package icu.windea.pls.lang.inspections.overrides

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.inspections.ChronicleInspectionBundle
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.dsl.configureByText
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see OverrideForFileInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class OverrideForFileInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections")
        markConfigDirectory("features/inspections/.config")
        initConfigGroups(project, gameType)
        myFixture.enableInspections(OverrideForFileInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun singleFile_noWarning() {
        markFileInfo(gameType, "common/test_entities/01_entities.txt")
        myFixture.configureByText("01_entities.txt", "entity_1 = {}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun overridingFiles_reportsWeakWarningAndNavigateFix() {
        val path = "common/test_entities/01_entities.txt"
        val m1 = ChronicleInspectionBundle.message("overrides.overrideForFile.desc", path)

        markFileInfo(gameType, path)
        myFixture.configureByText("01_entities.txt", "entity_1 = {}")

        markFileInfo(gameType, path)
        myFixture.configureByText("01_entities.copy.txt") {
            "${weakWarning(m1)}entity_2 = {}${weakWarningEnd()}"
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()

        val fixName = ChronicleInspectionBundle.message("fix.navigateTo.overridingFiles.name")
        assertTrue(myFixture.getAllQuickFixes().any { it.text == fixName })
    }

    @Test
    fun differentPath_noWarning() {
        markFileInfo(gameType, "common/test_entities/01_entities.txt")
        myFixture.configureByText("01_entities.txt", "entity_1 = {}")

        markFileInfo(gameType, "common/test_entities/02_entities.txt")
        myFixture.configureByText("02_entities.txt", "entity_2 = {}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }
}
