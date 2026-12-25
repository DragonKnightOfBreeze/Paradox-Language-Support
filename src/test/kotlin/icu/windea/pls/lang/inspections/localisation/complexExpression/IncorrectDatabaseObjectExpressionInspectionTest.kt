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
 * @see IncorrectDatabaseObjectExpressionInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class IncorrectDatabaseObjectExpressionInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_localisation_csv")
        markConfigDirectory("features/inspections_localisation_csv/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        myFixture.enableInspections(IncorrectDatabaseObjectExpressionInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun validDatabaseObject_noError() {
        markFileInfo(ParadoxGameType.Stellaris, "common/governments/civics/00_civics.txt")
        myFixture.configureByText("00_civics.txt", "my_civic = {}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "['civic:my_civic']"
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun unresolvedDatabaseObjectType_reportsError() {
        val m1 = ChronicleBundle.message("complexExpression.unresolvedDatabaseObjectType", "unknown_type")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "['${error(m1)}unknown_type${errorEnd()}:some_obj']"
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun unresolvedDatabaseObject_reportsErrorWithoutEscapeFix() {
        val m1 = ChronicleBundle.message("complexExpression.unresolvedDatabaseObject", "missing_civic", "civic")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "['civic:${error(m1)}missing_civic${errorEnd()}']"
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()

        val fixName = ChronicleInspectionBundle.message("fix.escapeCommand.name")
        assertTrue(myFixture.getAllQuickFixes().none { it.text == fixName })
    }

    @Test
    fun malformedDatabaseObject_reportsErrorAndRegistersEscapeFix() {
        val m1 = ChronicleBundle.message("complexExpression.malformedDatabaseObjectExpression", "civic:")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "prefix ['${error(m1)}civic:${errorEnd()}'] suffix"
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
             key: "prefix [['civic:'] suffix"
            """.trimIndent()
        )
    }
}
