package icu.windea.pls.lang.inspections.localisation.complexExpression

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleBundle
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
 * @see IncorrectCommandExpressionInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class IncorrectCommandExpressionInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_localisation_csv")
        markConfigDirectory("features/inspections_localisation_csv/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
        myFixture.enableInspections(IncorrectCommandExpressionInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun validCommandExpression_noError() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "[Root.GetName]"
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun malformedCommandExpression_reportsErrorAndRegistersEscapeFix() {
        val m1 = ChronicleBundle.message("complexExpression.malformedCommandExpression", "Root.bad!field")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "prefix [${error(m1)}Root.bad!field${errorEnd()}] suffix"
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()

        val fixName = ChronicleInspectionBundle.message("fix.escapeCommand.name")
        val fix = myFixture.getAllQuickFixes().find { it.text == fixName }
        assertNotNull(fix)
        myFixture.launchAction(fix!!)
        myFixture.checkResult(
            """
            l_english:
             key: "prefix [[Root.bad!field] suffix"
            """.trimIndent()
        )
    }
}
