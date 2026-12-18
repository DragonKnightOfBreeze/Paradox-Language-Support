package icu.windea.pls.lang.resolve

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.configExpression.CwtDataExpression
import icu.windea.pls.config.configExpression.CwtDataExpressionRole
import icu.windea.pls.lang.psi.light.ParadoxDefinitionSnippetLightElement
import icu.windea.pls.lang.psi.light.ParadoxLocalisationSnippetLightElement
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxSnippetService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxSnippetServiceTest : BasePlatformTestCase(), ChronicleTestScope {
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

    // region Resolve Related Definitions & Localisations

    @Test
    fun resolveRelatedDefinitions_andLocalisations_resolveByExpandedTemplates() {
        markFileInfo(gameType, "common/snippet_targets/00_targets.txt")
        val targetFile = myFixture.configureByText("00_targets.txt", "prefix_alpha_suffix = {}") as ParadoxScriptFile
        markFileInfo(gameType, "localisation/00_l_english.yml")
        val locFile = myFixture.configureByText("00_l_english.yml", "l_english:\n loc_prefix_alpha: \"Alpha\"\n") as ParadoxLocalisationFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val defTemplates = CwtDataExpression.resolve("<snippet_target>|prefix_\$_suffix", CwtDataExpressionRole.Value).metadata.snippetTemplates!!
        val defSnippet = ParadoxDefinitionSnippetLightElement(targetFile, "alpha", "snippet_target", defTemplates, gameType, project)
        assertEquals(listOf(targetFile.block!!.propertyList[0]), ParadoxSnippetService.resolveRelatedDefinitions(defSnippet))

        val emptyDefSnippet = ParadoxDefinitionSnippetLightElement(targetFile, "", "snippet_target", defTemplates, gameType, project)
        assertEquals(emptyList<Any>(), ParadoxSnippetService.resolveRelatedDefinitions(emptyDefSnippet))

        val locTemplates = CwtDataExpression.resolve("localisation|loc_prefix_\$", CwtDataExpressionRole.Value).metadata.snippetTemplates!!
        val locSnippet = ParadoxLocalisationSnippetLightElement(locFile, "alpha", locTemplates, gameType, project)
        assertEquals(listOf(locFile.properties[0]), ParadoxSnippetService.resolveRelatedLocalisations(locSnippet))

        val emptyLocSnippet = ParadoxLocalisationSnippetLightElement(locFile, "alpha", emptyList(), gameType, project)
        assertEquals(emptyList<Any>(), ParadoxSnippetService.resolveRelatedLocalisations(emptyLocSnippet))
    }

    // endregion
}
