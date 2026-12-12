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
 * @see UnresolvedConceptInspection
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class UnresolvedConceptInspectionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private lateinit var inspection: UnresolvedConceptInspection

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections_localisation_csv")
        markConfigDirectory("features/inspections_localisation_csv/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
        inspection = UnresolvedConceptInspection()
        myFixture.enableInspections(inspection)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun resolvedConcept_noWarning() {
        markFileInfo(ParadoxGameType.Stellaris, "common/game_concepts/00_concepts.txt")
        myFixture.configureByText("00_concepts.txt", "concept_known = {}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "['concept_known']"
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun unresolvedConcept_reportsWarning() {
        val m1 = ChronicleInspectionBundle.message("localisation.unresolvedConcept.desc", "concept_missing")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "['${error(m1)}concept_missing${errorEnd()}']"
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun ignoredNames_skipped() {
        inspection.ignoredNames = "concept_ignored*"
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "['concept_ignored_one']"
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }

    @Test
    fun ignoreByConfigs_skippedWhenExtendedDefinitionExists() {
        inspection.ignoreByConfigs = true
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml") {
            """
            l_english:
             key: "['extended_concept']"
            """.trimIndent()
        }
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.checkHighlighting()
    }
}
