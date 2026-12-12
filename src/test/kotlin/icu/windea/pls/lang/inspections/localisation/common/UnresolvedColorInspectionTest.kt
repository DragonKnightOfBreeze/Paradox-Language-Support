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
 * @see UnresolvedColorInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class UnresolvedColorInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_localisation_csv")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        myFixture.enableInspections(UnresolvedColorInspection::class.java)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun resolvedColor_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "interface/fonts.gfx")
        myFixture.configureByText(
            "fonts.gfx",
            """
            bitmapfonts = {
                textcolors = {
                    R = { 242 86 70 }
                }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "§RRed Text§!"
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun unresolvedColor_reportsWarning() {
        val m1 = ChronicleInspectionBundle.message("localisation.unresolvedColor.desc", "Z")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "§${error(m1)}Z${errorEnd()}Unknown Color§!"
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }
}
