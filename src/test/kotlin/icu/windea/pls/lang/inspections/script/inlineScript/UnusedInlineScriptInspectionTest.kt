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
 * @see UnusedInlineScriptInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class UnusedInlineScriptInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections")
        markConfigDirectory("features/inspections/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        myFixture.enableInspections(UnusedInlineScriptInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun usedInlineScript_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/00_effects.txt")
        myFixture.configureByText("00_effects.txt") {
            """
            my_effect = {
                inline_script = test_used
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/test_used.txt")
        myFixture.configureByText("test_used.txt", "pass = yes")
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun unusedInlineScript_reportsWarning() {
        val m1 = ChronicleInspectionBundle.message("script.unusedInlineScript.desc", "test_unused")
        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/test_unused.txt")
        myFixture.configureByText("test_unused.txt") {
            "${weakWarning(m1)}pass = yes${weakWarningEnd()}"
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }
}
