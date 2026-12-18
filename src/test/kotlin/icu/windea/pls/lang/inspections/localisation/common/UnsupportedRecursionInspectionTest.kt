package icu.windea.pls.lang.inspections.localisation.common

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
 * @see UnsupportedRecursionInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class UnsupportedRecursionInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_localisation_csv")
        myFixture.enableInspections(UnsupportedRecursionInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun acyclicLocalisationReference_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             KEY_BASE: "Base"
             KEY_USE: "${'$'}KEY_BASE${'$'}"
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun recursiveLocalisationReference_reportsWarningAndRegistersFix() {
        val m1 = ChronicleInspectionBundle.message("localisation.unsupportedRecursion.desc.1")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             ${warning(m1)}KEY_A${warningEnd()}: "${'$'}KEY_B${'$'}"
             ${warning(m1)}KEY_B${warningEnd()}: "${'$'}KEY_A${'$'}"
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()

        val fixName = ChronicleInspectionBundle.message("fix.navigateTo.recursions.name")
        assertTrue(myFixture.getAllQuickFixes().any { it.text == fixName })
    }
}
