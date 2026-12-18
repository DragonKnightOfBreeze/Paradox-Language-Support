package icu.windea.pls.lang.resolve

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxLocalisationService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/resolve_service")
        markConfigDirectory("features/resolve_service/.config")
        initInjectedConfigGroups(project, gameType)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Related Items & Presentable Text

    @Test
    fun resolveRelatedScriptedVariables_and_definitions_and_localisations() {
        markFileInfo(gameType, "common/scripted_variables/00_sv.txt")
        myFixture.configureByText("00_sv.txt", "@alpha_item = 5")
        markFileInfo(gameType, "common/test_items/00_items.txt")
        myFixture.configureByText("00_items.txt", "alpha_item = {}")
        markFileInfo(gameType, "localisation/00_l_english.yml")
        val locFile = myFixture.configureByText(
            "00_l_english.yml",
            """
            l_english:
             alpha_item: "Alpha Display"
             alpha_item_desc: "Alpha Description"
             empty_loc: ""
            """.trimIndent(),
        ) as ParadoxLocalisationFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val locAlpha = locFile.properties[0]
        val locDesc = locFile.properties[1]
        val locEmpty = locFile.properties[2]

        val svs = ParadoxLocalisationService.resolveRelatedScriptedVariables(locAlpha)
        assertEquals(listOf("alpha_item"), svs.map { it.name })

        val defsFromName = ParadoxLocalisationService.resolveRelatedDefinitions(locAlpha)
        assertEquals(listOf("alpha_item"), defsFromName.map { it.name })
        val defsFromDesc = ParadoxLocalisationService.resolveRelatedDefinitions(locDesc)
        assertEquals(listOf("alpha_item"), defsFromDesc.map { it.name })

        assertEquals(1, ParadoxLocalisationService.resolveRelatedLocalisationsFrom("alpha_item", locFile, onlyOne = true).size)
        assertEquals(emptyList<Any>(), ParadoxLocalisationService.resolveRelatedLocalisationsFrom("", locFile))
        assertEquals(emptyList<Any>(), ParadoxLocalisationService.resolveRelatedLocalisationsFrom(null, locFile))

        assertEquals("Alpha Display", ParadoxLocalisationService.resolvePresentableText(locAlpha))
        assertNull(ParadoxLocalisationService.resolvePresentableText(locEmpty))
    }

    // endregion
}
