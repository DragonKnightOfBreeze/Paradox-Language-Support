package icu.windea.pls.lang.resolve

import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.config.CwtDataTypes
import icu.windea.pls.config.config.CwtPropertyConfig
import icu.windea.pls.lang.util.ParadoxConfigManager
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptParameter
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxExtendedConfigService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxExtendedConfigServiceTest : BasePlatformTestCase(), ChronicleTestScope {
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

    // region Extended Parameter & Inline Script Configs

    @Test
    fun getContextConfigs_handlesNonInheritAndInheritParameterWithDynamicContextMarking() {
        markFileInfo(gameType, "common/scripted_triggers/00_ext.txt")
        val trigFile = myFixture.configureByText(
            "00_ext.txt",
            "param_trigger = { value_action = ${'$'}FIXED_PARAM${'$'} }",
        ) as ParadoxScriptFile
        markFileInfo(gameType, "common/inline_scripts/ext/inherit_inline.txt")
        myFixture.configureByText(
            "inherit_inline.txt",
            "flag_action = ${'$'}INHERIT_PARAM${'$'}",
        )
        markFileInfo(gameType, "common/any_items/00_caller.txt")
        val callerFile = myFixture.configureByText(
            "00_caller.txt",
            """
            caller = {
                inline_script = {
                    script = "ext/inherit_inline"
                    INHERIT_PARAM = "sub_flag = yes"
                }
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)

        // Non-inherit parameter config
        val fixedConfig = configGroup.extendedParameters["FIXED_PARAM"]!!.single()
        val fixedParam = PsiTreeUtil.findChildOfType(trigFile, ParadoxScriptParameter::class.java)!!
        val fixedLight = ParadoxParameterService.resolveParameter(fixedParam)!!
        val fixedConfigs = ParadoxExtendedConfigService.getContextConfigs(fixedConfig, fixedLight)
        assertEquals(CwtDataTypes.Int, fixedConfigs.single().configs!!.single().configExpression.type)
        assertNotNull(ParadoxExtendedConfigService.getContextContainerConfig(fixedConfig, fixedLight))

        // Inherit parameter config resolves from parent of `inline_script` usage (which is `caller`)
        val argProp = callerFile.block!!.propertyList[0].block!!.propertyList[0].block!!.propertyList[1]
        val argLight = ParadoxParameterService.resolveArgument(argProp.propertyKey, null, ParadoxConfigManager.getConfigs(argProp).first())!!
        val inheritConfig = configGroup.extendedParameters["INHERIT_PARAM"]!!.single()
        val inherited = ParadoxExtendedConfigService.getContextConfigs(inheritConfig, argLight)
        assertTrue(inherited.isNotEmpty())
        assertTrue(inherited.single().configs!!.any { it is CwtPropertyConfig && it.key == "int_prop" })
    }

    @Test
    fun getContextConfigs_forExtendedInlineScript_returnsConfiguredContextAndContainer() {
        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)
        val extInlineConfig = configGroup.extendedInlineScripts["ext/known_inline"]!!
        assertNotNull(ParadoxExtendedConfigService.getContextContainerConfig(extInlineConfig))
        val configs = ParadoxExtendedConfigService.getContextConfigs(extInlineConfig)
        assertTrue(configs.single().configs!!.single().configs!!.any { it is CwtPropertyConfig && it.key == "from_ext" })
    }

    // endregion
}
