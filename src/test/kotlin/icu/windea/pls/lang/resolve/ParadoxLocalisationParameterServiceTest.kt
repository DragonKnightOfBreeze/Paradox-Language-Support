package icu.windea.pls.lang.resolve

import com.intellij.openapi.util.TextRange
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.CwtDataTypes
import icu.windea.pls.config.config.CwtPropertyConfig
import icu.windea.pls.core.util.ReadWriteAccess
import icu.windea.pls.lang.psi.light.ParadoxLocalisationParameterLightElement
import icu.windea.pls.lang.search.ParadoxLocalisationParameterSearch
import icu.windea.pls.lang.util.ParadoxConfigManager
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.localisation.psi.ParadoxLocalisationParameter
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxLocalisationParameterService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationParameterServiceTest : BasePlatformTestCase(), ChronicleTestScope {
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

    // region Resolve Parameter & Argument

    @Test
    fun resolveParameter_fromPropertyAndPsiParameter_returnsReadAccessLightElement() {
        markFileInfo(gameType, "localisation/00_l_english.yml")
        val locFile = myFixture.configureByText(
            "00_l_english.yml",
            "l_english:\n loc_with_param: \"Hello ${'$'}TARGET${'$'}\"\n",
        ) as ParadoxLocalisationFile

        val locProp = locFile.properties.first()
        val locParam = PsiTreeUtil.findChildOfType(locProp, ParadoxLocalisationParameter::class.java)!!

        val fromProp = ParadoxLocalisationParameterService.resolveParameter(locProp, "TARGET")!!
        assertEquals("TARGET", fromProp.name)
        assertEquals("loc_with_param", fromProp.localisationName)
        assertEquals(ReadWriteAccess.Read, fromProp.readWriteAccess)

        val fromPsi = ParadoxLocalisationParameterService.resolveParameter(locParam)!!
        assertEquals("TARGET", fromPsi.name)
        assertEquals("loc_with_param", fromPsi.localisationName)
        assertEquals(ReadWriteAccess.Read, fromPsi.readWriteAccess)
    }

    @Test
    fun resolveArgument_resolvesWriteAccessLightElementAndRejectsNonLocalisationParamConfig() {
        markFileInfo(gameType, "localisation/00_arg_l_english.yml")
        myFixture.configureByText("00_arg_l_english.yml", "l_english:\n loc_with_param: \"Hello \${'$'}TARGET${'$'}\"\n")
        markFileInfo(gameType, "common/any_items/00_loc_arg.txt")
        val scriptFile = myFixture.configureByText(
            "00_loc_arg.txt",
            """
            d = {
                loc_param_host_block = {
                    loc_ref = loc_with_param
                }
                str_prop = "plain"
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val blockProps = scriptFile.block!!.propertyList[0].block!!.propertyList
        val nonParamProp = blockProps[1]
        val nonParamConfig = ParadoxConfigManager.getConfigs(nonParamProp).first()
        assertNull(ParadoxLocalisationParameterService.resolveArgument(nonParamProp.propertyKey, null, nonParamConfig))

        // Verify full <container> = { loc_ref = <loc> params = { <param> = <val> } } pattern
        markFileInfo(gameType, "common/any_items/01_loc_arg2.txt")
        val locHostFile = myFixture.configureByText(
            "01_loc_arg2.txt",
            """
            d = {
                loc_param_host = loc_with_param
                loc_param_host_block = {
                    PARAM_KEY = "value"
                }
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        val hostProps = locHostFile.block!!.propertyList[0].block!!.propertyList
        val argProp = hostProps[1].block!!.propertyList[0]
        val argConfig = ParadoxConfigManager.getConfigs(argProp).first() as CwtPropertyConfig
        val resolved = ParadoxLocalisationParameterService.resolveArgument(argProp.propertyKey, TextRange.create(0, 9), argConfig)!!
        assertEquals("PARAM_KEY", resolved.name)
        assertEquals("loc_with_param", resolved.localisationName)
        assertEquals(ReadWriteAccess.Write, resolved.readWriteAccess)
    }

    @Test
    fun resolveArgument_quotedKeyAndParameterizedScriptPatterns_avoidOutOfBoundsAndIndexSafely() {
        markFileInfo(gameType, "localisation/01_quoted_arg_l_english.yml")
        myFixture.configureByText(
            "01_quoted_arg_l_english.yml",
            "l_english:\n loc_with_param: \"Hello ${'$'}MAX${'$'}\"\n",
        )
        markFileInfo(gameType, "common/any_items/02_quoted_loc_arg.txt")
        val scriptFile = myFixture.configureByText(
            "02_quoted_loc_arg.txt",
            """
            d = {
                loc_param_host = loc_with_param
                loc_param_host_block = {
                    "MAX" = ${'$'}MAX${'$'}
                    "${'$'}MAX${'$'}" = ${'$'}MAX${'$'}
                }
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val blockProps = scriptFile.block!!.propertyList[0].block!!.propertyList[1].block!!.propertyList
        val quotedProp = blockProps[0]
        val quotedKey = quotedProp.propertyKey
        val quotedConfig = ParadoxConfigManager.getConfigs(quotedProp).first() as CwtPropertyConfig

        // Direct service call with unquoted expression range & null range
        val resolvedDirect = ParadoxLocalisationParameterService.resolveArgument(quotedKey, TextRange.create(0, 3), quotedConfig)!!
        assertEquals("MAX", resolvedDirect.name)
        assertEquals("loc_with_param", resolvedDirect.localisationName)
        assertEquals(ReadWriteAccess.Write, resolvedDirect.readWriteAccess)

        val resolvedNullRange = ParadoxLocalisationParameterService.resolveArgument(quotedKey, null, quotedConfig)!!
        assertEquals("MAX", resolvedNullRange.name)

        // Full PSI reference resolution path (where rangeInElement = [1, 4) for "\"MAX\"")
        val resolvedByRef = quotedKey.reference?.resolve() as? ParadoxLocalisationParameterLightElement
        assertNotNull(resolvedByRef)
        assertEquals("MAX", resolvedByRef!!.name)
        assertEquals("loc_with_param", resolvedByRef.localisationName)

        // Parameterized quoted key ("$MAX$" = $MAX$): PSI reference and direct resolution both return null without out-of-bounds
        val paramProp = blockProps[1]
        val paramKey = paramProp.propertyKey
        val paramConfig = ParadoxConfigManager.getConfigs(paramProp)
            .filterIsInstance<CwtPropertyConfig>()
            .first { it.configExpression.type == CwtDataTypes.LocalisationParameter }
        assertNull(paramKey.reference?.resolve())
        assertNull(ParadoxLocalisationParameterService.resolveArgument(paramKey, TextRange.create(0, 5), paramConfig))
        assertNull(ParadoxLocalisationParameterService.resolveArgument(paramKey, null, paramConfig))

        // Verify merged index data was built cleanly for the quoted localisation argument
        val selector = ParadoxLocalisationParameterSearch.selector(project, scriptFile)
        val indexed = ParadoxLocalisationParameterSearch.search(null, "loc_with_param", selector).findAll()
        assertEquals(listOf("MAX"), indexed.map { it.name })
    }

    @Test
    fun resolveArgument_parameterizedLocalisationHost_returnsNull() {
        markFileInfo(gameType, "common/any_items/03_param_loc_host.txt")
        val scriptFile = myFixture.configureByText(
            "03_param_loc_host.txt",
            """
            d = {
                loc_param_host = "${'$'}LOC${'$'}"
                loc_param_host_block = {
                    PARAM_KEY = "value"
                }
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val argProp = scriptFile.block!!.propertyList[0].block!!.propertyList[1].block!!.propertyList[0]
        val argConfig = ParadoxConfigManager.getConfigs(argProp).first() as CwtPropertyConfig
        assertNull(ParadoxLocalisationParameterService.resolveArgument(argProp.propertyKey, null, argConfig))
        assertNull(argProp.propertyKey.reference?.resolve())
    }

    // endregion
}
