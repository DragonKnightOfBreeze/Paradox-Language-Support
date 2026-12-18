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
 * @see UnusedDynamicValueInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class UnusedDynamicValueInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections")
        markConfigDirectory("features/inspections/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        myFixture.enableInspections(UnusedDynamicValueInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun usedDynamicValue_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/00_effects.txt")
        myFixture.configureByText("00_effects.txt") {
            """
            my_effect = {
                set_fleet_flag = my_flag
                remove_fleet_flag = my_flag
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun unusedDynamicValue_reportsWarning() {
        val m1 = ChronicleInspectionBundle.message("script.unusedDynamicValue.desc", "unused_flag", "fleet_flag")
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/00_effects.txt")
        myFixture.configureByText("00_effects.txt") {
            """
            my_effect = {
                set_fleet_flag = ${weakWarning(m1)}unused_flag${weakWarningEnd()}
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun parameterizedDynamicValue_skipped() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/00_effects.txt")
        myFixture.configureByText("00_effects.txt") {
            """
            my_effect = {
                set_fleet_flag = flag_${'$'}PARAM$
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }
}
