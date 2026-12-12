package icu.windea.pls.lang.inspections.script.event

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
 * @see NonTriggeredEventInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class NonTriggeredEventInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections")
        markConfigDirectory("features/inspections/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
        myFixture.enableInspections(NonTriggeredEventInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun triggeredEvent_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "events/test_events.txt")
        myFixture.configureByText("test_events.txt") {
            """
            namespace = test
            event = {
                id = test.1
                is_triggered_only = yes
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()
    }

    @Test
    fun inheritedEvent_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "events/test_events.txt")
        myFixture.configureByText("test_events.txt") {
            """
            namespace = test
            event = {
                id = test.1
                is_triggered_only = yes
            }
            event = {
                id = test.2
                base = test.1
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun nonTriggeredEvent_reportsWarningAndAppliesFix() {
        val m1 = ChronicleInspectionBundle.message("script.nonTriggeredEvent.desc")
        markFileInfo(ParadoxGameType.Stellaris, "events/test_events.txt")
        myFixture.configureByText("test_events.txt") {
            """
            namespace = test
            ${warning(m1)}<caret>event${warningEnd()} = {
                id = test.1
            }
            """.trimIndent()
        }
        myFixture.checkHighlighting()

        val fixName = ChronicleInspectionBundle.message("script.nonTriggeredEvent.fix.1.name")
        val fix = myFixture.findSingleIntention(fixName)
        myFixture.launchAction(fix)
        myFixture.checkResult(
            """
            namespace = test
            event = {
                id = test.1
                is_triggered_only = yes
            }
            """.trimIndent()
        )
    }
}
