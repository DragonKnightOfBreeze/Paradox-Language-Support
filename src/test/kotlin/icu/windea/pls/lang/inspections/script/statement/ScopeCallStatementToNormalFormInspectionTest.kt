package icu.windea.pls.lang.inspections.script.statement

import com.intellij.codeInspection.InspectionManager
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.util.Computable
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.inspections.ChronicleInspectionBundle
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ScopeCallStatementToNormalFormInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ScopeCallStatementToNormalFormInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val inspection = ScopeCallStatementToNormalFormInspection()

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections")
        markConfigDirectory("features/inspections/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris, ParadoxGameType.Eu5)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun safeScopeCall_eu5_reportsInfoAndAppliesModCommandFix() {
        val m1 = ChronicleInspectionBundle.message("script.scopeCallStatementToNormalForm.desc")
        val fixName = ChronicleInspectionBundle.message("script.scopeCallStatementToNormalForm.fix.1.name")
        markFileInfo(ParadoxGameType.Eu5, "common/scripted_effects/test.txt")
        myFixture.configureByText("test.txt", "test_effect = { owner ?= { set_fleet_flag = x } }")

        val problems = ProgressManager.getInstance().runProcess(
            Computable { inspection.processFile(myFixture.file, InspectionManager.getInstance(project)) },
            EmptyProgressIndicator(),
        )
        val problem = problems.single()
        assertEquals(m1, problem.descriptionTemplate)
        assertEquals(ProblemHighlightType.GENERIC_ERROR_OR_WARNING, problem.highlightType)

        val fix = problem.fixes?.singleOrNull() ?: error("Expected a single quick fix")
        assertEquals(fixName, fix.familyName)
        fix.applyFix(project, problem)
        myFixture.checkResult("test_effect = { owner = { set_fleet_flag = x } }")
    }

    @Test
    fun safeScopeCall_stellaris_reportsInfoAndAppliesModCommandFix() {
        val m1 = ChronicleInspectionBundle.message("script.scopeCallStatementToNormalForm.desc")
        val fixName = ChronicleInspectionBundle.message("script.scopeCallStatementToNormalForm.fix.1.name")
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/test.txt")
        myFixture.configureByText("test.txt", "test_effect = { owner? = { set_fleet_flag = x } }")

        val problems = ProgressManager.getInstance().runProcess(
            Computable { inspection.processFile(myFixture.file, InspectionManager.getInstance(project)) },
            EmptyProgressIndicator(),
        )
        val problem = problems.single()
        assertEquals(m1, problem.descriptionTemplate)
        assertEquals(ProblemHighlightType.GENERIC_ERROR_OR_WARNING, problem.highlightType)

        val fix = problem.fixes?.singleOrNull() ?: error("Expected a single quick fix")
        assertEquals(fixName, fix.familyName)
        fix.applyFix(project, problem)
        myFixture.checkResult("test_effect = { owner = { set_fleet_flag = x } }")
    }

    @Test
    fun normalScopeCall_noInfo() {
        markFileInfo(ParadoxGameType.Eu5, "common/scripted_effects/test.txt")
        myFixture.configureByText("test.txt", "test_effect = { owner = { set_fleet_flag = x } }")

        val problems = ProgressManager.getInstance().runProcess(
            Computable { inspection.processFile(myFixture.file, InspectionManager.getInstance(project)) },
            EmptyProgressIndicator(),
        )
        assertEmpty(problems)
    }
}
