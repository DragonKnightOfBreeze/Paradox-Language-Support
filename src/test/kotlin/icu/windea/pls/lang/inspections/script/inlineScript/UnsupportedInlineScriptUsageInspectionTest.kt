package icu.windea.pls.lang.inspections.script.inlineScript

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
 * @see UnsupportedInlineScriptUsageInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class UnsupportedInlineScriptUsageInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections")
        markConfigDirectory("features/inspections/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        myFixture.enableInspections(UnsupportedInlineScriptUsageInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun normalTxtFile_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/00_effects.txt")
        myFixture.configureByText("00_effects.txt", "e1 = { inline_script = test_script }")
        myFixture.checkHighlighting()
    }

    @Test
    fun assetFile_reportsWarning() {
        val m1 = ChronicleInspectionBundle.message("script.unsupportedInlineScriptUsage.desc.1")
        markFileInfo(ParadoxGameType.Stellaris, "gfx/models/test.asset")
        myFixture.configureByText("test.asset") {
            """
            entity = {
                ${warning(m1)}inline_script${warningEnd()} = test_script
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }
}
