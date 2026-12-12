package icu.windea.pls.lang.fixes

import com.intellij.codeInspection.InspectionManager
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.csv.psi.ParadoxCsvColumn
import icu.windea.pls.lang.inspections.ChronicleInspectionBundle
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptString
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see QuoteLiteralFix
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class QuoteLiteralFixTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun quoteScriptString_addsDoubleQuotes() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        myFixture.configureByText("test.txt", "key = <caret>foo_bar")
        val element = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptString>(withSelf = true)!!
        val fix = QuoteLiteralFix()

        assertEquals(ChronicleInspectionBundle.message("fix.quoteLiteral.name"), fix.familyName)

        val descriptor = InspectionManager.getInstance(project).createProblemDescriptor(
            element,
            "Test problem",
            fix,
            ProblemHighlightType.GENERIC_ERROR_OR_WARNING,
            true
        )
        fix.applyFix(project, descriptor)
        myFixture.checkResult("key = \"foo_bar\"")
    }

    @Test
    fun quoteCsvColumn_addsDoubleQuotes() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test.csv")
        myFixture.configureByText("test.csv", "col1;col2\n<caret>val1;val2")
        val element = myFixture.findElementAtCaret()!!.parentOfType<ParadoxCsvColumn>(withSelf = true)!!
        val fix = QuoteLiteralFix()

        val descriptor = InspectionManager.getInstance(project).createProblemDescriptor(
            element,
            "Test problem",
            fix,
            ProblemHighlightType.GENERIC_ERROR_OR_WARNING,
            true
        )
        fix.applyFix(project, descriptor)
        myFixture.checkResult("col1;col2\n\"val1\";val2")
    }
}
