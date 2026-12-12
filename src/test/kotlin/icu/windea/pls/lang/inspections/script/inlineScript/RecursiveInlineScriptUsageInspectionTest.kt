package icu.windea.pls.lang.inspections.script.inlineScript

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
 * @see RecursiveInlineScriptUsageInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class RecursiveInlineScriptUsageInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections")
        markConfigDirectory("features/inspections/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        myFixture.enableInspections(RecursiveInlineScriptUsageInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun nonRecursiveUsage_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/leaf.txt")
        myFixture.configureByText("leaf.txt", "pass = yes")
        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/parent.txt")
        myFixture.configureByText("parent.txt", "inline_script = leaf")
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun recursiveUsage_reportsWarningAndGotoFix() {
        val m1 = ChronicleInspectionBundle.message("script.recursiveInlineScriptUsage.desc", "test_rec")
        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/test_rec.txt")
        myFixture.configureByText("test_rec.txt") {
            "${warning(m1)}inline_script = test_rec${warningEnd()}"
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()

        val fixName = ChronicleInspectionBundle.message("fix.gotoInlineScriptUsages.fix")
        assertTrue(myFixture.getAllQuickFixes().any { it.text == fixName })
    }
}
