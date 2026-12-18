package icu.windea.pls.lang.inspections.script.inlineScript

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.indexing.FileBasedIndex
import icu.windea.pls.base.settings.ChronicleSettings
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
 * @see ConflictingInlineScriptUsageInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ConflictingInlineScriptUsageInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_script")
        markConfigDirectory("features/inspections_script/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        myFixture.enableInspections(ConflictingInlineScriptUsageInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun consistentUsages_noWarning() {
        val inferenceSettings = ChronicleSettings.getInstance().state.inference
        val oldFast = inferenceSettings.configContextForInlineScriptsFast
        inferenceSettings.configContextForInlineScriptsFast = false
        try {
            val itemsFile = myFixture.addFileToProject("00_items.txt", "s1 = { inline_script = test_ok }\ns2 = { inline_script = test_ok }").virtualFile
            itemsFile.injectFileInfo(ParadoxGameType.Stellaris, "common/test_scope_items/00_items.txt")
            FileBasedIndex.getInstance().requestReindex(itemsFile)
            IndexingTestUtil.waitUntilIndexesAreReady(project)

            markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/test_ok.txt")
            myFixture.configureByText("test_ok.txt", "country_only = yes")
            IndexingTestUtil.waitUntilIndexesAreReady(project)
            myFixture.checkHighlighting()
        } finally {
            inferenceSettings.configContextForInlineScriptsFast = oldFast
        }
    }

    @Test
    fun conflictingUsages_reportsWarningAndGotoFix() {
        val inferenceSettings = ChronicleSettings.getInstance().state.inference
        val oldFast = inferenceSettings.configContextForInlineScriptsFast
        inferenceSettings.configContextForInlineScriptsFast = false
        try {
            val scopeFile = myFixture.addFileToProject("00_scope.txt", "s1 = { inline_script = test_conflict }").virtualFile
            scopeFile.injectFileInfo(ParadoxGameType.Stellaris, "common/test_scope_items/00_scope.txt")
            FileBasedIndex.getInstance().requestReindex(scopeFile)
            val mechFile = myFixture.addFileToProject("00_mech.txt", "m1 = { inline_script = test_conflict }").virtualFile
            mechFile.injectFileInfo(ParadoxGameType.Stellaris, "common/test_mechs/00_mech.txt")
            FileBasedIndex.getInstance().requestReindex(mechFile)
            IndexingTestUtil.waitUntilIndexesAreReady(project)

            val m1 = ChronicleInspectionBundle.message("script.conflictingInlineScriptUsage.desc", "test_conflict")
            markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/test_conflict.txt")
            myFixture.configureByText("test_conflict.txt") {
                "${warning(m1)}hp = 1${warningEnd()}"
            }
            IndexingTestUtil.waitUntilIndexesAreReady(project)
            myFixture.checkHighlighting()

            val fixName = ChronicleInspectionBundle.message("fix.gotoInlineScriptUsages.fix")
            assertTrue(myFixture.getAllQuickFixes().any { it.text == fixName })
        } finally {
            inferenceSettings.configContextForInlineScriptsFast = oldFast
        }
    }
}
