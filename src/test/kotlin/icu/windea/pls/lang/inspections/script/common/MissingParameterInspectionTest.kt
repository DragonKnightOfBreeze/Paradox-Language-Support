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
 * @see MissingParameterInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class MissingParameterInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections")
        markConfigDirectory("features/inspections/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        myFixture.enableInspections(MissingParameterInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Parameter Checks

    @Test
    fun allRequiredParametersPassed_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/00_effects.txt")
        myFixture.configureByText("00_effects.txt") {
            """
            my_effect = {
                set_fleet_flag = ${'$'}PARAM$
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/01_caller.txt")
        myFixture.configureByText("01_caller.txt") {
            """
            caller_effect = {
                my_effect = { PARAM = flag_a }
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun missingSingleParameter_reportsWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/00_effects.txt")
        myFixture.configureByText("00_effects.txt") {
            """
            my_effect = {
                set_fleet_flag = ${'$'}PARAM$
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val m1 = ChronicleInspectionBundle.message("script.missingParameter.desc.1", "PARAM")
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/01_caller.txt")
        myFixture.configureByText("01_caller.txt") {
            """
            caller_effect = {
                ${warning(m1)}my_effect${warningEnd()} = yes
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun missingMultipleParameters_reportsWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/00_effects.txt")
        myFixture.configureByText("00_effects.txt") {
            """
            my_effect = {
                set_fleet_flag = ${'$'}P1$
                set_ship_flag = ${'$'}P2$
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val m2 = ChronicleInspectionBundle.message("script.missingParameter.desc.2", "P1, P2")
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/01_caller.txt")
        myFixture.configureByText("01_caller.txt") {
            """
            caller_effect = {
                ${warning(m2)}my_effect${warningEnd()} = yes
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun optionalParameter_notRequired() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/00_effects.txt")
        myFixture.configureByText("00_effects.txt") {
            """
            my_effect = {
                set_fleet_flag = ${'$'}PARAM|default_flag$
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/01_caller.txt")
        myFixture.configureByText("01_caller.txt") {
            """
            caller_effect = {
                my_effect = yes
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    // endregion
}
