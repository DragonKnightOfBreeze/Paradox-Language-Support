package icu.windea.pls.lang.inspections.script.event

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
 * @see MissingEventNamespaceInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class MissingEventNamespaceInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private lateinit var inspection: MissingEventNamespaceInspection

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections")
        markConfigDirectory("features/inspections/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris, ParadoxGameType.Eu5)
        inspection = MissingEventNamespaceInspection()
        myFixture.enableInspections(inspection)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun withNamespace_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "events/test_events.txt")
        myFixture.configureByText("test_events.txt") {
            """
            namespace = test
            event = {
                id = test.1
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun missingNamespace_reportsWarning() {
        val m1 = ChronicleInspectionBundle.message("script.missingEventNamespace.desc")
        markFileInfo(ParadoxGameType.Stellaris, "events/test_events.txt")
        myFixture.configureByText("test_events.txt") {
            """
            ${warning(m1)}event = {
                id = test.1
            }${warningEnd()}
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun nonEventFile_notAvailable() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test/test.txt")
        val file = myFixture.configureByText("test.txt", "a = 1")
        assertFalse(inspection.isAvailableForFile(file))
    }
}
