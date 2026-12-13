package icu.windea.pls.lang.resolve

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.config.util.CwtConfigManager
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.ep.resolve.ReferenceLinkProvider
import icu.windea.pls.lang.psi.light.ParadoxModifierLightElement
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ReferenceLinkService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ReferenceLinkServiceTest : BasePlatformTestCase(), ChronicleTestScope {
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

    // region Prefix Dispatch & Unresolved Messages

    @Test
    fun supports_matchesRegisteredPrefixesOnly() {
        assertTrue(ReferenceLinkService.supports("cwt:stellaris:links/owner"))
        assertTrue(ReferenceLinkService.supports("pdx.sv:my_var"))
        assertTrue(ReferenceLinkService.supports("pdx.d:test_item/alpha"))
        assertTrue(ReferenceLinkService.supports("pdx.l:alpha"))
        assertTrue(ReferenceLinkService.supports("pdx.p:common/test_items/00_items.txt"))
        assertTrue(ReferenceLinkService.supports("pdx.m:predef_mod"))
        assertFalse(ReferenceLinkService.supports("unknown:foo"))
        assertFalse(ReferenceLinkService.supports(""))
    }

    @Test
    fun getUnresolvedMessage_returnsProviderMessageOrDefaultFallback() {
        val cwtMsg = ReferenceLinkService.getUnresolvedMessage("cwt:stellaris:links/missing")
        val svMsg = ReferenceLinkService.getUnresolvedMessage("pdx.sv:missing_var")
        val defMsg = ReferenceLinkService.getUnresolvedMessage("pdx.d:missing_def")
        val locMsg = ReferenceLinkService.getUnresolvedMessage("pdx.l:missing_loc")
        val pathMsg = ReferenceLinkService.getUnresolvedMessage("pdx.p:missing/path.txt")
        val modMsg = ReferenceLinkService.getUnresolvedMessage("pdx.m:missing_mod")
        val defaultMsg = ReferenceLinkService.getUnresolvedMessage("unknown:link")

        Assert.assertNotEquals(ReferenceLinkProvider.getDefaultUnresolvedMessage("cwt:stellaris:links/missing"), cwtMsg)
        Assert.assertNotEquals(ReferenceLinkProvider.getDefaultUnresolvedMessage("pdx.sv:missing_var"), svMsg)
        Assert.assertNotEquals(ReferenceLinkProvider.getDefaultUnresolvedMessage("pdx.d:missing_def"), defMsg)
        Assert.assertNotEquals(ReferenceLinkProvider.getDefaultUnresolvedMessage("pdx.l:missing_loc"), locMsg)
        Assert.assertNotEquals(ReferenceLinkProvider.getDefaultUnresolvedMessage("pdx.p:missing/path.txt"), pathMsg)
        Assert.assertNotEquals(ReferenceLinkProvider.getDefaultUnresolvedMessage("pdx.m:missing_mod"), modMsg)
        assertEquals(ReferenceLinkProvider.getDefaultUnresolvedMessage("unknown:link"), defaultMsg)
    }

    // endregion

    // region Resolve & Create PSI Links

    @Test
    fun resolve_and_createPsiLink_forScriptedVariableDefinitionLocalisationAndFilePath() {
        markFileInfo(gameType, "common/scripted_variables/00_vars.txt")
        val varFile = myFixture.configureByText("00_vars.txt", "@global_rate = 10") as ParadoxScriptFile
        markFileInfo(gameType, "common/test_items/00_items.txt")
        val defFile = myFixture.configureByText("00_items.txt", "alpha_item = { is_special = yes }") as ParadoxScriptFile
        markFileInfo(gameType, "localisation/00_l_english.yml")
        val locFile = myFixture.configureByText("00_l_english.yml", "l_english:\n alpha_item: \"Alpha\"") as ParadoxLocalisationFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val sv = varFile.block!!.scriptedVariableList.first()
        val def = defFile.block!!.propertyList.first()
        val loc = locFile.properties.first()

        // Resolve
        assertSame(sv, ReferenceLinkService.resolve("pdx.sv:global_rate", defFile))
        assertSame(sv, ReferenceLinkService.resolve("pdx.sv:stellaris:global_rate", defFile))
        assertNull(ReferenceLinkService.resolve("pdx.sv:vic3:global_rate", defFile))

        assertSame(def, ReferenceLinkService.resolve("pdx.d:alpha_item", defFile))
        assertSame(def, ReferenceLinkService.resolve("pdx.d:test_item/alpha_item", defFile))
        assertSame(def, ReferenceLinkService.resolve("pdx.d:stellaris:test_item.special/alpha_item", defFile))

        assertSame(loc, ReferenceLinkService.resolve("pdx.l:alpha_item", defFile))
        assertSame(defFile, ReferenceLinkService.resolve("pdx.p:common/test_items/00_items.txt", defFile))

        assertNull(ReferenceLinkService.resolve("unknown:target", defFile))
        assertNull(ReferenceLinkService.resolve("pdx.sv:", defFile))

        // Create PSI Links
        assertEquals("<a href=\"psi_element://pdx.sv:stellaris:global_rate\"><code>global_rate</code></a>", ReferenceLinkService.createPsiLink(sv, plainLink = false))
        assertEquals("<a href=\"psi_element://pdx.sv:stellaris:global_rate\">global_rate</a>", ReferenceLinkService.createPsiLink(sv, plainLink = true))
        assertEquals("<a href=\"psi_element://pdx.d:stellaris:test_item.special/alpha_item\"><code>alpha_item</code></a>", ReferenceLinkService.createPsiLink(def, plainLink = false))
        assertEquals("<a href=\"psi_element://pdx.l:stellaris:alpha_item\"><code>alpha_item</code></a>", ReferenceLinkService.createPsiLink(loc, plainLink = false))
        assertNull(ReferenceLinkService.createPsiLink(defFile, plainLink = true))
    }

    @Test
    fun resolve_and_createPsiLink_forCwtConfigAndModifier() {
        markFileInfo(gameType, "common/test_items/01_ctx.txt")
        val ctxFile = myFixture.configureByText("01_ctx.txt", "ctx_item = {}") as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)
        val linkElement = configGroup.links["owner"]!!.pointer.element as CwtProperty
        linkElement.putUserData(CwtConfigManager.Keys.config, configGroup.links["owner"])

        val resolvedLink = ReferenceLinkService.resolve("cwt:stellaris:links/owner", ctxFile)
        assertSame(linkElement, resolvedLink)

        val createdLink = ReferenceLinkService.createPsiLink(linkElement, plainLink = false)
        assertNotNull(createdLink)
        assertTrue(createdLink!!.contains("cwt:stellaris:links/owner"))

        val resolvedMod = ReferenceLinkService.resolve("pdx.m:predef_mod", ctxFile)
        assertTrue(resolvedMod is ParadoxModifierLightElement)
        assertEquals("predef_mod", (resolvedMod as ParadoxModifierLightElement).name)
        assertNull(ReferenceLinkService.resolve("pdx.m:nonexistent_mod", ctxFile))
    }

    // endregion
}
