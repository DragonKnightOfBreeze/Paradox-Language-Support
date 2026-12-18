package icu.windea.pls.lang.resolve.util

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.config.config.CwtPropertyConfig
import icu.windea.pls.lang.psi.light.ParadoxComplexEnumValueLightElement
import icu.windea.pls.lang.psi.light.ParadoxDefinitionSnippetLightElement
import icu.windea.pls.lang.psi.light.ParadoxDynamicValueLightElement
import icu.windea.pls.lang.psi.light.ParadoxLocalisationSnippetLightElement
import icu.windea.pls.lang.psi.light.ParadoxMeshLocatorLightElement
import icu.windea.pls.lang.psi.light.ParadoxModifierLightElement
import icu.windea.pls.lang.psi.light.ParadoxShaderEffectLightElement
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptString
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxExpressionSupportFactory
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxExpressionSupportFactoryTest : BasePlatformTestCase(), ChronicleTestScope {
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

    // region Definitions, Localisations & Snippets

    @Test
    fun resolveDefinition_and_resolveLocalisation_and_snippets() {
        markFileInfo(gameType, "common/test_items/00_def.txt")
        val defFile = myFixture.configureByText("00_def.txt", "alpha_item = { loc_ref = loc_a }") as ParadoxScriptFile
        markFileInfo(gameType, "localisation/00_l_english.yml")
        val locFile = myFixture.configureByText("00_l_english.yml", "l_english:\n loc_a: \"Alpha\"\n") as ParadoxLocalisationFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)
        val itemProps = configGroup.declarations["test_item"]!!.config.configs!!.filterIsInstance<CwtPropertyConfig>().associateBy { it.key }
        val scriptItem = defFile.block!!.propertyList[0]
        val locRefExpr = scriptItem.block!!.propertyList[0].propertyValue as ParadoxScriptString

        val csvRowConfig = configGroup.rows["test_csv_row"]!!.columns.first { it.key == "ref_item" }.valueConfig!!
        assertSame(scriptItem, ParadoxExpressionSupportFactory.resolveDefinition(locRefExpr, "alpha_item", csvRowConfig))
        assertEquals(listOf(scriptItem), ParadoxExpressionSupportFactory.resolveAllDefinition(locRefExpr, "alpha_item", csvRowConfig))
        assertNull(ParadoxExpressionSupportFactory.resolveDefinition(locRefExpr, "", csvRowConfig))

        val locConfig = itemProps["loc_ref"]!!.valueConfig!!
        assertSame(locFile.properties[0], ParadoxExpressionSupportFactory.resolveLocalisation(locRefExpr, "loc_a", locConfig))
        assertEquals(listOf(locFile.properties[0]), ParadoxExpressionSupportFactory.resolveAllLocalisation(locRefExpr, "loc_a", locConfig))
        assertNull(ParadoxExpressionSupportFactory.resolveLocalisation(locRefExpr, "", locConfig))

        val defSnippet = ParadoxExpressionSupportFactory.resolveDefinitionSnippet(locRefExpr, "foo", itemProps["snippet_def"]!!.valueConfig!!)
        assertTrue(defSnippet is ParadoxDefinitionSnippetLightElement)
        assertEquals("foo", (defSnippet as ParadoxDefinitionSnippetLightElement).name)

        val locSnippet = ParadoxExpressionSupportFactory.resolveLocalisationSnippet(locRefExpr, "bar", itemProps["snippet_loc"]!!.valueConfig!!)
        assertTrue(locSnippet is ParadoxLocalisationSnippetLightElement)
        assertEquals("bar", (locSnippet as ParadoxLocalisationSnippetLightElement).name)
    }

    // endregion

    // region Enum, DynamicValue, Modifier, ShaderEffect & MeshLocator

    @Test
    fun resolveEnumValue_dynamicValue_modifier_shaderAndMesh() {
        markFileInfo(gameType, "common/ce_items/00_ce.txt")
        myFixture.configureByText("00_ce.txt", "ce_val = { value = 1 }")
        markFileInfo(gameType, "common/test_items/00_host.txt")
        val hostFile = myFixture.configureByText("00_host.txt", "host_item = { dyn_set = dyn_created }") as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)
        val itemProps = configGroup.declarations["test_item"]!!.config.configs!!.filterIsInstance<CwtPropertyConfig>().associateBy { it.key }
        val hostVal = hostFile.block!!.propertyList[0].block!!.propertyList[0].propertyValue as ParadoxScriptString

        // Static & complex enum
        assertNotNull(ParadoxExpressionSupportFactory.resolveStaticEnumValue("alpha", itemProps["enum_ref"]!!.valueConfig!!))
        assertNull(ParadoxExpressionSupportFactory.resolveStaticEnumValue("missing", itemProps["enum_ref"]!!.valueConfig!!))
        assertNotNull(ParadoxExpressionSupportFactory.resolveEnumValue(hostVal, "alpha", itemProps["enum_ref"]!!.valueConfig!!))

        val ceResolved = ParadoxExpressionSupportFactory.resolveComplexEnumValue(hostVal, "ce_val", itemProps["ce_ref"]!!.valueConfig!!)
        assertTrue(ceResolved is ParadoxComplexEnumValueLightElement)
        assertEquals("ce_val", (ceResolved as ParadoxComplexEnumValueLightElement).name)

        // Dynamic value (predefined + indexed)
        val dynPredef = ParadoxExpressionSupportFactory.resolveDynamicValue(hostVal, "dyn_one", itemProps["dyn_ref"]!!.valueConfig!!)
        assertNotNull(dynPredef)
        val dynIndexed = ParadoxExpressionSupportFactory.resolveDynamicValue(hostVal, "dyn_created", itemProps["dyn_ref"]!!.valueConfig!!)
        assertTrue(dynIndexed is ParadoxDynamicValueLightElement)

        // Modifier
        val mod = ParadoxExpressionSupportFactory.resolveModifier(hostVal, "predef_mod", configGroup)
        assertTrue(mod is ParadoxModifierLightElement)
        assertNull(ParadoxExpressionSupportFactory.resolveModifier(hostVal, "", configGroup))

        // Shader & Mesh
        val shader = ParadoxExpressionSupportFactory.resolveShaderEffect(hostVal, "fx_glow", configGroup)
        assertTrue(shader is ParadoxShaderEffectLightElement)
        val mesh = ParadoxExpressionSupportFactory.resolveMeshLocator(hostVal, "loc_turret", configGroup)
        assertTrue(mesh is ParadoxMeshLocatorLightElement)
    }

    // endregion

    // region Scope, ValueField & Localisation Links/Commands

    @Test
    fun resolvePredefinedScopesAndLocalisationLinksCommands_dispatchCorrectly() {
        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)

        assertNotNull(ParadoxExpressionSupportFactory.resolveSystemScope("This", configGroup))
        assertNull(ParadoxExpressionSupportFactory.resolveSystemScope("Missing", configGroup))

        assertNotNull(ParadoxExpressionSupportFactory.resolveScope("owner", configGroup))
        assertNull(ParadoxExpressionSupportFactory.resolveScope("num_ships", configGroup)) // value link, not scope

        assertNotNull(ParadoxExpressionSupportFactory.resolveValueField("num_ships", configGroup))
        assertNull(ParadoxExpressionSupportFactory.resolveValueField("owner", configGroup)) // scope link, not value
        assertNull(ParadoxExpressionSupportFactory.resolveValueField("value", configGroup)) // dynamic value link, not static

        assertNotNull(ParadoxExpressionSupportFactory.resolvePredefinedLocalisationScope("Owner", configGroup))
        assertNull(ParadoxExpressionSupportFactory.resolvePredefinedLocalisationScope("Missing", configGroup))

        assertNotNull(ParadoxExpressionSupportFactory.resolvePredefinedLocalisationCommand("GetName", configGroup))
        assertNull(ParadoxExpressionSupportFactory.resolvePredefinedLocalisationCommand("Missing", configGroup))
    }

    // endregion
}
