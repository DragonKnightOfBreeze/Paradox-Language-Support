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
import icu.windea.pls.script.text.ParadoxScriptTextBuilder.parameter as p
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ConditionalStatementToBlockFormInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ConditionalStatementToBlockFormInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val inspection = ConditionalStatementToBlockFormInspection()

    @Before
    fun doSetUp() {
        markIntegrationTest()
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun convertiblePropertyForm_reportsInfoAndAppliesModCommandFix() {
        val m1 = ChronicleInspectionBundle.message("script.conditionalStatementToBlockForm.desc")
        val fixName = ChronicleInspectionBundle.message("script.conditionalStatementToBlockForm.fix.1.name")
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        myFixture.configureByText("test.txt", "k = { PARAM = ${p("PARAM", "no")} }")

        val problems = ProgressManager.getInstance().runProcess(
            Computable { inspection.processFile(myFixture.file, InspectionManager.getInstance(project)) },
            EmptyProgressIndicator(),
        )
        val problem = problems.single()
        assertEquals(m1, problem.descriptionTemplate)
        assertEquals(ProblemHighlightType.GENERIC_ERROR_OR_WARNING, problem.highlightType)
        assertEquals("PARAM", problem.psiElement.text)

        val fix = problem.fixes?.singleOrNull() ?: error("Expected a single quick fix")
        assertEquals(fixName, fix.familyName)
        fix.applyFix(project, problem)
        myFixture.checkResult("k = { [[PARAM] PARAM = ${p("PARAM")} ] }")
    }

    @Test
    fun nonConvertible_noInfo() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        myFixture.configureByText("test.txt", "k = { PARAM = ${p("OTHER", "no")} }")

        val problems = ProgressManager.getInstance().runProcess(
            Computable { inspection.processFile(myFixture.file, InspectionManager.getInstance(project)) },
            EmptyProgressIndicator(),
        )
        assertEmpty(problems)
    }
}
