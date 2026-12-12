package icu.windea.pls.lang.inspections.script.complexExpression

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.dsl.configureByText
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see IncorrectArrayDefineReferenceExpressionInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class IncorrectArrayDefineReferenceExpressionInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_script")
        markConfigDirectory("features/inspections_script/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
        myFixture.enableInspections(IncorrectArrayDefineReferenceExpressionInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun validArrayDefineReference_noError() {
        markFileInfo(ParadoxGameType.Stellaris, "common/defines/00_defines.txt")
        myFixture.configureByText("00_defines.txt") {
            """
            NGameplay = {
                MY_ARRAY = { 10 20 }
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex_exps/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_1 = {
                array_define_ref_prop = "NGameplay|MY_ARRAY|0"
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun indexOutOfBounds_reportsError() {
        markFileInfo(ParadoxGameType.Stellaris, "common/defines/00_defines.txt")
        myFixture.configureByText("00_defines.txt") {
            """
            NGameplay = {
                MY_ARRAY = { 10 20 }
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val m1 = ChronicleBundle.message("complexExpression.indexOutOfBounds", 5, 2)
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex_exps/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_1 = {
                array_define_ref_prop = "NGameplay|MY_ARRAY|${error(m1)}5${errorEnd()}"
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun notArrayDefine_reportsError() {
        markFileInfo(ParadoxGameType.Stellaris, "common/defines/00_defines.txt")
        myFixture.configureByText("00_defines.txt") {
            """
            NGameplay = {
                SCALAR_DEFINE = 10
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val m1 = ChronicleBundle.message("complexExpression.notArrayDefine", "SCALAR_DEFINE")
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex_exps/test.txt")
        myFixture.configureByText("test.txt") {
            """
            item_1 = {
                array_define_ref_prop = "NGameplay|${error(m1)}SCALAR_DEFINE${errorEnd()}|0"
            }
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }
}
