package icu.windea.pls.lang.inspections.script.common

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
 * @see UnresolvedScriptedVariableInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class UnresolvedScriptedVariableInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private lateinit var inspection: UnresolvedScriptedVariableInspection

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections")
        inspection = UnresolvedScriptedVariableInspection()
        myFixture.enableInspections(inspection)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun resolvedLocalAndGlobal_noError() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_vars.txt")
        myFixture.configureByText("00_vars.txt", "@global_var = 10")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        myFixture.configureByText("test.txt") {
            """
            @local_var = 1
            k1 = @local_var
            k2 = @global_var
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun unresolved_reportsUnknownSymbolAndFixes() {
        val m1 = ChronicleInspectionBundle.message("script.unresolvedScriptedVariable.desc", "missing_var")
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        myFixture.configureByText("test.txt") {
            """
            k = ${error(m1)}@missing_var${errorEnd()}
            """.trimIndent()
        }
        myFixture.checkHighlighting()

        val localFixName = ChronicleInspectionBundle.message("fix.introduceLocalScriptedVariable.name", "missing_var")
        val globalFixName = ChronicleInspectionBundle.message("fix.introduceGlobalScriptedVariable.name", "missing_var")
        val fixNames = myFixture.getAllQuickFixes().map { it.text }
        assertTrue(localFixName in fixNames)
        assertTrue(globalFixName in fixNames)
    }

    @Test
    fun parameterized_skipped() {
        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/test.txt")
        myFixture.configureByText("test.txt", "k = @\$PARAM$")
        myFixture.checkHighlighting()
    }

    @Test
    fun ignoreInInlineScriptFiles_skipsInlineScript() {
        inspection.ignoreInInlineScriptFiles = true
        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/test.txt")
        val file = myFixture.configureByText("test.txt", "k = @missing_var")
        assertFalse(inspection.isAvailableForFile(file))
    }
}
